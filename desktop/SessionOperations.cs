using System;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.IO.Pipes;
using System.Net;
using System.Runtime.InteropServices;
using System.Security.Principal;
using System.Text;
using System.Threading;
using System.Threading.Tasks;
using Microsoft.Win32.SafeHandles;

internal sealed partial class SessionService
{
    // Independent lanes keep a continuous media or power request from blocking clipboard
    // and screen operations. The microphone lane serializes changes to the default device.
    private static readonly string[] OperationChannels = { "operation", "audio", "mic", "rdp-power", "task-start" };
    private readonly List<NamedPipeServerStream> operationListeners = new List<NamedPipeServerStream>();
    private readonly List<Task> operationTasks = new List<Task>();
    private bool relayReady, lockAfterRelay;
    private const int OperationTimeoutMs = 7500, OperationStartupMs = 5500;
    internal const int DesktopUnavailable = 3, InvalidOperationData = 4;
    internal const int MicrophoneFrameLimit = 16384; // Upper bound for one pipe frame of raw PCM.

    private void OpenOperationListeners()
    {
        foreach (string channel in OperationChannels)
            operationListeners.Add(CreateLocalPipe(Name + "-" + channel, owner));
    }

    private void StartOperationListeners()
    {
        for (int index = 0; index < OperationChannels.Length; index++)
        {
            string channel = OperationChannels[index];
            operationTasks.Add(Listen(operationListeners[index], pipe => ServeOperation(pipe, channel)));
        }
    }

    private void DisposeOperationListeners()
    {
        foreach (var listener in operationListeners) listener.Dispose();
    }

    internal sealed class Operation
    {
        internal string Header, Command, Argument, Extra, Channel;
        internal int InputLength, OutputLimit;
        internal bool Streaming { get { return Command == "audio" || Command == "mic" || Command == "rdp-power"; } }
        internal bool NeedsRelay { get { return Command != "screens" && Command != "mic-restore" &&
            Command != "rdp-power" && !TaskRules.IsOwnerCommand(Command); } }

        internal static bool TryParse(string header, string channel, out Operation request)
        {
            request = null;
            if (String.IsNullOrEmpty(header)) return false;
            string[] parts = header.Split(' ');
            int length;
            if (parts.Length < 2 || parts.Length > 4 ||
                !Int32.TryParse(parts[1], NumberStyles.None, CultureInfo.InvariantCulture, out length)) return false;
            string arg = parts.Length > 2 ? parts[2] : null;
            var next = new Operation {
                Header = header, Command = parts[0], Argument = arg, InputLength = length, Channel = "operation",
            };
            int maxInput = 0;
            int argCount = 0;
            switch (next.Command)
            {
                case "clipboard-get":
                    uint sequence;
                    if (!UInt32.TryParse(arg, NumberStyles.None, CultureInfo.InvariantCulture, out sequence)) return false;
                    argCount = 1;
                    next.OutputLimit = 20 * 1024 * 1024; // Includes base64 and JSON overhead.
                    break;
                case "clipboard-set":
                case "clipboard-set-image":
                    maxInput = next.Command == "clipboard-set" ? DesktopHost.MaxClipboardTextBytes : DesktopHost.MaxClipboardImageBytes;
                    if (next.Command == "clipboard-set-image" && length == 0) return false;
                    next.OutputLimit = 4096;
                    break;
                case "screenshot":
                    int monitor;
                    if (!Int32.TryParse(arg, NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out monitor) ||
                        monitor < -1 || monitor > 15) return false;
                    argCount = 1;
                    next.OutputLimit = 24 * 1024 * 1024;
                    break;
                case "screens": next.OutputLimit = 65536; break;
                case "lock": break;
                case "lock-on-end":
                    if (arg != "0" && arg != "1") return false;
                    argCount = 1;
                    break;
                case "audio": next.Channel = "audio"; break;
                case "mic":
                case "mic-restore": next.Channel = "mic"; break;
                case "rdp-power":
                    next.Extra = parts.Length == 4 ? parts[3] : null;
                    IPAddress address;
                    int port;
                    if (!DesktopPower.TryParseEndpoint(arg, next.Extra, out address, out port)) return false;
                    next.Channel = "rdp-power";
                    argCount = 2;
                    break;
                default:
                    if (!TaskRules.IsOwnerCommand(next.Command)) return false;
                    if (TaskRules.HasInput(next.Command))
                    {
                        if (length == 0) return false;
                        maxInput = TaskRules.InputLimit;
                    }
                    if (next.Command == "task-start") next.Channel = "task-start";
                    next.OutputLimit = TaskRules.OutputLimit;
                    break;
            }
            if (length > maxInput || parts.Length != 2 + argCount || (channel != null && next.Channel != channel)) return false;
            request = next;
            return true;
        }
    }

