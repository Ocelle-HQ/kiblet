// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import dev.ocelle.kiblet.server.access.Waits.Answer;
import dev.ocelle.kiblet.server.access.Waits.Place;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(120)
class WaitsTest {

    private static final Place HERE = new Place.Address("192.0.2.1");
    private static final Place THERE = new Place.Address("192.0.2.2");
    private static final Place APP = new Place.SignIn(new UUID(0, 1));
    private static final Answer RIGHT = new Answer.Right();
    private static final Answer WRONG = new Answer.Wrong(false);
    private static final Answer WAIT_BEGINS = new Answer.Wrong(true);
    /** The short wait when a check runs for this place, or none is free. */
    private static final Answer BUSY = new Answer.Wait(1);

    private Instant now = Instant.parse("2026-01-05T09:30:00Z");
    private final Waits waits = new Waits(() -> now);

    @Test
    void the5thWrongOneBeginsAWaitThatDoublesUpTo15Minutes() {
        wrong(HERE, 4);

        for (var seconds : new int[] {1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 900, 900, 900}) {
            assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
            assertEquals(new Answer.Wait(seconds), refused(HERE));
            pass(Duration.ofSeconds(seconds).minusMillis(1));
            // Less than a second is told as one, never as none.
            assertEquals(new Answer.Wait(1), refused(HERE));
            pass(Duration.ofMillis(1));
        }
        assertEquals(RIGHT, waits.attempt(HERE, () -> true));
    }

    @Test
    void aWaitIsToldInWholeSecondsRoundedUp() {
        wrong(HERE, 7);

        pass(Duration.ofMillis(1));
        assertEquals(new Answer.Wait(4), refused(HERE));
        pass(Duration.ofMillis(999));
        assertEquals(new Answer.Wait(3), refused(HERE));
    }

    @Test
    void anAttemptDuringTheWaitChangesNothing() {
        wrong(HERE, 6);

        for (var i = 0; i < 100; i++) {
            assertEquals(new Answer.Wait(2), refused(HERE));
        }

        pass(Duration.ofSeconds(2));
        assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
        assertEquals(new Answer.Wait(4), refused(HERE));
    }

    /** A slow check does not use up the wait that it begins. */
    @Test
    void theWaitBeginsWhenTheCheckEnds() {
        wrong(HERE, 7);
        pass(Duration.ofSeconds(4));

        waits.attempt(HERE, () -> {
            pass(Duration.ofSeconds(3));
            return false;
        });

        assertEquals(new Answer.Wait(8), refused(HERE));
    }

    @Test
    void theRightPasswordSetsBackOnlyItsOwnPlace() {
        wrong(HERE, 4);
        wrong(THERE, 4);
        wrong(APP, 4);

        assertEquals(RIGHT, waits.attempt(HERE, () -> true));

        wrong(HERE, 4);
        assertEquals(WAIT_BEGINS, waits.attempt(THERE, () -> false));
        assertEquals(WAIT_BEGINS, waits.attempt(APP, () -> false));
    }

    @Test
    void aWaitThatBeganInTheFutureDoesNotCount() {
        wrong(HERE, 15);
        assertEquals(new Answer.Wait(900), refused(HERE));

        pass(Duration.ofMillis(-1));

        // The count stays.
        assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
        assertEquals(new Answer.Wait(900), refused(HERE));
    }

    @Test
    void aPlaceIsForgotten24HoursAfterItsLastAttempt() {
        wrong(HERE, 4);
        wrong(THERE, 4);
        pass(Duration.ofHours(24).minusMillis(1));
        assertEquals(WAIT_BEGINS, waits.attempt(THERE, () -> false));

        pass(Duration.ofMillis(1));

        wrong(HERE, 4);
        pass(Duration.ofSeconds(1));
        assertEquals(WAIT_BEGINS, waits.attempt(THERE, () -> false));
    }

    @Test
    void of10001AddressesTheOneWithTheOldestAttemptIsForgotten() {
        wrong(APP, 4);
        wrong(HERE, 3);
        wrong(THERE, 4);
        // Now HERE is no longer the oldest, although it came first.
        wrong(HERE, 1);
        for (var i = 0; i < 9_998; i++) {
            wrong(new Place.Address("test " + i), 1);
        }
        // These need no room among the addresses.
        for (var i = 0; i < 10_001; i++) {
            wrong(new Place.SignIn(new UUID(1, i)), 1);
        }
        wrong(new Place.Address("one more"), 1);

        assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
        wrong(THERE, 4);
        assertEquals(WAIT_BEGINS, waits.attempt(APP, () -> false));
    }

