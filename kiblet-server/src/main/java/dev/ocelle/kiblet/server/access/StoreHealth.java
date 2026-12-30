// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.access.AccessStore;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * Up while the rules store and the access file answer. They are asked at most once in 10 seconds, by one request at a
 * time, so neither a flood of questions nor a slow store costs more than that. Reading a large source holds the rules
 * store for many seconds. That is no failure, so nobody waits long for the check, and it has a minute to end.
 */
final class StoreHealth implements HealthIndicator {

    private static final Logger LOG = LoggerFactory.getLogger(StoreHealth.class);
    private static final Duration KEPT = Duration.ofSeconds(10);
    private static final Duration HANGS = Duration.ofSeconds(60);
    /** Who asks may give up early. */
    private static final Duration USUAL_PATIENCE = Duration.ofSeconds(3);

    private final Runnable check;
    private final Duration patience;
    private final InstantSource clock;
    private Instant begun;
    private boolean isChecking;
    /** Not before the first check has ended. */
    private boolean isUp;
    private boolean isSaidToBeDown;

    /** Asks once and waits for it as long as a request, so that it is up when the server has started. */
    StoreHealth(Kiblet kiblet, AccessStore access, InstantSource clock) {
        this(() -> {
            kiblet.checkStore();
            access.owner();
        }, clock, USUAL_PATIENCE);
    }

    /** @param patience how long a request waits for the check that it began, before it gets the last answer */
    StoreHealth(Runnable check, InstantSource clock, Duration patience) {
        this.check = check;
        this.clock = clock;
        this.patience = patience;
        begin();
        if (!hasEnded()) {
            LOG.warn("The storage and the access file have not answered in {} seconds. The server starts all the same, "
                    + "and health is DOWN until they do.", patience.toSeconds());
        }
    }

    @Override
    public Health health() {
        if (begin()) {
            hasEnded();
        }
        return isUp() ? Health.up().build() : Health.down().build();
    }

    /** Runs the check, and says whether it ended while somebody waited. */
    private boolean hasEnded() {
        try {
            return Thread.startVirtualThread(this::check).join(patience);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private synchronized boolean begin() {
        var now = clock.instant();
        // Before the begin only when the clock was set back.
        if (isChecking || begun != null && !now.isBefore(begun) && now.isBefore(begun.plus(KEPT))) {
            return false;
        }
        begun = now;
        isChecking = true;
        return true;
    }

    private void check() {
        String failure = null;
        try {
            check.run();
        } catch (Throwable e) {
            failure = e.getCause() == null ? e.toString() : e + ", because of " + e.getCause();
        }
        end(failure);
    }

    /** @param failure null if the stores have answered */
    private synchronized void end(String failure) {
        isChecking = false;
        isUp = failure == null;
        if (isUp && isSaidToBeDown) {
            LOG.info("Health is UP again");
        } else if (!isUp && !isSaidToBeDown) {
            LOG.error("Health is DOWN: {}", failure);
        }
        isSaidToBeDown = !isUp;
    }

    private synchronized boolean isUp() {
        return isUp && !(isChecking && clock.instant().isAfter(begun.plus(HANGS)));
    }
}
