package app.privateserver.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.text.InputType;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * Laptop shells and open windows, driven from the control screen: open PowerShell, Windows
 * Terminal or CMD (as the owner or as administrator) with commands to run, and switch, minimize,
 * maximize, restore or close the laptop's open windows.
 */
final class LaptopTools {
    /** Sends one key with modifiers into the live session (Shift=1, Ctrl=2, Alt=4, Win=8). */
    interface Keys { void press(int key, int mods); }

    private static final String PREFS = "laptop-tools";
    private static final int KEY_TAB = 9, KEY_D = 68, MOD_ALT = 4, MOD_WIN = 8;

    private final Activity activity;
    private final Remote remote;
    private final Executor network;
    private final Handler ui;
    private final Keys keys;

    LaptopTools(Activity activity, Remote remote, Executor network, Handler ui, Keys keys) {
        this.activity = activity;
        this.remote = remote;
        this.network = network;
        this.ui = ui;
        this.keys = keys;
    }

    // ==================== Shells ====================

    void showTerminal() {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Activity.MODE_PRIVATE);
        int pad = dp(18);
        LinearLayout form = new LinearLayout(activity);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(pad, dp(8), pad, 0);

        RadioGroup shells = new RadioGroup(activity);
        ShellCommand.Shell[] choices = ShellCommand.Shell.values();
        int[] labels = { R.string.shell_powershell, R.string.shell_terminal, R.string.shell_cmd };
        int saved = Math.max(0, Math.min(choices.length - 1, prefs.getInt("shell", 0)));
        for (int i = 0; i < choices.length; i++) {
            RadioButton option = new RadioButton(activity);
            option.setId(View.generateViewId());
            option.setText(labels[i]);
            option.setTag(choices[i]);
            shells.addView(option);
            if (i == saved) shells.check(option.getId());
        }
        form.addView(shells);

        CheckBox admin = new CheckBox(activity);
        admin.setText(R.string.shell_run_as_admin);
        admin.setChecked(prefs.getBoolean("admin", false));
        form.addView(admin);

        EditText script = new EditText(activity);
        script.setHint(R.string.shell_commands_hint);
        script.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        script.setMinLines(3);
        script.setMaxLines(8);
        script.setTypeface(Typeface.MONOSPACE);
        script.setTextDirection(View.TEXT_DIRECTION_LTR); // commands read left to right
        form.addView(script);

