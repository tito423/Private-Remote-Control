using System.Buffers.Binary;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Security;
using System.Security;
using System.Security.Authentication;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.Json;
using PrivateServer.Core;

namespace PrivateServer.Tests;

internal static class Program
{
    private static int _passed;
    private static int _failed;

    private static async Task<int> Main()
    {
        Console.OutputEncoding = Encoding.UTF8;
        Console.WriteLine("=== PrivateRemoteControl Windows Client Security & TLS Tests (§8) ===");

        await RunTest("1. HTTP downgrade is refused before socket open", TestHttpDowngradeRefused);
        await RunTest("2. Non-Tailscale hostnames are refused", TestNonTailnetRefused);
        await RunTest("3. TLS validation rejects self-signed certificate", TestTlsSelfSignedFails);
        await RunTest("4. TLS validation rejects wrong-host certificate", TestTlsWrongHostFails);
        await RunTest("5. Windows CNG ECDSA P-256 device key is non-exportable and signs validly", TestCngNonExportableKey);
        await RunTest("6. DPAPI ClientStore encrypts secrets at rest (zero plaintext on disk)", TestDpapiStoreEncryption);
        await RunTest("7. Mutual pairing fingerprint matches SHA-256(serverDer:clientDer:code)", TestPairingFingerprintMath);
        await RunTest("8. PCM16 header accepts big-endian mono and stereo", TestPcmHeader);
        await RunTest("9. PCM16 header rejects truncation, excess bytes, invalid rates, channels and sample sizes", TestPcmBounds);
        await RunTest("10. Control frame preserves alignment, unsigned clipboard sequence and Unicode chat", TestControlFrames);
        await RunTest("11. Control frame rejects truncated, empty, negative, oversized and invalid JSON", TestBadControlFrames);
        await RunTest("12. Clipboard enforces exact UTF-8 and PNG byte limits", TestClipboardLimits);
        await RunTest("13. Clipboard replies reject bad types, lengths, base64 and PNG dimensions", TestClipboardReplies);
        await RunTest("14. Clipboard SHA-256 suppresses duplicates and recognizes changed content", TestClipboardEcho);
        await RunTest("15. Reconnect terminates on 403/revocation and TLS failure", TestReconnectPolicy);
        await RunTest("16. Chat allows 500 UTF-16 units and rejects overlong or blank messages", TestChatLimit);
        await RunTest("17. RDP profile flags respect trust and audio preferences with strict authentication", TestRdpProfile);
        await RunTest("18. Tailnet URLs use port 10000 when the port is omitted", TestDefaultTailnetPort);
        await RunTest("19. Startup retries a locked key store and uses the original result", TestIdentityStartupRetry);
        await RunTest("20. Startup closes on a locked key store and propagates unrelated failures", TestIdentityStartupClose);

        Console.WriteLine($"=== Summary: {_passed} passed, {_failed} failed ===");
        return _failed == 0 ? 0 : 1;
    }

    private static async Task RunTest(string name, Func<Task> body)
    {
        try
        {
            await body();
            _passed++;
            Console.WriteLine($"PASS: {name}");
        }
        catch (Exception ex)
        {
            _failed++;
            Console.WriteLine($"FAIL: {name} -> {ex.GetType().Name} (0x{ex.HResult:X8}): {ex.Message}");
        }
    }

    private static Task TestIdentityStartupRetry()
    {
        const int locked = unchecked((int)0x80090010);
        var existing = new object();
        int attempts = 0;
        var opened = IdentityStartup.Open(() => ++attempts == 1
            ? throw new CryptographicException("Device key unavailable.", new CryptographicException(locked)) : existing,
            code => { Assert(code == locked); return true; });
        Assert(attempts == 2 && ReferenceEquals(opened, existing));
        return Task.CompletedTask;
    }

    private static Task TestIdentityStartupClose()
    {
        const int locked = unchecked((int)0x8009000B);
        int attempts = 0;
        Assert(IdentityStartup.Open<object>(() =>
        {
            attempts++;
            throw new CryptographicException(locked);
        }, code => { Assert(code == locked); return false; }) is null);
        Assert(attempts == 1);
        Throws<InvalidOperationException>(() =>
            IdentityStartup.Open<object>(() => throw new InvalidOperationException(), _ => throw new Exception("Unexpected retry")));
        return Task.CompletedTask;
    }

