package app.privateserver.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * The app's own lock: a password, and optionally a pattern and a fingerprint. Any one of them opens the app.
 * Secrets are never stored. Each is stretched, then sealed with a key that cannot leave this phone.
 */
final class AppLock {
    enum Secret { PASSWORD, PATTERN }

    static final int MIN_PASSWORD = 6, MIN_PATTERN = 5;
    /** Long enough for a file picker or a quick look at another app. */
    private static final long GRACE_MS = 60_000;
    private static final int FREE_ATTEMPTS = 5, MAX_DOUBLINGS = 7;
    private static final long FIRST_DELAY_MS = 30_000;
    private static final int STRETCH_ROUNDS = 150_000, SALT_BYTES = 16, HASH_BITS = 256;
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String SEAL_KEY = "private-server-app-lock", FINGERPRINT_KEY = "private-server-app-lock-fingerprint";
    private static final String PREFS = "app-lock", FINGERPRINT = "fingerprint";
    private static final String FAILURES = "failures", RETRY_AT = "retry-at", RETRY_BOOT = "retry-boot";

    // Main thread only. A new process always starts locked.
    private static boolean unlocked;
    private static int visibleScreens;
    private static long hiddenSince;

    private AppLock() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) { return has(context, Secret.PASSWORD); }

    static boolean has(Context context, Secret secret) { return prefs(context).contains(secret.name()); }

    static boolean locked(Context context) { return enabled(context) && !unlocked; }

    /** True when the app lock is enabled and either not unlocked or past the background grace window. */
    static boolean lockedNow(Context context) {
        if (!enabled(context)) return false;
        if (!unlocked) return true;
        return visibleScreens == 0 && SystemClock.elapsedRealtime() - hiddenSince > GRACE_MS;
    }

    static void unlock() { unlocked = true; }

    static void screenShown() {
        if (visibleScreens++ == 0 && SystemClock.elapsedRealtime() - hiddenSince > GRACE_MS) unlocked = false;
    }

    static void screenHidden() {
        if (--visibleScreens == 0) hiddenSince = SystemClock.elapsedRealtime();
    }

    /** Slow on purpose: call it away from the main thread. */
    static void save(Context context, Secret secret, String value) throws GeneralSecurityException {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        String saved = encode(salt) + ":" + encode(seal(secret, value, salt));
        if (!prefs(context).edit().putString(secret.name(), saved).commit()) throw new GeneralSecurityException("Not saved");
    }

    static void removePattern(Context context) { prefs(context).edit().remove(Secret.PATTERN.name()).apply(); }

    static void disable(Context context) {
        prefs(context).edit().clear().commit();
        deleteFingerprintKey();
    }

    /** How long until another password or pattern may be tried. Restarting the phone does not shorten it. */
    static synchronized long retryDelay(Context context) {
        SharedPreferences prefs = prefs(context);
        long penalty = penalty(prefs.getInt(FAILURES, 0));
        if (penalty == 0) return 0;
        int boot = bootCount(context);
        long now = SystemClock.elapsedRealtime();
        if (prefs.getInt(RETRY_BOOT, -1) != boot) {
            prefs.edit().putInt(RETRY_BOOT, boot).putLong(RETRY_AT, now + penalty).commit();
            return penalty;
        }
        return Math.max(0, prefs.getLong(RETRY_AT, now + penalty) - now);
    }

    static long penalty(int failures) {
        return failures < FREE_ATTEMPTS ? 0 : FIRST_DELAY_MS << Math.min(failures - FREE_ATTEMPTS, MAX_DOUBLINGS);
    }

    /** Slow on purpose: call it away from the main thread. */
    static synchronized boolean check(Context context, Secret secret, String value) throws GeneralSecurityException {
        String saved = prefs(context).getString(secret.name(), null);
        if (saved == null || retryDelay(context) > 0) return false;
        // Count the attempt first, so closing the app halfway does not make it free.
        int failures = prefs(context).getInt(FAILURES, 0) + 1;
        if (!prefs(context).edit().putInt(FAILURES, failures).putInt(RETRY_BOOT, bootCount(context))
            .putLong(RETRY_AT, SystemClock.elapsedRealtime() + penalty(failures)).commit()) return false;
        String[] parts = saved.split(":");
        if (!MessageDigest.isEqual(decode(parts[1]), seal(secret, value, decode(parts[0])))) return false;
        clearFailures(context);
        return true;
    }

    static void clearFailures(Context context) {
        prefs(context).edit().remove(FAILURES).remove(RETRY_AT).remove(RETRY_BOOT).commit();
    }

    private static int bootCount(Context context) {
        return Settings.Global.getInt(context.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
    }

    private static byte[] seal(Secret secret, String value, byte[] salt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(value.toCharArray(), salt, STRETCH_ROUNDS, HASH_BITS);
        try {
            byte[] stretched = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(sealKey());
            mac.update((byte) secret.ordinal());
            return mac.doFinal(stretched);
        } finally { spec.clearPassword(); }
    }

    private static SecretKey sealKey() throws GeneralSecurityException {
        SecretKey existing = key(SEAL_KEY);
        if (existing != null) return existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, KEYSTORE);
        generator.init(new KeyGenParameterSpec.Builder(SEAL_KEY, KeyProperties.PURPOSE_SIGN).build());
        return generator.generateKey();
    }

    private static KeyStore keyStore() throws GeneralSecurityException {
        KeyStore store = KeyStore.getInstance(KEYSTORE);
        try { store.load(null); }
        catch (java.io.IOException unreadable) { throw new GeneralSecurityException(unreadable); }
        return store;
    }

    private static SecretKey key(String alias) throws GeneralSecurityException {
        return (SecretKey) keyStore().getKey(alias, null);
    }

    // ---- Fingerprint: the phone releases this key only for a fingerprint that existed when it was turned on. ----

    static boolean fingerprintSupported(Context context) {
        return Build.VERSION.SDK_INT >= 28 &&
            context.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_FINGERPRINT);
    }

    static boolean fingerprintEnabled(Context context) {
        return fingerprintSupported(context) && enabled(context) && prefs(context).getBoolean(FINGERPRINT, false);
    }

    static void fingerprintEnabled(Context context, boolean on) {
        prefs(context).edit().putBoolean(FINGERPRINT, on).apply();
        if (!on) deleteFingerprintKey();
    }

    /** Throws when the phone has no fingerprint, or when its fingerprints changed since this was turned on. */
    static Cipher fingerprintCipher(boolean create) throws GeneralSecurityException {
        if (create) {
            deleteFingerprintKey();
            KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
            generator.init(new KeyGenParameterSpec.Builder(FINGERPRINT_KEY, KeyProperties.PURPOSE_ENCRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true).build());
            generator.generateKey();
        }
        SecretKey key = key(FINGERPRINT_KEY);
        if (key == null) throw new GeneralSecurityException("No fingerprint key");
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        return cipher;
    }

    private static void deleteFingerprintKey() {
        try { keyStore().deleteEntry(FINGERPRINT_KEY); }
        catch (GeneralSecurityException unavailable) { /* A key that cannot be opened unlocks nothing. */ }
    }

    private static String encode(byte[] value) { return Base64.encodeToString(value, Base64.NO_WRAP); }
    private static byte[] decode(String value) { return Base64.decode(value, Base64.NO_WRAP); }
}
