using System.Buffers.Binary;
using System.IO;
using System.Net;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace PrivateServer.Core;

public sealed record DesktopControlEvent(
    string Type, uint Seq = 0, int Monitor = 0, int Width = 0, int Height = 0,
    bool Active = false, bool Supported = false, bool Ok = false, string? Text = null);

public sealed record DesktopClipboard(uint Seq, string Kind, string? Text = null, byte[]? Png = null)
{
    public const int TextLimit = 1_048_576;
    public const int PngLimit = 10_485_760;
    internal const int Base64Limit = ((PngLimit + 2) / 3) * 4;
    // Allow JSON escaping, in addition to the exact decoded bounds below.
    public const int ResponseLimit = Base64Limit + 1024;

    public static bool FitsText(string value) => value.Length <= TextLimit && Encoding.UTF8.GetByteCount(value) <= TextLimit;
    public static bool FitsPng(ReadOnlySpan<byte> value) => value.Length <= PngLimit && DesktopProtocol.IsPng(value);
    public static byte[] HashText(string value) => SHA256.HashData(Encoding.UTF8.GetBytes(value));
    public static byte[] HashImage(ReadOnlySpan<byte> png) => SHA256.HashData(png);
    public static bool IsEcho(byte[]? previous, byte[] next) =>
        previous is not null && CryptographicOperations.FixedTimeEquals(previous, next);

    public static DesktopClipboard Parse(ReadOnlyMemory<byte> payload)
    {
        if (payload.Length > ResponseLimit) throw DesktopProtocol.BadClipboard();
        try
        {
            using var doc = JsonDocument.Parse(payload, new JsonDocumentOptions { MaxDepth = 4 });
            var root = doc.RootElement;
            var seq = root.GetProperty("seq").GetUInt32();
            if (root.TryGetProperty("unchanged", out var unchanged) && unchanged.ValueKind == JsonValueKind.True)
                return new(seq, "unchanged");
            var kind = root.GetProperty("kind").GetString();
            var bytes = root.GetProperty("bytes").GetInt32();
            if (kind == "empty" && bytes == 0) return new(seq, "empty");
            if (kind == "text" && bytes is >= 0 and <= TextLimit)
            {
                var value = root.GetProperty("text").GetString();
                if (value is not null && FitsText(value) && Encoding.UTF8.GetByteCount(value) == bytes)
                    return new(seq, kind, value);
            }
            if (kind == "image" && bytes is > 0 and <= PngLimit &&
                root.GetProperty("mime").GetString() == "image/png")
            {
                var encoded = root.GetProperty("imageBase64").GetString();
                if (encoded is not null && encoded.Length == ((bytes + 2) / 3) * 4)
                {
                    var png = new byte[bytes];
                    if (Convert.TryFromBase64String(encoded, png, out int written) && written == bytes &&
                        FitsPng(png) && DesktopProtocol.HasSafeClipboardDimensions(png))
                        return new(seq, kind, Png: png);
                }
            }
        }
        catch (Exception ex) when (ex is JsonException or InvalidOperationException or KeyNotFoundException or FormatException)
        {
            throw DesktopProtocol.BadClipboard();
        }
        throw DesktopProtocol.BadClipboard();
    }
}

public readonly record struct PcmHeader(int SampleRate, int Channels)
{
    public const int Size = 8;
    public int BlockAlign => Channels * 2;

    public static PcmHeader Parse(ReadOnlySpan<byte> header)
    {
        if (header.Length != Size) throw new InvalidDataException("Invalid PCM header.");
        uint rate = BinaryPrimitives.ReadUInt32BigEndian(header);
        int channels = BinaryPrimitives.ReadUInt16BigEndian(header[4..]);
        int bits = BinaryPrimitives.ReadUInt16BigEndian(header[6..]);
        if (rate is < 8000 or > 192000 || channels is < 1 or > 2 || bits != 16)
            throw new InvalidDataException("Invalid PCM format.");
        return new((int)rate, channels);
    }
}

