package app.privateserver.mobile;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.util.Base64;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult.HandshakeStatus;
import javax.net.ssl.SSLException;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

public final class ServerTlsProbe {
    private static KeyStore load(String path, char[] password) throws Exception {
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream input = Files.newInputStream(Path.of(path))) { store.load(input, password); }
        return store;
    }

    private static SSLContext server(KeyStore store, char[] password) throws Exception {
        KeyManagerFactory keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        keys.init(store, password);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(keys.getKeyManagers(), null, null);
        return context;
    }

    private static SSLContext client(KeyStore anchors, String pin) throws Exception {
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(anchors);
        X509TrustManager platform = (X509TrustManager) trust.getTrustManagers()[0];
        TrustManager manager = pin.isEmpty() ? platform : ServerTls.withCertificatePin(platform, pin);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, new TrustManager[]{manager}, null);
        return context;
    }

    private static void advance(SSLEngine engine, ByteBuffer incoming, ByteBuffer outgoing) throws SSLException {
        switch (engine.getHandshakeStatus()) {
            case NEED_TASK:
                for (Runnable task; (task = engine.getDelegatedTask()) != null;) task.run();
                break;
            case NEED_WRAP:
                engine.wrap(ByteBuffer.allocate(0), outgoing);
                break;
            case NEED_UNWRAP:
            case NEED_UNWRAP_AGAIN:
                incoming.flip();
                try { engine.unwrap(incoming, ByteBuffer.allocate(65536)); }
                finally { incoming.compact(); }
                break;
            default:
                break;
        }
    }

    private static void handshake(SSLContext clientContext, SSLContext serverContext, String host) throws SSLException {
        SSLEngine fromClient = clientContext.createSSLEngine(host, 443);
        fromClient.setUseClientMode(true);
        var rules = fromClient.getSSLParameters();
        rules.setEndpointIdentificationAlgorithm("HTTPS");
        fromClient.setSSLParameters(rules);

        SSLEngine fromServer = serverContext.createSSLEngine();
        fromServer.setUseClientMode(false);
        ByteBuffer toClient = ByteBuffer.allocate(131072);
        ByteBuffer toServer = ByteBuffer.allocate(131072);
        fromClient.beginHandshake();
        fromServer.beginHandshake();
        for (int i = 0; i < 100; i++) {
            advance(fromClient, toClient, toServer);
            advance(fromServer, toServer, toClient);
            if (fromClient.getHandshakeStatus() == HandshakeStatus.NOT_HANDSHAKING
                && fromServer.getHandshakeStatus() == HandshakeStatus.NOT_HANDSHAKING
                && !"NONE".equals(fromClient.getSession().getProtocol())) return;
        }
        throw new AssertionError("In-memory TLS handshake did not finish");
    }

    private static void refuses(SSLContext client, SSLContext server, String hostname, String reason) throws Exception {
        try {
            handshake(client, server, hostname);
            throw new AssertionError("TLS accepted " + reason);
        } catch (SSLException expected) { }
    }

    private static String pin(KeyStore store) throws Exception {
        byte[] key = store.getCertificate("test").getPublicKey().getEncoded();
        return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(key));
    }

    public static void main(String[] args) throws Exception {
        char[] password = System.getenv("PRIVATE_SERVER_TLS_TEST_PW").toCharArray();
        KeyStore trusted = load(args[0], password);
        KeyStore untrusted = load(args[1], password);
        KeyStore anchors = load(args[2], password);
        SSLContext first = server(trusted, password);
        SSLContext second = server(untrusted, password);
        SSLContext pinned = client(anchors, pin(trusted));
        handshake(client(anchors, ""), first, "localhost");
        handshake(pinned, first, "localhost");
        refuses(client(anchors, pin(untrusted)), first, "localhost", "a changed key");
        refuses(pinned, first, "127.0.0.1", "the wrong hostname");
        refuses(client(anchors, pin(untrusted)), second, "localhost", "an untrusted certificate with a matching pin");
    }
}
