// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import java.time.Duration;

/**
 * How long a publication waits. Only tests use others than {@link #REAL}.
 *
 * @param connect until there is a connection
 * @param answer until the whole answer of one call is read
 * @param publication for all calls of one publication together
 * @param often between two questions about an upload, at first
 * @param seldom between two such questions later
 */
public record CharterLimits(Duration connect, Duration answer, Duration publication, Duration often,
        Duration seldom) {

    public static final CharterLimits REAL = new CharterLimits(Duration.ofSeconds(5), Duration.ofSeconds(30),
            Duration.ofMinutes(2), Duration.ofMillis(100), Duration.ofSeconds(1));
}
