package app.privateserver.mobile;

import java.util.Base64;
import java.io.IOException;
import java.net.Proxy;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.concurrent.ConcurrentHashMap;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;
import javax.net.ssl.SSLEngine;
import java.net.Socket;

/** Adds a pairing-time leaf public-key pin to the platform's trust checks. */
final class ServerTls {
    private static final ConcurrentHashMap<String, SSLSocketFactory> factories = new ConcurrentHashMap<>();

    private ServerTls() {}

    static HttpsURLConnection open(String address, String expectedPin) throws IOException {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol())) throw new IOException("HTTPS is required.");
        HttpsURLConnection connection = (HttpsURLConnection) url.openConnection(Proxy.NO_PROXY);
        if (!expectedPin.isEmpty()) {
            SSLSocketFactory factory = factories.get(expectedPin);
            if (factory == null) {
                try {
                    factory = pinnedFactory(expectedPin);
                } catch (GeneralSecurityException error) {
                    throw new IOException("Could not configure the server certificate pin.", error);
                }
                factories.putIfAbsent(expectedPin, factory);
            }
            connection.setSSLSocketFactory(factory);
        }
        return connection;
    }

    static String peerPin(HttpsURLConnection connection) throws IOException, GeneralSecurityException {
        Certificate[] chain = connection.getServerCertificates();
        if (chain.length == 0) throw new CertificateException("The server did not present a certificate.");
        return pin(chain[0]);
    }

    private static String pin(Certificate leaf) throws CertificateException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(leaf.getPublicKey().getEncoded());
            return Base64.getEncoder().encodeToString(digest);
        } catch (GeneralSecurityException error) {
            throw new CertificateException(error);
        }
    }

    private static SSLSocketFactory pinnedFactory(String expectedPin) throws GeneralSecurityException {
        TrustManagerFactory defaults = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        defaults.init((KeyStore) null);
        for (TrustManager manager : defaults.getTrustManagers()) {
            if (!(manager instanceof X509TrustManager)) continue;
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(null, new TrustManager[]{withCertificatePin((X509TrustManager) manager, expectedPin)}, null);
            return tls.getSocketFactory();
        }
        throw new GeneralSecurityException("Platform certificate trust manager is unavailable.");
    }

    /**
     * Platform validation plus the pairing-time leaf pin.
     *
     * It is an X509ExtendedTrustManager on purpose: the TLS stack then calls the Socket/SSLEngine
     * variants, and the platform gets the hostname from them. Android refuses the plain
     * checkServerTrusted(chain, authType) whenever the app's network security config has a
     * domain-config (ours does, for 127.0.0.1), so with a plain X509TrustManager every pinned
     * connection after pairing failed with "Could not verify the connection certificate"
     * (2.1.1, found on two real phones).
     */
    static X509TrustManager withCertificatePin(X509TrustManager platform, String expectedPin) {
        X509ExtendedTrustManager extended = platform instanceof X509ExtendedTrustManager ? (X509ExtendedTrustManager) platform : null;
        return new X509ExtendedTrustManager() {
            @Override public X509Certificate[] getAcceptedIssuers() { return platform.getAcceptedIssuers(); }

            @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                platform.checkClientTrusted(chain, authType);
            }

            @Override public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
                if (extended != null) extended.checkClientTrusted(chain, authType, socket); else platform.checkClientTrusted(chain, authType);
            }

            @Override public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
                if (extended != null) extended.checkClientTrusted(chain, authType, engine); else platform.checkClientTrusted(chain, authType);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                platform.checkServerTrusted(chain, authType);
                requirePin(chain, expectedPin);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
                if (extended != null) extended.checkServerTrusted(chain, authType, socket); else platform.checkServerTrusted(chain, authType);
                requirePin(chain, expectedPin);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
                if (extended != null) extended.checkServerTrusted(chain, authType, engine); else platform.checkServerTrusted(chain, authType);
                requirePin(chain, expectedPin);
            }
        };
    }

    private static void requirePin(X509Certificate[] chain, String expectedPin) throws CertificateException {
        if (chain.length == 0 || !expectedPin.equals(pin(chain[0]))) {
            throw new CertificateException("The server certificate key changed. Pair again on the laptop.");
        }
    }
}
