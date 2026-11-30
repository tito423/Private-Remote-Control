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
import javax.net.ssl.X509TrustManager;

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

    static X509TrustManager withCertificatePin(X509TrustManager platform, String expectedPin) {
        return new X509TrustManager() {
            @Override public X509Certificate[] getAcceptedIssuers() { return platform.getAcceptedIssuers(); }

            @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                platform.checkClientTrusted(chain, authType);
            }

            @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
                platform.checkServerTrusted(chain, authType);
                if (chain.length == 0 || !expectedPin.equals(pin(chain[0]))) {
                    throw new CertificateException("The server certificate key changed. Pair again on the laptop.");
                }
            }
        };
    }
}
