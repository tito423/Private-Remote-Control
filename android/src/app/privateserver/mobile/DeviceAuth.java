package app.privateserver.mobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.security.keystore.StrongBoxUnavailableException;
import android.util.Base64;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Device-key authentication (SECURITY_REQUIREMENTS §2): an ECDSA P-256 key made
 * in the Android Keystore (StrongBox when the phone has it), never exportable.
 * The server keeps only the public key. Every request is signed over
 * METHOD\nPATH_WITH_QUERY\nTIMESTAMP\nNONCE\nDEVICE_ID with a single-use server
 * nonce, so a captured request cannot be replayed. Pairing pins the server's
 * identity fingerprint; every challenge is checked against that pin.
 */
final class DeviceAuth {
    private static final String ALIAS = "private-server-device-key";
    private static final String PREFS = "device-auth";
    private static final long NONCE_MAX_AGE_MS = 45_000;
    private static Context app;
    private static final Map<String, ArrayDeque<long[]>> nonceTimes = new HashMap<>();
    private static final Map<String, ArrayDeque<String>> nonces = new HashMap<>();

    static final class Paired {
        final boolean trusted; final String compare;
        Paired(boolean trusted, String compare) { this.trusted = trusted; this.compare = compare; }
    }

    private DeviceAuth() {}

    static void init(Context context) {
        if (app == null && context != null) app = context.getApplicationContext();
        AppSettings.init(context);
    }

    static String key(String base) { return base.trim().replaceAll("/+$", "").toLowerCase(Locale.ROOT).replaceFirst(":443$", ""); }

    private static SharedPreferences prefs() {
        if (app == null) throw new IllegalStateException("DeviceAuth not initialised");
        return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static boolean paired(String base) {
        if (app == null) return false;
        SharedPreferences p = prefs();
        String k = key(base);
        return !p.getString(k + "#id", "").isEmpty() && !p.getString(k + "#pin", "").isEmpty() && !certificatePin(base).isEmpty();
    }

    static String certificatePin(String base) {
        return app == null ? "" : prefs().getString(key(base) + "#tls", "");
    }

    static void forget(String base) {
        String k = key(base);
        prefs().edit().remove(k + "#id").remove(k + "#pin").remove(k + "#tls").apply();
        synchronized (nonces) { nonces.remove(k); nonceTimes.remove(k); }
    }

    // ---------- key ----------

    private static synchronized PrivateKey privateKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (!store.containsAlias(ALIAS)) create(true);
        store.load(null);
        return (PrivateKey) store.getKey(ALIAS, null);
    }

    private static PublicKey publicKey() throws Exception {
        privateKey();
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        return store.getCertificate(ALIAS).getPublicKey();
    }

