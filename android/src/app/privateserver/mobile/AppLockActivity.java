package app.privateserver.mobile;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.format.DateUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.security.GeneralSecurityException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;

/** Asks for the app's password, pattern or fingerprint, and records new ones. Internal to the app. */
public final class AppLockActivity extends LocalizedActivity {
    /** UNLOCK opens the app. CONFIRM asks again before the lock settings. The rest record something new. */
    enum Mode { UNLOCK, CONFIRM, NEW_PASSWORD, NEW_PATTERN, NEW_FINGERPRINT }

    private static final String MODE = "mode";
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Runnable countdown = this::refresh;
    private Mode mode;
    private TextView status;
    private EditText password;
    private EditText repeated;
    private Button accept;
    private PatternView pattern;
    private String firstPattern;
    private CancellationSignal fingerprint;
    private boolean checking;
    private boolean askedFingerprint;

    static Intent intent(Context context, Mode mode) {
        return new Intent(context, AppLockActivity.class).putExtra(MODE, mode.name());
    }

    @Override boolean isLockScreen() { return true; }

    private boolean asking() { return mode == Mode.UNLOCK || mode == Mode.CONFIRM; }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Design.applyTheme(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        String wanted = getIntent().getStringExtra(MODE);
        mode = wanted == null ? Mode.UNLOCK : Mode.valueOf(wanted);
        // Nothing new may be recorded from behind the lock.
        if (!asking() && AppLock.locked(this)) mode = Mode.UNLOCK;
        build();
    }

