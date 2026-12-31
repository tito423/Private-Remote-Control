using System;
using System.ComponentModel;
using System.Diagnostics;
using System.Globalization;
using System.IO;
using System.IO.Pipes;
using System.Runtime.InteropServices;
using System.Security.AccessControl;
using System.Security.Cryptography;
using System.Security.Principal;
using System.ServiceProcess;
using System.Text;
using System.Text.RegularExpressions;
using System.Threading;
using System.Threading.Tasks;
using System.Web.Script.Serialization;
using Microsoft.Win32.SafeHandles;

internal sealed partial class SessionService : ServiceBase
{
    internal const string Name = "PrivateRemoteControlSessionHost";
    internal const uint NoActiveConsoleSession = UInt32.MaxValue;
    // Windows EventLog.WriteEntry rejects entries over ~31,839 chars; cap well below
    // that so full stack traces and inner exceptions fit without failing or bloating logs.
    internal const int MaxEventLogChars = 8000;
    private const string TruncatedSuffix = "\n... (truncated)";
    private const string RelayPrefix = Name + "-";
    private static readonly Regex LongHexSecretPattern = new Regex(@"\b[0-9a-fA-F]{64,}\b", RegexOptions.Compiled);
    private static readonly Regex KeyValueSecretPattern = new Regex(
        @"(?i)\b(authorization|bearer|token|secret|password|pass|x-admin-secret|x-auth-signature|x-desktop-key)\s*[:=]\s*([^\s,;]+)",
        RegexOptions.Compiled);
    private static readonly Regex BearerSecretPattern = new Regex(@"(?i)\bbearer\s+([^\s,;]+)", RegexOptions.Compiled);
    private static readonly SecurityIdentifier SystemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);
    private static readonly SecurityIdentifier AdministratorsSid = new SecurityIdentifier(WellKnownSidType.BuiltinAdministratorsSid, null);
    private static readonly string InstallDirectory =
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles), "PrivateRemoteControl", "SessionHost");
    private static readonly string SecretDirectory =
        Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.CommonApplicationData), "PrivateRemoteControl");
    private static readonly string SecretPath = Path.Combine(SecretDirectory, "session-host.secret");

    private readonly SecurityIdentifier owner;
    private readonly CancellationTokenSource stopping = new CancellationTokenSource();
    private readonly object relayGate = new object();
    private CancellationTokenSource relayConsole;
    private uint relaySession;
    private bool relayPreLogon;
    private NamedPipeServerStream listener;
    private NamedPipeServerStream alertListener;
    private Task listening;
    private Task listeningForAlerts;
    private UacMonitor uacMonitor;
    private byte[] secret;

    private SessionService(SecurityIdentifier owner)
    {
        this.owner = owner;
        ServiceName = Name;
        CanStop = true;
        CanHandleSessionChangeEvent = true;
    }

    internal static int Run(string ownerSid)
    {
        if (!IsSystem() || !String.Equals(CurrentExecutable(),
            Path.Combine(InstallDirectory, "PrivateRemoteControlDesktop.exe"), StringComparison.OrdinalIgnoreCase))
            return 4;

        var sid = new SecurityIdentifier(ownerSid);
        if (!sid.IsAccountSid()) return 4;
        using (var service = new SessionService(sid)) ServiceBase.Run(service);
        return 0;
    }

    private static bool IsSystem()
    {
        using (var identity = WindowsIdentity.GetCurrent()) return identity.IsSystem;
    }

    internal static bool IsSystemProcess(Process process)
    {
        if (process == null) return false;
        SafeFileHandle token = null;
        try
        {
            if (!OpenProcessToken(process.Handle, 8, out token) || !IsValidHandle(token))
            {
                if (token != null) token.Dispose();
                return false;
            }
            using (token)
            using (var identity = new WindowsIdentity(token.DangerousGetHandle()))
                return identity.IsSystem;
        }
        catch (ArgumentException) { if (token != null) token.Dispose(); return false; }
        catch (InvalidOperationException) { if (token != null) token.Dispose(); return false; }
        catch (Win32Exception) { if (token != null) token.Dispose(); return false; }
    }

    internal static bool CanUseProcessMainModule(Process process, out string fileName)
    {
        fileName = null;
        if (process == null) return false;
        try
        {
            if (process.HasExited) return false;
            ProcessModule module = process.MainModule;
            if (module == null || String.IsNullOrEmpty(module.FileName)) return false;
            fileName = module.FileName;
            return true;
        }
        catch (InvalidOperationException) { return false; }
        catch (Win32Exception) { return false; }
    }

    internal static bool IsValidConsoleSession(uint session)
    {
        return session != NoActiveConsoleSession && session != 0;
    }

    internal static string FormatSessionId(uint session)
    {
        return session == NoActiveConsoleSession
            ? "none (0xFFFFFFFF)"
            : session.ToString(CultureInfo.InvariantCulture);
    }

    internal static bool ShouldClearSessionPrompts(SessionChangeReason reason)
    {
        return reason == SessionChangeReason.SessionLogoff ||
            reason == SessionChangeReason.ConsoleDisconnect ||
            reason == SessionChangeReason.RemoteConnect || reason == SessionChangeReason.RemoteDisconnect;
    }

    internal static bool IsValidHandle(SafeFileHandle handle)
    {
        return handle != null && !handle.IsInvalid && !handle.IsClosed;
    }

    private static string CurrentExecutable()
    {
        using (var current = Process.GetCurrentProcess())
        {
            string fileName;
            return CanUseProcessMainModule(current, out fileName) ? fileName : null;
        }
    }

    protected override void OnStart(string[] args)
    {
        // The pipes below run on short deadlines, so stay responsive under heavy CPU load.
        try { Process.GetCurrentProcess().PriorityClass = ProcessPriorityClass.AboveNormal; }
        catch (Win32Exception) { }
        // Keep the single, first pipe instance open across requests.
        listener = CreateLocalPipe(Name, owner);
        try
        {
            alertListener = CreateLocalPipe(Name + "-alerts", owner);
            OpenOperationListeners();
            secret = RandomBytes(32);
            WriteSecret();
            uacMonitor = new UacMonitor(IsOwnerConsole, IsConsoleUnlocked,
                message => LogThrottled(message), CaptureUac,
                message => Log(message, EventLogEntryType.Information));
            listening = Listen(listener, Serve);
            listeningForAlerts = Listen(alertListener, ServeAlerts);
            StartOperationListeners();
        }
        catch
        {
            if (uacMonitor != null) uacMonitor.Dispose();
            DisposeOperationListeners();
            if (alertListener != null) alertListener.Dispose();
            if (listener != null) listener.Dispose();
            throw;
        }
    }

    protected override void OnSessionChange(SessionChangeDescription changeDescription)
    {
        try
        {
            uint sessionId = unchecked((uint)changeDescription.SessionId);
            SessionChangeReason reason = changeDescription.Reason;
            Log("Session change: " + reason + " (session=" + FormatSessionId(sessionId) + ").",
                EventLogEntryType.Information);
            if (ShouldClearSessionPrompts(reason) && uacMonitor != null)
                uacMonitor.ClearSession(sessionId);
            lock (relayGate)
            {
                if (relayConsole != null && relaySession == sessionId &&
                    (ShouldClearSessionPrompts(reason) ||
                        (relayPreLogon && reason == SessionChangeReason.SessionLogon && GetConsoleUser(sessionId) != ConsoleUser.Owner)))
                    relayConsole.Cancel();
            }
        }
        catch (Exception error)
        {
            LogThrottled(FormatFailure("Session change handler failed", error, secret));
        }
    }

    protected override void OnStop()
    {
        stopping.Cancel(); // also cancels an active relay and closes its job
        var waitList = new System.Collections.Generic.List<Task>(2);
        if (listening != null) waitList.Add(listening);
        if (listeningForAlerts != null) waitList.Add(listeningForAlerts);
        waitList.AddRange(operationTasks);
        if (waitList.Count > 0)
        {
            try { Task.WaitAll(waitList.ToArray(), TimeSpan.FromSeconds(4)); }
            catch (AggregateException) { }
        }
        if (alertListener != null) alertListener.Dispose();
        DisposeOperationListeners();
        if (listener != null) listener.Dispose();
        if (uacMonitor != null) uacMonitor.Dispose();
        try { File.Delete(SecretPath); }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
    }

    private void WriteSecret()
    {
        var directory = new DirectoryInfo(SecretDirectory);
        var access = directory.GetAccessControl();
        var directoryOwner = access.GetOwner(typeof(SecurityIdentifier));
        if ((directory.Attributes & FileAttributes.ReparsePoint) != 0 || !access.AreAccessRulesProtected ||
            (!SystemSid.Equals(directoryOwner) && !AdministratorsSid.Equals(directoryOwner)))
            throw new InvalidOperationException("Invalid session secret directory");
        var rules = access.GetAccessRules(true, true, typeof(SecurityIdentifier));
        foreach (FileSystemAccessRule rule in rules)
        {
            var sid = rule.IdentityReference;
            var expected = sid == null ? 0 :
                sid.Equals(owner) ? FileSystemRights.ReadAndExecute | FileSystemRights.Synchronize :
                sid.Equals(SystemSid) || sid.Equals(AdministratorsSid) ? FileSystemRights.FullControl : 0;
            if (expected == 0 || rule.FileSystemRights != expected || rule.AccessControlType != AccessControlType.Allow)
                throw new InvalidOperationException("Invalid session secret directory ACL");
        }
        if (rules.Count != 3) throw new InvalidOperationException("Missing session secret directory ACL");

        var fileSecurity = new FileSecurity();
        fileSecurity.SetOwner(SystemSid);
        fileSecurity.SetAccessRuleProtection(true, false);
        fileSecurity.AddAccessRule(new FileSystemAccessRule(SystemSid, FileSystemRights.FullControl, AccessControlType.Allow));
        fileSecurity.AddAccessRule(new FileSystemAccessRule(owner, FileSystemRights.Read, AccessControlType.Allow));

        File.Delete(SecretPath);
        using (var file = new FileStream(SecretPath, FileMode.CreateNew, FileSystemRights.Write, FileShare.Read, 4096, FileOptions.None, fileSecurity))
        {
            byte[] bytes = Encoding.ASCII.GetBytes(Hex(secret));
            file.Write(bytes, 0, bytes.Length);
        }
    }

    private async Task Listen(NamedPipeServerStream pipe, Func<NamedPipeServerStream, Task> serve)
    {
        if (pipe == null || serve == null) return;
        while (!stopping.IsCancellationRequested)
        {
            bool failed = false;
            try
            {
                await pipe.WaitForConnectionAsync(stopping.Token).ConfigureAwait(false);
                await serve(pipe).ConfigureAwait(false);
            }
            catch (Exception error)
            {
                if (!stopping.IsCancellationRequested)
                {
                    LogThrottled(FormatFailure("Session helper failed", error, secret));
                    failed = true;
                }
            }
            finally
            {
                // A client that closed first leaves the pipe Broken (IsConnected == false);
                // it must still be disconnected, or every later wait fails at once.
                if (!stopping.IsCancellationRequested)
                {
                    try { pipe.Disconnect(); }
                    catch (InvalidOperationException) { } // also covers ObjectDisposedException
                    catch (IOException) { }
                }
            }
            // Never spin: a pipe error must not turn into a tight loop.
            if (failed)
            {
                try { await Task.Delay(250, stopping.Token).ConfigureAwait(false); }
                catch (OperationCanceledException) { }
            }
        }
    }

    private readonly object logGate = new object();
    private DateTime logWindow = DateTime.MinValue;
    private int logCount;

    // At most 10 warnings a minute, whatever goes wrong.
    private void LogThrottled(string message)
    {
        lock (logGate)
        {
            var now = DateTime.UtcNow;
            if (now - logWindow > TimeSpan.FromMinutes(1)) { logWindow = now; logCount = 0; }
            if (++logCount > 10) return;
        }
        Log(message, EventLogEntryType.Warning);
    }

    private async Task Serve(NamedPipeServerStream client)
    {
        if (client == null) return;
        using (var startup = CancellationTokenSource.CreateLinkedTokenSource(stopping.Token))
        using (startup.Token.Register(() => CancelPipeIo(client)))
        {
            startup.CancelAfter(2800);
            string header = await AuthenticatePipe(client, startup.Token).ConfigureAwait(false);
            Request request;
            if (header == null || !Request.TryParse(header, secret, out request))
            {
                Log("Refused a session request (bad header or secret).", EventLogEntryType.Warning);
                return;
            }

            uint session = WTSGetActiveConsoleSessionId();
            if (!IsValidConsoleSession(session))
            {
                LogThrottled("Desktop session refused: invalid console session " + FormatSessionId(session) + ".");
                await WriteResponse(client, new byte[] { 3 }, startup.Token).ConfigureAwait(false);
                return;
            }
            int consoleState = ConsoleState(session);
            ConsoleUser consoleUser = GetConsoleUser(session);
            RelayMode mode;
            string refusalReason;
            if (!ShouldAllowRelayStart(session, consoleState, consoleUser, request.FullDesktop, out mode, out refusalReason))
            {
                LogThrottled("Desktop session refused: " + refusalReason + ".");
                await WriteResponse(client, new byte[] { 3 }, startup.Token).ConfigureAwait(false);
                return;
            }
            bool allowed;
            lock (relayGate)
            {
                // Register before launching so a later console disconnect cancels the existing job.
                allowed = ConsoleState(session) != ConsoleUnavailable && GetConsoleUser(session) == consoleUser &&
                    ActiveConsoleSession == session;
                if (allowed)
                {
                    relaySession = session;
                    relayPreLogon = mode == RelayMode.SignIn;
                    relayConsole = startup;
                    relayReady = false;
                    lockAfterRelay = false;
                }
            }
            if (!allowed)
            {
                LogThrottled("Desktop session refused: active console changed during startup (session=" +
                    FormatSessionId(session) + ").");
                await WriteResponse(client, new byte[] { 3 }, startup.Token).ConfigureAwait(false);
                return;
            }

            try
            {
                await RelayToConsole(client, request, session, mode, startup).ConfigureAwait(false);
            }
            finally
            {
                bool shouldLock;
                lock (relayGate)
                {
                    shouldLock = lockAfterRelay;
                    relayReady = lockAfterRelay = false;
                    relayConsole = null;
                }
                startup.Cancel();
                if (shouldLock) LockAfterRelay(session).GetAwaiter().GetResult();
            }
        }
    }

    private async Task RelayToConsole(NamedPipeServerStream client, Request request, uint session,
        RelayMode mode, CancellationTokenSource startup)
    {
        startup.Token.ThrowIfCancellationRequested();
        bool signIn = mode == RelayMode.SignIn;
        string pipeName = RelayPrefix + Hex(RandomBytes(16));
        uint pid;
        using (var job = StartHelper("relay", pipeName, null, session, out pid, signIn))
        using (var helper = new NamedPipeClientStream(".", pipeName, PipeDirection.InOut,
            PipeOptions.Asynchronous, TokenImpersonationLevel.Anonymous))
        {
            await ConnectHelper(helper, pid, startup.Token).ConfigureAwait(false);

            byte[] options = { (byte)(request.Monitor + 1), (byte)request.Quality,
                (byte)(request.LocalCursor ? 1 : 0), (byte)(request.ProtoV2 ? 1 : 0),
                (byte)(request.ExternalStopBar ? 1 : 0), (byte)mode };
            await helper.WriteAsync(options, 0, options.Length, startup.Token).ConfigureAwait(false);
            var ready = new byte[1];
            using (startup.Token.Register(() => CancelPipeIo(helper)))
            {
                if (!await ReadExactly(helper, ready, startup.Token).ConfigureAwait(false))
                {
                    LogThrottled("Secure helper closed before it was ready.");
                    await WriteResponse(client, new byte[] { 5 }, startup.Token).ConfigureAwait(false);
                    return;
                }
                if (ready[0] != 1)
                {
                    if (ready[0] != 2) LogThrottled("Secure helper could not open the input desktop.");
                    await WriteResponse(client, new byte[] { ready[0] == 2 ? (byte)2 : (byte)5 }, startup.Token).ConfigureAwait(false);
                    return;
                }
            }

            lock (relayGate) relayReady = !signIn && request.FullDesktop;
            await client.WriteAsync(new byte[] { signIn ? (byte)4 : ready[0] }, 0, 1, startup.Token).ConfigureAwait(false);
            startup.CancelAfter(Timeout.Infinite);
            Log(signIn ? "Pre-logon desktop session started." : "Secure desktop session started.", EventLogEntryType.Information);
            try
            {
                using (var relay = CancellationTokenSource.CreateLinkedTokenSource(startup.Token))
                using (relay.Token.Register(() => CancelPipeIo(client)))
                using (relay.Token.Register(() => CancelPipeIo(helper)))
                {
                    Task input = client.CopyToAsync(helper, 4096, relay.Token);
                    Task output = helper.CopyToAsync(client, 65536, relay.Token);
                    // End the request on EOF or failure in either direction, including service stop.
                    await Task.WhenAny(input, output).ConfigureAwait(false);
                    relay.Cancel();
                    try { await Task.WhenAll(input, output).ConfigureAwait(false); }
                    catch (IOException) { }
                    catch (ObjectDisposedException) { }
                    catch (OperationCanceledException) { }
                }
            }
            finally
            {
                Log(signIn ? "Pre-logon desktop session ended." : "Secure desktop session ended.", EventLogEntryType.Information);
            }
        }
    }

    private async Task ServeAlerts(NamedPipeServerStream client)
    {
        if (client == null) return;
        using (var request = CancellationTokenSource.CreateLinkedTokenSource(stopping.Token))
        using (request.Token.Register(() => CancelPipeIo(client)))
        {
            request.CancelAfter(4200);
            string header = await AuthenticatePipe(client, request.Token).ConfigureAwait(false);
            if (header == null) return;
            UacMonitor monitor = uacMonitor;
            if (Request.MatchesSecret(header, secret))
            {
                if (monitor == null)
                {
                    LogThrottled("UAC alert snapshot skipped: monitor unavailable.");
                    return;
                }
                var snapshot = Encoding.UTF8.GetBytes(monitor.Snapshot());
                await WriteResponse(client, WithLength(snapshot), request.Token).ConfigureAwait(false);
                return;
            }
            string id, answer;
            if (!TryParseUacAnswer(header, secret, out id, out answer))
            {
                LogThrottled("Refused an invalid UAC answer request.");
                return;
            }
            byte result = 0;
            try
            {
                if (monitor == null)
                {
                    LogThrottled("UAC answer skipped: monitor unavailable.");
                }
                else
                {
                    uint pid, session;
                    long created, window;
                    result = monitor.BeginAnswer(id, out pid, out session, out created, out window);
                    if (result == 1)
                    {
                        result = 0;
                        var payload = await RunUacHelper("uac-answer", answer, pid, session, created, window,
                            request.Token).ConfigureAwait(false);
                        if (payload != null && payload.Length == 1 && payload[0] <= 2) result = payload[0];
                    }
                }
            }
            catch (Win32Exception) { }
            catch (IOException) { }
            catch (OperationCanceledException) { }
            finally
            {
                Log("UAC answer: " + id + " " + answer + " " + (result == 1 ? "ok" : result == 2 ? "closed" : "failed"),
                    EventLogEntryType.Information);
            }
            await WriteResponse(client, new[] { result }, request.Token).ConfigureAwait(false);
        }
    }

    internal static bool TryParseUacAnswer(string line, byte[] secret, out string id, out string answer)
    {
        id = answer = null;
        if (line == null || secret == null) return false;
        var parts = line.Split(' ');
        if (parts.Length != 4 || parts[1] != "answer" || !Request.MatchesSecret(parts[0], secret) ||
            parts[2].Length != 32 || !IsLowerHex(parts[2]) || (parts[3] != "yes" && parts[3] != "no")) return false;
        id = parts[2];
        answer = parts[3];
        return true;
    }

    private async Task<UacPrompt.Snapshot> CaptureUac(uint pid, uint session, long created, bool mayOpen)
    {
        var payload = await RunUacHelper(mayOpen ? "uac-open" : "uac-snap", null, pid, session, created, 0, stopping.Token).ConfigureAwait(false);
        return payload == null || payload.Length == 0 ? null : new JavaScriptSerializer().Deserialize<UacPrompt.Snapshot>(Encoding.UTF8.GetString(payload));
    }

    private static void CancelPipeIo(PipeStream pipe)
    {
        if (pipe == null) return;
        try
        {
            SafePipeHandle handle = pipe.SafePipeHandle;
            if (handle != null && !handle.IsInvalid && !handle.IsClosed)
                CancelIoEx(handle, IntPtr.Zero);
        }
        catch (ObjectDisposedException) { }
    }

    private static async Task ConnectHelper(NamedPipeClientStream helper, uint pid, CancellationToken cancel)
    {
        if (helper == null) throw new ArgumentNullException("helper");
        // Short attempts give cancellation a chance even during process startup.
        while (!helper.IsConnected)
        {
            cancel.ThrowIfCancellationRequested();
            try { helper.Connect(50); }
            catch (System.TimeoutException) { }
            if (!helper.IsConnected) await Task.Delay(20, cancel).ConfigureAwait(false);
        }
        SafePipeHandle handle = helper.SafePipeHandle;
        uint server;
        if (handle == null || handle.IsInvalid || handle.IsClosed ||
            !GetNamedPipeServerProcessId(handle, out server) || server != pid)
            throw new InvalidOperationException("Unexpected helper pipe server");
    }

    private async Task<byte[]> RunUacHelper(string mode, string answer, uint pid, uint session, long created,
        long window, CancellationToken cancel)
    {
        if (!IsOwnerConsole(session) || !IsConsoleUnlocked(session))
            return new byte[0];
        using (var deadline = CancellationTokenSource.CreateLinkedTokenSource(cancel))
        {
            deadline.CancelAfter(2800);
            string pipeName = RelayPrefix + Hex(RandomBytes(16));
            uint helperPid;
            using (var job = StartHelper(mode, pipeName, answer, session, out helperPid))
            using (var helper = new NamedPipeClientStream(".", pipeName, PipeDirection.InOut,
                PipeOptions.Asynchronous, TokenImpersonationLevel.Anonymous))
            {
                await ConnectHelper(helper, helperPid, deadline.Token).ConfigureAwait(false);
                using (deadline.Token.Register(() => CancelPipeIo(helper)))
                {
                    var options = new byte[20];
                    Buffer.BlockCopy(BitConverter.GetBytes(pid), 0, options, 0, 4);
                    Buffer.BlockCopy(BitConverter.GetBytes(created), 0, options, 4, 8);
                    Buffer.BlockCopy(BitConverter.GetBytes(window), 0, options, 12, 8);
                    await helper.WriteAsync(options, 0, options.Length, deadline.Token).ConfigureAwait(false);
                    var header = new byte[4];
                    if (!await ReadExactly(helper, header, deadline.Token).ConfigureAwait(false)) return new byte[0];
                    int size = System.Net.IPAddress.NetworkToHostOrder(BitConverter.ToInt32(header, 0));
                    if (size < 0 || size > UacPrompt.MaxPacket) return new byte[0];
                    var payload = new byte[size];
                    return await ReadExactly(helper, payload, deadline.Token).ConfigureAwait(false) ? payload : new byte[0];
                }
            }
        }
    }

    private static byte[] WithLength(byte[] payload)
    {
        byte[] packet = new byte[4 + payload.Length];
        Buffer.BlockCopy(BitConverter.GetBytes(System.Net.IPAddress.HostToNetworkOrder(payload.Length)), 0, packet, 0, 4);
        Buffer.BlockCopy(payload, 0, packet, 4, payload.Length);
        return packet;
    }

    private async Task<string> AuthenticatePipe(NamedPipeServerStream client, CancellationToken cancel)
    {
        if (client == null || secret == null) return null;
        // Prove the fixed pipe's identity before the client reveals the per-service secret.
        var nonce = new byte[32];
        if (!await ReadExactly(client, nonce, cancel).ConfigureAwait(false)) return null;
        byte[] proof;
        using (var hmac = new HMACSHA256(secret)) proof = hmac.ComputeHash(nonce);
        await client.WriteAsync(proof, 0, proof.Length, cancel).ConfigureAwait(false);
        return await ReadHeader(client, cancel).ConfigureAwait(false);
    }

    private static async Task WriteResponse(NamedPipeServerStream client, byte[] bytes, CancellationToken cancel)
    {
        if (client == null || bytes == null) return;
        await client.WriteAsync(bytes, 0, bytes.Length, cancel).ConfigureAwait(false);
        // Disconnect discards unread bytes. The client closes after reading the response;
        // an immediate socket.destroy() on the client can surface as IOException here.
        try { await client.ReadAsync(new byte[1], 0, 1, cancel).ConfigureAwait(false); }
        catch (IOException) { }
    }

    private static async Task<string> ReadHeader(Stream stream, CancellationToken cancel)
    {
        if (stream == null) return null;
        var bytes = new byte[128];
        var one = new byte[1];
        for (int length = 0; length < bytes.Length; length++)
        {
            if (await stream.ReadAsync(one, 0, 1, cancel).ConfigureAwait(false) == 0) return null;
            if (one[0] == (byte)'\n') return Encoding.ASCII.GetString(bytes, 0, length);
            bytes[length] = one[0];
        }
        return null;
    }

    internal static async Task<bool> ReadExactly(Stream stream, byte[] bytes, CancellationToken cancel)
    {
        if (stream == null || bytes == null) return false;
        for (int offset = 0; offset < bytes.Length; )
        {
            int count = await stream.ReadAsync(bytes, offset, bytes.Length - offset, cancel).ConfigureAwait(false);
            if (count == 0) return false;
            offset += count;
        }
        return true;
    }

    internal static string FormatFailure(string prefix, Exception error, byte[] secret = null, int maxLength = MaxEventLogChars)
    {
        string label = String.IsNullOrWhiteSpace(prefix) ? "Failure" : prefix;
        string header = label;
        string body;
        if (error == null)
        {
            body = "(null exception)";
        }
        else
        {
            var native = error as Win32Exception;
            if (native != null) header = label + " (Win32 " + native.NativeErrorCode + ")";
            try { body = error.ToString(); }
            catch (Exception) { body = error.GetType().Name; }
        }
        string redacted = RedactSecrets(header + ": " + body, secret);
        return TrimForEventLog(redacted, maxLength);
    }

    private static string RedactSecrets(string message, byte[] secret)
    {
        if (String.IsNullOrEmpty(message)) return "";
        string result = message;
        if (secret != null && secret.Length > 0)
        {
            string lower = Hex(secret);
            result = Regex.Replace(result, Regex.Escape(lower), "[REDACTED]", RegexOptions.IgnoreCase);
        }
        result = LongHexSecretPattern.Replace(result, "[REDACTED]");
        result = KeyValueSecretPattern.Replace(result, "$1=[REDACTED]");
        result = BearerSecretPattern.Replace(result, "Bearer [REDACTED]");
        return result;
    }

    internal static string TrimForEventLog(string message, int maxLength)
    {
        if (message == null) return "";
        int limit = maxLength > 0 ? maxLength : MaxEventLogChars;
        if (message.Length <= limit) return message;
        if (limit <= TruncatedSuffix.Length) return message.Substring(0, limit);
        return message.Substring(0, limit - TruncatedSuffix.Length) + TruncatedSuffix;
    }

    private void Log(string message, EventLogEntryType type)
    {
        try { EventLog.WriteEntry(Name, TrimForEventLog(message, MaxEventLogChars), type); }
        catch (ArgumentException) { }
        catch (Win32Exception) { }
        catch (InvalidOperationException) { }
        catch (System.Security.SecurityException) { }
    }

    private static byte[] RandomBytes(int length)
    {
        var bytes = new byte[length];
        using (var rng = RandomNumberGenerator.Create()) rng.GetBytes(bytes);
        return bytes;
    }

    private static string Hex(byte[] value)
    {
        var text = new StringBuilder(value.Length * 2);
        foreach (byte b in value) text.Append(b.ToString("x2"));
        return text.ToString();
    }

    // Diagnostics from the SYSTEM helper (no user content, no input data).
    internal static void HelperLog(string message)
    {
        try { EventLog.WriteEntry(Name, TrimForEventLog(message, MaxEventLogChars), EventLogEntryType.Warning); }
        catch (Exception) { }
    }

    internal static int RunRelay(string name)
    {
        if (!CanRunHelper(name)) return 4;

        using (var pipe = CreateLocalPipe(name, null))
        using (var startup = new CancellationTokenSource(2800))
        {
            AwaitConnection(pipe, startup.Token);
            var options = new byte[6];
            if (!ReadExactly(pipe, options, startup.Token).GetAwaiter().GetResult() ||
                options[0] > 16 || options[1] > 3 || options[2] > 1 || options[3] > 1 || options[4] > 1 || options[5] > (byte)RelayMode.SignIn)
            {
                HelperLog("Secure helper got invalid options.");
                return 4;
            }
            // Run on a fresh MTA thread that owns no window: the STA main thread has an
            // OLE window, so SetThreadDesktop on it fails with ERROR_BUSY (170).
            int code = 4;
            var worker = new Thread(() => {
                try
                {
                    code = DesktopHost.RunLockScreen(pipe, options[0] - 1, options[1], options[2] == 1, options[3] == 1,
                        (RelayMode)options[5]);
                }
                catch (Exception error)
                {
                    HelperLog(FormatFailure("Secure relay helper failed", error));
                }
            }) { Name = "secure-capture" };
            worker.SetApartmentState(ApartmentState.MTA);
            worker.Start();
            worker.Join();
            return code;
        }
    }

    private static bool CanRunHelper(string name)
    {
        return name != null && IsSystem() && name.StartsWith(RelayPrefix, StringComparison.Ordinal) &&
            name.Length == RelayPrefix.Length + 32 && IsLowerHex(name.Substring(RelayPrefix.Length));
    }

    internal static int RunUac(string name, string answer, bool openWaiting)
    {
        if (!CanRunHelper(name) || (answer != null && answer != "yes" && answer != "no")) return 4;
        using (var pipe = CreateLocalPipe(name, null))
        using (var startup = new CancellationTokenSource(2800))
        {
            AwaitConnection(pipe, startup.Token);
            var options = new byte[20];
            if (!ReadExactly(pipe, options, startup.Token).GetAwaiter().GetResult()) return 4;
            uint pid = BitConverter.ToUInt32(options, 0);
            long created = BitConverter.ToInt64(options, 4);
            long window = BitConverter.ToInt64(options, 12);
            byte[] payload = answer == null ? new byte[0] : new byte[] { 0 };
            DesktopHost.Native.SecureDesktopMode = true;
            DesktopHost.Native.FollowAllDesktops = true;
            DesktopHost.Native.SetProcessDpiAwarenessContext(DesktopHost.Native.PerMonitorV2);
            var worker = new Thread(() => {
                try
                {
                    DesktopHost.Native.SetThreadDpiAwarenessContext(DesktopHost.Native.PerMonitorV2);
                    if (answer == null)
                    {
                        if (openWaiting) UacPrompt.OpenIfWaiting(pid, created);
                        var image = UacPrompt.Capture(pid, created);
                        if (image != null) payload = Encoding.UTF8.GetBytes(new JavaScriptSerializer().Serialize(image));
                    }
                    else payload[0] = UacPrompt.Answer(pid, created, window, answer == "yes");
                }
                catch (Exception error) { HelperLog(FormatFailure("UAC helper failed", error)); }
            });
            worker.SetApartmentState(ApartmentState.MTA);
            worker.Start();
            worker.Join();

            var packet = WithLength(payload);
            pipe.Write(packet, 0, packet.Length);
            pipe.ReadByte(); // Keep the response available until the service closes the pipe.
            return 0;
        }
    }

    private static void AwaitConnection(NamedPipeServerStream pipe, CancellationToken cancel)
    {
        using (cancel.Register(pipe.Dispose)) pipe.WaitForConnectionAsync().GetAwaiter().GetResult();
    }

    private const uint FileFlagOverlapped = 0x40000000, FileFlagFirstPipeInstance = 0x00080000;
    private const uint PipeAccessDuplex = 3, PipeRejectRemoteClients = 8;
    private const int TokenSessionId = 12, SecurityImpersonation = 2, TokenPrimary = 1;
    private const uint TokenAllAccess = 0xF01FF, CreateSuspended = 4, CreateNoWindow = 0x08000000;
    // Helpers must answer within a few seconds; above-normal priority keeps them responsive
    // when builds or emulators saturate the CPU.
    private const uint AboveNormalPriorityClass = 0x00008000;
    private const int JobObjectExtendedLimitInformation = 9;
    private const uint JobObjectLimitKillOnJobClose = 0x2000;
    private const uint JobObjectLimitSilentBreakawayOk = 0x1000;

    private static NamedPipeServerStream CreateLocalPipe(string name, SecurityIdentifier client)
    {
        var security = new PipeSecurity();
        security.SetAccessRuleProtection(true, false);
        security.AddAccessRule(new PipeAccessRule(SystemSid, PipeAccessRights.FullControl, AccessControlType.Allow));
        // Node/libuv opens a duplex pipe with GENERIC_READ | GENERIC_WRITE.
        // The pipe has exactly one instance, held open for the lifetime of its server.
        if (client != null)
            security.AddAccessRule(new PipeAccessRule(client, (PipeAccessRights)0x12019f, AccessControlType.Allow));
        byte[] descriptor = security.GetSecurityDescriptorBinaryForm();
        var pinned = GCHandle.Alloc(descriptor, GCHandleType.Pinned);
        try
        {
            var attrs = new SecurityAttributes {
                Length = Marshal.SizeOf(typeof(SecurityAttributes)), Descriptor = pinned.AddrOfPinnedObject(),
            };
            var handle = CreateNamedPipe(@"\\.\pipe\" + name, PipeAccessDuplex | FileFlagOverlapped | FileFlagFirstPipeInstance,
                PipeRejectRemoteClients, 1, 65536, 65536, 0, ref attrs);
            if (handle.IsInvalid)
            {
                int error = Marshal.GetLastWin32Error();
                handle.Dispose();
                throw new Win32Exception(error);
            }
            try { return new NamedPipeServerStream(PipeDirection.InOut, true, false, handle); }
            catch { handle.Dispose(); throw; }
        }
        finally { pinned.Free(); }
    }

    internal enum ConsoleUser { Unknown, None, Owner, Other }
    internal enum RelayMode { Refused = -1, Secure = 0, Full = 1, SignIn = 2 }

    internal static bool ShouldAllowRelayStart(uint session, int consoleState, ConsoleUser user, bool full,
        out RelayMode mode, out string reason)
    {
        if (!IsValidConsoleSession(session))
        {
            mode = RelayMode.Refused;
            reason = "invalid console session " + FormatSessionId(session);
            return false;
        }
        mode = SelectRelayMode(consoleState, user, full);
        if (mode == RelayMode.Refused)
        {
            reason = "console state=" + consoleState + ", user=" + user;
            return false;
        }
        reason = null;
        return true;
    }

    internal static RelayMode SelectRelayMode(int consoleState, ConsoleUser user, bool full)
    {
        if (user == ConsoleUser.None && full && (consoleState == ConsoleLocked || consoleState == ConsoleFlagsUnknown))
            return RelayMode.SignIn;
        if (user != ConsoleUser.Owner || (consoleState != ConsoleLocked && consoleState != ConsoleUnlocked))
            return RelayMode.Refused;
        return full ? RelayMode.Full : RelayMode.Secure;
    }

    internal static bool IsOwnerConsoleDecision(uint session, uint activeConsoleSession, ConsoleUser user,
        int connectionState, int clientProtocol)
    {
        return IsValidConsoleSession(session) && session == activeConsoleSession && user == ConsoleUser.Owner &&
            connectionState == WtsActive && clientProtocol == WtsConsoleProtocol;
    }

    private bool IsOwnerConsole(uint session)
    {
        if (!IsValidConsoleSession(session) || ActiveConsoleSession != session) return false;
        int state, flags;
        if (!TryReadConsoleInfo(session, out state, out flags)) return false;
        int protocol = ReadClientProtocol(session);
        var user = GetConsoleUser(session);
        return IsOwnerConsoleDecision(session, ActiveConsoleSession, user, state, protocol);
    }

    private ConsoleUser GetConsoleUser(uint session)
    {
        const int ErrorNoToken = 1008;
        if (!IsValidConsoleSession(session)) return ConsoleUser.Unknown;
        SafeFileHandle token = null;
        if (!WTSQueryUserToken(session, out token))
        {
            int error = Marshal.GetLastWin32Error();
            if (token != null) token.Dispose();
            return error == ErrorNoToken && session == ActiveConsoleSession ? ConsoleUser.None : ConsoleUser.Unknown;
        }
        if (!IsValidHandle(token))
        {
            if (token != null) token.Dispose();
            return ConsoleUser.Unknown;
        }
        using (token)
        {
            try
            {
                IntPtr rawToken = token.DangerousGetHandle();
                if (rawToken == IntPtr.Zero || rawToken == new IntPtr(-1)) return ConsoleUser.Unknown;
                using (var user = new WindowsIdentity(rawToken))
                    return user.User != null && owner != null && owner.Equals(user.User) ? ConsoleUser.Owner : ConsoleUser.Other;
            }
            catch (ArgumentException) { return ConsoleUser.Unknown; }
            catch (System.Security.SecurityException) { return ConsoleUser.Unknown; }
        }
    }

    internal static uint ActiveConsoleSession { get { return WTSGetActiveConsoleSessionId(); } }
    internal const int ConsoleLocked = 0, ConsoleUnlocked = 1, ConsoleFlagsUnknown = -1, ConsoleUnavailable = -2;
    internal const int WtsActive = 0, WtsConsoleProtocol = 0;
    private const int WtsClientProtocolType = 16, WtsSessionInfoEx = 25;

    internal static bool IsConsoleUnlocked(uint session) { return ConsoleState(session) == ConsoleUnlocked; }
    internal static bool IsSignedInConsoleState(int state) { return state == ConsoleLocked || state == ConsoleUnlocked; }

    internal static int ConsoleState(uint session)
    {
        int state, flags;
        if (!IsValidConsoleSession(session) || ActiveConsoleSession != session ||
            !TryReadConsoleInfo(session, out state, out flags) || state != WtsActive ||
            ReadClientProtocol(session) != WtsConsoleProtocol || ActiveConsoleSession != session)
            return ConsoleUnavailable;
        return flags == ConsoleLocked || flags == ConsoleUnlocked ? flags : ConsoleFlagsUnknown;
    }

    private static bool TryReadConsoleInfo(uint session, out int state, out int flags)
    {
        state = -1;
        flags = ConsoleFlagsUnknown;
        IntPtr buffer;
        uint bytes;
        if (!WTSQuerySessionInformation(IntPtr.Zero, session, WtsSessionInfoEx, out buffer, out bytes) ||
            buffer == IntPtr.Zero) return false;
        try
        {
            // x64 WTSINFOEXW: DWORD Level, padding, then SessionId, SessionState, SessionFlags.
            if (bytes < 20 || Marshal.ReadInt32(buffer) != 1 ||
                unchecked((uint)Marshal.ReadInt32(buffer, 8)) != session) return false;
            state = Marshal.ReadInt32(buffer, 12);
            flags = Marshal.ReadInt32(buffer, 16);
            return true;
        }
        finally { WTSFreeMemory(buffer); }
    }

    private static int ReadClientProtocol(uint session)
    {
        IntPtr buffer;
        uint bytes;
        if (!WTSQuerySessionInformation(IntPtr.Zero, session, WtsClientProtocolType, out buffer, out bytes) ||
            buffer == IntPtr.Zero) return -1;
        try { return bytes >= sizeof(ushort) ? (ushort)Marshal.ReadInt16(buffer) : -1; }
        finally { WTSFreeMemory(buffer); }
    }

    private static SafeFileHandle StartHelper(string mode, string pipeName, string answer, uint session, out uint pid,
        bool signIn = false, SecurityIdentifier consoleOwner = null, bool launchChildren = false, bool signedInOnly = false)
    {
        if (!IsValidConsoleSession(session))
            throw new InvalidOperationException("Cannot start helper for invalid console session " + FormatSessionId(session) + ".");
        string exe = CurrentExecutable();
        if (String.IsNullOrEmpty(exe))
            throw new InvalidOperationException("Could not resolve current executable path.");
        var job = CreateJobObject(IntPtr.Zero, null);
        try
        {
            // Keep the launcher itself scoped to the pipe, but never close the owner's new app with it.
            uint jobFlags = JobObjectLimitKillOnJobClose | (launchChildren ? JobObjectLimitSilentBreakawayOk : 0);
            var limits = new JobLimits { Basic = new BasicJobLimits { Flags = jobFlags } };
            Check(IsValidHandle(job) && SetInformationJobObject(job, JobObjectExtendedLimitInformation,
                ref limits, Marshal.SizeOf(typeof(JobLimits))));
            // Prefer winlogon.exe's own token in the target session (as AnyDesk/RustDesk do):
            // SendInput to the Winlogon desktop (PIN / password / UAC) is refused with
            // ERROR_ACCESS_DENIED for a plain duplicated service token. Fallback: our token.
            SafeFileHandle self = null;
            if (consoleOwner != null)
            {
                if (!WTSQueryUserToken(session, out self) || !IsValidHandle(self))
                {
                    if (self != null) self.Dispose();
                    throw new Win32Exception();
                }
            }
            else self = WinlogonToken(session);
            if (!IsValidHandle(self))
            {
                if (self != null) self.Dispose();
                Check(OpenProcessToken(GetCurrentProcess(), TokenAllAccess, out self) && IsValidHandle(self));
            }
            using (self)
            {
                if (consoleOwner != null)
                {
                    using (var identity = new WindowsIdentity(self.DangerousGetHandle()))
                    {
                        int state = ConsoleState(session);
                        if (!consoleOwner.Equals(identity.User) || ActiveConsoleSession != session ||
                            !(signedInOnly ? IsSignedInConsoleState(state) : state == ConsoleUnlocked))
                            throw new InvalidOperationException("The owner console changed before helper launch.");
                    }
                }
                SafeFileHandle token;
                Check(DuplicateTokenEx(self, TokenAllAccess, IntPtr.Zero, SecurityImpersonation, TokenPrimary, out token) &&
                    IsValidHandle(token));
                using (token)
                {
                    if (consoleOwner == null) Check(SetTokenInformation(token, TokenSessionId, ref session, sizeof(uint)));
                    var command = new StringBuilder("\"" + exe + "\" " + mode + " " + pipeName);
                    if (answer != null) command.Append(' ').Append(answer);
                    var startup = new StartupInfo {
                        Size = Marshal.SizeOf(typeof(StartupInfo)), Desktop = signIn ? "winsta0\\Winlogon" : "winsta0\\default",
                    };
                    ProcessInformation info;
                    // Terminal Services forbids handle inheritance across sessions.
                    IntPtr environment = IntPtr.Zero;
                    const uint CreateUnicodeEnvironment = 0x400;
                    try
                    {
                        if (consoleOwner != null) Check(CreateEnvironmentBlock(out environment, token, false));
                        uint flags = CreateNoWindow | CreateSuspended | AboveNormalPriorityClass;
                        if (environment != IntPtr.Zero) flags |= CreateUnicodeEnvironment;
                        Check(CreateProcessAsUser(token, exe, command, IntPtr.Zero, IntPtr.Zero, false,
                            flags, environment, InstallDirectory, ref startup, out info));
                    }
                    finally { if (environment != IntPtr.Zero) DestroyEnvironmentBlock(environment); }
                    if (info.Process == IntPtr.Zero || info.Thread == IntPtr.Zero)
                    {
                        if (info.Process != IntPtr.Zero)
                            using (var strayProcess = new SafeFileHandle(info.Process, true)) TerminateProcess(strayProcess, 1);
                        if (info.Thread != IntPtr.Zero)
                            using (var strayThread = new SafeFileHandle(info.Thread, true)) { }
                        throw new InvalidOperationException("CreateProcessAsUser returned a null handle.");
                    }
                    using (var process = new SafeFileHandle(info.Process, true))
                    using (var thread = new SafeFileHandle(info.Thread, true))
                    {
                        try
                        {
                            Check(AssignProcessToJobObject(job, process));
                            Check(ResumeThread(thread) != UInt32.MaxValue);
                            pid = info.ProcessId;
                            return job;
                        }
                        catch
                        {
                            TerminateProcess(process, 1);
                            throw;
                        }
                    }
                }
            }
        }
        catch { if (job != null) job.Dispose(); throw; }
    }

    private static SafeFileHandle WinlogonToken(uint session)
    {
        if (!IsValidConsoleSession(session)) return null;
        string winlogonPath = Path.Combine(Environment.SystemDirectory, "winlogon.exe");
        var processes = Process.GetProcessesByName("winlogon");
        try
        {
            foreach (var process in processes)
            {
                if (process == null) continue;
                try
                {
                    if ((uint)process.SessionId != session) continue;
                    string fileName;
                    if (!CanUseProcessMainModule(process, out fileName) ||
                        !String.Equals(fileName, winlogonPath, StringComparison.OrdinalIgnoreCase)) continue;
                    SafeFileHandle token;
                    // TOKEN_DUPLICATE | TOKEN_QUERY | TOKEN_ASSIGN_PRIMARY | TOKEN_ADJUST_DEFAULT | TOKEN_ADJUST_SESSIONID
                    if (OpenProcessToken(process.Handle, 0x0002 | 0x0008 | 0x0001 | 0x0080 | 0x0100, out token) &&
                        IsValidHandle(token)) return token;
                    if (token != null) token.Dispose();
                }
                catch (InvalidOperationException) { }
                catch (Win32Exception) { }
            }
        }
        finally
        {
            foreach (var process in processes) if (process != null) process.Dispose();
        }
        return null;
    }

    private static void Check(bool success)
    {
        if (!success) throw new Win32Exception();
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct SecurityAttributes { public int Length; public IntPtr Descriptor; public bool Inherit; }

    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    private struct StartupInfo
    {
        public int Size; public string Reserved, Desktop, Title;
        public int X, Y, XSize, YSize, XCountChars, YCountChars, FillAttribute, Flags;
        public short ShowWindow, Reserved2Length; public IntPtr Reserved2, Stdin, Stdout, Stderr;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct ProcessInformation { public IntPtr Process, Thread; public uint ProcessId, ThreadId; }

    [StructLayout(LayoutKind.Sequential)]
    private struct BasicJobLimits
    {
        public long ProcessTime, JobTime;
        public uint Flags;
        public UIntPtr MinimumWorkingSet, MaximumWorkingSet;
        public uint ActiveProcessLimit;
        public UIntPtr Affinity;
        public uint PriorityClass, SchedulingClass;
    }

    [StructLayout(LayoutKind.Sequential)]
    private struct JobLimits
    {
        public BasicJobLimits Basic;
        public ulong ReadOperations, WriteOperations, OtherOperations, ReadBytes, WriteBytes, OtherBytes;
        public UIntPtr ProcessMemory, JobMemory, PeakProcessMemory, PeakJobMemory;
    }

    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern SafePipeHandle CreateNamedPipe(string path, uint mode, uint pipeMode, uint instances,
        uint outSize, uint inSize, uint timeout, ref SecurityAttributes attrs);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool GetNamedPipeServerProcessId(SafePipeHandle pipe, out uint pid);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool CancelIoEx(SafePipeHandle pipe, IntPtr overlapped);
    [DllImport("kernel32.dll")]
    private static extern uint WTSGetActiveConsoleSessionId();
    [DllImport("wtsapi32.dll", SetLastError = true)]
    private static extern bool WTSQueryUserToken(uint session, out SafeFileHandle token);
    [DllImport("userenv.dll", SetLastError = true)]
    private static extern bool CreateEnvironmentBlock(out IntPtr environment, SafeFileHandle token, bool inherit);
    [DllImport("userenv.dll")]
    private static extern bool DestroyEnvironmentBlock(IntPtr environment);
    [DllImport("wtsapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern bool WTSQuerySessionInformation(IntPtr server, uint session, int infoClass, out IntPtr buffer, out uint bytes);
    [DllImport("wtsapi32.dll")]
    private static extern void WTSFreeMemory(IntPtr buffer);
    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern SafeFileHandle CreateJobObject(IntPtr attributes, string name);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool SetInformationJobObject(SafeFileHandle job, int infoClass, ref JobLimits limits, int size);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool AssignProcessToJobObject(SafeFileHandle job, SafeFileHandle process);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern uint ResumeThread(SafeFileHandle thread);
    [DllImport("kernel32.dll", SetLastError = true)]
    private static extern bool TerminateProcess(SafeFileHandle process, uint code);
    [DllImport("kernel32.dll")]
    private static extern IntPtr GetCurrentProcess();
    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool OpenProcessToken(IntPtr process, uint access, out SafeFileHandle token);
    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool DuplicateTokenEx(SafeFileHandle token, uint access, IntPtr attributes, int level, int type, out SafeFileHandle newToken);
    [DllImport("advapi32.dll", SetLastError = true)]
    private static extern bool SetTokenInformation(SafeFileHandle token, int infoClass, ref uint value, int length);
    [DllImport("advapi32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    private static extern bool CreateProcessAsUser(SafeFileHandle token, string application, StringBuilder commandLine, IntPtr processAttributes,
        IntPtr threadAttributes, bool inheritHandles, uint flags, IntPtr environment, string directory, ref StartupInfo startup, out ProcessInformation info);

    private static bool IsLowerHex(string value)
    {
        foreach (char digit in value)
            if (!(digit >= '0' && digit <= '9') && !(digit >= 'a' && digit <= 'f')) return false;
        return true;
    }

    internal sealed class Request
    {
        internal int Monitor, Quality;
        internal bool LocalCursor, ProtoV2, ExternalStopBar, FullDesktop;

        // Header: "<secret-hex> <monitor> <quality> <localCursor 0|1> <protoV2 0|1> <externalStopBar 0|1> [<fullDesktop 0|1>]"
        // fullDesktop: the SYSTEM helper keeps the whole control session, the unlocked
        // Default desktop included, so clicks reach elevated windows (UIPI drops a
        // medium-integrity helper's SendInput on them). Node asks for it only for a
        // trusted, signed device in control mode.
        internal static bool TryParse(string line, byte[] secret, out Request request)
        {
            request = null;
            if (line == null || secret == null) return false;
            string[] parts = line.Split(' ');
            if ((parts.Length != 6 && parts.Length != 7) || !MatchesSecret(parts[0], secret)) return false;
            int monitor, quality;
            if (!Int32.TryParse(parts[1], out monitor) || monitor < -1 || monitor > 15) return false;
            if (!Int32.TryParse(parts[2], out quality) || quality < 0 || quality > 3) return false;
            for (int i = 3; i < parts.Length; i++) if (parts[i] != "0" && parts[i] != "1") return false;
            request = new Request {
                Monitor = monitor, Quality = quality,
                LocalCursor = parts[3] == "1", ProtoV2 = parts[4] == "1", ExternalStopBar = parts[5] == "1",
                FullDesktop = parts.Length == 7 && parts[6] == "1",
            };
            return true;
        }

        internal static bool MatchesSecret(string value, byte[] secret)
        {
            if (value == null || secret == null || value.Length != secret.Length * 2) return false;
            byte[] given = new byte[secret.Length];
            for (int i = 0; i < given.Length; i++)
            {
                int hi = HexValue(value[2 * i]), lo = HexValue(value[2 * i + 1]);
                if (hi < 0 || lo < 0) return false;
                given[i] = (byte)(hi * 16 + lo);
            }
            int diff = 0;
            for (int i = 0; i < secret.Length; i++) diff |= secret[i] ^ given[i];
            return diff == 0;
        }

        private static int HexValue(char c)
        {
            if (c >= '0' && c <= '9') return c - '0';
            if (c >= 'a' && c <= 'f') return c - 'a' + 10;
            return -1;
        }
    }

}
