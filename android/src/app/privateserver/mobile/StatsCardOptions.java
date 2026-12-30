package app.privateserver.mobile;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.Locale;
import static app.privateserver.mobile.StreamStats.*;

/** In-session and app-settings dialog for customizing the stream stats card live. */
final class StatsCardOptions {
    private StatsCardOptions() {}

    static int modeLabel(Mode mode) {
        return switch (mode) {
            case OFF -> R.string.stats_mode_off;
            case AUTO -> R.string.stats_mode_auto;
            case ALWAYS -> R.string.stats_mode_always;
        };
    }

    static AlertDialog show(Context context, boolean showConnectionOption, Runnable onChanged) {
        int bg = Design.SURFACE;
        int raised = Design.RAISED;
        int line = Design.LINE;
        int ink = Design.INK;
        int muted = Design.MUTED;
        int accent = Design.light ? Color.rgb(58, 110, 22) : Design.LIME;
        int accentText = Design.light ? Color.WHITE : Design.DARK;
        int dir = context.getResources().getConfiguration().getLayoutDirection();

        Runnable notifyChange = onChanged != null ? onChanged : () -> {};

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(dir);
        int padH = dp(context, 16), padV = dp(context, 8);
        root.setPadding(padH, padV, padH, padV);

        // --- Show mode (Off / Always / Auto) ---
        addSectionTitle(context, root, R.string.stats_mode_label, ink);
        LinearLayout modeRow = row(context, dir);
        TextView[] modeButtons = new TextView[3];
        Mode[] modes = { Mode.OFF, Mode.ALWAYS, Mode.AUTO };
        for (int i = 0; i < modes.length; i++) {
            final Mode choice = modes[i];
            TextView btn = choiceButton(context, context.getString(modeLabel(choice)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(context, 42), 1f);
            if (i > 0) lp.setMarginStart(dp(context, 6));
            btn.setOnClickListener(v -> {
                AppSettings.statsMode(choice);
                updateSelected(context, modeButtons, modes, choice, raised, line, ink, accent, accentText);
                notifyChange.run();
            });
            modeButtons[i] = btn;
            modeRow.addView(btn, lp);
        }
        root.addView(modeRow);
        TextView autoHint = note(context, context.getString(R.string.stats_auto_hint), muted);
        root.addView(autoHint);

        // --- Position (4 physical corners) ---
        addSectionTitle(context, root, R.string.stats_corner_label, ink);
        LinearLayout cornerGrid = new LinearLayout(context);
        cornerGrid.setOrientation(LinearLayout.VERTICAL);
        // Keep physical left/right matching the screen regardless of RTL locale.
        cornerGrid.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        Corner[] corners = { Corner.TOP_LEFT, Corner.TOP_RIGHT, Corner.BOTTOM_LEFT, Corner.BOTTOM_RIGHT };
        int[] cornerLabels = {
            R.string.stats_corner_top_left, R.string.stats_corner_top_right,
            R.string.stats_corner_bottom_left, R.string.stats_corner_bottom_right
        };
        TextView[] cornerButtons = new TextView[4];
        for (int r = 0; r < 2; r++) {
            LinearLayout cornerRow = row(context, View.LAYOUT_DIRECTION_LTR);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
            if (r > 0) rowLp.topMargin = dp(context, 6);
            for (int c = 0; c < 2; c++) {
                int idx = r * 2 + c;
                final Corner choice = corners[idx];
                TextView btn = choiceButton(context, context.getString(cornerLabels[idx]));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(context, 40), 1f);
                if (c > 0) lp.leftMargin = dp(context, 6);
                btn.setOnClickListener(v -> {
                    AppSettings.statsCorner(choice);
                    updateSelected(context, cornerButtons, corners, choice, raised, line, ink, accent, accentText);
                    notifyChange.run();
                });
                cornerButtons[idx] = btn;
                cornerRow.addView(btn, lp);
            }
            cornerGrid.addView(cornerRow, rowLp);
        }
        root.addView(cornerGrid);
        root.addView(note(context, context.getString(R.string.stats_drag_hint), muted));

        // --- Visible items ---
        addSectionTitle(context, root, R.string.stats_items_label, ink);
        Options initial = AppSettings.streamStats();
        Item[] items = showConnectionOption
            ? new Item[] { Item.FPS, Item.LATENCY, Item.BITRATE, Item.QUALITY, Item.CONNECTION, Item.SKIPPED }
            : new Item[] { Item.FPS, Item.LATENCY, Item.BITRATE, Item.QUALITY, Item.SKIPPED };
        for (Item item : items) {
            CheckBox box = new CheckBox(context);
            box.setText(itemLabel(item));
            box.setTextColor(ink);
            box.setTextSize(14);
            box.setMinHeight(dp(context, 40));
            box.setChecked(initial.includes(item));
            box.setLayoutDirection(dir);
            box.setTextDirection(View.TEXT_DIRECTION_LOCALE);
            box.setOnCheckedChangeListener((button, checked) -> {
                AppSettings.statsItem(item, checked);
                notifyChange.run();
            });
            root.addView(box);
        }

        // --- Style (Compact / Detailed) ---
        addSectionTitle(context, root, R.string.stats_style_label, ink);
        LinearLayout styleRow = row(context, dir);
        Style[] styles = { Style.COMPACT, Style.DETAILED };
        int[] styleLabels = { R.string.stats_style_compact, R.string.stats_style_detailed };
        TextView[] styleButtons = new TextView[2];
        for (int i = 0; i < styles.length; i++) {
            final Style choice = styles[i];
            TextView btn = choiceButton(context, context.getString(styleLabels[i]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(context, 40), 1f);
            if (i > 0) lp.setMarginStart(dp(context, 6));
            btn.setOnClickListener(v -> {
                AppSettings.statsStyle(choice);
                updateSelected(context, styleButtons, styles, choice, raised, line, ink, accent, accentText);
                notifyChange.run();
            });
            styleButtons[i] = btn;
            styleRow.addView(btn, lp);
        }
        root.addView(styleRow);

        // --- Size (Small / Normal / Large) ---
        addSectionTitle(context, root, R.string.stats_size_label, ink);
        LinearLayout sizeRow = row(context, dir);
        Size[] sizes = { Size.SMALL, Size.NORMAL, Size.LARGE };
        int[] sizeLabels = { R.string.stats_size_small, R.string.stats_size_normal, R.string.stats_size_large };
        TextView[] sizeButtons = new TextView[3];
        for (int i = 0; i < sizes.length; i++) {
            final Size choice = sizes[i];
            TextView btn = choiceButton(context, context.getString(sizeLabels[i]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(context, 40), 1f);
            if (i > 0) lp.setMarginStart(dp(context, 6));
            btn.setOnClickListener(v -> {
                AppSettings.statsSize(choice);
                updateSelected(context, sizeButtons, sizes, choice, raised, line, ink, accent, accentText);
                notifyChange.run();
            });
            sizeButtons[i] = btn;
            sizeRow.addView(btn, lp);
        }
        root.addView(sizeRow);

        // --- Opacity (40–100%) ---
        LinearLayout opacityHeader = row(context, dir);
        LinearLayout.LayoutParams opacityHeaderLp = new LinearLayout.LayoutParams(-1, -2);
        opacityHeaderLp.topMargin = dp(context, 14);
        opacityHeaderLp.bottomMargin = dp(context, 4);
        TextView opacityTitle = new TextView(context);
        opacityTitle.setText(R.string.stats_opacity_label);
        opacityTitle.setTextColor(ink);
        opacityTitle.setTextSize(14);
        opacityTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        opacityHeader.addView(opacityTitle, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView opacityValue = new TextView(context);
        opacityValue.setTextColor(muted);
        opacityValue.setTextSize(13);
        opacityValue.setTextDirection(View.TEXT_DIRECTION_LTR);
        opacityValue.setText(String.format(Locale.US, "%d%%", initial.opacity()));
        opacityHeader.addView(opacityValue, new LinearLayout.LayoutParams(-2, -2));
        root.addView(opacityHeader, opacityHeaderLp);

        SeekBar slider = new SeekBar(context);
        slider.setMax(MAX_OPACITY - MIN_OPACITY);
        slider.setProgress(Math.max(0, Math.min(MAX_OPACITY - MIN_OPACITY, initial.opacity() - MIN_OPACITY)));
        slider.setContentDescription(context.getString(R.string.stats_opacity_label));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int value = MIN_OPACITY + progress;
                opacityValue.setText(String.format(Locale.US, "%d%%", value));
                if (fromUser) {
                    AppSettings.statsOpacity(value);
                    notifyChange.run();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        root.addView(slider, new LinearLayout.LayoutParams(-1, dp(context, 42)));

        updateSelected(context, modeButtons, modes, initial.mode(), raised, line, ink, accent, accentText);
        updateSelected(context, cornerButtons, corners, initial.corner(), raised, line, ink, accent, accentText);
        updateSelected(context, styleButtons, styles, initial.style(), raised, line, ink, accent, accentText);
        updateSelected(context, sizeButtons, sizes, initial.size(), raised, line, ink, accent, accentText);

        ScrollView scroll = new ScrollView(context);
        scroll.addView(root);
        AlertDialog dialog = new AlertDialog.Builder(context)
            .setTitle(R.string.stats_card_title)
            .setView(scroll)
            .setPositiveButton(R.string.done, null)
            .create();
        dialog.show();
        styleDialog(context, dialog, bg, line, ink, accent, dir);
        return dialog;
    }

    private static int itemLabel(Item item) {
        return switch (item) {
            case FPS -> R.string.stats_fps;
            case LATENCY -> R.string.stats_latency;
            case BITRATE -> R.string.stats_bitrate;
            case QUALITY -> R.string.stats_quality;
            case CONNECTION -> R.string.stats_connection;
            case SKIPPED -> R.string.stats_skipped;
        };
    }

    private static void addSectionTitle(Context context, LinearLayout parent, int textId, int color) {
        TextView title = new TextView(context);
        title.setText(textId);
        title.setTextColor(color);
        title.setTextSize(14);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(context, 12);
        lp.bottomMargin = dp(context, 6);
        parent.addView(title, lp);
    }

    private static TextView note(Context context, String text, int color) {
        TextView view = new TextView(context);
        view.setText(text);
        view.setTextColor(color);
        view.setTextSize(12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(context, 4);
        view.setLayoutParams(lp);
        return view;
    }

    private static LinearLayout row(Context context, int dir) {
        LinearLayout view = new LinearLayout(context);
        view.setOrientation(LinearLayout.HORIZONTAL);
        view.setLayoutDirection(dir);
        return view;
    }

    private static TextView choiceButton(Context context, String label) {
        TextView view = new TextView(context);
        view.setText(label);
        view.setTextSize(13);
        view.setGravity(Gravity.CENTER);
        view.setMaxLines(1);
        view.setPadding(dp(context, 8), 0, dp(context, 8), 0);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private static <T> void updateSelected(Context context, TextView[] buttons, T[] values, T selected,
            int raised, int line, int ink, int accent, int accentText) {
        for (int i = 0; i < buttons.length; i++) {
            boolean active = values[i] == selected;
            GradientDrawable bg = Design.shape(context, active ? accent : raised, 10, active ? accent : line);
            buttons[i].setBackground(bg);
            buttons[i].setTextColor(active ? accentText : ink);
            buttons[i].setTypeface(null, active ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            buttons[i].setSelected(active);
        }
    }

    private static void styleDialog(Context context, AlertDialog dialog, int bg, int line, int ink, int accent, int dir) {
        Window window = dialog.getWindow();
        if (window != null) {
            window.getDecorView().setLayoutDirection(dir);
            window.setBackgroundDrawable(Design.shape(context, bg, 20, line));
        }
        int titleId = context.getResources().getIdentifier("alertTitle", "id", "android");
        TextView title = titleId == 0 ? null : dialog.findViewById(titleId);
        if (title != null) title.setTextColor(ink);
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (ok != null) ok.setTextColor(accent);
    }

    private static int dp(Context context, int value) {
        return Design.dp(context, value);
    }
}
