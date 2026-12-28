using System.IO;
using System.Text;
using System.Text.Json;

namespace PrivateServer.Core;

public sealed class SavedServerEntry
{
    public string Id { get; set; } = Guid.NewGuid().ToString("D");
    public string Name { get; set; } = "";
    public string Host { get; set; } = "";
    public int Port { get; set; } = 10000;
    public string DeviceId { get; set; } = "";
    public string ServerFingerprint { get; set; } = "";
    public string CertificateKey { get; set; } = "";
    public string ShortServerFingerprint { get; set; } = "";
    public string ServerPublicKeyPem { get; set; } = "";
    public bool Trusted { get; set; }
    public bool Favorite { get; set; }
    public string InputMode { get; set; } = "mouse"; // mouse | touch | both
    public int RdpPort { get; set; } = 33489;
    public string RdpFingerprint { get; set; } = "";
    public long PairedAt { get; set; }
    public long LastConnectedAt { get; set; }
}

public sealed class AppPreferences
{
    public string Role { get; set; } = "server"; // server | client
    public string Theme { get; set; } = "dark";  // dark | light
    public string Language { get; set; } = "ar"; // ar | en
    public int DefaultQuality { get; set; } = 1;
}

public sealed class ClientStoreData
{
    public List<SavedServerEntry> Servers { get; set; } = [];
    public AppPreferences Preferences { get; set; } = new();
}

/// <summary>
/// Persists the Client address book, pinned server fingerprints, and user preferences
/// encrypted at rest with Windows DPAPI (CurrentUser) and owner-only NTFS ACL (§5).
/// </summary>
public sealed class ClientStore
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase,
        WriteIndented = true,
    };

    private readonly string _filePath;
    private readonly object _lock = new();
    public string DirectoryPath { get; }

    public ClientStore(string? directoryPath = null)
    {
        var dir = directoryPath ?? Path.Combine(
            Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "PrivateServerPublic");
        Directory.CreateDirectory(dir);
        DeviceIdentity.ApplyOwnerOnlyAcl(dir);
        DirectoryPath = dir;
        _filePath = Path.Combine(dir, "client-store.dpapi");
    }

    public ClientStoreData Load()
    {
        lock (_lock)
        {
            if (!File.Exists(_filePath)) return new ClientStoreData();
            try
            {
                var encrypted = File.ReadAllBytes(_filePath);
                var plain = DeviceIdentity.UnprotectDpapi(encrypted, "ClientStore.v1");
                return JsonSerializer.Deserialize<ClientStoreData>(plain, JsonOptions) ?? new ClientStoreData();
            }
            catch
            {
                return new ClientStoreData();
            }
        }
    }

    public void Save(ClientStoreData data)
    {
        lock (_lock)
        {
            var json = JsonSerializer.Serialize(data, JsonOptions);
            var encrypted = DeviceIdentity.ProtectDpapi(Encoding.UTF8.GetBytes(json), "ClientStore.v1");
            var temp = _filePath + "." + Guid.NewGuid().ToString("N") + ".tmp";
            File.WriteAllBytes(temp, encrypted);
            File.Move(temp, _filePath, overwrite: true);
            DeviceIdentity.ApplyOwnerOnlyAcl(_filePath);
        }
    }
}