    private static Task TestPcmHeader()
    {
        Assert(PcmHeader.Parse(Convert.FromHexString("0000BB8000020010")) == new PcmHeader(48000, 2));
        Assert(PcmHeader.Parse(Convert.FromHexString("00001F4000010010")).BlockAlign == 2);
        return Task.CompletedTask;
    }

    private static Task TestPcmBounds()
    {
        foreach (var invalid in new[]
        {
            "0000BB80000200", "0000BB800002001000", "00001F3F00020010", "0002EE0100020010",
            "FFFFFFFF00020010", "0000BB8000000010", "0000BB8000030010", "0000BB8000020020"
        })
            Throws<InvalidDataException>(() => PcmHeader.Parse(Convert.FromHexString(invalid)));
        return Task.CompletedTask;
    }

    private static async Task TestControlFrames()
    {
        byte[] all = EventBytes("""{"type":"clipboard-changed","seq":4294967295}""")
            .Concat(EventBytes("""{"type":"extension"}"""))
            .Concat(EventBytes("""{"type":"monitor-changed","monitor":-1,"width":4000,"height":1900}"""))
            .Concat(EventBytes("""{"type":"chat","text":"أهلاً"}""")).ToArray();
        using var input = new MemoryStream(all);
        Assert((await DesktopProtocol.ReadControlEventAsync(input))?.Seq == uint.MaxValue);
        Assert(await DesktopProtocol.ReadControlEventAsync(input) is null);
        var monitor = await DesktopProtocol.ReadControlEventAsync(input);
        Assert(monitor is { Monitor: -1, Width: 4000, Height: 1900 });
        Assert((await DesktopProtocol.ReadControlEventAsync(input))?.Text == "أهلاً" && input.Position == input.Length);
    }

    private static async Task TestBadControlFrames()
    {
        foreach (var payload in new[]
        {
            EventBytes("", 0), EventBytes("", -1), EventBytes("", DesktopProtocol.EventLimit + 1),
            EventBytes("{"), EventBytes("[]"), EventBytes("""{"type":"clipboard-changed","seq":-1}"""),
            EventBytes("""{"type":"monitor-changed","monitor":-1,"width":400000000,"height":40}"""),
            EventBytes("""{"type":"sas-result","ok":"true"}"""),
            EventBytes(JsonSerializer.Serialize(new { type = "chat", text = new string('a', 501) })),
        })
        {
            using var input = new MemoryStream(payload);
            await ThrowsAsync<InvalidDataException>(() => DesktopProtocol.ReadControlEventAsync(input));
        }
        foreach (var payload in new[] { new byte[3], EventBytes("{}", 8) })
        {
            using var input = new MemoryStream(payload);
            await ThrowsAsync<EndOfStreamException>(() => DesktopProtocol.ReadControlEventAsync(input));
        }
    }

    private static byte[] EventBytes(string json, int? length = null)
    {
        var utf8 = Encoding.UTF8.GetBytes(json);
        var frame = new byte[4 + utf8.Length];
        BinaryPrimitives.WriteInt32BigEndian(frame, length ?? utf8.Length);
        utf8.CopyTo(frame, 4);
        return frame;
    }

    private static Task TestClipboardLimits()
    {
        string max = new('س', DesktopClipboard.TextLimit / 2);
        Assert(DesktopClipboard.FitsText(max) && !DesktopClipboard.FitsText(max + "س"));
        var image = new byte[DesktopClipboard.PngLimit + 1];
        Convert.FromHexString("89504E470D0A1A0A").CopyTo(image, 0);
        Assert(DesktopClipboard.FitsPng(image.AsSpan(0, DesktopClipboard.PngLimit)) && !DesktopClipboard.FitsPng(image));
        var reply = JsonSerializer.SerializeToUtf8Bytes(new { seq = 7, kind = "text", text = max, bytes = DesktopClipboard.TextLimit });
        Assert(DesktopClipboard.Parse(reply).Text == max);
        return Task.CompletedTask;
    }

