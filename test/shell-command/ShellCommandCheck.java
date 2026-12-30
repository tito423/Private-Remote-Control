package app.privateserver.mobile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

public final class ShellCommandCheck {
    public static void main(String[] args) {
        ShellCommand open = ShellCommand.of(ShellCommand.Shell.POWERSHELL, "  ");
        same(open.command, "powershell.exe");
        same(open.arguments, "-NoExit");

        String script = "Get-Process | Sort-Object CPU -Descending\n\"تجربة\" | Out-Host";
        ShellCommand run = ShellCommand.of(ShellCommand.Shell.POWERSHELL, script);
        String prefix = "-NoExit -EncodedCommand ";
        if (!run.arguments.startsWith(prefix)) throw new AssertionError(run.arguments);
        String decoded = new String(Base64.getDecoder().decode(run.arguments.substring(prefix.length())), StandardCharsets.UTF_16LE);
        same(decoded, script);
        if (run.arguments.contains("\n") || run.arguments.contains(";")) throw new AssertionError("unsafe characters");

        same(ShellCommand.of(ShellCommand.Shell.TERMINAL, "").command, "wt.exe");
        same(ShellCommand.of(ShellCommand.Shell.TERMINAL, "").arguments, "");
        same(ShellCommand.of(ShellCommand.Shell.TERMINAL, "dir").arguments,
            "powershell.exe " + ShellCommand.of(ShellCommand.Shell.POWERSHELL, "dir").arguments);
        same(ShellCommand.of(ShellCommand.Shell.CMD, "cd \\\r\n  dir").arguments, "/k cd \\ & dir");

        StringBuilder longScript = new StringBuilder();
        while (longScript.length() < 800) longScript.append("Write-Output 1\n");
        if (ShellCommand.of(ShellCommand.Shell.POWERSHELL, longScript.toString()) != null)
            throw new AssertionError("too long accepted");
    }

    private static void same(String actual, String expected) {
        if (!actual.equals(expected)) throw new AssertionError(actual + " != " + expected);
    }
}
