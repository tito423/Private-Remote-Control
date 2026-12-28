using System.Diagnostics;
using System.IO;
using System.Runtime.InteropServices;
using System.Security.Cryptography;
using System.Text;

namespace PrivateServer.Core;

/// <summary>
/// Manages the non-exportable Windows CNG ECDSA P-256 device key and DPAPI-protected local secrets.
/// Meets SECURITY_REQUIREMENTS.md §2 and §5.
/// </summary>
public sealed class DeviceIdentity : IDisposable
{
    private const string DefaultKeyName = "PrivateServerPublic.WindowsClient.DeviceKey.v1";
    private readonly CngKey _key;
    private readonly ECDsaCng _ecdsa;

    public string KeyName { get; }
    public string PublicKeyPem { get; }
    public byte[] PublicKeySpkiDer { get; }
    public string FingerprintHex { get; }
    public string ShortFingerprint { get; }

    private DeviceIdentity(string keyName, CngKey key)
    {
        KeyName = keyName;
        _key = key;
        _ecdsa = new ECDsaCng(key) { HashAlgorithm = CngAlgorithm.Sha256 };
        PublicKeySpkiDer = _ecdsa.ExportSubjectPublicKeyInfo();
        PublicKeyPem = _ecdsa.ExportSubjectPublicKeyInfoPem();
        FingerprintHex = Convert.ToHexStringLower(SHA256.HashData(PublicKeySpkiDer));
        ShortFingerprint = FormatShortFingerprint(FingerprintHex);
    }

    /// <summary>
    /// Opens or creates a persisted, non-exportable ECDSA P-256 key in Windows CNG
    /// (Platform Crypto Provider / TPM if available, falling back to Microsoft Software Key Storage Provider).
    /// </summary>
    public static DeviceIdentity OpenOrCreate(string keyName = DefaultKeyName, bool ephemeral = false)
    {
        if (ephemeral)
        {
            var ephParams = new CngKeyCreationParameters
            {
                ExportPolicy = CngExportPolicies.None,
                KeyUsage = CngKeyUsages.Signing,
                Provider = CngProvider.MicrosoftSoftwareKeyStorageProvider,
            };
            var ephKey = CngKey.Create(CngAlgorithm.ECDsaP256, null, ephParams);
            return new DeviceIdentity(keyName, ephKey);
        }

        // Try TPM / Platform Crypto Provider first, then Microsoft Software KSP.
        var providers = new[]
        {
            new CngProvider("Microsoft Platform Crypto Provider"),
            CngProvider.MicrosoftSoftwareKeyStorageProvider,
        };
        CryptographicException? lastProviderError = null;

        foreach (var provider in providers)
        {
            try
            {
                if (CngKey.Exists(keyName, provider, CngKeyOpenOptions.UserKey))
                {
                    return new DeviceIdentity(keyName, CngKey.Open(keyName, provider, CngKeyOpenOptions.UserKey));
                }
            }
            catch (CryptographicException error)
            {
                lastProviderError = error;
            }
            catch
            {
                // Provider unavailable on this machine; try next.
            }
        }

        foreach (var provider in providers)
        {
            try
            {
                var creationParams = new CngKeyCreationParameters
                {
                    ExportPolicy = CngExportPolicies.None, // Strictly non-exportable (§2)
                    KeyUsage = CngKeyUsages.Signing,
                    KeyCreationOptions = CngKeyCreationOptions.None,
                    Provider = provider,
                };
                var created = CngKey.Create(CngAlgorithm.ECDsaP256, keyName, creationParams);
                return new DeviceIdentity(keyName, created);
            }
            catch (CryptographicException error)
            {
                lastProviderError = error;
            }
            catch
            {
                // Try fallback KSP if TPM/Platform KSP unavailable.
            }
        }

        throw new CryptographicException("Unable to create non-exportable Windows CNG ECDSA P-256 device key.", lastProviderError);
    }