    internal static bool MayRunOperation(Operation request, bool ownerConsole, int consoleState, bool liveRelay)
    {
        if (request == null) return false;
        if (request.Command == "rdp-power") return true;
        if (TaskRules.IsOwnerCommand(request.Command)) return ownerConsole && IsSignedInConsoleState(consoleState);
        return ownerConsole && consoleState == ConsoleUnlocked && (!request.NeedsRelay || liveRelay);
    }

    private async Task ServeOperation(NamedPipeServerStream client, string channel)
    {
        using (var deadline = CancellationTokenSource.CreateLinkedTokenSource(stopping.Token))
        using (deadline.Token.Register(() => CancelPipeIo(client)))
        {
            deadline.CancelAfter(OperationTimeoutMs);
            string header = await AuthenticatePipe(client, deadline.Token).ConfigureAwait(false);
            int separator = header == null ? -1 : header.IndexOf(' ');
            Operation request;
            if (separator < 0 || !Request.MatchesSecret(header.Substring(0, separator), secret) ||
                !Operation.TryParse(header.Substring(separator + 1), channel, out request)) return;

            if (request.Command == "rdp-power")
            {
                await ServePowerWatch(client, request, deadline).ConfigureAwait(false);
                return;
            }

            uint session = ActiveConsoleSession;
            CancellationToken relay = CancellationToken.None;
            bool liveRelay;
            lock (relayGate)
            {
                liveRelay = relayConsole != null && relayReady && relaySession == session && !relayConsole.IsCancellationRequested;
                if (liveRelay) relay = relayConsole.Token;
            }
            if (!MayRunOperation(request, IsOwnerConsole(session), ConsoleState(session), liveRelay))
            {
                await WriteResponse(client, OperationResult(request.Streaming, DesktopUnavailable, new byte[0]),
                    deadline.Token).ConfigureAwait(false);
                return;
            }
            // ShellExecute with runas may wait for a phone user to answer UAC.
            if (request.Command == "task-start") deadline.CancelAfter(115000);
            using (var scope = CancellationTokenSource.CreateLinkedTokenSource(deadline.Token,
                request.NeedsRelay ? relay : CancellationToken.None))
            {
                if (request.Streaming)
                {
                    deadline.CancelAfter(OperationStartupMs);
                    await RelayMediaOperation(client, request, session, deadline, scope.Token).ConfigureAwait(false);
                    return;
                }

                var input = new byte[request.InputLength];
                if (!await ReadExactly(client, input, scope.Token).ConfigureAwait(false)) return;
                using (var disconnected = CancellationTokenSource.CreateLinkedTokenSource(scope.Token))
                {
                    Task end = WatchOperationClient(client, disconnected);
                    try
                    {
                        byte[] result = request.Command == "lock-on-end" ?
                            SetLockAfterRelay(session, request.Argument == "1") :
                            await RunOwnerOperation(request, session, input, disconnected.Token).ConfigureAwait(false);
                        await client.WriteAsync(result, 0, result.Length, disconnected.Token).ConfigureAwait(false);
                        await end.ConfigureAwait(false);
                    }
                    finally { disconnected.Cancel(); }
                }
            }
        }
    }

    private byte[] SetLockAfterRelay(uint session, bool enabled)
    {
        lock (relayGate)
        {
            if (relayConsole == null || !relayReady || relaySession != session || relayConsole.IsCancellationRequested)
                return OperationResult(false, DesktopUnavailable, new byte[0]);
            lockAfterRelay = enabled;
        }
        return OperationResult(false, 0, new byte[0]);
    }

    private async Task LockAfterRelay(uint session)
    {
        if (stopping.IsCancellationRequested || !IsOwnerConsole(session) || !IsConsoleUnlocked(session)) return;
        Operation request;
        Operation.TryParse("lock 0", "operation", out request);
        using (var limit = CancellationTokenSource.CreateLinkedTokenSource(stopping.Token))
        {
            limit.CancelAfter(OperationStartupMs);
            try { await RunOwnerOperation(request, session, new byte[0], limit.Token).ConfigureAwait(false); }
            catch (Exception error) { LogThrottled(FormatFailure("Could not lock the owner console", error, secret)); }
        }
    }

