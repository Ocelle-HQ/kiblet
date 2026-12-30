// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class WindowTest {

    private static final Optional<Instant> COUNTED = Optional.empty();

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2030-01-01T10:00:00.250Z"));
    private final Window<String> window = new Window<>(now::get, 2);

    @Test
    void whatIsFullCountsNothingMoreAndSaysWhenTheNextIsPossible() {
        assertEquals(COUNTED, window.take("one"));
        now.set(Instant.parse("2030-01-01T11:00:00Z"));
        assertEquals(COUNTED, window.take("one"));

        assertEquals(Optional.of(Instant.parse("2030-01-02T10:00:01Z")), window.take("one"));
        assertEquals(COUNTED, window.take("another"));
        assertEquals(3, window.size());
    }

    @Test
    void theNextIsPossibleAfterExactlyADay() {
        window.take("one");
        now.set(Instant.parse("2030-01-01T11:00:00Z"));
        window.take("one");

        now.set(Instant.parse("2030-01-02T10:00:00.249Z"));
        assertEquals(Optional.of(Instant.parse("2030-01-02T10:00:01Z")), window.take("one"));
        now.set(Instant.parse("2030-01-02T10:00:00.250Z"));
        assertEquals(COUNTED, window.take("one"));
        // Not rounded: it is a whole second already.
        assertEquals(Optional.of(Instant.parse("2030-01-02T11:00:00Z")), window.take("one"));
    }

    @Test
    void aLookCountsNothing() {
        assertEquals(COUNTED, window.fullUntil("one"));
        assertEquals(0, window.size());
    }

    @Test
    void whatIsOlderThanADayIsDroppedForEveryKey() {
        window.take("one");
        window.take("another");
        now.set(Instant.parse("2030-01-02T10:00:00.250Z"));

        window.take("one");

        assertEquals(1, window.size());
    }

    @Test
    void ofManyAtOnceExactlyTheLimitGetsThrough() throws InterruptedException {
        // Each looks at the clock to see whether there is room, and again to note the time. The second look waits, so
        // that without turns all would see room before any has counted.
        var looked = new ThreadLocal<Boolean>();
        var slow = new Window<String>(() -> {
            if (looked.get() != null) {
                try {
                    Thread.sleep(20);
                } catch (InterruptedException stopped) {
                    throw new IllegalStateException(stopped);
                }
            }
            looked.set(true);
            return now.get();
        }, 2);
        var through = new AtomicInteger();

        var threads = IntStream.range(0, 20).mapToObj(_ -> Thread.ofPlatform().start(() -> {
            if (slow.take("one").isEmpty()) {
                through.incrementAndGet();
            }
        })).toList();
        for (var thread : threads) {
            thread.join();
        }

        assertEquals(2, through.get());
    }
}
