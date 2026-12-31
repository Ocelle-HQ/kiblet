// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;

/** The released service that {@code ./gradlew charterTest} is given. */
@Tag("charter")
class RealCharterTest extends CharterServiceContract {

    static final URI ADDRESS = URI.create(System.getProperty("charter", ""));
    static final Path TOKEN_FILE = Path.of(System.getProperty("charterToken", ""));

    @Override
    URI address() {
        return ADDRESS;
    }

    @Override
    String token() {
        return readToken();
    }

    static String readToken() {
        try {
            return Files.readString(TOKEN_FILE).strip();
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }
}
