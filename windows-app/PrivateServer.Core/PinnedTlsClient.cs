using System.IO;
using System.Net;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Net.Security;
using System.Security;
using System.Security.Authentication;
using System.Security.Cryptography;
using System.Security.Cryptography.X509Certificates;
using System.Text;
using System.Text.Encodings.Web;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace PrivateServer.Core;

public sealed record PairingResult(
    string DeviceId,
    bool Trusted,
    long Until,
    string ServerFingerprint,
    string ShortServerFingerprint,
    string ServerPublicKeyPem,
    string CompareFingerprint,
    string CertificateKey
);


/// <summary>
/// Authenticated, strictly validated TLS 1.3 client with Tailscale MagicDNS validation,
/// pairing-time server public-key pinning, and per-request CNG ECDSA P-256 challenge-response signing.
/// Complies with SECURITY_REQUIREMENTS.md §1, §2, §8.
/// </summary>
public sealed partial class PinnedTlsClient : IDisposable
{
    internal static readonly JsonSerializerOptions RequestJsonOptions = new()
    {
        PropertyNameCaseInsensitive = true,
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        Encoder = JavaScriptEncoder.UnsafeRelaxedJsonEscaping, // JSON sent over TLS, never embedded in HTML.
    };

    private readonly DeviceIdentity _identity;
    private readonly HttpClient _http;
    private readonly SocketsHttpHandler _handler;
    private readonly SemaphoreSlim _nonceLock = new(1, 1);
    private string? _cachedNonce;
    private string _observedCertificateKey = "";

    public Uri BaseUri { get; }
    public string ExpectedHost { get; }
    public string DeviceId { get; set; }
    public string PinnedServerFingerprint { get; set; }
    public string PinnedCertificateKey { get; private set; }
    public bool RequireTailnetHost { get; }

    [GeneratedRegex(@"^[a-z0-9.-]+\.ts\.net$", RegexOptions.IgnoreCase)]
    private static partial Regex TailnetHostRegex();

    public PinnedTlsClient(
        DeviceIdentity identity,
        string host,
        int port = 10000,
        string deviceId = "",
        string pinnedServerFingerprint = "",
        bool requireTailnetHost = true,
        SslProtocols sslProtocols = SslProtocols.Tls13,
        string pinnedCertificateKey = "",
        Func<SocketsHttpConnectionContext, CancellationToken, ValueTask<Stream>>? connectTransport = null)
    {
        _identity = identity;
        DeviceId = deviceId;
        PinnedServerFingerprint = pinnedServerFingerprint;
        PinnedCertificateKey = pinnedCertificateKey;
        RequireTailnetHost = requireTailnetHost;

        var normalizedHost = ValidateAndNormalizeHost(host, port, requireTailnetHost);
        ExpectedHost = normalizedHost;
        var builder = new UriBuilder("https", normalizedHost, port);
        BaseUri = builder.Uri;

        _handler = new SocketsHttpHandler
        {
            UseProxy = false,
            AllowAutoRedirect = false, // Never silently redirect to HTTP or another host
            AutomaticDecompression = DecompressionMethods.None,
            ConnectTimeout = TimeSpan.FromSeconds(10),
            PooledConnectionLifetime = TimeSpan.FromMinutes(2),
            SslOptions = new SslClientAuthenticationOptions
            {
                EnabledSslProtocols = sslProtocols,
                TargetHost = normalizedHost,
                CertificateRevocationCheckMode = X509RevocationMode.Online,
                RemoteCertificateValidationCallback = ValidateServerCertificate,
            },
        };
        // Only the byte transport is replaceable. TLS and certificate validation always run on top of it.
        if (connectTransport is not null)
            _handler.ConnectCallback = connectTransport;

        _http = new HttpClient(_handler, disposeHandler: false)
        {
            Timeout = TimeSpan.FromSeconds(50), // Covers the 30 s per-session owner approval and helper startup.
        };
    }

