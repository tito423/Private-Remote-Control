using System;
using System.Diagnostics;
using System.IO;
using System.Threading;

internal static class ServerServiceChecks
{
    private const string Owner = "S-1-5-21-100-200-300-400";
    private const string GoodConfig = "{\"port\":4872,\"roots\":[],\"tailscale\":{\"port\":10000,\"host\":\"prc.lab.ts.net\",\"login\":\"owner@example.test\"}}";

    internal static int Main(string[] args)
    {
        try
        {
            string fixture = Path.GetFullPath(args[0]);
            string programFiles = Path.Combine(fixture, "Program Files");
            string programData = Path.Combine(fixture, "ProgramData");
            string dataConfig = Path.Combine(programData, "PrivateRemoteControl", "config.local.json");
            string appConfig = Path.Combine(programFiles, "PrivateRemoteControl", "ServerHost", "app", "config.local.json");
            ServerServiceOptions options = ServerServiceOptions.Parse(new[] { dataConfig, Owner }, programFiles, programData);
            Check(options.Configuration == dataConfig && !options.DryRun, "ProgramData configuration");
            Check(ServerServiceOptions.Parse(new[] { "--dry-run", appConfig, Owner }, programFiles, programData).DryRun,
                "installed app configuration in dry-run");
            Denied(() => ServerServiceOptions.Parse(new[] { Path.Combine(fixture, "config.local.json"), Owner }, programFiles, programData));
            Denied(() => ServerServiceOptions.Parse(new[] { dataConfig }, programFiles, programData));
            Denied(() => ServerServiceOptions.Parse(new[] { dataConfig, "S-1-5-18" }, programFiles, programData));
            foreach (string invalid in new[] { @"C:relative", @"C:\test\..\file", @"C:\test\file:stream", @"C:\test.\file", @"\\server\share\file" })
                Denied(() => ServerServiceOptions.CanonicalPath(invalid));
            ServerServiceOptions.RejectReparsePoints(fixture);
            try
            {
                ServerServiceOptions.RejectReparsePoints(Path.Combine(fixture, "junction"));
                throw new InvalidOperationException("A directory junction was accepted.");
            }
            catch (IOException) { }
            Console.WriteLine("PASS: argument validation, both config roots, unsafe paths and real reparse point.");

            ServerServiceOptions.ValidateJson(GoodConfig, options.Owner);
            Denied(() => ServerServiceOptions.ValidateJson(GoodConfig.Replace("4872", "0"), options.Owner));
            Denied(() => ServerServiceOptions.ValidateJson(GoodConfig.Replace("prc.lab.ts.net", "other.example.com"), options.Owner));
            Denied(() => ServerServiceOptions.ValidateJson(GoodConfig.Insert(1, "\"ownerSid\":\"S-1-5-21-100-200-300-999\","), options.Owner));
            int previous = 0;
            foreach (int expected in new[] { 1000, 2000, 4000, 8000, 16000, 30000, 30000 })
            {
                previous = ServerServiceOptions.NextDelay(previous, TimeSpan.FromSeconds(1));
                Check(previous == expected, "backoff ceiling");
            }
            Check(ServerServiceOptions.NextDelay(previous, TimeSpan.FromMinutes(5)) == 1000, "healthy reset");
            Console.WriteLine("PASS: config checks, exponential backoff, cap and five-minute reset.");

            TestNodeProcess(options, args[1]);
            Console.WriteLine("PASS: real Node direct launch, private stdin EOF and job closing kills its live descendant.");
            return 0;
        }
        catch (Exception error)
        {
            Console.Error.WriteLine(error);
            return 1;
        }
    }

    private static void TestNodeProcess(ServerServiceOptions options, string node)
    {
        string app = Path.Combine(options.Root, "app");
        Directory.CreateDirectory(app);
        File.Copy(node, Path.Combine(options.Root, "node.exe"));
        string pid = Path.Combine(app, "child.pid"), closed = Path.Combine(app, "closed");
        File.WriteAllText(Path.Combine(app, "server.mjs"),
            "import fs from 'node:fs'; import { spawn } from 'node:child_process';\n" +
            "if (process.argv[2] !== '--service' || process.argv.length !== 4 || process.env.NODE_OPTIONS) process.exit(3);\n" +
            "const child = spawn(process.execPath, ['-e', 'setInterval(() => {}, 60000)'], { windowsHide: true, stdio: 'ignore' });\n" +
            "fs.writeFileSync('child.pid', String(child.pid));\n" +
            "process.stdin.on('end', () => { fs.writeFileSync('closed', 'yes'); process.exit(0); }); process.stdin.resume();\n");
        Process child = null;
        try
        {
            using (var parent = ServerNodeProcess.Start(options, "test-front", "test-back"))
            {
                child = ReadDescendant(parent, pid);
                Check(!child.HasExited, "child is running inside the job");
                parent.RequestStop();
                Check(parent.WaitOne(4000) && parent.ExitCode == 0 && File.Exists(closed), "stdin EOF shutdown");
            }
            Check(child.WaitForExit(4000), "job killed the remaining descendant");
        }
        finally { if (child != null) child.Dispose(); }

        string secondPid = pid + ".second";
        File.WriteAllText(Path.Combine(app, "server.mjs"),
            "import fs from 'node:fs'; import { spawn } from 'node:child_process';\n" +
            "const child = spawn(process.execPath, ['-e', 'setInterval(() => {}, 60000)'], { windowsHide: true, stdio: 'ignore' });\n" +
            "fs.writeFileSync('child.pid.second', String(child.pid)); setInterval(() => {}, 60000);\n");
        using (var parent = ServerNodeProcess.Start(options, "test-front", "test-back"))
        using (var descendant = ReadDescendant(parent, secondPid))
        {
            Check(!descendant.HasExited && !parent.WaitOne(0), "parent and descendant are alive before forced cleanup");
            // This fixture ignores stdin. Closing a job must terminate both processes without help from Node.
            parent.RequestStop();
            Check(!parent.WaitOne(100), "fixture ignores graceful shutdown");
            parent.Dispose();
            Check(descendant.WaitForExit(4000), "job killed a live process tree");
        }
    }

    private static Process ReadDescendant(ServerNodeProcess parent, string filename)
    {
        var wait = Stopwatch.StartNew();
        while (!parent.WaitOne(20) && wait.ElapsedMilliseconds < 5000)
        {
            if (File.Exists(filename))
            {
                int pid;
                if (Int32.TryParse(File.ReadAllText(filename), out pid)) return Process.GetProcessById(pid);
            }
        }
        throw new InvalidOperationException("Node did not publish its child PID.");
    }

    private static void Denied(Action operation)
    {
        try { operation(); }
        catch (ArgumentException) { return; }
        throw new InvalidOperationException("An invalid input was accepted.");
    }

    private static void Check(bool value, string description)
    {
        if (!value) throw new InvalidOperationException("Check failed: " + description);
    }
}
