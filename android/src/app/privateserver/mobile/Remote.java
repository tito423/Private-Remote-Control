package app.privateserver.mobile;

import android.content.Context;
import android.net.Uri;
import android.os.SystemClock;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

final class Remote {
    // Short timeout for initial reachability checks so a dead laptop is reported quickly instead of after 37 s.
    static final int CONNECT_CHECK_MS = 8000;
    final String base;

    Remote(String address) {
        base = address.trim().replaceAll("/+$", "");
        if (!base.matches("https://[a-zA-Z0-9.-]+\\.ts\\.net(?::[0-9]{1,5})?")
                && !base.matches("http://(?:localhost|127\\.0\\.0\\.1):[0-9]{1,5}")) {
            throw new AppError.InvalidInput(R.string.invalid_tailscale_address);
        }
    }

    static JSONObject object(Object... pairs) {
        JSONObject value = new JSONObject();
        try {
            for (int index = 0; index < pairs.length; index += 2) {
                value.put((String) pairs[index], pairs[index + 1]);
            }
            return value;
        } catch (Exception error) { throw new IllegalArgumentException(error); }
    }

    String link(String action, String root, String path) {
        return "/api/" + action + "?root=" + Uri.encode(root) + "&path=" + Uri.encode(path);
    }

    String media(String root, String path) {
        return base + link("file", root, path);
    }

    String transcode(String root, String path, double startSeconds, int audioIndex) {
        StringBuilder url = new StringBuilder(base).append(link("transcode", root, path));
        if (startSeconds > 0.05) url.append("&start=").append(String.format(java.util.Locale.US, "%.3f", startSeconds));
        if (audioIndex >= 0) url.append("&audio=").append(audioIndex);
        return url.toString();
    }

    JSONObject listPage(String root, String path, String kind, String query, String sort, String dir, int cursor, int limit) throws Exception {
        StringBuilder suffix = new StringBuilder(link("list", root, path))
            .append("&paged=1&cursor=").append(Math.max(0, cursor))
            .append("&limit=").append(Math.max(1, Math.min(500, limit)));
        if (kind != null && !kind.isEmpty()) suffix.append("&kind=").append(Uri.encode(kind));
        if (query != null && !query.isEmpty()) suffix.append("&q=").append(Uri.encode(query));
        if (sort != null && !sort.isEmpty()) suffix.append("&sort=").append(Uri.encode(sort));
        if (dir != null && !dir.isEmpty()) suffix.append("&dir=").append(Uri.encode(dir));
        return new JSONObject(request("GET", suffix.toString(), null));
    }

    JSONObject mediaContext(String root, String path) throws Exception {
        return new JSONObject(request("GET", link("media/context", root, path), null));
    }

    HttpURLConnection connection(String method, String suffix) throws IOException {
        return connection(method, suffix, 0);
    }

    HttpURLConnection connection(String method, String suffix, int desktopTimeout) throws IOException {
        // WHATWG URL parsing on the server encodes ' in the query; send it encoded so the signed path matches.
        suffix = suffix.replace("'", "%27");
        HttpURLConnection connection = ServerTls.open(base + suffix, DeviceAuth.certificatePin(base));
        connection.setConnectTimeout(desktopTimeout > 0 ? desktopTimeout : AppSettings.timeout(12000));
        connection.setReadTimeout(desktopTimeout > 0 ? desktopTimeout : AppSettings.timeout(suffix.startsWith("/api/drive/") ? 110000 : 25000));
        connection.setInstanceFollowRedirects(false);
        connection.setRequestMethod(method);
        connection.setRequestProperty("X-Private-Remote-Control", "1");
        connection.setRequestProperty("Accept-Encoding", "identity");
        if (!method.equals("GET") && !method.equals("HEAD")) connection.setRequestProperty("Origin", DeviceAuth.key(base));
        DeviceAuth.apply(connection, base, method, suffix, desktopTimeout);
        return connection;
    }

    JSONObject details() throws Exception { return new JSONObject(request("GET", "/api/info", null)); }

    JSONObject details(int timeoutMs) throws Exception {
        return new JSONObject(request("GET", "/api/info", null, null, timeoutMs));
    }

    JSONArray list(String root, String path) throws Exception {
        return new JSONArray(request("GET", link("list", root, path), null));
    }

    JSONArray trash() throws Exception { return new JSONArray(request("GET", "/api/trash", null)); }

    JSONObject text(String root, String path) throws Exception {
        return new JSONObject(request("GET", link("text", root, path), null));
    }

    JSONObject post(String action, JSONObject body) throws Exception {
        return new JSONObject(request("POST", "/api/" + action, body.toString().getBytes(StandardCharsets.UTF_8)));
    }