    /// <summary>
    /// Validates a user-supplied address or URL. Strictly rejects HTTP, IP literals (when Tailnet required),
    /// credentials in URL, or non-*.ts.net hostnames.
    /// </summary>
    public static (string Host, int Port) ParseServerAddress(string rawInput, int defaultPort = 10000, bool requireTailnetHost = true)
    {
        var text = (rawInput ?? "").Trim();
        if (string.IsNullOrEmpty(text))
            throw new ArgumentException("عنوان السيرفر مطلوب.");

        if (text.StartsWith("http://", StringComparison.OrdinalIgnoreCase))
            throw new SecurityException("ممنوع استخدام HTTP غير المشفّر. الاتصال مسموح بـ HTTPS عبر تيل سكيل فقط.");

        if (!text.Contains("://", StringComparison.Ordinal))
            text = "https://" + text;

        if (!Uri.TryCreate(text, UriKind.Absolute, out var uri))
            throw new ArgumentException("عنوان السيرفر غير صالح.");

        if (!string.Equals(uri.Scheme, "https", StringComparison.OrdinalIgnoreCase))
            throw new SecurityException("البروتوكول لازم يكون HTTPS فقط.");

        if (!string.IsNullOrEmpty(uri.UserInfo))
            throw new SecurityException("ممنوع تمرير بيانات دخول في عنوان السيرفر.");

        var authority = text[(text.IndexOf("://", StringComparison.Ordinal) + 3)..].Split('/', '?', '#')[0];
        var port = authority.LastIndexOf(':') > authority.LastIndexOf(']') ? uri.Port : defaultPort;
        var host = ValidateAndNormalizeHost(uri.Host, port, requireTailnetHost);
        return (host, port);
    }

    private static string ValidateAndNormalizeHost(string host, int port, bool requireTailnetHost)
    {
        var clean = (host ?? "").Trim().TrimEnd('.').ToLowerInvariant();
        if (string.IsNullOrEmpty(clean))
            throw new ArgumentException("اسم مضيف السيرفر مطلوب.");
        if (port < 1 || port > 65535)
            throw new ArgumentOutOfRangeException(nameof(port), "رقم المنفذ غير صالح.");
        if (requireTailnetHost && !TailnetHostRegex().IsMatch(clean))
            throw new SecurityException("الاتصال مسموح بعناوين تيل سكيل (*.ts.net) فقط.");
        return clean;
    }

    /// <summary>
    /// Strict TLS certificate validation: NO trust-all, NO hostname bypass, NO self-signed acceptance (§1, §8).
    /// </summary>
    private bool ValidateServerCertificate(
        object sender,
        X509Certificate? certificate,
        X509Chain? chain,
        SslPolicyErrors sslPolicyErrors)
    {
        if (sslPolicyErrors != SslPolicyErrors.None || certificate is null) return false;
        using var leaf = X509CertificateLoader.LoadCertificate(certificate.GetRawCertData());
        var keyPin = Convert.ToBase64String(SHA256.HashData(leaf.PublicKey.ExportSubjectPublicKeyInfo()));
        if (PinnedCertificateKey.Length != 0 && !string.Equals(PinnedCertificateKey, keyPin, StringComparison.Ordinal))
            return false;
        _observedCertificateKey = keyPin;
        return true;
    }

    private void VerifyPinnedServerIdentity(string? returnedFingerprint)
    {
        if (string.IsNullOrWhiteSpace(PinnedServerFingerprint)) return;
        if (string.IsNullOrWhiteSpace(returnedFingerprint))
            throw new SecurityException("السيرفر لم يرسل بصمة الهوية المثبّتة.");

        var expected = Encoding.UTF8.GetBytes(PinnedServerFingerprint.Trim().ToLowerInvariant());
        var actual = Encoding.UTF8.GetBytes(returnedFingerprint.Trim().ToLowerInvariant());
        if (expected.Length != actual.Length || !CryptographicOperations.FixedTimeEquals(expected, actual))
        {
            throw new SecurityException("تحذير أمني: بصمة هوية السيرفر لا تطابق البصمة المثبّتة وقت الاقتران!");
        }
    }

    private string OriginHeader => BaseUri.IsDefaultPort
        ? $"https://{BaseUri.Host}"
        : $"https://{BaseUri.Host}:{BaseUri.Port}";

    public async Task<(string Nonce, string ServerFingerprint, string ShortServerFingerprint)> RequestChallengeAsync(CancellationToken ct = default)
    {
        using var req = new HttpRequestMessage(HttpMethod.Post, new Uri(BaseUri, "/api/auth/challenge"));
        req.Headers.Add("X-Private-Remote-Control", "1");
        req.Headers.Add("Origin", OriginHeader);
        req.Content = new StringContent("{}", Encoding.UTF8, "application/json");

        using var res = await _http.SendAsync(req, ct);
        var body = await res.Content.ReadAsStringAsync(ct);
        if (!res.IsSuccessStatusCode)
            throw new HttpRequestException(ExtractServerError(body, res.StatusCode), null, res.StatusCode);

        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement;
        var nonce = root.GetProperty("nonce").GetString() ?? "";
        var fp = root.TryGetProperty("serverFingerprint", out var fpEl) ? fpEl.GetString() ?? "" : "";
        var shortFp = root.TryGetProperty("shortServerFingerprint", out var sfpEl) ? sfpEl.GetString() ?? "" : "";
        VerifyPinnedServerIdentity(fp);
        return (nonce, fp, shortFp);
    }

