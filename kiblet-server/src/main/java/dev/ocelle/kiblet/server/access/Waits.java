// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;

/**
 * Slows down wrong passwords, for each place on its own. Addresses and sign-ins have checks of their own, so a flood
 * of one kind does not take the checks of the other.
 */
public final class Waits {

    /** Where wrong passwords are counted. */
    public sealed interface Place {

        /** All visitors with the same text share one count. */
        record Address(String text) implements Place {}

        /** A sign-in, also one that has ended. */
        record SignIn(UUID id) implements Place {}
    }

    public sealed interface Answer {

        /** The password was not checked, and nothing was counted. At least 1 second. */
        record Wait(long seconds) implements Answer {}

        record Right() implements Answer {}

        /** Whether a wait began by it. */
        record Wrong(boolean waitBegan) implements Answer {}
    }

    private static final int FREE_WRONG_ONES = 4;
    private static final Duration LONGEST = Duration.ofMinutes(15);
    private static final Duration KEPT = Duration.ofHours(24);
    private static final int MOST_ADDRESSES = 10_000;
    private static final Answer.Wait BUSY = new Answer.Wait(1);

    private final InstantSource clock;
    private final Kind addresses = new Kind(MOST_ADDRESSES);
    private final Kind signIns = new Kind(Integer.MAX_VALUE);

    public Waits(InstantSource clock) {
        this.clock = clock;
    }

    /**
     * Runs the check of the password, unless this place has to wait. The attempt is counted before the check, so one
     * that ends with an exception stays counted. What is taken for a check is always given back.
     *
     * @param isRight true sets the count of this place back
     */
    public Answer attempt(Place place, BooleanSupplier isRight) {
        var kind = switch (place) {
            case Place.Address _ -> addresses;
            case Place.SignIn _ -> signIns;
        };
        var wait = begin(kind, place);
        if (wait != null) {
            return wait;
        }
        var right = false;
        var waitBegan = false;
        try {
            right = isRight.getAsBoolean();
        } finally {
            waitBegan = end(kind, place, right);
        }
        return right ? new Answer.Right() : new Answer.Wrong(waitBegan);
    }

    /** Null: the check may run. */
    private synchronized Answer.Wait begin(Kind kind, Place place) {
        var now = clock.instant();
        var count = kind.counts.get(place);
        if (count != null) {
            if (count.isChecking) {
                return BUSY;
            }
            var left = count.waitLeft(now);
            if (left.isPositive()) {
                return new Answer.Wait(left.plusNanos(999_999_999).toSeconds());
            }
        }
        if (!kind.freeChecks.tryAcquire()) {
            return BUSY;
        }
        kind.count(place, now);
        return null;
    }

    private synchronized boolean end(Kind kind, Place place, boolean right) {
        kind.freeChecks.release();
        if (right) {
            kind.counts.remove(place);
            return false;
        }
        var count = kind.counts.get(place);
        count.isChecking = false;
        if (count.attempts <= FREE_WRONG_ONES) {
            return false;
        }
        count.waitBegin = clock.instant();
        return true;
    }

    /** One kind of place. Used only under the lock of {@link Waits}. */
    private static final class Kind {

        private final Semaphore freeChecks = new Semaphore(2);
        /** The place with the oldest attempt comes first. */
        private final LinkedHashMap<Place, Count> counts = new LinkedHashMap<>();
        private final int most;

        private Kind(int most) {
            this.most = most;
        }

        /**
         * A place whose check runs is never forgotten, or a second check could begin beside it. After the clock was
         * set back, a place can stay longer than it must, behind a newer time.
         */
        private void count(Place place, Instant now) {
            for (var oldest = counts.values().iterator(); oldest.hasNext();) {
                var other = oldest.next();
                if (other.isChecking) {
                    continue;
                }
                if (now.isBefore(other.lastAttempt.plus(KEPT))) {
                    break;
                }
                oldest.remove();
            }
            var count = counts.getOrDefault(place, new Count());
            count.attempts++;
            count.isChecking = true;
            count.lastAttempt = now;
            count.waitBegin = null;
            counts.putLast(place, count);
            if (counts.size() > most) {
                counts.values().stream().filter(other -> !other.isChecking).findFirst()
                        .ifPresent(counts.values()::remove);
            }
        }
    }

    private static final class Count {

        private int attempts;
        private boolean isChecking;
        private Instant lastAttempt;
        private Instant waitBegin;

        /** A wait that began in the future does not count: the clock was set back. */
        private Duration waitLeft(Instant now) {
            if (waitBegin == null || now.isBefore(waitBegin)) {
                return Duration.ZERO;
            }
            // Beyond 10 doublings it is the longest wait anyway.
            var doublings = Math.min(attempts - FREE_WRONG_ONES - 1, 10);
            var wait = Duration.ofSeconds(1L << doublings);
            return Duration.between(now, waitBegin.plus(wait.compareTo(LONGEST) < 0 ? wait : LONGEST));
        }
    }
}
