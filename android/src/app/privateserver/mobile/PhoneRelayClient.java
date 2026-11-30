package app.privateserver.mobile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;

final class PhoneRelayClient {
    static final String ADDRESS = "address";
    private static final String HOST = "/api/phone-host/";
    private static final String PHONES = "/api/phones";
    private final Remote remote;

    PhoneRelayClient(String address) throws IOException {
        remote = new Remote(address);
        if (!remote.base.startsWith("https://") || !DeviceAuth.paired(remote.base)) {
            throw new AppError(R.string.phone_relay_pair_first);
        }
    }

    JSONArray phones() throws Exception { return new JSONArray(request("GET", PHONES, null)); }

    String connect(int width, int height, boolean control) throws Exception {
        return new JSONObject(request("POST", HOST + "connect",
            Remote.object("width", width, "height", height, "control", control))).getString("host");
    }

    JSONObject events(String host, long revision) throws Exception {
        return new JSONObject(request("GET", hostPath("events", host) + "&revision=" + revision, null));
    }

    void decision(String host, String viewer, boolean approve) throws Exception {
        request("POST", hostPath("decision", host), Remote.object("viewer", viewer, "approve", approve));
    }

    void stop(String host, boolean locked) {
        String path = hostPath("stop", host) + (locked ? "&locked=1" : "");
        try { request("POST", path, null); }
        catch (Exception ignored) { /* The server closes the registration when its lease expires. */ }
    }

    void frame(String host, String viewer, byte[] jpeg) throws IOException {
        HttpURLConnection connection = open("POST", hostPath("frame", host) + "&viewer=" + id(viewer));
        try {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/octet-stream");
            connection.setFixedLengthStreamingMode(4 + jpeg.length);
            try (DataOutputStream output = new DataOutputStream(connection.getOutputStream())) {
                PhoneHostFrames.writeJpeg(output, jpeg);
            }
            requireOk(connection);
            try (InputStream body = connection.getInputStream()) { Remote.read(body, 2048); }
        } finally {
            connection.disconnect();
        }
    }

    HttpURLConnection viewer(String hostDevice, boolean viewOnly) throws IOException {
        HttpURLConnection connection = open("GET", PHONES + "/" + id(hostDevice) + "/stream" + (viewOnly ? "?viewOnly=1" : ""));
        connection.setReadTimeout(40_000);
        return connection;
    }

    /** Viewer to controlled phone: tap/long/swipe/drag/pinch (0..1 coordinates), key, text. */
    void input(String hostDevice, String session, JSONObject event) throws Exception {
        request("POST", PHONES + "/" + id(hostDevice) + "/input?session=" + id(session), event);
    }

    void requireOk(HttpURLConnection connection) throws IOException {
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) {
            if (status == 404 || status == 410) throw new AppError(R.string.phone_view_ended);
            if (status == 409) throw new AppError(R.string.phone_view_busy);
            if (status == 403) throw new AppError(R.string.phone_view_denied);
            throw new AppError(R.string.server_http_error, status);
        }
        DeviceAuth.checkPhoneRelayPin(remote.base, connection.getHeaderField("X-Phone-Server-Fingerprint"));
        DeviceAuth.harvest(connection.getURL(), connection.getHeaderField("X-Auth-Next-Nonce"));
    }

    private String request(String method, String path, JSONObject body) throws IOException {
        HttpURLConnection connection = open(method, path);
        try {
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setFixedLengthStreamingMode(bytes.length);
                connection.setRequestProperty("Content-Type", "application/json");
                try (OutputStream output = connection.getOutputStream()) { output.write(bytes); }
            }
            requireOk(connection);
            try (InputStream input = connection.getInputStream()) { return Remote.read(input, 16384); }
        } finally {
            connection.disconnect();
        }
    }

    private HttpURLConnection open(String method, String path) throws IOException {
        if (!DeviceAuth.paired(remote.base)) throw new AppError(R.string.phone_relay_pair_first);
        HttpURLConnection result = remote.connection(method, path);
        result.setConnectTimeout(6000);
        result.setReadTimeout(path.startsWith(HOST + "events") ? 17_000 : 8000);
        return result;
    }

    private static String hostPath(String action, String host) { return HOST + action + "?host=" + id(host); }

    private static String id(String value) {
        if (value == null || !value.matches("[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")) {
            throw new IllegalArgumentException("Invalid phone relay identifier");
        }
        return value;
    }
}