    public async Task<PairingResult> PairAsync(string tenDigitCode, string deviceName, CancellationToken ct = default)
    {
        var cleanCode = new string((tenDigitCode ?? "").Where(char.IsDigit).ToArray());
        if (cleanCode.Length != 10)
            throw new ArgumentException("رمز الاقتران لازم يكون 10 أرقام.");

        var payload = JsonSerializer.Serialize(new
        {
            code = cleanCode,
            publicKey = _identity.PublicKeyPem,
            deviceName = string.IsNullOrWhiteSpace(deviceName) ? Environment.MachineName : deviceName.Trim(),
            platform = "windows",
        }, RequestJsonOptions);

        using var req = new HttpRequestMessage(HttpMethod.Post, new Uri(BaseUri, "/api/auth/pair"));
        req.Headers.Add("X-Private-Remote-Control", "1");
        req.Headers.Add("Origin", OriginHeader);
        req.Content = new StringContent(payload, Encoding.UTF8, "application/json");

        using var res = await _http.SendAsync(req, ct);
        var body = await res.Content.ReadAsStringAsync(ct);
        if (!res.IsSuccessStatusCode)
            throw new HttpRequestException(ExtractServerError(body, res.StatusCode), null, res.StatusCode);

        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement;
        var deviceId = root.GetProperty("deviceId").GetString() ?? "";
        var trusted = root.TryGetProperty("trusted", out var tEl) && tEl.GetBoolean();
        var until = root.TryGetProperty("until", out var uEl) ? uEl.GetInt64() : 0;
        var serverFp = root.GetProperty("serverFingerprint").GetString() ?? "";
        var shortServerFp = root.GetProperty("shortServerFingerprint").GetString() ?? "";
        var serverPubPem = root.GetProperty("serverPublicKey").GetString() ?? "";
        var serverCompareFp = root.GetProperty("compareFingerprint").GetString() ?? "";

        // Independently recompute compareFingerprint to guarantee server public key integrity
        var localCompareFp = DeviceIdentity.ComputePairingFingerprint(serverPubPem, _identity.PublicKeySpkiDer, cleanCode);
        if (!string.Equals(localCompareFp, serverCompareFp, StringComparison.OrdinalIgnoreCase))
            throw new SecurityException("بصمة التحقق المتبادل غير متطابقة!");

        if (_observedCertificateKey.Length == 0) throw new SecurityException("The TLS certificate key was unavailable.");
        PinnedCertificateKey = _observedCertificateKey;
        DeviceId = deviceId;
        PinnedServerFingerprint = serverFp;
        return new PairingResult(deviceId, trusted, until, serverFp, shortServerFp, serverPubPem, localCompareFp, PinnedCertificateKey);
    }

    public async Task<HttpResponseMessage> SendSignedAsync(
        HttpMethod method,
        string pathWithQuery,
        HttpContent? content = null,
        Action<HttpRequestMessage>? configure = null,
        HttpCompletionOption completion = HttpCompletionOption.ResponseContentRead,
        CancellationToken ct = default)
    {
        if (string.IsNullOrWhiteSpace(DeviceId))
            throw new SecurityException("الجهاز غير مقترن بهذا السيرفر بعد.");

        if (string.IsNullOrWhiteSpace(PinnedServerFingerprint) || string.IsNullOrWhiteSpace(PinnedCertificateKey) ||
            !pathWithQuery.StartsWith("/api/", StringComparison.Ordinal))
            throw new SecurityException("A paired server identity pin and API path are required.");

        for (int attempt = 0; attempt < 2; attempt++)
        {
            string nonce;
            await _nonceLock.WaitAsync(ct);
            try
            {
                if (!string.IsNullOrEmpty(_cachedNonce))
                {
                    nonce = _cachedNonce;
                    _cachedNonce = null;
                }
                else
                {
                    var ch = await RequestChallengeAsync(ct);
                    nonce = ch.Nonce;
                }
            }
            finally
            {
                _nonceLock.Release();
            }

            var ts = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
            var sig = _identity.SignRequest(method.Method, pathWithQuery, ts, nonce, DeviceId);

            using var req = new HttpRequestMessage(method, new Uri(BaseUri, pathWithQuery));
            req.Headers.Add("X-Private-Remote-Control", "1");
            if (method != HttpMethod.Get && method != HttpMethod.Head)
                req.Headers.Add("Origin", OriginHeader);
            req.Headers.Add("X-Device-Id", DeviceId);
            req.Headers.Add("X-Auth-Nonce", nonce);
            req.Headers.Add("X-Auth-Timestamp", ts.ToString());
            req.Headers.Add("X-Auth-Signature", sig);
            if (content is not null)
                req.Content = content;
            configure?.Invoke(req);

            var res = await _http.SendAsync(req, completion, ct);
            if (res.Headers.TryGetValues("X-Auth-Next-Nonce", out var nextVals))
            {
                var next = nextVals.FirstOrDefault();
                if (!string.IsNullOrEmpty(next))
                {
                    await _nonceLock.WaitAsync(ct);
                    try { _cachedNonce = next; } finally { _nonceLock.Release(); }
                }
            }

            // If cached nonce expired while idle, retry once with a fresh challenge (only for safe/replayable requests)
            if (res.StatusCode == HttpStatusCode.Forbidden && attempt == 0 && content is null)
            {
                using (res)
                {
                    string errBody = "";
                    try
                    {
                        await res.Content.LoadIntoBufferAsync(8192, ct);
                        errBody = await res.Content.ReadAsStringAsync(ct);
                    }
                    catch (HttpRequestException) { }
                    if (IsExpiredChallenge(errBody))
                        continue;
                }
                throw new HttpRequestException("HTTP 403", null, HttpStatusCode.Forbidden);
            }

            return res;
        }

        throw new SecurityException("فشلت المصادقة بمفتاح الجهاز.");
    }

