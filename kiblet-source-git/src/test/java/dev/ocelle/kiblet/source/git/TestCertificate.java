// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.List;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;

/** A certificate for "localhost", made once for each run of the tests that needs it. */
final class TestCertificate {

    private static final char[] PASSWORD = "made-up".toCharArray();

    private static final class Made {
        static final KeyStore STORE = make();
    }

    private TestCertificate() {}

    /** For a server. */
    static SSLContext context() {
        try {
            var keys = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keys.init(Made.STORE, PASSWORD);
            var context = SSLContext.getInstance("TLS");
            context.init(keys.getKeyManagers(), null, null);
            return context;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** For a client: trusts only this certificate. */
    static TrustManager trust() {
        return trust(Made.STORE);
    }

    /** For a client in another process. */
    static TrustManager trust(Path file) throws Exception {
        return trust(KeyStore.getInstance(file.toFile(), PASSWORD));
    }

    static void writeTo(Path file) throws Exception {
        try (var out = Files.newOutputStream(file)) {
            Made.STORE.store(out, PASSWORD);
        }
    }

    private static TrustManager trust(KeyStore store) {
        try {
            var trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trust.init(store);
            return trust.getTrustManagers()[0];
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static KeyStore make() {
        try {
            var folder = Files.createTempDirectory("certificate");
            var file = folder.resolve("store.p12");
            var keytool = new ProcessBuilder(List.of(
                    Path.of(System.getProperty("java.home"), "bin", "keytool").toString(), "-genkeypair",
                    "-keystore", file.toString(), "-storetype", "PKCS12", "-storepass", new String(PASSWORD),
                    "-alias", "test", "-keyalg", "EC", "-dname", "CN=localhost", "-ext", "san=dns:localhost"))
                    .redirectErrorStream(true).start();
            var output = new String(keytool.getInputStream().readAllBytes());
            assertEquals(0, keytool.waitFor(), output);
            var store = KeyStore.getInstance(file.toFile(), PASSWORD);
            Files.delete(file);
            Files.delete(folder);
            return store;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