    /** Neither the limit nor the 24 hours may let a second check in beside it. */
    @Test
    void aPlaceWhoseCheckRunsIsNotForgotten() {
        assertEquals(WRONG, waits.attempt(HERE, () -> {
            for (var i = 0; i < 10_001; i++) {
                wrong(new Place.Address("test " + i), 1);
            }
            assertEquals(BUSY, refused(HERE));
            pass(Duration.ofHours(25));
            wrong(THERE, 1);
            assertEquals(BUSY, refused(HERE));
            pass(Duration.ofHours(-25));
            return false;
        }));
        wrong(HERE, 3);
        assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
    }

    @Test
    void ofTwoThreadsForOnePlaceOneChecks() throws Exception {
        wrong(HERE, 3);
        var isChecking = new CountDownLatch(1);
        var mayEnd = new CountDownLatch(1);
        try (var threads = Executors.newSingleThreadExecutor()) {
            var first = threads.submit(() -> waits.attempt(HERE, () -> {
                isChecking.countDown();
                return !await(mayEnd);
            }));
            try {
                await(isChecking);
                assertEquals(BUSY, refused(HERE));
            } finally {
                mayEnd.countDown();
            }
            assertEquals(WRONG, first.get());
        }
        // The refused attempt was not counted: this is the 5th.
        assertEquals(WAIT_BEGINS, waits.attempt(HERE, () -> false));
    }

    @Test
    void twoChecksForAddressesAndTwoForSignInsRunAtOnce() {
        whileBothChecksFor(HERE, THERE, () -> {
            var third = new Place.Address("192.0.2.3");
            assertEquals(BUSY, refused(third));
            whileBothChecksFor(APP, new Place.SignIn(new UUID(0, 2)),
                    () -> assertEquals(BUSY, refused(new Place.SignIn(new UUID(0, 3)))));
        });

        // It had no check, so it was not counted.
        wrong(new Place.Address("192.0.2.3"), 4);
    }

    /** It keeps its count, because it was counted before. But its place and its check are free again. */
    @Test
    void aCheckThatThrowsGivesEverythingBackAndStaysCounted() {
        for (var place : new Place[] {HERE, APP}) {
            for (var i = 0; i < 4; i++) {
                assertThrows(IllegalStateException.class, () -> waits.attempt(place, () -> {
                    throw new IllegalStateException("made by the test");
                }));
            }
            assertEquals(WAIT_BEGINS, waits.attempt(place, () -> false));
        }
        whileBothChecksFor(THERE, new Place.Address("192.0.2.3"), () -> {});
        whileBothChecksFor(new Place.SignIn(new UUID(0, 2)), new Place.SignIn(new UUID(0, 3)), () -> {});
    }

    @Test
    void someoneWhoNeverStopsFor24HoursLeavesOthersUntouched() {
        var checks = 0;
        for (var second = 0; second < 24 * 60 * 60; second++) {
            if (!(waits.attempt(HERE, () -> false) instanceof Answer.Wait)) {
                checks++;
            }
            if (second % 60 == 0) {
                assertEquals(RIGHT, waits.attempt(THERE, () -> true));
                assertEquals(RIGHT, waits.attempt(APP, () -> true));
            }
            pass(Duration.ofSeconds(1));
        }
        // The 15th comes after 1,027 seconds, then there is one every 15 minutes.
        assertEquals(15 + (24 * 60 * 60 - 1 - 1_027) / 900, checks);
    }

    /** Wrong passwords that begin no wait up to the 4th; after that each wait passes. */
    private void wrong(Place place, int times) {
        for (var i = 0; i < times; i++) {
            var answer = waits.attempt(place, () -> false);
            if (answer instanceof Answer.Wait(var seconds)) {
                pass(Duration.ofSeconds(seconds));
                answer = waits.attempt(place, () -> false);
            }
            assertEquals(i < 4 ? WRONG : WAIT_BEGINS, answer, "attempt " + (i + 1));
        }
    }

    private Answer refused(Place place) {
        return waits.attempt(place, () -> fail("the password was checked"));
    }

    private void whileBothChecksFor(Place one, Place two, Runnable work) {
        BooleanSupplier inner = () -> {
            work.run();
            return true;
        };
        assertEquals(RIGHT, waits.attempt(one, () -> {
            assertEquals(RIGHT, waits.attempt(two, inner));
            return true;
        }));
    }

    private void pass(Duration time) {
        now = now.plus(time);
    }

    private static boolean await(CountDownLatch latch) {
        try {
            return latch.await(1, TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