public static class DesktopProtocol
{
    public const int EventLimit = 8192;
    public const int ChatLimit = 500;

    public static bool CanReconnect(Exception error) => error switch
    {
        HttpRequestException { StatusCode: HttpStatusCode.Forbidden or HttpStatusCode.Unauthorized } => false,
        HttpRequestException { HttpRequestError: HttpRequestError.SecureConnectionError } => false,
        HttpRequestException { StatusCode: null or HttpStatusCode.RequestTimeout or HttpStatusCode.Conflict } => true,
        HttpRequestException { StatusCode: var status } => (int)status! >= 500,
        InvalidDataException => false,
        IOException or TimeoutException or OperationCanceledException => true,
        _ => false,
    };

    public static string ValidateChat(string text)
    {
        var trimmed = text.Trim();
        if (text.Length > ChatLimit || trimmed.Length == 0)
            throw new ArgumentException("Chat requires 1–500 characters.", nameof(text));
        return trimmed;
    }

    public static bool IsPng(ReadOnlySpan<byte> bytes) =>
        bytes.StartsWith(new byte[] { 137, 80, 78, 71, 13, 10, 26, 10 });

    public static bool HasSafeClipboardDimensions(ReadOnlySpan<byte> png)
    {
        if (png.Length < 33 || !IsPng(png) ||
            BinaryPrimitives.ReadUInt32BigEndian(png[8..]) != 13 || !png.Slice(12, 4).SequenceEqual("IHDR"u8))
            return false;
        uint width = BinaryPrimitives.ReadUInt32BigEndian(png[16..]);
        uint height = BinaryPrimitives.ReadUInt32BigEndian(png[20..]);
        return width is > 0 and <= 16384 && height is > 0 and <= 16384 && (ulong)width * height <= 64_000_000;
    }

    internal static InvalidDataException BadClipboard() => new("Invalid clipboard response.");

    public static async Task<DesktopControlEvent?> ReadControlEventAsync(Stream stream, CancellationToken ct = default)
    {
        var lengthBytes = new byte[4];
        await stream.ReadExactlyAsync(lengthBytes, ct);
        int length = BinaryPrimitives.ReadInt32BigEndian(lengthBytes);
        if (length is <= 0 or > EventLimit) throw new InvalidDataException("Invalid desktop event length.");
        var payload = new byte[length];
        await stream.ReadExactlyAsync(payload, ct);
        try
        {
            using var doc = JsonDocument.Parse(payload, new JsonDocumentOptions { MaxDepth = 4 });
            var root = doc.RootElement;
            return root.GetProperty("type").GetString() switch
            {
                "clipboard-changed" => new("clipboard-changed", Seq: root.GetProperty("seq").GetUInt32()),
                "monitor-changed" => ReadMonitor(root),
                "privacy-state" => new("privacy-state", Active: root.GetProperty("active").GetBoolean(),
                    Supported: root.GetProperty("supported").GetBoolean()),
                "sas-result" => new("sas-result", Ok: root.GetProperty("ok").GetBoolean()),
                "chat" => new("chat", Text: ValidateChat(root.GetProperty("text").GetString() ?? "")),
                _ => null,
            };
        }
        catch (Exception ex) when (ex is JsonException or InvalidOperationException or KeyNotFoundException or FormatException or ArgumentException)
        {
            throw new InvalidDataException("Invalid desktop event.");
        }
    }

    private static DesktopControlEvent ReadMonitor(JsonElement root)
    {
        int monitor = root.GetProperty("monitor").GetInt32();
        int width = root.GetProperty("width").GetInt32();
        int height = root.GetProperty("height").GetInt32();
        if (monitor is < -1 or > 15 || width is <= 0 or > 32768 || height is <= 0 or > 32768)
            throw new InvalidDataException("Invalid monitor dimensions.");
        return new("monitor-changed", Monitor: monitor, Width: width, Height: height);
    }
}