    String desktop(String method,String suffix,String key,JSONObject body) throws Exception {
        return request(method,"/api/desktop/" + suffix,body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8),key);
    }

    String desktop(String method, String suffix, JSONObject body, int timeoutMs) throws Exception {
        return request(method, "/api/desktop/" + suffix,
            body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8), null, timeoutMs);
    }

    static final class TimedResponse {
        final String body;
        final long serverTime;
        final long receivedElapsed;

        TimedResponse(HttpURLConnection connection) throws IOException {
            body = result(connection);
            receivedElapsed = SystemClock.elapsedRealtime();
            serverTime = connection.getHeaderFieldDate("Date", System.currentTimeMillis());
        }
    }

    TimedResponse desktopTimed(String method, String suffix, JSONObject body, int timeoutMs) throws Exception {
        byte[] data = body == null ? null : body.toString().getBytes(StandardCharsets.UTF_8);
        return request(method, "/api/desktop/" + suffix, data, null, timeoutMs, TimedResponse::new);
    }

    byte[] desktopBytes(String method,String suffix,String key,int maxBytes) throws Exception {
        HttpURLConnection connection = connection(method,"/api/desktop/" + suffix);
        try {
            if (key != null) connection.setRequestProperty("X-Desktop-Key",key);
            requireOk(connection);
            try (InputStream stream = connection.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                int count;
                while ((count = stream.read(buf)) != -1) {
                    if (out.size() + count > maxBytes) throw new AppError(R.string.data_limit_exceeded);
                    out.write(buf,0,count);
                }
                return out.toByteArray();
            }
        } finally { connection.disconnect(); }
    }

    JSONObject part(String id, long offset, byte[] bytes, int length) throws Exception {
        HttpURLConnection connection = connection("PUT", "/api/upload/part?id=" + Uri.encode(id) + "&offset=" + offset);
        try {
            connection.setDoOutput(true);
            connection.setFixedLengthStreamingMode(length);
            connection.setRequestProperty("Content-Type", "application/octet-stream");
            try (OutputStream output = connection.getOutputStream()) { output.write(bytes, 0, length); }
            return new JSONObject(result(connection));
        } finally { connection.disconnect(); }
    }

    private String request(String method, String suffix, byte[] data) throws Exception {
        return request(method, suffix, data, null, 0);
    }

    private String request(String method, String suffix, byte[] data, String desktopKey) throws Exception {
        return request(method, suffix, data, desktopKey, 0);
    }

    private String request(String method, String suffix, byte[] data, String desktopKey, int timeoutMs) throws Exception {
        return request(method, suffix, data, desktopKey, timeoutMs, Remote::result);
    }

    private interface ResponseReader<T> { T read(HttpURLConnection connection) throws IOException; }

    private <T> T request(String method, String suffix, byte[] data, String desktopKey, int timeoutMs,
            ResponseReader<T> responseReader) throws Exception {
        HttpURLConnection connection = connection(method, suffix, timeoutMs);
        try {
            if (desktopKey != null) connection.setRequestProperty("X-Desktop-Key", desktopKey);
            if (data != null) {
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(data.length);
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream output = connection.getOutputStream()) { output.write(data); }
            }
            return responseReader.read(connection);
        } finally { connection.disconnect(); }
    }

    static void requireOk(HttpURLConnection connection) throws IOException {
        int code = connection.getResponseCode();
        DeviceAuth.harvest(connection.getURL(), connection.getHeaderField("X-Auth-Next-Nonce"));
        if (code >= 200 && code < 300) return;
        String message = null;
        String reason = "";
        String category = "";
        Boolean retryable = null;
        try (InputStream stream = connection.getErrorStream()) {
            if (stream != null) {
                JSONObject body = new JSONObject(read(stream, 32768));
                message = body.optString("error", null);
                reason = body.optString("reason", "");
                category = body.optString("category", "");
                if (body.has("retryable") && !body.isNull("retryable")) {
                    retryable = body.optBoolean("retryable");
                }
            }
        } catch (Exception ignored) {}
        if (message != null) throw new AppError.ServerResponse(code, message, reason, category, retryable);
        throw new AppError(R.string.server_http_error, code);
    }

    private static String result(HttpURLConnection connection) throws IOException {
        requireOk(connection);
        try (InputStream stream = connection.getInputStream()) { return read(stream, 64 * 1024 * 1024); }
    }

    static String read(InputStream stream, int limit) throws IOException {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        int count;
        while ((count = stream.read(buffer)) != -1) {
            if (data.size() + count > limit) throw new AppError(R.string.list_too_large);
            data.write(buffer, 0, count);
        }
        return data.toString("UTF-8");
    }

    static String explain(Context context, Exception error) {
        if (error instanceof AppError appError) return context.getString(appError.resource, appError.arguments);
        if (error instanceof AppError.InvalidInput invalid) return context.getString(invalid.resource);
        if (error instanceof AppError.ServerResponse) return error.getMessage();
        if (error instanceof java.net.UnknownHostException || error instanceof java.net.ConnectException
                || error instanceof java.net.SocketTimeoutException || error instanceof java.net.NoRouteToHostException) {
            return context.getString(R.string.network_unavailable);
        }
        if (error instanceof javax.net.ssl.SSLException) return context.getString(R.string.certificate_validation_failed);
        if (error instanceof SecurityException) return context.getString(R.string.file_permission_denied);
        return context.getString(R.string.operation_failed);
    }

    static boolean errorMatches(Context context, Exception error, String... markers) {
        String original = explain(AppSettings.withLocale(context, AppSettings.ARABIC), error);
        for (String marker : markers) {
            if (original.contains(marker)) return true;
        }
        return false;
    }
}
