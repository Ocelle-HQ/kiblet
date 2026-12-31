// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.follow;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.server.follow.Follower.Times;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class FollowerTest {

    private static final Duration NEVER = Duration.ofHours(1);
    private static final Duration SOON = Duration.ofMillis(1);
    /** Then only {@code changed} and {@code ask} lead to work. */
    private static final Times WHEN_ASKED = new Times(NEVER, NEVER, NEVER);

    private final BlockingQueue<String> begun = new LinkedBlockingQueue<>();
    private Follower<String> follower;

    @AfterEach
    void close() {
        if (follower != null) {
            follower.close();
        }
    }

    private void make(Times times, Predicate<String> work, String... keys) {
        follower = new Follower<>(List.of(keys), key -> {
            begun.add(key);
            return work.test(key);
        }, times);
    }

    /** Ends with null if the next one does not come. */
    private List<String> next(int count) throws InterruptedException {
        var next = new ArrayList<String>();
        do {
            next.add(begun.poll(10, TimeUnit.SECONDS));
        } while (next.size() < count && next.getLast() != null);
        return next;
    }

    /** Asks twice for the key {@code z}: whatever else is due would come between, because the keys take turns. */
    private void assertNothingElseIsDue() throws InterruptedException {
        for (var again = 0; again < 2; again++) {
            follower.ask("z");
            assertEquals(List.of("z"), next(1));
        }
        assertEquals(List.of(), List.copyOf(begun));
    }

    @Test
    void theRealTimes() {
        assertEquals(new Times(Duration.ofMinutes(10), Duration.ofSeconds(5), Duration.ofMinutes(10)), Times.REAL);
        assertEquals(List.of(5L, 10L, 20L, 40L, 80L, 160L, 320L, 600L, 600L), IntStream.rangeClosed(1, 9)
                .mapToObj(failures -> Duration.ofNanos(Times.REAL.nanosAfter(failures)).toSeconds()).toList());
        assertEquals(Duration.ofMinutes(10), Duration.ofNanos(Times.REAL.nanosAfter(Integer.MAX_VALUE)));
    }

    @Test
    void keysThatAreDueTakeTurns() throws Exception {
        var works = new AtomicInteger();
        make(WHEN_ASKED, key -> {
            // The first key is always due.
            if (key.equals("a") && works.incrementAndGet() < 4) {
                follower.ask("a");
                if (works.get() == 2) {
                    follower.ask("c");
                }
            }
            return true;
        }, "a", "b", "c", "z");

        follower.start();

        assertEquals(List.of("a", "b", "c", "z", "a", "c", "a", "a"), next(8));
        assertNothingElseIsDue();
    }

    @Test
    void whatCameBeforeTheStartIsServedByTheFirstWork() throws Exception {
        make(WHEN_ASKED, _ -> true, "a", "z");
        follower.changed();
        follower.ask("a");
        assertTrue(follower.ended());

        follower.start();

        assertEquals(List.of("a", "z"), next(2));
        assertNothingElseIsDue();
    }

    /** The work is held at its end, after all that it does. */
    @Test
    void whatComesDuringTheWorkLeadsToOneMore() throws Exception {
        var end = new Semaphore(0);
        make(WHEN_ASKED, key -> {
            if (key.equals("a")) {
                end.acquireUninterruptibly();
            }
            return true;
        }, "a", "z");
        follower.start();
        assertEquals(List.of("a"), next(1));

        follower.changed();
        follower.changed();
        end.release();
        assertEquals(List.of("z", "a"), next(2));
        follower.ask("a");
        follower.ask("a");
        end.release();
        assertEquals(List.of("a"), next(1));
        end.release();

        assertNothingElseIsDue();
    }

    /** At any moment: also between the end of the work and the wait. */
    @Test
    void noChangeIsLost() {
        var stored = new AtomicInteger();
        var served = new AtomicInteger();
        follower = new Follower<>(List.of("a"), _ -> {
            served.set(stored.get());
            return true;
        }, WHEN_ASKED);
        follower.start();

        for (var change = 1; change <= 20_000; change++) {
            stored.set(change);
            follower.changed();
            var end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (served.get() < change) {
                assertTrue(System.nanoTime() < end, "lost: change " + change);
                Thread.onSpinWait();
            }
        }
    }

    @Test
    void afterASuccessTheKeyIsDueAgainLater() throws Exception {
        var wait = Duration.ofMillis(30);
        var times = Collections.synchronizedList(new ArrayList<Long>());
        make(new Times(wait, NEVER, NEVER), _ -> times.add(System.nanoTime()), "a");
        follower.start();

        assertEquals(List.of("a", "a", "a"), next(3));
        await().until(() -> times.size() >= 3);
        assertTrue(times.get(1) - times.get(0) >= wait.toNanos());
        assertTrue(times.get(2) - times.get(1) >= wait.toNanos());
    }

    /** With a wait that doubles from 1 ms, the tenth is half a second and the thirtieth is six days. */
    @Test
    void theWaitsGrowAndAreCutShortButNotReset() throws Exception {
        var works = new AtomicInteger();
        make(new Times(NEVER, SOON, Duration.ofDays(100)), _ -> {
            // Five waits are waited for, and the others are cut short.
            if (works.incrementAndGet() > 5 && works.get() < 30) {
                follower.ask("a");
            }
            return false;
        }, "a");

        follower.start();

        assertFalse(next(30).contains(null));
        assertNull(begun.poll(50, TimeUnit.MILLISECONDS));
        follower.ask("a");
        assertEquals(List.of("a"), next(1));
        assertNull(begun.poll(50, TimeUnit.MILLISECONDS));
        follower.changed();
        assertEquals(List.of("a"), next(1));
        assertNull(begun.poll(50, TimeUnit.MILLISECONDS));
    }

    @Test
    void aSuccessResetsTheWaits() throws Exception {
        var works = new AtomicInteger();
        make(new Times(SOON, SOON, Duration.ofDays(100)), _ -> {
            if (works.incrementAndGet() < 30) {
                follower.ask("a");
            }
            return works.get() == 30;
        }, "a");

        follower.start();

        assertFalse(next(33).contains(null));
    }

    @Test
    void theWaitsHaveALongest() throws Exception {
        var works = new AtomicInteger();
        make(new Times(NEVER, SOON, Duration.ofMillis(2)), _ -> {
            if (works.incrementAndGet() < 30) {
                follower.ask("a");
            }
            return false;
        }, "a");

        follower.start();

        assertFalse(next(33).contains(null));
    }

    /** What reaches the handler of uncaught errors ends the server. */
    @Test
    void whateverIsThrownIsAFailureAndTheThreadLivesOn() throws Exception {
        var thrown = List.<Runnable>of(
                () -> {
                    throw new OutOfMemoryError("made up");
                },
                () -> {
                    throw new LinkageError("made up");
                },
                () -> {
                    throw new IllegalStateException("made up");
                });
        var works = new AtomicInteger();
        var threads = new LinkedBlockingQueue<Thread>();
        var uncaught = new LinkedBlockingQueue<Throwable>();
        var before = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((_, error) -> uncaught.add(error));
        try {
            make(new Times(NEVER, SOON, SOON), _ -> {
                threads.add(Thread.currentThread());
                var work = works.getAndIncrement();
                if (work < thrown.size()) {
                    thrown.get(work).run();
                }
                return true;
            }, "a");
            follower.start();

            assertFalse(next(thrown.size() + 1).contains(null), uncaught::toString);
            assertEquals(List.of(), List.copyOf(uncaught));
            assertEquals(1, threads.stream().distinct().count());
            assertFalse(follower.ended());
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(before);
        }
    }

    /** Started as the server starts it: a thread that is none itself passes that on. */
    @Test
    void theThreadHasANameAndIsADaemon() throws Exception {
        var seen = new LinkedBlockingQueue<Thread>();
        make(WHEN_ASKED, _ -> seen.add(Thread.currentThread()), "a");

        Thread.ofPlatform().daemon(false).start(follower::start).join();

        var thread = seen.poll(10, TimeUnit.SECONDS);
        assertEquals("follower", thread.getName());
        assertTrue(thread.isDaemon());
    }

    /** Some code sets the mark again after it was interrupted. */
    @Test
    void anInterruptThatTheWorkLeavesBehindReachesNoOtherWork() throws Exception {
        var interrupted = new LinkedBlockingQueue<Boolean>();
        make(new Times(NEVER, SOON, SOON), key -> {
            interrupted.add(Thread.currentThread().isInterrupted());
            Thread.currentThread().interrupt();
            return key.equals("a");
        }, "a", "b");

        follower.start();

        assertEquals(List.of("a", "b", "b", "b"), next(4));
        assertFalse(interrupted.contains(true));
    }

    /** For example from a helper of the work that is late. */
    @Test
    void anInterruptDuringAWaitDoesNotEndTheThread() throws Exception {
        var threads = new LinkedBlockingQueue<Thread>();
        make(WHEN_ASKED, _ -> threads.add(Thread.currentThread()), "a");
        follower.start();
        assertEquals(List.of("a"), next(1));
        var thread = threads.poll(10, TimeUnit.SECONDS);
        await().until(() -> thread.getState() == Thread.State.TIMED_WAITING);

        thread.interrupt();
        // The mark goes away when the wait ends. A change before that would hide a thread that ends.
        await().until(() -> !thread.isAlive()
                || thread.getState() == Thread.State.TIMED_WAITING && !thread.isInterrupted());
        assertFalse(follower.ended());
        follower.changed();

        assertEquals(List.of("a"), next(1));
    }

    @Test
    void aSecondStartMakesNoSecondThread() throws Exception {
        var end = new Semaphore(0);
        make(WHEN_ASKED, _ -> {
            end.acquireUninterruptibly();
            return true;
        }, "a", "b");
        follower.start();
        follower.start();

        assertEquals(List.of("a"), next(1));
        // A second thread would begin the other key.
        assertNull(begun.poll(50, TimeUnit.MILLISECONDS));
        end.release(2);
        assertEquals(List.of("b"), next(1));
    }

    @Test
    void closingInterruptsTheWorkAndDoesNotWaitForIt() throws Exception {
        var interrupted = new CountDownLatch(1);
        var end = new Semaphore(0);
        make(WHEN_ASKED, _ -> {
            try {
                end.acquire();
            } catch (InterruptedException _) {
                interrupted.countDown();
                end.acquireUninterruptibly();
            }
            return true;
        }, "a", "b");
        follower.start();
        assertEquals(List.of("a"), next(1));

        assertTimeoutPreemptively(Duration.ofSeconds(1), follower::close);

        assertTrue(interrupted.await(10, TimeUnit.SECONDS));
        assertFalse(follower.ended());
        follower.changed();
        end.release();
        await().until(follower::ended);
        assertEquals(List.of(), List.copyOf(begun));
    }

    @Test
    void closingEndsAWait() throws Exception {
        make(WHEN_ASKED, _ -> true, "a");
        follower.start();
        assertEquals(List.of("a"), next(1));

        follower.close();

        await().until(follower::ended);
    }

    @Test
    void afterClosingNothingStarts() {
        make(WHEN_ASKED, _ -> true, "a");
        follower.close();

        follower.start();

        assertTrue(follower.ended());
        assertEquals(List.of(), List.copyOf(begun));
    }
}