    private static Task TestClipboardReplies()
    {
        var png = Convert.FromBase64String("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=");
        byte[] ImageReply(byte[] data) => JsonSerializer.SerializeToUtf8Bytes(new
        {
            seq = 8, kind = "image", bytes = data.Length, mime = "image/png", imageBase64 = Convert.ToBase64String(data),
        });
        Assert(DesktopClipboard.Parse(ImageReply(png)).Png!.SequenceEqual(png));
        Assert(DesktopClipboard.Parse("""{"seq":8,"unchanged":true}"""u8.ToArray()).Kind == "unchanged");
        Assert(DesktopClipboard.Parse("""{"seq":8,"kind":"empty","bytes":0}"""u8.ToArray()).Kind == "empty");
        foreach (string invalid in new[]
        {
            """{"seq":-1,"unchanged":true}""", """{"seq":2,"kind":"text","text":"س","bytes":1}""",
            """{"seq":2,"kind":"text","text":{},"bytes":0}""",
            """{"seq":2,"kind":"image","mime":"image/png","bytes":3,"imageBase64":"!!!!"}""",
            """{"seq":2,"kind":"image","mime":"image/png","bytes":10485761,"imageBase64":""}""",
            """{"seq":2,"kind":"image","mime":"image/jpg","bytes":3,"imageBase64":"AAAA"}""",
        })
            Throws<InvalidDataException>(() => DesktopClipboard.Parse(Encoding.UTF8.GetBytes(invalid)));
        BinaryPrimitives.WriteUInt32BigEndian(png.AsSpan(16), 20000);
        Throws<InvalidDataException>(() => DesktopClipboard.Parse(ImageReply(png)));
        Throws<InvalidDataException>(() => DesktopClipboard.Parse(new byte[DesktopClipboard.ResponseLimit + 1]));
        return Task.CompletedTask;
    }

    private static Task TestClipboardEcho()
    {
        var hash = DesktopClipboard.HashText("أهلاً");
        Assert(hash.Length == 32 && DesktopClipboard.IsEcho(hash, SHA256.HashData(Encoding.UTF8.GetBytes("أهلاً"))));
        Assert(!DesktopClipboard.IsEcho(hash, DesktopClipboard.HashText("أهلاً ")));
        Assert(!DesktopClipboard.IsEcho(null, hash));
        Assert(DesktopClipboard.IsEcho(DesktopClipboard.HashImage([1, 2, 3]), DesktopClipboard.HashImage([1, 2, 3])));
        Assert(!DesktopClipboard.IsEcho(DesktopClipboard.HashImage([1, 2, 3]), DesktopClipboard.HashImage([1, 2, 4])));
        return Task.CompletedTask;
    }

    private static Task TestReconnectPolicy()
    {
        Assert(!DesktopProtocol.CanReconnect(new HttpRequestException("revoked", null, HttpStatusCode.Forbidden)));
        Assert(!DesktopProtocol.CanReconnect(new HttpRequestException("rejected", null, HttpStatusCode.Forbidden)));
        Assert(!DesktopProtocol.CanReconnect(new HttpRequestException(HttpRequestError.SecureConnectionError)));
        Assert(!DesktopProtocol.CanReconnect(new SecurityException("identity pin mismatch")));
        Assert(DesktopProtocol.CanReconnect(new HttpRequestException("offline", null, HttpStatusCode.ServiceUnavailable)));
        Assert(DesktopProtocol.CanReconnect(new EndOfStreamException()));
        Assert(DesktopProtocol.CanReconnect(new OperationCanceledException()));
        return Task.CompletedTask;
    }

    private static Task TestChatLimit()
    {
        Assert(DesktopProtocol.ValidateChat(new string('س', 500)).Length == 500);
        Assert(DesktopProtocol.ValidateChat(string.Concat(Enumerable.Repeat("🙂", 250))).Length == 500);
        Throws<ArgumentException>(() => DesktopProtocol.ValidateChat(new string('س', 501)));
        Throws<ArgumentException>(() => DesktopProtocol.ValidateChat(" \n "));
        return Task.CompletedTask;
    }