    private static void create(boolean strongBox) throws Exception {
        KeyGenParameterSpec.Builder spec = new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256);
        if (strongBox && Build.VERSION.SDK_INT >= 28) spec.setIsStrongBoxBacked(true);
        KeyPairGenerator generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore");
        try {
            generator.initialize(spec.build());
            generator.generateKeyPair();
        } catch (Exception error) {
            if (strongBox && (Build.VERSION.SDK_INT >= 28 && isStrongBoxMissing(error))) { create(false); return; }
            throw error;
        }
    }

    private static boolean isStrongBoxMissing(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (Build.VERSION.SDK_INT >= 28 && t instanceof StrongBoxUnavailableException) return true;
        }
        return false;
    }

    private static String publicPem() throws Exception {
        String body = Base64.encodeToString(publicKey().getEncoded(), Base64.NO_WRAP);
        StringBuilder pem = new StringBuilder("-----BEGIN PUBLIC KEY-----\n");
        for (int i = 0; i < body.length(); i += 64) pem.append(body, i, Math.min(body.length(), i + 64)).append('\n');
        return pem.append("-----END PUBLIC KEY-----\n").toString();
    }

    private static String sign(String canonical) throws Exception {
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(privateKey());
        signer.update(canonical.getBytes(StandardCharsets.UTF_8));
        return Base64.encodeToString(signer.sign(), Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING);
    }

    // ---------- nonces ----------

    static void harvest(URL url, String next) {
        if (url == null) return;
        String base = url.getProtocol() + "://" + url.getHost() + (url.getPort() > 0 ? ":" + url.getPort() : "");
        harvest(base, next);
    }

    static void harvest(String base, String next) {
        if (next == null || next.isEmpty() || next.length() > 200) return;
        String k = key(base);
        synchronized (nonces) {
            ArrayDeque<String> list = nonces.computeIfAbsent(k, x -> new ArrayDeque<>());
            ArrayDeque<long[]> times = nonceTimes.computeIfAbsent(k, x -> new ArrayDeque<>());
            if (list.size() >= 8) { list.pollFirst(); times.pollFirst(); }
            list.addLast(next); times.addLast(new long[]{System.currentTimeMillis()});
        }
    }

    private static String cachedNonce(String k) {
        synchronized (nonces) {
            ArrayDeque<String> list = nonces.get(k);
            ArrayDeque<long[]> times = nonceTimes.get(k);
            if (list == null || times == null) return null;
            long now = System.currentTimeMillis();
            while (!list.isEmpty()) {
                String nonce = list.pollLast(); long[] at = times.pollLast();
                if (at != null && now - at[0] < NONCE_MAX_AGE_MS) return nonce;
            }
            return null;
        }
    }

    private static String challenge(String base, int timeout) throws Exception {
        HttpsURLConnection connection = ServerTls.open(base + "/api/auth/challenge", certificatePin(base));
        try {
            JSONObject answer = postJson(connection, base, "{}", timeout);
            String nonce = answer.optString("nonce", "");
            if (nonce.isEmpty()) throw new AppError(R.string.challenge_missing);
            checkPin(base, answer.optString("serverFingerprint", ""));
            return nonce;
        } finally { connection.disconnect(); }
    }

    static void checkPhoneRelayPin(String base, String returned) throws IOException {
        if (!paired(base) || returned == null || returned.isEmpty()) {
            throw new AppError(R.string.server_identity_mismatch);
        }
        checkPin(base, returned);
    }

    private static void checkPin(String base, String returned) throws IOException {
        String pin = prefs().getString(key(base) + "#pin", "");
        if (pin.isEmpty()) return;
        byte[] a = pin.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        byte[] b = returned.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(a, b)) {
            throw new AppError(R.string.server_identity_mismatch);
        }
    }

    // ---------- signing ----------

    /** Headers for one signed request, or an empty map when this phone is not paired with a device key. */
    static Map<String, String> headers(String base, String method, String pathWithQuery) throws IOException {
        return headers(base, method, pathWithQuery, 0);
    }

    private static Map<String, String> headers(String base, String method, String pathWithQuery, int timeout) throws IOException {
        Map<String, String> out = new LinkedHashMap<>();
        if (!paired(base)) return out;
        String k = key(base);
        String deviceId = prefs().getString(k + "#id", "");
        try {
            String nonce = cachedNonce(k);
            if (nonce == null) nonce = challenge(base, timeout);
            long ts = System.currentTimeMillis();
            String canonical = method.toUpperCase(Locale.ROOT) + "\n" + pathWithQuery + "\n" + ts + "\n" + nonce + "\n" + deviceId;
            out.put("X-Device-Id", deviceId);
            out.put("X-Auth-Nonce", nonce);
            out.put("X-Auth-Timestamp", Long.toString(ts));
            out.put("X-Auth-Signature", sign(canonical));
            return out;
        } catch (IOException error) {
            throw error;
        } catch (Exception error) {
            throw new AppError(R.string.request_signing_failed, error);
        }
    }

    static void apply(HttpURLConnection connection, String base, String method, String pathWithQuery) throws IOException {
        apply(connection, base, method, pathWithQuery, 0);
    }

    static void apply(HttpURLConnection connection, String base, String method, String pathWithQuery, int timeout) throws IOException {
        for (Map.Entry<String, String> h : headers(base, method, pathWithQuery, timeout).entrySet()) {
            connection.setRequestProperty(h.getKey(), h.getValue());
        }
    }

    // ---------- pairing ----------

    static Paired pair(String base, String rawCode, String deviceName) throws Exception {
        String code = rawCode == null ? "" : rawCode.replaceAll("[^0-9]", "");
        if (code.length() != 10) throw new AppError(R.string.pairing_code_length);
        byte[] clientSpki = publicKey().getEncoded();
        JSONObject body = new JSONObject()
            .put("code", code).put("publicKey", publicPem())
            .put("deviceName", deviceName == null || deviceName.trim().isEmpty() ? "Android" : deviceName.trim())
            .put("platform", "android");
        HttpsURLConnection connection = ServerTls.open(base + "/api/auth/pair", "");
        try {
            JSONObject answer = postJson(connection, base, body.toString(), 0);
            String deviceId = answer.optString("deviceId", "");
            String serverFp = answer.optString("serverFingerprint", "");
            String serverPem = answer.optString("serverPublicKey", "");
            String compare = answer.optString("compareFingerprint", "");
            if (deviceId.isEmpty() || serverFp.isEmpty() || serverPem.isEmpty()) throw new AppError(R.string.pairing_response_incomplete);
            String local = compareFingerprint(serverPem, clientSpki, code);
            if (!hex(local).equals(hex(compare))) throw new AppError(R.string.pairing_fingerprint_mismatch);
            String tlsPin = ServerTls.peerPin(connection);
            String savedKey = key(base);
            prefs().edit().putString(savedKey + "#id", deviceId).putString(savedKey + "#pin", serverFp)
                .putString(savedKey + "#tls", tlsPin).apply();
            synchronized (nonces) { nonces.remove(savedKey); nonceTimes.remove(savedKey); }
            return new Paired(answer.optBoolean("trusted"), local);
        } finally { connection.disconnect(); }
    }

    private static String hex(String value) { return value.replaceAll("[^0-9a-fA-F]", "").toUpperCase(Locale.ROOT); }

    private static String compareFingerprint(String serverPem, byte[] clientSpki, String code) throws Exception {
        String b64 = serverPem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
        byte[] serverDer = Base64.decode(b64, Base64.DEFAULT);
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        sha.update(serverDer);
        sha.update(":".getBytes(StandardCharsets.UTF_8));
        sha.update(clientSpki);
        sha.update(":".getBytes(StandardCharsets.UTF_8));
        sha.update(code.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : sha.digest()) hex.append(String.format(Locale.ROOT, "%02X", b));
        String clean = hex.substring(0, 16);
        return clean.substring(0, 4) + "-" + clean.substring(4, 8) + "-" + clean.substring(8, 12) + "-" + clean.substring(12, 16);
    }

    private static JSONObject postJson(HttpsURLConnection connection, String base, String json, int timeout) throws Exception {
        connection.setConnectTimeout(timeout > 0 ? timeout : 12000);
        connection.setReadTimeout(timeout > 0 ? timeout : 20000);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("X-Private-Remote-Control", "1");
        connection.setRequestProperty("Origin", key(base));
        connection.setRequestProperty("Content-Type", "application/json");
        try (OutputStream out = connection.getOutputStream()) { out.write(json.getBytes(StandardCharsets.UTF_8)); }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        String text = stream == null ? "{}" : read(stream);
        JSONObject answer = new JSONObject(text.isEmpty() ? "{}" : text);
        if (status < 200 || status >= 300) {
            String message = answer.optString("error", null);
            if (message != null) throw new AppError.ServerResponse(status, message);
            throw new AppError(R.string.server_http_error, status);
        }
        return answer;
    }

    private static String read(InputStream stream) throws IOException {
        try (InputStream in = stream) {
            ByteArrayOutputStream data = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) > 0 && data.size() < 65536) data.write(buffer, 0, count);
            return data.toString("UTF-8");
        }
    }
}
