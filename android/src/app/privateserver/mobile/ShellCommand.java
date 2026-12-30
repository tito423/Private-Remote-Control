package app.privateserver.mobile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * What the laptop runs to open a shell window, optionally with the owner's commands in it.
 * PowerShell gets the commands encoded, so quotes, Arabic text and several lines arrive intact
 * and the window stays open to show the result.
 */
final class ShellCommand {
    enum Shell { POWERSHELL, TERMINAL, CMD }

    /** The laptop's limit for launch arguments (tasks.mjs, TaskOwner.Start). */
    static final int MAX_ARGUMENTS = 2048;

    final String command, arguments;

    private ShellCommand(String command, String arguments) {
        this.command = command;
        this.arguments = arguments;
    }

    /** Null when the commands are too long to pass on a Windows command line. */
    static ShellCommand of(Shell shell, String text) {
        String script = text == null ? "" : text.trim();
        String powershell = script.isEmpty() ? "-NoExit"
            : "-NoExit -EncodedCommand " + Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        ShellCommand result;
        switch (shell) {
            case TERMINAL:
                // Windows Terminal opens its default profile when given nothing to run.
                result = new ShellCommand("wt.exe", script.isEmpty() ? "" : "powershell.exe " + powershell);
                break;
            case CMD:
                result = new ShellCommand("cmd.exe", script.isEmpty() ? "" : "/k " + script.replaceAll("\\s*\\R\\s*", " & "));
                break;
            default:
                result = new ShellCommand("powershell.exe", powershell);
                break;
        }
        return result.arguments.length() > MAX_ARGUMENTS ? null : result;
    }
}
