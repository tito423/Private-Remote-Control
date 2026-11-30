using System.Text;

namespace PrivateServer.Core;

public static class RdpLauncher
{
    // Profile settings only. The app cannot launch MSTSC until the native connection
    // can independently enforce the pairing-time certificate fingerprint.
    public static string BuildWindowsSignInProfile(string host, bool trusted, bool clipboardEnabled, bool audioEnabled)
    {
        const int port = 33489;
        var (validHost, _) = PinnedTlsClient.ParseServerAddress($"https://{host}:{port}", port);

        var content = new StringBuilder();
        content.AppendLine($"full address:s:{validHost}:{port}");
        content.AppendLine("prompt for credentials:i:1");
        content.AppendLine("enablecredsspsupport:i:1");
        content.AppendLine("authentication level:i:1");
        content.AppendLine("negotiate security layer:i:1");
        content.AppendLine($"redirectclipboard:i:{(trusted && clipboardEnabled ? 1 : 0)}");
        content.AppendLine($"audiomode:i:{(audioEnabled ? 0 : 2)}");
        content.AppendLine("redirectprinters:i:0");
        content.AppendLine("redirectdrives:i:0");
        content.AppendLine("use multimon:i:0");
        content.AppendLine("screen mode id:i:1");
        content.AppendLine("smart sizing:i:1");
        return content.ToString();
    }
}