        new AlertDialog.Builder(activity)
            .setTitle(R.string.laptop_terminal_title)
            .setView(form)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.shell_run, (dialog, which) -> {
                View picked = shells.findViewById(shells.getCheckedRadioButtonId());
                ShellCommand.Shell shell = picked == null ? ShellCommand.Shell.POWERSHELL : (ShellCommand.Shell) picked.getTag();
                prefs.edit().putInt("shell", shell.ordinal()).putBoolean("admin", admin.isChecked()).apply();
                launch(shell, script.getText().toString(), admin.isChecked());
            })
            .show();
    }

    private void launch(ShellCommand.Shell shell, String text, boolean admin) {
        ShellCommand command = ShellCommand.of(shell, text);
        if (command == null) {
            toast(activity.getString(R.string.shell_commands_too_long));
            return;
        }
        // Administrator waits for the Windows approval prompt, which the phone can answer too.
        toast(activity.getString(admin ? R.string.shell_waiting_for_admin : R.string.shell_opening));
        network.execute(() -> {
            try {
                new TasksApi(remote).startTask(command.command, command.arguments, admin);
                ui.post(() -> toast(activity.getString(R.string.shell_opened)));
            } catch (Exception error) {
                ui.post(() -> toast(Remote.explain(activity, error)));
            }
        });
    }

    // ==================== Open windows ====================

    void showWindows() {
        network.execute(() -> {
            try {
                List<TasksApi.OpenWindow> windows = new TasksApi(remote).getWindows();
                ui.post(() -> { if (!activity.isFinishing()) showWindowList(windows); });
            } catch (Exception error) {
                ui.post(() -> toast(Remote.explain(activity, error)));
            }
        });
    }

    private void showWindowList(List<TasksApi.OpenWindow> windows) {
        String[] rows = new String[windows.size()];
        for (int i = 0; i < rows.length; i++) rows[i] = describe(windows.get(i));
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
            .setTitle(R.string.laptop_windows_title)
            .setPositiveButton(R.string.windows_alt_tab, (dialog, which) -> keys.press(KEY_TAB, MOD_ALT))
            .setNeutralButton(R.string.windows_show_desktop, (dialog, which) -> keys.press(KEY_D, MOD_WIN))
            .setNegativeButton(R.string.close, null);
        if (rows.length == 0) builder.setMessage(R.string.laptop_windows_empty);
        else builder.setItems(rows, (dialog, index) -> change(windows.get(index), TasksApi.WINDOW_FOCUS, false));
        AlertDialog dialog = builder.show();
        if (dialog.getListView() != null) {
            dialog.getListView().setOnItemLongClickListener((parent, view, index, id) -> {
                dialog.dismiss();
                windowOptions(windows.get(index));
                return true;
            });
        }
    }

    private String describe(TasksApi.OpenWindow window) {
        String title = window.title.isEmpty() ? window.process : window.title;
        StringBuilder row = new StringBuilder(window.foreground ? "● " : "○ ").append(title);
        if (!window.process.isEmpty() && !window.process.equalsIgnoreCase(title)) row.append(" — ").append(window.process);
        if (TasksApi.WINDOW_MINIMIZED.equals(window.state)) row.append(" · ").append(activity.getString(R.string.window_state_minimized));
        else if (TasksApi.WINDOW_MAXIMIZED.equals(window.state)) row.append(" · ").append(activity.getString(R.string.window_state_maximized));
        return row.toString();
    }

    private void windowOptions(TasksApi.OpenWindow window) {
        String[] actions = { TasksApi.WINDOW_FOCUS, TasksApi.WINDOW_MINIMIZE, TasksApi.WINDOW_MAXIMIZE,
            TasksApi.WINDOW_RESTORE, TasksApi.WINDOW_CLOSE };
        String[] labels = { activity.getString(R.string.window_focus), activity.getString(R.string.window_minimize),
            activity.getString(R.string.window_maximize), activity.getString(R.string.window_restore),
            activity.getString(R.string.window_close) };
        new AlertDialog.Builder(activity)
            .setTitle(window.title.isEmpty() ? window.process : window.title)
            .setItems(labels, (dialog, index) -> {
                if (TasksApi.WINDOW_CLOSE.equals(actions[index])) confirmClose(window);
                else change(window, actions[index], !TasksApi.WINDOW_FOCUS.equals(actions[index]));
            })
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    private void confirmClose(TasksApi.OpenWindow window) {
        new AlertDialog.Builder(activity)
            .setTitle(R.string.window_close_confirm_title)
            .setMessage(window.title.isEmpty() ? window.process : window.title)
            .setPositiveButton(R.string.window_close, (dialog, which) -> change(window, TasksApi.WINDOW_CLOSE, true))
            .setNegativeButton(R.string.cancel, null)
            .show();
    }

    /** Applies an action; reopens the list after actions that leave the owner choosing again. */
    private void change(TasksApi.OpenWindow window, String action, boolean reopen) {
        network.execute(() -> {
            try {
                new TasksApi(remote).changeWindow(window.id, action);
                ui.post(() -> { if (reopen && !activity.isFinishing()) showWindows(); });
            } catch (Exception error) {
                ui.post(() -> toast(Remote.explain(activity, error)));
            }
        });
    }

    private void toast(String text) { Toast.makeText(activity, text, Toast.LENGTH_SHORT).show(); }

    private int dp(int value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }
}
