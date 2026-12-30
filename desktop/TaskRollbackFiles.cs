using System;
using System.IO;
using System.Security.AccessControl;
using System.Security.Principal;
using System.Text;

internal sealed class TaskRollbackFiles
{
    private static readonly SecurityIdentifier SystemSid = new SecurityIdentifier(WellKnownSidType.LocalSystemSid, null);
    private static readonly SecurityIdentifier Administrators = new SecurityIdentifier(WellKnownSidType.BuiltinAdministratorsSid, null);
    private static readonly UTF8Encoding Utf8 = new UTF8Encoding(false, true);
    private readonly string directory;

    internal TaskRollbackFiles(string programData)
    {
        directory = Path.Combine(programData, "Private Remote Control", "rollback");
    }

    internal string PlanPath(string id) { return IdPath(id, ".json"); }

    private string IdPath(string id, string suffix)
    {
        if (!TaskRules.IsRollbackId(id)) throw TaskRollbackPlan.Invalid();
        return Path.Combine(directory, id + suffix);
    }

    internal void Write(TaskRollbackPlan plan)
    {
        string path = PlanPath(plan.rollbackId);
        byte[] data = Utf8.GetBytes(plan.Serialize());
        if (data.Length > TaskRollbackPlan.MaxBytes) throw TaskRollbackPlan.Invalid();
        CheckDirectory(true);
        bool created = false;
        try
        {
            using (var stream = Create(path))
            {
                created = true;
                stream.Write(data, 0, data.Length);
                stream.Flush(true);
            }
        }
        catch
        {
            if (created) File.Delete(path);
            throw;
        }
    }

    internal FileStream Open(string id)
    {
        string path = PlanPath(id);
        CheckDirectory(false);
        RejectReparsePoints(path);
        // Denying shared reads lets the runner and keep claim the plan exclusively.
        // Sharing deletion lets the holder remove the plan before giving up its claim.
        var stream = new FileStream(path, FileMode.Open, FileAccess.Read, FileShare.Delete);
        try
        {
            Verify(stream.GetAccessControl(), false);
            return stream;
        }
        catch
        {
            stream.Dispose();
            throw;
        }
    }

    internal static string Read(FileStream stream)
    {
        if (stream.Length == 0 || stream.Length > TaskRollbackPlan.MaxBytes) throw TaskRollbackPlan.Invalid();
        var data = new byte[(int)stream.Length];
        int count = 0;
        while (count < data.Length)
        {
            int read = stream.Read(data, count, data.Length - count);
            if (read == 0) throw TaskRollbackPlan.Invalid();
            count += read;
        }
        try { return Utf8.GetString(data); }
        catch (DecoderFallbackException) { throw TaskRollbackPlan.Invalid(); }
    }

    // The marker is created atomically while holding the plan. A crashed or interrupted
    // handoff is never repeated. An explicit return can claim it before a handoff starts.
    internal bool ClaimHandoff(string id)
    {
        string path = IdPath(id, ".claimed");
        try
        {
            using (var marker = Create(path)) marker.Flush(true);
            return true;
        }
        catch (IOException error)
        {
            int code = error.HResult & 0xffff;
            if (code == 80 || code == 183) return false; // ERROR_FILE_EXISTS or ERROR_ALREADY_EXISTS.
            throw;
        }
    }

    internal void Delete(string id)
    {
        // Remove executable input first so a concurrent scheduler launch cannot use it.
        File.Delete(PlanPath(id));
        File.Delete(IdPath(id, ".claimed"));
    }

    private static FileStream Create(string path)
    {
        return new FileStream(path, FileMode.CreateNew, FileSystemRights.Write, FileShare.None,
            4096, FileOptions.None, (FileSecurity)Security(false));
    }

    private void CheckDirectory(bool create)
    {
        string parent = Path.GetDirectoryName(directory);
        RejectReparsePoints(Path.GetDirectoryName(parent));
        foreach (string path in new[] { parent, directory })
        {
            if (create) Directory.CreateDirectory(path, (DirectorySecurity)Security(true));
            RejectReparsePoints(path);
            Verify(Directory.GetAccessControl(path), true);
        }
    }

    internal static void RejectReparsePoints(string path)
    {
        for (string current = path; current != null; current = Path.GetDirectoryName(current))
            if ((File.GetAttributes(current) & FileAttributes.ReparsePoint) != 0)
                throw new UnauthorizedAccessException("Rollback paths may not contain reparse points.");
    }

    // Use the same descriptor abstraction for both kinds of filesystem object. Windows
    // receives it at creation time, so the path is never published with an inherited ACL.
    internal static FileSystemSecurity Security(bool folder)
    {
        FileSystemSecurity acl = folder ? (FileSystemSecurity)new DirectorySecurity() : new FileSecurity();
        acl.SetOwner(Administrators);
        acl.SetAccessRuleProtection(true, false);
        var inheritance = folder ? InheritanceFlags.ContainerInherit | InheritanceFlags.ObjectInherit : InheritanceFlags.None;
        foreach (var sid in new[] { SystemSid, Administrators })
            acl.AddAccessRule(new FileSystemAccessRule(sid, FileSystemRights.FullControl,
                inheritance, PropagationFlags.None, AccessControlType.Allow));
        return acl;
    }

    internal static void Verify(FileSystemSecurity acl, bool folder)
    {
        var owner = acl.GetOwner(typeof(SecurityIdentifier));
        var rules = acl.GetAccessRules(true, true, typeof(SecurityIdentifier));
        var inheritance = folder ? InheritanceFlags.ContainerInherit | InheritanceFlags.ObjectInherit : InheritanceFlags.None;
        bool system = false, admins = false;
        if (acl.AreAccessRulesProtected && (SystemSid.Equals(owner) || Administrators.Equals(owner)))
        {
            foreach (FileSystemAccessRule rule in rules)
            {
                if (rule.IsInherited || rule.AccessControlType != AccessControlType.Allow ||
                    rule.FileSystemRights != FileSystemRights.FullControl || rule.InheritanceFlags != inheritance ||
                    rule.PropagationFlags != PropagationFlags.None) break;
                if (SystemSid.Equals(rule.IdentityReference)) system = true;
                if (Administrators.Equals(rule.IdentityReference)) admins = true;
            }
            if (rules.Count == 2 && system && admins) return;
        }
        throw new UnauthorizedAccessException("Unexpected rollback path permissions.");
    }
}