    public bool IsExportable => (_key.ExportPolicy & (CngExportPolicies.AllowExport | CngExportPolicies.AllowPlaintextExport)) != 0;

    /// <summary>
    /// Signs the canonical request payload: METHOD\nPATH_WITH_QUERY\nTIMESTAMP\nNONCE\nDEVICE_ID
    /// Returns base64url-encoded RFC 3279 DER signature.
    /// </summary>
    public string SignRequest(string method, string pathWithQuery, long timestampMs, string nonce, string deviceId)
    {
        var canonical = $"{method.ToUpperInvariant()}\n{pathWithQuery}\n{timestampMs}\n{nonce}\n{deviceId}";
        var bytes = Encoding.UTF8.GetBytes(canonical);
        var sig = _ecdsa.SignData(bytes, HashAlgorithmName.SHA256, DSASignatureFormat.Rfc3279DerSequence);
        return Base64UrlEncode(sig);
    }

    public static string ComputePairingFingerprint(string serverPublicKeyPem, byte[] clientSpkiDer, string pairingCode)
    {
        using var serverKey = ECDsa.Create();
        serverKey.ImportFromPem(serverPublicKeyPem);
        var serverDer = serverKey.ExportSubjectPublicKeyInfo();
        using var hash = IncrementalHash.CreateHash(HashAlgorithmName.SHA256);
        hash.AppendData(serverDer);
        hash.AppendData(Encoding.UTF8.GetBytes(":"));
        hash.AppendData(clientSpkiDer);
        hash.AppendData(Encoding.UTF8.GetBytes(":"));
        hash.AppendData(Encoding.UTF8.GetBytes(pairingCode));
        var digest = Convert.ToHexStringLower(hash.GetHashAndReset());
        return FormatShortFingerprint(digest);
    }

    public static string FormatShortFingerprint(string hex)
    {
        var clean = new string(hex.Where(Uri.IsHexDigit).Take(16).ToArray()).ToUpperInvariant();
        if (clean.Length == 0) return "";
        var parts = new List<string>(4);
        for (int i = 0; i < clean.Length; i += 4)
        {
            parts.Add(clean.Substring(i, Math.Min(4, clean.Length - i)));
        }
        return string.Join('-', parts);
    }