    private static async Task WatchOperationClient(NamedPipeServerStream client, CancellationTokenSource scope)
    {
        using (scope.Token.Register(() => CancelPipeIo(client)))
        {
            try { await client.ReadAsync(new byte[1], 0, 1, scope.Token).ConfigureAwait(false); }
            catch (IOException) { }
            catch (OperationCanceledException) { }
            finally
            {
                try { scope.Cancel(); }
                catch (ObjectDisposedException) { }
            }
        }
    }

    private async Task<byte[]> RunOwnerOperation(Operation request, uint session, byte[] input, CancellationToken cancel)
    {
        cancel.ThrowIfCancellationRequested();
        string name = RelayPrefix + Hex(RandomBytes(16));
        uint pid;
        using (var pipe = CreateLocalPipe(name, owner))
        using (var job = StartHelper("owner-operation", name, null, session, out pid, consoleOwner: owner,
            launchChildren: request.Command == "task-start", signedInOnly: TaskRules.IsOwnerCommand(request.Command)))
        using (cancel.Register(() => CancelPipeIo(pipe)))
        {
            await ConnectOwnerHelper(pipe, pid, request, cancel).ConfigureAwait(false);
            if (input.Length > 0) await pipe.WriteAsync(input, 0, input.Length, cancel).ConfigureAwait(false);
            var header = new byte[5];
            if (!await ReadExactly(pipe, header, cancel).ConfigureAwait(false)) throw new EndOfStreamException();
            int length = IPAddress.NetworkToHostOrder(BitConverter.ToInt32(header, 1));
            if (length < 0 || length > request.OutputLimit || (header[0] != 0 && length != 0))
                throw new InvalidDataException("Invalid owner helper result.");
            var result = new byte[length];
            if (!await ReadExactly(pipe, result, cancel).ConfigureAwait(false)) throw new EndOfStreamException();
            // A lock changes the console state by design. Reads cannot return data across a session change.
            if (length > 0 && !MayRunOperation(request, IsOwnerConsole(session), ConsoleState(session), true))
                return OperationResult(false, DesktopUnavailable, new byte[0]);
            return OperationResult(false, header[0], result);
        }
    }

    private async Task RelayMediaOperation(NamedPipeServerStream client, Operation request, uint session,
        CancellationTokenSource deadline, CancellationToken cancel)
    {
        cancel.ThrowIfCancellationRequested();
        string name = RelayPrefix + Hex(RandomBytes(16));
        uint pid;
        using (var pipe = CreateLocalPipe(name, owner))
        using (var job = StartHelper("owner-operation", name, null, session, out pid, consoleOwner: owner))
        using (var media = CancellationTokenSource.CreateLinkedTokenSource(cancel))
        using (media.Token.Register(() => CancelPipeIo(pipe)))
        using (media.Token.Register(() => CancelPipeIo(client)))
        {
            await ConnectOwnerHelper(pipe, pid, request, media.Token).ConfigureAwait(false);
            var status = new byte[1];
            if (!await ReadExactly(pipe, status, media.Token).ConfigureAwait(false)) throw new EndOfStreamException();
            if (status[0] != 0)
            {
                await WriteResponse(client, status, media.Token).ConfigureAwait(false);
                return;
            }
            await client.WriteAsync(status, 0, 1, media.Token).ConfigureAwait(false);
            deadline.CancelAfter(Timeout.Infinite);
            if (request.Command == "mic")
                await RelayMicrophone(client, pipe, status, media).ConfigureAwait(false);
            else
            {
                Task end = WatchOperationClient(client, media);
                Task output = pipe.CopyToAsync(client, 16384, media.Token);
                await Task.WhenAny(end, output).ConfigureAwait(false);
                media.Cancel();
                await DrainMedia(output).ConfigureAwait(false);
                await end.ConfigureAwait(false);
            }
        }
    }

    private static async Task RelayMicrophone(NamedPipeServerStream client, NamedPipeServerStream helper,
        byte[] status, CancellationTokenSource media)
    {
        Task input = ForwardMicrophone(client, helper, media.Token);
        Task<bool> complete = ReadExactly(helper, status, media.Token);
        try
        {
            if (await Task.WhenAny(input, complete).ConfigureAwait(false) == input)
            {
                await input.ConfigureAwait(false);
                // Give waveOut and the default-endpoint restoration time to finish after EOF.
                media.CancelAfter(4000);
            }
            if (await complete.ConfigureAwait(false))
            {
                await client.WriteAsync(status, 0, 1, media.Token).ConfigureAwait(false);
                media.CancelAfter(1200);
                await input.ConfigureAwait(false);
                await WatchOperationClient(client, media).ConfigureAwait(false);
            }
        }
        finally { media.Cancel(); }
        await DrainMedia(input).ConfigureAwait(false);
        await DrainMedia(complete).ConfigureAwait(false);
    }

