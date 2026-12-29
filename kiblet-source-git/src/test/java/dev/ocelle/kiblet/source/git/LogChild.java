// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import java.io.IOException;
import java.net.Proxy;
import java.net.URI;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Prints the whole log of a reading. Before it, the logger of the JDK's requests is made, used by a connection and
 * forgotten. Without {@link GitSources#keepKeyOutOfLogs} at the start, the JDK then goes on with a logger that the
 * module cannot reach.
 */
final class LogChild {

    private LogChild() {}

    /** Arguments: the folder for copies, the address, the file with the certificate to trust. */
    public static void main(String[] arguments) throws Exception {
        GitSources.keepKeyOutOfLogs();

        Logger.getLogger("sun.net.www.protocol.http.HttpURLConnection").setLevel(Level.ALL);
        try {
            URI.create(arguments[1]).toURL().openConnection(Proxy.NO_PROXY).getInputStream();
        } catch (IOException e) {
            // This connection does not trust the server. It only has to use the logger.
        }
        System.gc();

        var root = Logger.getLogger("");
        root.setLevel(Level.ALL);
        root.getHandlers()[0].setLevel(Level.ALL);
        var key = Sources.key(arguments[1]);
        try (var sources = GitSources.open(Path.of(arguments[0]), Sources.LIMITS, Set.of(key),
                Optional.of(TestCertificate.trust(Path.of(arguments[2]))))) {
            System.out.println(sources.source(key, Optional.of(() -> "made-up-key")).newest(Optional.empty()));
        }
    }
}
