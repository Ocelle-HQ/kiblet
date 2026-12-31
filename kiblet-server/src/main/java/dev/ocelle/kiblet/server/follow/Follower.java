// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.follow;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * Does the work of each key after every change, again after a failure, and again after some time without either. One
 * thread does it, one key at a time, and keys that are due take turns. What came before the work of a key begins is
 * served by it; what comes later leads to one more.
 */
public final class Follower<K> implements AutoCloseable {

    /**
     * @param first the wait after a first failure; it doubles with each further one in a row
     * @param longest the longest of these waits
     */
    public record Times(Duration afterSuccess, Duration first, Duration longest) {

        public static final Times REAL =
                new Times(Duration.ofMinutes(10), Duration.ofSeconds(5), Duration.ofMinutes(10));

        long nanosAfter(int failures) {
            var most = longest.toNanos();
            var wait = first.toNanos();
            for (var failure = 1; failure < failures && wait < most; failure++) {
                wait *= 2;
            }
            return Math.min(wait, most);
        }
    }

    /** Where one key stands. */
    private static final class Standing<K> {

        private final K key;
        /** Whether {@code start}, {@code changed} or {@code ask} came since its work last began. */
        private boolean asked = true;
        private long dueAt;
        private int failures;

        Standing(K key) {
            this.key = key;
        }
    }

    private final Map<K, Standing<K>> byKey = new LinkedHashMap<>();
    private final List<Standing<K>> inTurn;
    private final Predicate<K> work;
    private final Times times;

    /** Guards everything below, and the standings. No work is done under it. */
    private final Object lock = new Object();
    private Thread thread;
    private boolean closed;
    /** The place of the key whose turn was last. */
    private int last = -1;

    /** @param work whether it succeeded; whatever it throws is a failure */
    public Follower(Collection<K> keys, Predicate<K> work, Times times) {
        keys.forEach(key -> byKey.put(key, new Standing<>(key)));
        this.inTurn = List.copyOf(byKey.values());
        this.work = work;
        this.times = times;
    }

    /** All keys are due. A second call does nothing. */
    public void start() {
        synchronized (lock) {
            if (!closed && thread == null) {
                thread = Thread.ofPlatform().daemon().name("follower").start(this::run);
            }
        }
    }

    /** All keys are due. Returns at once. */
    public void changed() {
        synchronized (lock) {
            // No iterator: with too little memory for one no key would be due.
            for (var place = 0; place < inTurn.size(); place++) {
                inTurn.get(place).asked = true;
            }
            lock.notifyAll();
        }
    }

    /** This key is due. Returns at once. */
    public void ask(K key) {
        synchronized (lock) {
            byKey.get(key).asked = true;
            lock.notifyAll();
        }
    }

    /** No more work. The running work is interrupted and not waited for. */
    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            if (thread != null) {
                thread.interrupt();
            }
        }
    }

    /** Whether no thread of it runs. */
    public boolean ended() {
        synchronized (lock) {
            return thread == null || !thread.isAlive();
        }
    }

    /** Makes no objects outside the work: with too little memory for one the thread would end. */
    private void run() {
        for (var standing = next(); standing != null; standing = next()) {
            end(standing, succeeds(standing.key));
        }
    }

    private boolean succeeds(K key) {
        try {
            return work.test(key);
        } catch (Throwable _) {
            return false;
        }
    }

    /** Waits until a key is due, and begins its turn. Null once it is closed. */
    private Standing<K> next() {
        synchronized (lock) {
            while (!closed) {
                // What the last work left behind is not for the next one.
                Thread.interrupted();
                var now = System.nanoTime();
                var wait = Long.MAX_VALUE;
                for (var step = 1; step <= inTurn.size(); step++) {
                    var place = (last + step) % inTurn.size();
                    var standing = inTurn.get(place);
                    if (standing.asked || standing.dueAt - now <= 0) {
                        last = place;
                        standing.asked = false;
                        return standing;
                    }
                    wait = Math.min(wait, standing.dueAt - now);
                }
                try {
                    TimeUnit.NANOSECONDS.timedWait(lock, wait);
                } catch (InterruptedException _) {
                    // Closed, or something late from the work: the loop looks, and takes this back.
                    Thread.currentThread().interrupt();
                }
            }
            return null;
        }
    }

    private void end(Standing<K> standing, boolean succeeded) {
        synchronized (lock) {
            standing.failures = succeeded ? 0 : standing.failures + 1;
            standing.dueAt = System.nanoTime()
                    + (succeeded ? times.afterSuccess().toNanos() : times.nanosAfter(standing.failures));
        }
    }
}