    private static Task TestRdpProfile()
    {
        foreach (var (trusted, clipboard, audio) in new[] { (true, true, true), (true, false, false), (false, true, true) })
        {
            var settings = RdpLauncher.BuildWindowsSignInProfile("laptop.tailnet.ts.net", trusted, clipboard, audio)
                .Split(Environment.NewLine);
            Assert(settings.Contains("full address:s:laptop.tailnet.ts.net:33489"));
            Assert(settings.Contains("authentication level:i:1") && settings.Contains("enablecredsspsupport:i:1"));
            Assert(settings.Contains($"redirectclipboard:i:{(trusted && clipboard ? 1 : 0)}"));
            Assert(settings.Contains($"audiomode:i:{(audio ? 0 : 2)}"));
        }
        return Task.CompletedTask;
    }

    private static void Assert(bool condition)
    {
        if (!condition) throw new InvalidOperationException("Assertion failed.");
    }

    private static void Throws<T>(Action action) where T : Exception
    {
        try { action(); }
        catch (T) { return; }
        throw new InvalidOperationException($"Expected {typeof(T).Name}.");
    }

    private static async Task ThrowsAsync<T>(Func<Task> action) where T : Exception
    {
        try { await action(); }
        catch (T) { return; }
        throw new InvalidOperationException($"Expected {typeof(T).Name}.");
    }

    private static Task TestDefaultTailnetPort()
    {
        const string host = "server.example.ts.net";
        if (PinnedTlsClient.ParseServerAddress(host) != (host, 10000) ||
            PinnedTlsClient.ParseServerAddress($"https://{host}/") != (host, 10000) ||
            PinnedTlsClient.ParseServerAddress($"https://{host}:443/") != (host, 443) ||
            PinnedTlsClient.ParseServerAddress($"{host}:8443") != (host, 8443))
            throw new Exception("Tailnet port selection changed unexpectedly.");
        return Task.CompletedTask;
    }

    private static Task TestHttpDowngradeRefused()
    {
        bool threw = false;
        try
        {
            PinnedTlsClient.ParseServerAddress("http://laptop.tailnet.ts.net:10000");
        }
        catch (SecurityException)
        {
            threw = true;
        }
        if (!threw) throw new Exception("Expected SecurityException for http:// URL");
        return Task.CompletedTask;
    }

    private static Task TestNonTailnetRefused()
    {
        foreach (var bad in new[] { "https://example.com:10000", "https://192.168.1.10:10000", "https://evil.ts.net.attacker.com:10000" })
        {
            bool threw = false;
            try
            {
                PinnedTlsClient.ParseServerAddress(bad, requireTailnetHost: true);
            }
            catch (SecurityException)
            {
                threw = true;
            }
            if (!threw) throw new Exception($"Expected SecurityException for non-tailnet host: {bad}");
        }

        var (host, port) = PinnedTlsClient.ParseServerAddress("my-laptop.tailnet-abc.ts.net:10000", requireTailnetHost: true);
        if (host != "my-laptop.tailnet-abc.ts.net" || port != 10000)
            throw new Exception("Valid Tailscale MagicDNS host failed parsing");
        return Task.CompletedTask;
    }

    private static async Task TestTlsSelfSignedFails()
    {
        using var cert = CreateSelfSignedCert("localhost", IPAddress.Loopback);
        await AssertTlsHandshakeRejected(cert, "localhost");
    }

    private static async Task TestTlsWrongHostFails()
    {
        using var cert = CreateSelfSignedCert("wrong-host.tailnet.ts.net", null);
        await AssertTlsHandshakeRejected(cert, "localhost");
    }

