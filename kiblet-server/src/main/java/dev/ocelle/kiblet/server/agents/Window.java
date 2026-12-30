// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.time.temporal.ChronoUnit;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Counts one kind of what is stored, for 24 hours. Kept in memory, so a start of the server forgets it. What was
 * counted is not given back if the store then fails.
 *
 * @param <K> for whom it counts
 */
final class Window<K> {

    private static final Duration LENGTH = Duration.ofHours(24);

    private final InstantSource clock;
    private final int most;
    /** The oldest first. */
    private final Map<K, Deque<Instant>> counted = new HashMap<>();

    Window(InstantSource clock, int most) {
        this.clock = clock;
        this.most = most;
    }

    /** Counts one more. If it is full, it counts nothing and says when the next is possible. */
    synchronized Optional<Instant> take(K key) {
        var full = fullUntil(key);
        if (full.isEmpty()) {
            counted.computeIfAbsent(key, _ -> new ArrayDeque<>()).add(clock.instant());
        }
        return full;
    }

    /** Empty if one more is possible now. */
    synchronized Optional<Instant> fullUntil(K key) {
        var until = clock.instant().minus(LENGTH);
        counted.values().forEach(times -> times.removeIf(at -> !at.isAfter(until)));
        counted.values().removeIf(Deque::isEmpty);
        // Rounded up to a whole second, so that it is possible at the time that is told.
        return Optional.ofNullable(counted.get(key)).filter(times -> times.size() >= most)
                .map(times -> times.getFirst().plus(LENGTH).plusSeconds(1).minusNanos(1)
                        .truncatedTo(ChronoUnit.SECONDS));
    }

    /** How much is held. */
    synchronized int size() {
        return counted.values().stream().mapToInt(Deque::size).sum();
    }
}
