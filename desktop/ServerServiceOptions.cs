using System;
using System.Collections.Generic;
using System.IO;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;

internal sealed class ServerServiceOptions
{
    internal readonly string Root, Data, Configuration;
    internal readonly SecurityIdentifier Owner;
    internal readonly bool DryRun;
    private static readonly SecurityIdentifier SystemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);
    private static readonly SecurityIdentifier AdminSid = new SecurityIdentifier(WellKnownSidType.BuiltinAdministratorsSid, null);

    private ServerServiceOptions(string root, string data, string config, SecurityIdentifier owner, bool dryRun)
    {
        Root = root;
        Data = data;
        Configuration = config;
        Owner = owner;
        DryRun = dryRun;
    }

    internal static ServerServiceOptions Parse(string[] args, string programFiles, string programData)
    {
        bool dryRun = args.Length == 3 && args[0] == "--dry-run";
        int offset = dryRun ? 1 : 0;
        if (args.Length != offset + 2) throw new ArgumentException("Expected [--dry-run] <config> <owner SID>.");
        if (!Regex.IsMatch(args[offset + 1], @"\AS-1-5-21(?:-\d{1,10}){4}\z", RegexOptions.CultureInvariant))
            throw new ArgumentException("Expected a Windows account SID.");
        var owner = new SecurityIdentifier(args[offset + 1]);
        if (!owner.IsAccountSid()) throw new ArgumentException("Expected a Windows account SID.");
        string root = Path.Combine(programFiles, "PrivateRemoteControl", "ServerHost");
        string data = Path.Combine(programData, "PrivateRemoteControl", "ServerHost");
        string config = CanonicalPath(args[offset]);
        if (!Same(config, Path.Combine(root, "app", "config.local.json")) &&
            !Same(config, Path.Combine(programData, "PrivateRemoteControl", "config.local.json")))
            throw new ArgumentException("Config must be in an installed configuration location.");
        return new ServerServiceOptions(root, data, config, owner, dryRun);
    }

    internal static int NextDelay(int previous, TimeSpan uptime)
    {
        return previous < 1000 || uptime >= TimeSpan.FromMinutes(5) ? 1000 : Math.Min(previous * 2, 30000);
    }

    internal static void ValidateJson(string text, SecurityIdentifier owner)
    {
        var json = new JavaScriptSerializer().DeserializeObject(text) as Dictionary<string, object>;
        if (json == null || !Port(json, "port") || !(Value(json, "roots") is object[]))
            throw new ArgumentException("Invalid server configuration.");
        var tailnet = Value(json, "tailscale") as Dictionary<string, object>;
        string login = tailnet == null ? null : Value(tailnet, "login") as string;
        string host = tailnet == null ? null : Value(tailnet, "host") as string;
        if (tailnet == null || !Port(tailnet, "port") || String.IsNullOrWhiteSpace(login) ||
            login == "you@example.invalid" || !Regex.IsMatch(host ?? "", @"\A[a-z0-9-]+\.[a-z0-9-]+\.ts\.net\z", RegexOptions.IgnoreCase))
            throw new ArgumentException("Invalid Tailscale configuration.");
        if (json.ContainsKey("ownerSid") && !String.Equals(Value(json, "ownerSid") as string, owner.Value, StringComparison.Ordinal))
            throw new ArgumentException("Configuration owner does not match the service owner.");
    }

    private static object Value(Dictionary<string, object> json, string key)
    {
        object value;
        return json.TryGetValue(key, out value) ? value : null;
    }

    private static bool Port(Dictionary<string, object> json, string key)
    {
        object value = Value(json, key);
        return value is int && (int)value > 0 && (int)value <= 65535;
    }

    internal static string CanonicalPath(string value)
    {
        if (String.IsNullOrEmpty(value) || !Regex.IsMatch(value, @"\A[A-Za-z]:\\") ||
            value.IndexOfAny(new[] { '"', '/', ':' }, 2) >= 0 || value.IndexOfAny(Path.GetInvalidPathChars()) >= 0 ||
            !Same(value, Path.GetFullPath(value)))
            throw new ArgumentException("Expected a canonical local absolute path.");
        foreach (string component in value.Substring(3).Split('\\'))
            if (component.EndsWith(".", StringComparison.Ordinal) || component.EndsWith(" ", StringComparison.Ordinal))
                throw new ArgumentException("Unexpected Windows path component.");
        return value;
    }

    internal static void RejectReparsePoints(string path)
    {
        for (string current = CanonicalPath(path); current != null; current = Path.GetDirectoryName(current))
            if ((File.GetAttributes(current) & FileAttributes.ReparsePoint) != 0)
                throw new IOException("Unexpected reparse point in service path.");
    }

    internal void ValidateInstallation()
    {
        RequireProtected(new DirectoryInfo(Path.GetDirectoryName(Root)));
        RequireProtected(new DirectoryInfo(Path.GetDirectoryName(Data)));
        ValidateTree(new DirectoryInfo(Root));
        ValidateTree(new DirectoryInfo(Data));
        foreach (string file in new[] { Configuration, Path.Combine(Root, "node.exe"),
            Path.Combine(Root, "PrivateRemoteControlServer.exe"), Path.Combine(Root, "app", "server.mjs"),
            Path.Combine(Root, "app", "PrivateRemoteControlDesktop.exe") })
            RequireProtected(new FileInfo(file));
        if (new FileInfo(Configuration).Length > 1024 * 1024) throw new IOException("Config exceeds size limit.");
        ValidateJson(File.ReadAllText(Configuration), Owner);
    }

    private void ValidateTree(DirectoryInfo directory)
    {
        RequireProtected(directory);
        foreach (FileSystemInfo item in directory.EnumerateFileSystemInfos())
        {
            var child = item as DirectoryInfo;
            if (child == null) RequireProtected(item);
            else ValidateTree(child);
        }
    }

    private void RequireProtected(FileSystemInfo item)
    {
        RejectReparsePoints(item.FullName);
        var directory = item as DirectoryInfo;
        FileSystemSecurity acl = directory == null ? (FileSystemSecurity)((FileInfo)item).GetAccessControl() : directory.GetAccessControl();
        var owner = (SecurityIdentifier)acl.GetOwner(typeof(SecurityIdentifier));
        if (!owner.Equals(SystemSid) && !owner.Equals(AdminSid)) throw new UnauthorizedAccessException("Untrusted service path owner.");
        const int writes = 0x500D0156;
        foreach (FileSystemAccessRule rule in acl.GetAccessRules(true, true, typeof(SecurityIdentifier)))
            if (rule.AccessControlType == AccessControlType.Allow && ((int)rule.FileSystemRights & writes) != 0 &&
                !rule.IdentityReference.Equals(SystemSid) && !rule.IdentityReference.Equals(AdminSid))
                throw new UnauthorizedAccessException("Untrusted service path write permission.");
    }

    private static bool Same(string a, string b) { return String.Equals(a, b, StringComparison.OrdinalIgnoreCase); }
}