    public static string Base64UrlEncode(byte[] bytes)
        => Convert.ToBase64String(bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_');

    public static byte[] ProtectDpapi(byte[] plaintext, string purpose)
    {
        var entropy = SHA256.HashData(Encoding.UTF8.GetBytes("PrivateServer.DPAPI." + purpose));
        return DpapiNative.Protect(plaintext, entropy);
    }

    public static byte[] UnprotectDpapi(byte[] ciphertext, string purpose)
    {
        var entropy = SHA256.HashData(Encoding.UTF8.GetBytes("PrivateServer.DPAPI." + purpose));
        return DpapiNative.Unprotect(ciphertext, entropy);
    }

    private static class DpapiNative
    {
        private const uint CryptProtectUiForbidden = 0x1;

        [StructLayout(LayoutKind.Sequential)]
        private struct DataBlob
        {
            public int cbData;
            public IntPtr pbData;
        }

        [DllImport("crypt32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
        private static extern bool CryptProtectData(
            ref DataBlob pDataIn,
            string? szDataDescr,
            ref DataBlob pOptionalEntropy,
            IntPtr pvReserved,
            IntPtr pPromptStruct,
            uint dwFlags,
            out DataBlob pDataOut);

        [DllImport("crypt32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
        private static extern bool CryptUnprotectData(
            ref DataBlob pDataIn,
            IntPtr ppszDataDescr,
            ref DataBlob pOptionalEntropy,
            IntPtr pvReserved,
            IntPtr pPromptStruct,
            uint dwFlags,
            out DataBlob pDataOut);

        [DllImport("kernel32.dll", SetLastError = true)]
        private static extern IntPtr LocalFree(IntPtr hMem);

        public static byte[] Protect(byte[] data, byte[] entropy)
        {
            var dataHandle = GCHandle.Alloc(data, GCHandleType.Pinned);
            var entropyHandle = GCHandle.Alloc(entropy, GCHandleType.Pinned);
            var outBlob = new DataBlob();
            try
            {
                var inBlob = new DataBlob { cbData = data.Length, pbData = dataHandle.AddrOfPinnedObject() };
                var entBlob = new DataBlob { cbData = entropy.Length, pbData = entropyHandle.AddrOfPinnedObject() };
                if (!CryptProtectData(ref inBlob, null, ref entBlob, IntPtr.Zero, IntPtr.Zero, CryptProtectUiForbidden, out outBlob))
                    throw new CryptographicException(Marshal.GetLastWin32Error());
                var result = new byte[outBlob.cbData];
                Marshal.Copy(outBlob.pbData, result, 0, outBlob.cbData);
                return result;
            }
            finally
            {
                if (outBlob.pbData != IntPtr.Zero) LocalFree(outBlob.pbData);
                dataHandle.Free();
                entropyHandle.Free();
            }
        }

        public static byte[] Unprotect(byte[] data, byte[] entropy)
        {
            var dataHandle = GCHandle.Alloc(data, GCHandleType.Pinned);
            var entropyHandle = GCHandle.Alloc(entropy, GCHandleType.Pinned);
            var outBlob = new DataBlob();
            try
            {
                var inBlob = new DataBlob { cbData = data.Length, pbData = dataHandle.AddrOfPinnedObject() };
                var entBlob = new DataBlob { cbData = entropy.Length, pbData = entropyHandle.AddrOfPinnedObject() };
                if (!CryptUnprotectData(ref inBlob, IntPtr.Zero, ref entBlob, IntPtr.Zero, IntPtr.Zero, CryptProtectUiForbidden, out outBlob))
                    throw new CryptographicException(Marshal.GetLastWin32Error());
                var result = new byte[outBlob.cbData];
                Marshal.Copy(outBlob.pbData, result, 0, outBlob.cbData);
                return result;
            }
            finally
            {
                if (outBlob.pbData != IntPtr.Zero) LocalFree(outBlob.pbData);
                dataHandle.Free();
                entropyHandle.Free();
            }
        }
    }

    public static void ApplyOwnerOnlyAcl(string targetPath)
    {
        try
        {
            var user = Environment.UserName;
            if (string.IsNullOrWhiteSpace(user)) return;
            var domain = Environment.UserDomainName;
            var principal = string.IsNullOrWhiteSpace(domain) ? user : $"{domain}\\{user}";
            var isDir = Directory.Exists(targetPath);
            var perm = isDir ? "(OI)(CI)(F)" : "(F)";
            var icacls = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.System), "icacls.exe");
            using var proc = Process.Start(new ProcessStartInfo
            {
                FileName = icacls,
                ArgumentList = { targetPath, "/inheritance:r", "/grant:r", $"*S-1-5-18:{perm}", "/grant:r", $"{principal}:{perm}" },
                UseShellExecute = false,
                CreateNoWindow = true,
                RedirectStandardOutput = true,
                RedirectStandardError = true,
            });
            proc?.WaitForExit(3000);
        }
        catch
        {
            // Best effort if running in restricted environment
        }
    }

    public static void DeleteKeyIfExists(string keyName)
    {
        foreach (var provider in new[] { new CngProvider("Microsoft Platform Crypto Provider"), CngProvider.MicrosoftSoftwareKeyStorageProvider })
        {
            try
            {
                if (CngKey.Exists(keyName, provider, CngKeyOpenOptions.UserKey))
                {
                    using var k = CngKey.Open(keyName, provider, CngKeyOpenOptions.UserKey);
                    k.Delete();
                }
            }
            catch { }
        }
    }

    public void Dispose()
    {
        _ecdsa.Dispose();
        _key.Dispose();
    }
}
