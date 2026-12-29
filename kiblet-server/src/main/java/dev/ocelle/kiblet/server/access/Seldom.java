// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;

/** For a warning that a visitor can cause: at most once in 10 minutes, or whoever guesses would fill the log. */
public final class Seldom {

    private static final Duration BETWEEN = Duration.ofMinutes(10);

    private final InstantSource clock;
    private Instant last;

    public Seldom(InstantSource clock) {
        this.clock = clock;
    }

    /** True begins the next 10 minutes. */
    public synchronized boolean isTime() {
        var now = clock.instant();
        // Before the last one only when the clock was set back.
        if (last != null && !now.isBefore(last) && now.isBefore(last.plus(BETWEEN))) {
            return false;
        }
        last = now;
        return true;
    }
}