    private void build() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER);
        int padding = Design.dp(this, 24);
        content.setPadding(padding, padding, padding, padding);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Design.BG);
        scroll.addView(content);

        TextView title = label(content, 23, Design.INK);
        title.setText(titleText());
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        status = label(content, 16, Design.MUTED);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setText(hintText());

        if (asking() || mode == Mode.NEW_PASSWORD) {
            password = passwordField(content, R.string.app_lock_password);
            if (mode == Mode.NEW_PASSWORD) repeated = passwordField(content, R.string.app_lock_repeat_password);
            accept = button(content, asking() ? R.string.app_lock_open : R.string.save, true, this::acceptPassword);
            (repeated == null ? password : repeated).setOnEditorActionListener((view, action, event) -> {
                acceptPassword();
                return true;
            });
        }
        if (mode == Mode.NEW_PATTERN || asking() && AppLock.has(this, AppLock.Secret.PATTERN)) {
            pattern = new PatternView(this, this::acceptPattern);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-2, -2);
            place.topMargin = Design.dp(this, 16);
            content.addView(pattern, place);
        }
        if (mode == Mode.NEW_FINGERPRINT || asking() && AppLock.fingerprintEnabled(this)) {
            button(content, R.string.app_lock_use_fingerprint, false, this::askFingerprint);
        }
        if (mode != Mode.UNLOCK) button(content, R.string.cancel, false, this::finish);
        setContentView(scroll);
        refresh();
    }

    private int titleText() {
        return switch (mode) {
            case UNLOCK, CONFIRM -> R.string.app_lock_locked;
            case NEW_PASSWORD -> R.string.app_lock_new_password;
            case NEW_PATTERN -> R.string.app_lock_new_pattern;
            case NEW_FINGERPRINT -> R.string.app_lock_fingerprint;
        };
    }

    private String hintText() {
        return switch (mode) {
            case UNLOCK, CONFIRM -> getString(R.string.app_lock_locked_hint);
            case NEW_PASSWORD -> getString(R.string.app_lock_password_rule, AppLock.MIN_PASSWORD);
            case NEW_PATTERN -> getString(R.string.app_lock_pattern_rule, AppLock.MIN_PATTERN);
            case NEW_FINGERPRINT -> getString(R.string.app_lock_fingerprint_hint);
        };
    }

    @Override protected void onResume() {
        super.onResume();
        if (mode == Mode.UNLOCK && !AppLock.locked(this)) { finish(); return; }
        if (!asking() && AppLock.locked(this)) {
            // The app locked itself while this screen was in the background.
            mode = Mode.UNLOCK;
            pattern = null;
            repeated = null;
            build();
        }
        refresh();
        if (askedFingerprint) return;
        askedFingerprint = true;
        if (mode == Mode.NEW_FINGERPRINT || asking() && AppLock.fingerprintEnabled(this)) askFingerprint();
    }

    @Override protected void onStop() {
        askedFingerprint = false;
        super.onStop();
    }

    @Override protected void onPause() {
        ui.removeCallbacks(countdown);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (fingerprint != null) fingerprint.cancel();
        worker.shutdown();
        super.onDestroy();
    }

    /** Back leaves the app. It must never show what is behind the lock. */
    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (mode == Mode.UNLOCK) moveTaskToBack(true);
        else super.onBackPressed();
    }

    private void refresh() {
        ui.removeCallbacks(countdown);
        long wait = asking() ? AppLock.retryDelay(this) : 0;
        boolean ready = wait == 0 && !checking;
        if (accept != null) accept.setEnabled(ready);
        if (pattern != null) { pattern.setEnabled(ready); pattern.invalidate(); }
        if (wait > 0) {
            // Round up, so the screen never says zero while attempts are still refused.
            status.setText(getString(R.string.app_lock_wait, DateUtils.formatElapsedTime((wait + 999) / 1000)));
            ui.postDelayed(countdown, 500);
        }
    }

    private void acceptPassword() {
        String value = password.getText().toString();
        if (asking()) { if (!value.isEmpty()) verify(AppLock.Secret.PASSWORD, value); return; }
        if (value.length() < AppLock.MIN_PASSWORD) status.setText(hintText());
        else if (!value.equals(repeated.getText().toString())) status.setText(R.string.app_lock_no_match);
        else record(AppLock.Secret.PASSWORD, value);
    }

    private void acceptPattern(String value) {
        if (asking()) { verify(AppLock.Secret.PATTERN, value); return; }
        if (firstPattern == null) {
            if (value.length() < AppLock.MIN_PATTERN) { status.setText(hintText()); return; }
            firstPattern = value;
            status.setText(R.string.app_lock_repeat_pattern);
        } else if (firstPattern.equals(value)) {
            record(AppLock.Secret.PATTERN, value);
        } else {
            firstPattern = null;
            status.setText(R.string.app_lock_no_match);
        }
    }

    private interface Task { boolean run() throws GeneralSecurityException; }

    private void verify(AppLock.Secret secret, String value) {
        run(() -> AppLock.check(this, secret, value), R.string.app_lock_wrong);
    }

    private void record(AppLock.Secret secret, String value) {
        run(() -> { AppLock.save(this, secret, value); return true; }, R.string.app_lock_failed);
    }

    private void run(Task task, int refusal) {
        if (checking || worker.isShutdown()) return;
        checking = true;
        refresh();
        worker.execute(() -> {
            boolean accepted = false;
            int message = refusal;
            try { accepted = task.run(); }
            catch (GeneralSecurityException | RuntimeException error) { message = R.string.app_lock_failed; }
            boolean passed = accepted;
            int reason = message;
            ui.post(() -> {
                checking = false;
                if (passed) { succeed(); return; }
                if (password != null) password.setText("");
                status.setText(reason);
                refresh();
            });
        });
    }

    private void succeed() {
        AppLock.unlock();
        setResult(Activity.RESULT_OK);
        finish();
    }

    private void askFingerprint() {
        if (Build.VERSION.SDK_INT < 28 || fingerprint != null) return;
        Cipher cipher;
        try { cipher = AppLock.fingerprintCipher(mode == Mode.NEW_FINGERPRINT); }
        catch (GeneralSecurityException | RuntimeException unavailable) {
            // No fingerprint on the phone, or a new one was added: only the password can turn this on again.
            AppLock.fingerprintEnabled(this, false);
            if (mode == Mode.NEW_FINGERPRINT) {
                Toast.makeText(this, R.string.app_lock_no_fingerprint, Toast.LENGTH_LONG).show();
                finish();
            } else status.setText(R.string.app_lock_fingerprint_changed);
            return;
        }
        fingerprint = new CancellationSignal();
        new BiometricPrompt.Builder(this).setTitle(getString(R.string.app_lock_locked))
            .setNegativeButton(getString(mode == Mode.NEW_FINGERPRINT ? R.string.cancel : R.string.app_lock_other_way),
                getMainExecutor(), (dialog, which) -> fingerprintClosed())
            .build().authenticate(new BiometricPrompt.CryptoObject(cipher), fingerprint, getMainExecutor(),
                new BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                        fingerprint = null;
                        fingerprintAccepted(result);
                    }

                    @Override public void onAuthenticationError(int code, CharSequence message) {
                        fingerprintClosed();
                        if (code != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED &&
                            code != BiometricPrompt.BIOMETRIC_ERROR_CANCELED) status.setText(message);
                    }
                });
    }

    private void fingerprintClosed() {
        fingerprint = null;
        if (mode == Mode.NEW_FINGERPRINT) finish();
    }

    private void fingerprintAccepted(BiometricPrompt.AuthenticationResult result) {
        // The key itself must work: the phone's word alone is not proof.
        try { result.getCryptoObject().getCipher().doFinal(new byte[1]); }
        catch (GeneralSecurityException | RuntimeException refused) {
            status.setText(R.string.app_lock_failed);
            return;
        }
        if (mode == Mode.NEW_FINGERPRINT) AppLock.fingerprintEnabled(this, true);
        AppLock.clearFailures(this);
        succeed();
    }

    private TextView label(LinearLayout parent, int size, int color) {
        TextView view = new TextView(this);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        view.setPadding(0, 0, 0, Design.dp(this, 12));
        parent.addView(view, -1, -2);
        return view;
    }

    private EditText passwordField(LinearLayout parent, int hint) {
        EditText view = new EditText(this);
        view.setHint(hint);
        view.setSingleLine(true);
        view.setTextColor(Design.INK);
        view.setHintTextColor(Design.MUTED);
        view.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        view.setTypeface(Typeface.DEFAULT); // Password fields fall back to a monospace font.
        view.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        view.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        parent.addView(view, -1, Design.dp(this, 53));
        return view;
    }

    private Button button(LinearLayout parent, int title, boolean primary, Runnable action) {
        Button view = new Button(this);
        view.setText(title);
        view.setAllCaps(false);
        view.setTextColor(primary ? Design.DARK : Design.INK);
        Design.button(view, primary ? Design.LIME : Design.RAISED, 18, primary ? 0 : Design.LINE);
        view.setOnClickListener(ignored -> action.run());
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(-1, Design.dp(this, 48));
        place.topMargin = Design.dp(this, 10);
        parent.addView(view, place);
        return view;
    }
}