    private static async Task AssertTlsHandshakeRejected(X509Certificate2 cert, string connectHost)
    {
        // Use a test server with its own TLS implementation so a failure to set up
        // the Windows server credential cannot be mistaken for client validation.
        // TLS runs over the process's pipes, never a socket: with a loopback HTTPS server, Avast's
        // service died as these tests ended (eight times by 2026-12-24) and took the laptop's DNS down.
        var startInfo = new ProcessStartInfo("node.exe")
        {
            UseShellExecute = false,
            RedirectStandardInput = true,
            RedirectStandardOutput = true,
            CreateNoWindow = true,
        };
        startInfo.ArgumentList.Add("-e");
        startInfo.ArgumentList.Add("""
            const { Duplex } = require('node:stream');
            const { TLSSocket } = require('node:tls');
            const { cert, key } = JSON.parse(process.env.PRC_TLS_FIXTURE);
            const pipes = Duplex.from({ readable: process.stdin, writable: process.stdout });
            const server = new TLSSocket(pipes, { isServer: true, cert, key });
            server.on('error', () => {});
            server.once('data', () => server.end('HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n{}'));
            """);
        using var key = cert.GetECDsaPrivateKey() ?? throw new InvalidOperationException("Missing TLS test key.");
        startInfo.Environment["PRC_TLS_FIXTURE"] = JsonSerializer.Serialize(new
        {
            cert = cert.ExportCertificatePem(),
            key = key.ExportPkcs8PrivateKeyPem(),
        });
        using var process = Process.Start(startInfo) ?? throw new InvalidOperationException("Could not start TLS fixture.");
        using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(10));
        try
        {
            using var id = DeviceIdentity.OpenOrCreate(ephemeral: true);
            using var client = new PinnedTlsClient(id, connectHost, requireTailnetHost: false,
                connectTransport: (_, _) => ValueTask.FromResult<Stream>(new PipeStream(
                    process.StandardOutput.BaseStream, process.StandardInput.BaseStream)));
            try
            {
                await client.RequestChallengeAsync(timeout.Token);
            }
            catch (Exception error) when (HasInner<AuthenticationException>(error))
            {
                if (error.ToString().Contains("RemoteCertificateValidationCallback", StringComparison.Ordinal)) return;
                throw new InvalidOperationException("TLS ended before certificate validation: " + error.GetBaseException().Message, error);
            }
            throw new Exception("Client accepted an untrusted or mismatched TLS certificate!");
        }
        finally
        {
            if (!process.HasExited) process.Kill();
            await process.WaitForExitAsync();
        }
    }

    /// <summary>Joins a process's output and input into the one two-way stream TLS needs.</summary>
    private sealed class PipeStream(Stream input, Stream output) : Stream
    {
        public override bool CanRead => true;
        public override bool CanWrite => true;
        public override bool CanSeek => false;
        public override long Length => throw new NotSupportedException();
        public override long Position { get => throw new NotSupportedException(); set => throw new NotSupportedException(); }
        public override int Read(byte[] buffer, int offset, int count) => input.Read(buffer, offset, count);
        public override ValueTask<int> ReadAsync(Memory<byte> buffer, CancellationToken ct = default) => input.ReadAsync(buffer, ct);
        public override void Write(byte[] buffer, int offset, int count) => output.Write(buffer, offset, count);
        public override async ValueTask WriteAsync(ReadOnlyMemory<byte> buffer, CancellationToken ct = default)
        {
            await output.WriteAsync(buffer, ct);
            await output.FlushAsync(ct);
        }
        public override void Flush() => output.Flush();
        public override Task FlushAsync(CancellationToken ct) => output.FlushAsync(ct);
        public override long Seek(long offset, SeekOrigin origin) => throw new NotSupportedException();
        public override void SetLength(long value) => throw new NotSupportedException();
    }

    private static bool HasInner<T>(Exception? ex) where T : Exception
    {
        while (ex is not null)
        {
            if (ex is T) return true;
            ex = ex.InnerException;
        }
        return false;
    }

    private static X509Certificate2 CreateSelfSignedCert(string dnsName, IPAddress? ip)
    {
        using var ecdsa = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        var req = new CertificateRequest($"CN={dnsName}", ecdsa, HashAlgorithmName.SHA256);
        var san = new SubjectAlternativeNameBuilder();
        san.AddDnsName(dnsName);
        if (ip is not null) san.AddIpAddress(ip);
        req.CertificateExtensions.Add(san.Build());
        req.CertificateExtensions.Add(new X509BasicConstraintsExtension(false, false, 0, false));
        using var rawCert = req.CreateSelfSigned(DateTimeOffset.UtcNow.AddMinutes(-5), DateTimeOffset.UtcNow.AddHours(1));
        // Re-import without persisting the ephemeral test key in the Windows profile
        var pfx = rawCert.Export(X509ContentType.Pfx);
        return X509CertificateLoader.LoadPkcs12(pfx, null, X509KeyStorageFlags.EphemeralKeySet | X509KeyStorageFlags.Exportable);
    }

    private static Task TestCngNonExportableKey()
    {
        using var id = DeviceIdentity.OpenOrCreate(ephemeral: true);
        if (id.IsExportable) throw new Exception("CNG device private key MUST NOT be exportable!");
        if (!id.PublicKeyPem.StartsWith("-----BEGIN PUBLIC KEY-----", StringComparison.Ordinal))
            throw new Exception("Invalid SPKI PEM");

        var sigB64Url = id.SignRequest("GET", "/api/info", 1700000000000, "nonce-123", "dev-1");
        var sigBytes = Base64UrlDecode(sigB64Url);
        using var verifier = ECDsa.Create();
        verifier.ImportFromPem(id.PublicKeyPem);
        var payload = Encoding.UTF8.GetBytes("GET\n/api/info\n1700000000000\nnonce-123\ndev-1");
        if (!verifier.VerifyData(payload, sigBytes, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence))
            throw new Exception("CNG ECDSA P-256 signature verification failed!");
        return Task.CompletedTask;
    }

    private static Task TestDpapiStoreEncryption()
    {
        var tempDir = Path.Combine(Path.GetTempPath(), "ps-dpapi-test-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(tempDir);
        try
        {
            var store = new ClientStore(tempDir);
            var data = new ClientStoreData();
            data.Servers.Add(new SavedServerEntry
            {
                Name = "SecretLaptop",
                Host = "secret-box.tailnet.ts.net",
                Port = 10000,
                DeviceId = "device-uuid-sensitive-9999",
                ServerFingerprint = "abcdef0123456789abcdef0123456789",
                Trusted = true,
            });
            store.Save(data);

            var rawOnDisk = File.ReadAllText(Path.Combine(tempDir, "client-store.dpapi"), Encoding.Latin1);
            if (rawOnDisk.Contains("secret-box.tailnet.ts.net", StringComparison.Ordinal)
                || rawOnDisk.Contains("device-uuid-sensitive-9999", StringComparison.Ordinal))
            {
                throw new Exception("ClientStore wrote plaintext secrets to disk instead of DPAPI ciphertext!");
            }

            var reloaded = store.Load();
            if (reloaded.Servers.Count != 1 || reloaded.Servers[0].DeviceId != "device-uuid-sensitive-9999")
                throw new Exception("DPAPI round-trip failed!");
        }
        finally
        {
            Directory.Delete(tempDir, recursive: true);
        }
        return Task.CompletedTask;
    }

    private static Task TestPairingFingerprintMath()
    {
        using var server = ECDsa.Create(ECCurve.NamedCurves.nistP256);
        using var client = DeviceIdentity.OpenOrCreate(ephemeral: true);
        var fp1 = DeviceIdentity.ComputePairingFingerprint(server.ExportSubjectPublicKeyInfoPem(), client.PublicKeySpkiDer, "1234567890");
        var fp2 = DeviceIdentity.ComputePairingFingerprint(server.ExportSubjectPublicKeyInfoPem(), client.PublicKeySpkiDer, "1234567890");
        var fpDiff = DeviceIdentity.ComputePairingFingerprint(server.ExportSubjectPublicKeyInfoPem(), client.PublicKeySpkiDer, "1234567891");
        if (fp1 != fp2 || fp1 == fpDiff || fp1.Length != 19) // XXXX-XXXX-XXXX-XXXX
            throw new Exception($"Unexpected pairing fingerprint output: {fp1}");
        return Task.CompletedTask;
    }

    private static byte[] Base64UrlDecode(string value)
    {
        var s = value.Replace('-', '+').Replace('_', '/');
        switch (s.Length % 4)
        {
            case 2: s += "=="; break;
            case 3: s += "="; break;
        }
        return Convert.FromBase64String(s);
    }
}
