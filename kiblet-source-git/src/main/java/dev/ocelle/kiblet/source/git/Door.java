// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.SourceFailed;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Proxy;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.KeyManager;
import javax.net.ssl.TrustManager;
import org.eclipse.jgit.transport.http.HttpConnection;
import org.eclipse.jgit.transport.http.HttpConnectionFactory;
import org.eclipse.jgit.transport.http.JDKHttpConnection;

/**
 * Every connection of one reading over HTTPS. Only here is the key, and only here is decided where a request goes,
 * which answers are taken and how many bytes of them.
 */
final class Door implements HttpConnectionFactory {

    /**
     * The JDK writes the headers of each request, and so the key, into this log. The field keeps the logger,
     * because the JDK would forget one that nobody holds, with its filter.
     */
    private static final Logger REQUESTS = Logger.getLogger("sun.net.www.protocol.http.HttpURLConnection");

    static {
        keepKeyOutOfLogs();
    }

    private static final String KEY_HEADER = "Authorization";

    private final Set<String> open;
    private final Optional<String> key;
    private final Optional<TrustManager> trust;
    private final Reading reading;

    private long bytesLeft;
    private SourceFailed failed;

    /**
     * @param address begins with "https://"
     * @param trust   whom to trust in place of the JDK's list, for tests
     */
    Door(String address, Optional<String> key, Optional<TrustManager> trust, Reading reading) {
        var start = address.endsWith("/") ? address.substring(0, address.length() - 1) : address;
        open = Set.of(start + "/info/refs?service=git-upload-pack", start + "/git-upload-pack");
        this.key = key.map(text -> "Basic "
                + Base64.getEncoder().encodeToString(("x-access-token:" + text).getBytes(UTF_8)));
        this.trust = trust;
        this.reading = reading;
    }

    /** Stops this log at every level. */
    static void keepKeyOutOfLogs() {
        REQUESTS.setFilter(line -> false);
    }

    /** From now on all answers together may have this many bytes. */
    void allow(long bytes) {
        bytesLeft = bytes;
    }

    /** The last failure that happened here. JGit wraps it, so it is asked for here. */
    Optional<SourceFailed> failed() {
        return Optional.ofNullable(failed);
    }

    @Override
    public HttpConnection create(URL url) throws IOException {
        reading.check();
        // JGit asks for other addresses when a server does not speak the present protocol. In the old one it
        // would read objects one by one, without the limit for one object.
        if (!open.contains(url.toString())) {
            throw fail(Failure.OTHER, "The server does not speak the present protocol of git over HTTPS.", null);
        }
        return new Connection(url);
    }

    /** Never through a proxy, so that nobody but the configured host is contacted. */
    @Override
    public HttpConnection create(URL url, Proxy proxy) throws IOException {
        return create(url);
    }

    private IOException fail(Failure failure, String message, IOException cause) {
        failed = new SourceFailed(failure, message, GitSource.withoutText(cause));
        return new IOException(message);
    }

    private interface Step<T> {
        T run() throws IOException;
    }

    private <T> T onTheNetwork(Step<T> step) throws IOException {
        reading.check();
        try {
            return step.run();
        } catch (IOException e) {
            throw fail(Failure.NOT_REACHED,
                    "The server cannot be reached (" + e.getClass().getSimpleName() + ").", e);
        }
    }

    private final class Connection extends JDKHttpConnection {

        Connection(URL url) throws IOException {
            super(url, Proxy.NO_PROXY);
            super.setInstanceFollowRedirects(false);
            // Asked only after the JDK's own check has failed. Without this a default of the process would be asked.
            super.setHostnameVerifier((host, session) -> false);
            // A packed answer would be unpacked after its bytes were counted.
            super.setRequestProperty("Accept-Encoding", "identity");
            key.ifPresent(value -> super.setRequestProperty(KEY_HEADER, value));
            if (trust.isPresent()) {
                try {
                    super.configure(null, new TrustManager[] {trust.get()}, null);
                } catch (GeneralSecurityException e) {
                    throw new IOException(e);
                }
            }
        }

        @Override
        public void setRequestProperty(String name, String value) {
            if (!name.equalsIgnoreCase("Accept-Encoding") && !name.equalsIgnoreCase(KEY_HEADER)) {
                super.setRequestProperty(name, value);
            }
        }

        @Override
        public void setInstanceFollowRedirects(boolean follow) {
            // Never.
        }

        @Override
        public void setHostnameVerifier(HostnameVerifier verifier) {
            // JGit calls this only to switch the check off.
        }

        @Override
        public void configure(KeyManager[] keys, TrustManager[] trusted, SecureRandom random) {
            // JGit calls this only to switch the check off.
        }

        @Override
        public OutputStream getOutputStream() throws IOException {
            return onTheNetwork(super::getOutputStream);
        }

        /** Lets only a plain 200 through. */
        @Override
        public int getResponseCode() throws IOException {
            int code = onTheNetwork(super::getResponseCode);
            if (code >= 300 && code < 400) {
                throw fail(Failure.MOVED, "The server sends Kiblet to another address (status " + code + ").", null);
            }
            if (code == 401 || code == 403) {
                throw fail(Failure.REFUSED, "The server refuses access (status " + code + ").", null);
            }
            if (code != 200) {
                throw fail(Failure.NOT_REACHED, "The server does not give the repository (status " + code + ").",
                        null);
            }
            for (var encoding : getHeaderFields("Content-Encoding")) {
                if (!encoding.equalsIgnoreCase("identity")) {
                    throw fail(Failure.OTHER, "The server sends a packed answer, which Kiblet did not ask for.", null);
                }
            }
            return code;
        }

        @Override
        public InputStream getInputStream() throws IOException {
            getResponseCode();
            return new Answer(onTheNetwork(super::getInputStream));
        }
    }

    /** Counts what is read. */
    private final class Answer extends InputStream {

        private final InputStream in;

        Answer(InputStream in) {
            this.in = in;
        }

        @Override
        public int read() throws IOException {
            var one = new byte[1];
            return read(one, 0, 1) < 0 ? -1 : one[0] & 0xFF;
        }

        @Override
        public int read(byte[] target, int start, int most) throws IOException {
            int count = onTheNetwork(() -> in.read(target, start, most));
            bytesLeft -= Math.max(count, 0);
            if (bytesLeft < 0) {
                throw fail(Failure.TOO_MUCH, "The server sends more than the limit allows.", null);
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            in.close();
        }
    }
}
