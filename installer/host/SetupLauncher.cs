// "Private Remote Control Setup.exe" / "... Uninstall.exe": the same job as Setup.cmd /
// Uninstall.cmd, with the app's name and icon. Runs the script next to it in this console
// as the current user (asInvoker); the script itself asks for administrator approval.
using System;
using System.Diagnostics;
using System.IO;
using System.Reflection;

[assembly: AssemblyTitle(LauncherInfo.Title)]
[assembly: AssemblyProduct("Private Remote Control")]
[assembly: AssemblyVersion("1.0.0.0")]

static class SetupLauncher
{
    static int Main(string[] args)
    {
        string folder = AppDomain.CurrentDomain.BaseDirectory;
        string script = Path.Combine(folder, LauncherInfo.Script);
        int code = 1;
        Console.Title = LauncherInfo.Title;
        if (!File.Exists(script)) Console.Error.WriteLine("Extract the entire installer ZIP first. Missing: " + LauncherInfo.Script);
        else
        {
            string line = "-NoProfile -ExecutionPolicy Bypass -File \"" + script + "\"";
            foreach (string arg in args) line += " \"" + arg.Replace("\"", "\\\"") + "\"";
            var start = new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, @"WindowsPowerShell\v1.0\powershell.exe"), line)
            { UseShellExecute = false, WorkingDirectory = folder };
            using (Process process = Process.Start(start)) { process.WaitForExit(); code = process.ExitCode; }
        }
        if (!Console.IsInputRedirected) { Console.WriteLine(); Console.Write("Press any key to close . . . "); Console.ReadKey(true); }
        return code;
    }
}
