using System.IO;
using System.Net;
using System.Net.Http.Headers;
using System.Net.Http;
using System.Security.Cryptography;
using System.Text.Json;

namespace PrivateServer.Core;

public sealed record LocalFsEntry(
    string Name,
    string FullPath,
    bool IsDirectory,
    long Size,
    long ModifiedMs,
    string Extension
);

public sealed record ClientTransferProgress(
    string Id,
    string Direction, // "upload" | "download"
    string Name,
    long TransferredBytes,
    long TotalBytes,
    string Status,    // "active" | "completed" | "failed" | "cancelled"
    double SpeedBps,
    string? Sha256 = null,
    string? Error = null
);

/// <summary>
/// Dual-pane local file browsing + chunked resumable uploads & SHA-256 verified downloads
/// over PinnedTlsClient.
/// </summary>
public sealed class DownloadCheckpoint(string id)
{
    public string Id { get; } = id;
    internal EntityTagHeaderValue? Version { get; set; }
}

public static class FileTransferClient
{
    public const int DefaultChunkSize = 8 * 1024 * 1024;

    public static object ListLocalRoots()
    {
        var drives = DriveInfo.GetDrives()
            .Where(d => d.IsReady && (d.DriveType == DriveType.Fixed || d.DriveType == DriveType.Removable))
            .Select(d => new
            {
                name = string.IsNullOrWhiteSpace(d.VolumeLabel) ? d.Name : $"{d.VolumeLabel} ({d.Name.TrimEnd('\\')})",
                path = d.RootDirectory.FullName,
                totalBytes = d.TotalSize,
                freeBytes = d.AvailableFreeSpace,
            })
            .ToList();