    private static async Task ForwardMicrophone(Stream client, Stream helper, CancellationToken cancel)
    {
        // Forward explicit EOF even after a client disconnect so the helper can restore the endpoint.
        var header = new byte[4];
        var buffer = new byte[MicrophoneFrameLimit];
        while (true)
        {
            int length;
            try
            {
                if (!await ReadExactly(client, header, cancel).ConfigureAwait(false)) break;
                length = IPAddress.NetworkToHostOrder(BitConverter.ToInt32(header, 0));
                if (length <= 0 || length > buffer.Length) break;
                int offset = 0;
                while (offset < length)
                {
                    int got = await client.ReadAsync(buffer, offset, length - offset, cancel).ConfigureAwait(false);
                    if (got == 0) break;
                    offset += got;
                }
                if (offset != length) break;
            }
            catch (IOException) { break; }
            await helper.WriteAsync(header, 0, header.Length, cancel).ConfigureAwait(false);
            await helper.WriteAsync(buffer, 0, length, cancel).ConfigureAwait(false);
        }
        Array.Clear(header, 0, header.Length);
        await helper.WriteAsync(header, 0, header.Length, cancel).ConfigureAwait(false);
    }

    private static async Task DrainMedia(Task task)
    {
        try { await task.ConfigureAwait(false); }
        catch (IOException) { }
        catch (OperationCanceledException) { }
    }

    private static async Task ServePowerWatch(NamedPipeServerStream client, Operation request, CancellationTokenSource deadline)
    {
        // TCP and power requests are machine-wide. Watching here keeps RDP awake even
        // before logon and avoids running any helper on a locked desktop.
        await client.WriteAsync(new byte[1], 0, 1, deadline.Token).ConfigureAwait(false);
        deadline.CancelAfter(Timeout.Infinite);
        Task end = WatchOperationClient(client, deadline);
        Task watch = Task.Run(() => DesktopPower.WatchWindowsSignIn(request.Argument, request.Extra, deadline.Token.WaitHandle));
        await Task.WhenAny(end, watch).ConfigureAwait(false);
        deadline.Cancel();
        await end.ConfigureAwait(false);
        await watch.ConfigureAwait(false);
    }

    private static async Task ConnectOwnerHelper(NamedPipeServerStream pipe, uint pid, Operation request, CancellationToken cancel)
    {
        using (cancel.Register(pipe.Dispose))
            await pipe.WaitForConnectionAsync().ConfigureAwait(false);
        uint clientPid;
        if (!GetNamedPipeClientProcessId(pipe.SafePipeHandle, out clientPid) || clientPid != pid)
            throw new InvalidOperationException("Unexpected owner helper pipe client.");
        byte[] header = Encoding.ASCII.GetBytes(request.Header + "\n");
        await pipe.WriteAsync(header, 0, header.Length, cancel).ConfigureAwait(false);
    }

    internal static int RunOwnerHelper(string name)
    {
        if (name == null || !name.StartsWith(RelayPrefix, StringComparison.Ordinal) ||
            name.Length != RelayPrefix.Length + 32 || !IsLowerHex(name.Substring(RelayPrefix.Length))) return InvalidOperationData;
        using (var pipe = new NamedPipeClientStream(".", name, PipeDirection.InOut, PipeOptions.None, TokenImpersonationLevel.Anonymous))
        {
            pipe.Connect(OperationStartupMs);
            Operation request;
            if (!Operation.TryParse(ReadHeader(pipe, CancellationToken.None).GetAwaiter().GetResult(), null, out request) ||
                request.Command == "rdp-power" || request.Command == "lock-on-end") return InvalidOperationData;
            DesktopHost.RunOwnerOperation(request, pipe);
            // Keep buffered output available until the service has read it and closed.
            if (request.Command != "audio") pipe.ReadByte();
        }
        return 0;
    }

    internal static byte[] OperationResult(bool streaming, int code, byte[] body)
    {
        if (streaming) return new[] { (byte)code };
        byte[] packet = new byte[5 + body.Length];
        packet[0] = (byte)code;
        Buffer.BlockCopy(BitConverter.GetBytes(IPAddress.HostToNetworkOrder(body.Length)), 0, packet, 1, 4);
        Buffer.BlockCopy(body, 0, packet, 5, body.Length);
        return packet;
    }

    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool GetNamedPipeClientProcessId(SafePipeHandle pipe, out uint pid);
}