    public async Task<JsonElement> GetJsonAsync(string pathWithQuery, CancellationToken ct = default)
    {
        using var res = await SendSignedAsync(HttpMethod.Get, pathWithQuery, ct: ct);
        var body = await res.Content.ReadAsStringAsync(ct);
        if (!res.IsSuccessStatusCode)
            throw new HttpRequestException(ExtractServerError(body, res.StatusCode), null, res.StatusCode);
        using var doc = JsonDocument.Parse(body);
        var root = doc.RootElement.Clone();
        if (pathWithQuery == "/api/info" && root.TryGetProperty("serverFingerprint", out var fpEl))
            VerifyPinnedServerIdentity(fpEl.GetString());
        return root;
    }

    public async Task<JsonElement> PostJsonAsync(string pathWithQuery, object bodyObj, CancellationToken ct = default)
    {
        var json = JsonSerializer.Serialize(bodyObj, RequestJsonOptions);
        using var content = new StringContent(json, Encoding.UTF8, "application/json");
        using var res = await SendSignedAsync(HttpMethod.Post, pathWithQuery, content, ct: ct);
        var body = await res.Content.ReadAsStringAsync(ct);
        if (!res.IsSuccessStatusCode)
            throw new HttpRequestException(ExtractServerError(body, res.StatusCode), null, res.StatusCode);
        using var doc = JsonDocument.Parse(body);
        return doc.RootElement.Clone();
    }

    public Task<HttpResponseMessage> SendMediaSignedAsync(
        string pathWithQuery,
        string? rangeHeader = null,
        CancellationToken ct = default)
    {
        return SendSignedAsync(HttpMethod.Get, pathWithQuery, completion: HttpCompletionOption.ResponseHeadersRead,
            configure: req =>
            {
                if (!string.IsNullOrWhiteSpace(rangeHeader) && RangeHeaderValue.TryParse(rangeHeader, out var range))
                    req.Headers.Range = range;
            }, ct: ct);
    }

    public async Task<HttpResponseMessage> PutBytesSignedAsync(string pathWithQuery, byte[] buffer, int count, CancellationToken ct = default)
    {
        using var content = new ByteArrayContent(buffer, 0, count);
        content.Headers.ContentType = new MediaTypeHeaderValue("application/octet-stream");
        return await SendSignedAsync(HttpMethod.Put, pathWithQuery, content, ct: ct);
    }

    private static string ExtractServerError(string body, HttpStatusCode status)
    {
        try
        {
            using var doc = JsonDocument.Parse(body);
            if (doc.RootElement.TryGetProperty("error", out var err) && err.ValueKind == JsonValueKind.String)
                return err.GetString() ?? $"HTTP {(int)status}";
        }
        catch { }
        return $"HTTP {(int)status}";
    }

    private static bool IsExpiredChallenge(string body) =>
        ExtractServerError(body, HttpStatusCode.Forbidden) == "رمز التحدي منتهي أو مستخدم من قبل.";

    public void Dispose()
    {
        _http.Dispose();
        _handler.Dispose();
        _nonceLock.Dispose();
    }
}