        var quick = new[]
        {
            ("التنزيلات", Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.UserProfile), "Downloads")),
            ("سطح المكتب", Environment.GetFolderPath(Environment.SpecialFolder.DesktopDirectory)),
            ("المستندات", Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments)),
            ("الصور", Environment.GetFolderPath(Environment.SpecialFolder.MyPictures)),
            ("الفيديوهات", Environment.GetFolderPath(Environment.SpecialFolder.MyVideos)),
        }
        .Where(x => Directory.Exists(x.Item2))
        .Select(x => new { name = x.Item1, path = x.Item2 })
        .ToList();

        return new { drives, quick };
    }

    public static List<LocalFsEntry> ListLocalDirectory(string dirPath)
    {
        if (string.IsNullOrWhiteSpace(dirPath) || !Directory.Exists(dirPath))
            throw new DirectoryNotFoundException("المجلد المحلي غير موجود.");

        var entries = new List<LocalFsEntry>();
        var info = new DirectoryInfo(dirPath);
        foreach (var d in info.EnumerateDirectories())
        {
            try
            {
                if ((d.Attributes & (FileAttributes.System | FileAttributes.ReparsePoint)) != 0) continue;
                entries.Add(new LocalFsEntry(
                    d.Name,
                    d.FullName,
                    true,
                    0,
                    new DateTimeOffset(d.LastWriteTimeUtc).ToUnixTimeMilliseconds(),
                    ""));
            }
            catch { }
        }
        foreach (var f in info.EnumerateFiles())
        {
            try
            {
                if ((f.Attributes & (FileAttributes.System | FileAttributes.ReparsePoint)) != 0) continue;
                entries.Add(new LocalFsEntry(
                    f.Name,
                    f.FullName,
                    false,
                    f.Length,
                    new DateTimeOffset(f.LastWriteTimeUtc).ToUnixTimeMilliseconds(),
                    f.Extension.TrimStart('.').ToLowerInvariant()));
            }
            catch { }
        }
        return entries
            .OrderByDescending(e => e.IsDirectory)
            .ThenBy(e => e.Name, StringComparer.CurrentCultureIgnoreCase)
            .Take(1000)
            .ToList();
    }

    public static async Task<ClientTransferProgress> UploadFileAsync(
        PinnedTlsClient client,
        string localFilePath,
        string remoteRoot,
        string remoteFolderPath,
        Action<ClientTransferProgress>? onProgress,
        CancellationToken ct = default,
        string? uploadId = null)
    {
        var fi = new FileInfo(localFilePath);
        if (!fi.Exists) throw new FileNotFoundException("الملف المحلي غير موجود.", localFilePath);

        var id = uploadId ?? Guid.NewGuid().ToString("D");
        var total = fi.Length;
        var started = DateTime.UtcNow;
        await using var fs = new FileStream(localFilePath, FileMode.Open, FileAccess.Read, FileShare.Read, 65536, useAsync: true);
        if (fs.Length != total) throw new IOException("The source file changed.");

        var startRes = await client.PostJsonAsync("/api/upload/start", new
        {
            id,
            root = remoteRoot,
            path = remoteFolderPath,
            name = fi.Name,
            size = total,
        }, ct);

        long offset = startRes.TryGetProperty("offset", out var offEl) ? offEl.GetInt64() : 0;
        bool complete = startRes.TryGetProperty("complete", out var cEl) && cEl.GetBoolean();
        if (offset < 0 || offset > total) throw new InvalidDataException("Invalid upload offset.");

        onProgress?.Invoke(new ClientTransferProgress(id, "upload", fi.Name, offset, total, "active", 0));

        if (!complete)
        {
            fs.Position = offset;
            var buffer = new byte[(int)Math.Max(1, Math.Min(total, DefaultChunkSize))];

            while (offset < total)
            {
                ct.ThrowIfCancellationRequested();
                int toRead = (int)Math.Min(buffer.Length, total - offset);
                await fs.ReadExactlyAsync(buffer.AsMemory(0, toRead), ct);

                using var partRes = await client.PutBytesSignedAsync($"/api/upload/part?id={Uri.EscapeDataString(id)}&offset={offset}", buffer, toRead, ct);
                partRes.EnsureSuccessStatusCode();

                offset += toRead;
                var sec = Math.Max(0.05, (DateTime.UtcNow - started).TotalSeconds);
                onProgress?.Invoke(new ClientTransferProgress(id, "upload", fi.Name, offset, total, "active", offset / sec));
            }

            await client.PostJsonAsync("/api/upload/finish", new { id }, ct);
        }

        var doneSec = Math.Max(0.05, (DateTime.UtcNow - started).TotalSeconds);
        var finalProg = new ClientTransferProgress(id, "upload", fi.Name, total, total, "completed", total / doneSec);
        onProgress?.Invoke(finalProg);
        return finalProg;
    }

    public static async Task<ClientTransferProgress> DownloadFileAsync(
        PinnedTlsClient client,
        string remoteRoot,
        string remotePath,
        string localDestinationFolder,
        string fileName,
        Action<ClientTransferProgress>? onProgress,
        CancellationToken ct = default,
        DownloadCheckpoint? checkpoint = null)
    {
        if (string.IsNullOrWhiteSpace(fileName) || fileName != Path.GetFileName(fileName) ||
            fileName.IndexOfAny(Path.GetInvalidFileNameChars()) >= 0 || fileName.EndsWith('.') || fileName.EndsWith(' ') ||
            WindowsDeviceNames.Contains(fileName.Split('.')[0]))
            throw new IOException("Invalid destination filename.");
        Directory.CreateDirectory(localDestinationFolder);
        var destPath = Path.Combine(localDestinationFolder, fileName);
        var id = checkpoint?.Id ?? Guid.NewGuid().ToString("D");
        var partPath = Path.Combine(localDestinationFolder, "." + id + ".part");
        var started = DateTime.UtcNow;
        long received = checkpoint?.Version is not null && File.Exists(partPath) ? new FileInfo(partPath).Length : 0;

        var query = $"/api/file?root={Uri.EscapeDataString(remoteRoot)}&path={Uri.EscapeDataString(remotePath)}&download";
        using var res = await client.SendSignedAsync(HttpMethod.Get, query, configure: req =>
        {
            if (received == 0) return;
            req.Headers.Range = new RangeHeaderValue(received, null);
            req.Headers.IfRange = new RangeConditionHeaderValue(checkpoint!.Version!);
        }, completion: HttpCompletionOption.ResponseHeadersRead, ct: ct);
        res.EnsureSuccessStatusCode();

        long total = res.Content.Headers.ContentLength ?? throw new InvalidDataException("Missing download length.");
        if (received > 0)
        {
            var range = res.Content.Headers.ContentRange;
            if (res.StatusCode != HttpStatusCode.PartialContent || range?.From != received ||
                range.Length is not long length || range.To != length - 1 || total != length - received ||
                !Equals(res.Headers.ETag, checkpoint!.Version))
                throw new InvalidDataException("The remote file changed during transfer.");
            total = length;
        }
        if (checkpoint is not null) checkpoint.Version = res.Headers.ETag;
        onProgress?.Invoke(new ClientTransferProgress(id, "download", fileName, 0, total, "active", 0));

        try
        {
            await using var netStream = await res.Content.ReadAsStreamAsync(ct);
            await using var fs = new FileStream(partPath, received > 0 ? FileMode.Append : FileMode.Create,
                FileAccess.Write, FileShare.None, 65536, useAsync: true);
            var buffer = new byte[65536];
            var lastReport = DateTime.UtcNow;

            int read;
            while ((read = await netStream.ReadAsync(buffer, ct)) > 0)
            {
                if (read > total - received) throw new InvalidDataException("Invalid download length.");
                await fs.WriteAsync(buffer.AsMemory(0, read), ct);
                received += read;
                if ((DateTime.UtcNow - lastReport).TotalMilliseconds >= 180)
                {
                    lastReport = DateTime.UtcNow;
                    var sec = Math.Max(0.05, (DateTime.UtcNow - started).TotalSeconds);
                    onProgress?.Invoke(new ClientTransferProgress(id, "download", fileName, received, total, "active", received / sec));
                }
            }
            if (received != total) throw new EndOfStreamException("Incomplete download.");
        }
        catch
        {
            if (checkpoint is null) try { File.Delete(partPath); } catch { }
            throw;
        }

        string? digest = null;
        if (checkpoint is null)
        {
            await using var saved = File.OpenRead(partPath);
            digest = Convert.ToHexStringLower(await SHA256.HashDataAsync(saved, ct));
        }
        File.Move(partPath, destPath, overwrite: checkpoint is null);
        var totalSec = Math.Max(0.05, (DateTime.UtcNow - started).TotalSeconds);
        var done = new ClientTransferProgress(id, "download", fileName, received, total > 0 ? total : received, "completed", received / totalSec, digest);
        onProgress?.Invoke(done);
        return done;
    }

    private static readonly HashSet<string> WindowsDeviceNames = new(
        new[] { "CON", "PRN", "AUX", "NUL", "CONIN$", "CONOUT$", "COM¹", "COM²", "COM³", "LPT¹", "LPT²", "LPT³" }
            .Concat(Enumerable.Range(1, 9).SelectMany(i => new[] { $"COM{i}", $"LPT{i}" })),
        StringComparer.OrdinalIgnoreCase);
}
