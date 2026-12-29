// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.store.Store;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** What someone reads whose store makes a mistake. */
class RandomHistoriesFailureTest {

    private static final Pattern SEED = Pattern.compile("repeat it with -Pseed=(-?\\d+)\n");

    private final String given = System.getProperty("seed");

    @AfterEach
    void giveTheSeedBack() {
        useSeed(given);
    }

    @Test
    void aFailureNamesTheSeedThatRepeatsIt() {
        useSeed(null);
        var first = failure();
        var seed = SEED.matcher(first);
        assertTrue(seed.find(), first);

        useSeed(seed.group(1));
        // The sets of a content are printed in another order in another process, but not within one.
        assertEquals(first, failure());
        assertTrue(Pattern.compile("\nstep \\d+ of \\d+: \\w+\\[by=").matcher(first).find(), first);
        assertTrue(first.contains(" ==> expected: <"), first);
        assertTrue(first.contains("> but was: <"), first);
    }

    @Test
    void aSeedThatIsGivenRunsOnlyItsOneHistory() {
        useSeed("1");
        var places = new int[1];
        var histories = new RandomHistories() {
            @Override
            protected Supplier<Store> newPlace() {
                places[0]++;
                return MemoryStore::new;
            }
        };
        histories.historiesWithFreshSeedsAgreeWithTheModel();
        assertEquals(2, places[0], "one place with the steps of others, one without");
    }

    @Test
    void historiesRunAtTheSameTimeAndTheFirstFailureEndsTheRun() {
        useSeed(null);
        var threads = Math.min(4, Runtime.getRuntime().availableProcessors());
        var together = new CountDownLatch(threads);
        var places = new AtomicInteger();
        var histories = new RandomHistories() {
            @Override
            protected Supplier<Store> newPlace() {
                places.incrementAndGet();
                together.countDown();
                try {
                    assertTrue(together.await(10, TimeUnit.SECONDS), "the histories run one after the other");
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
                throw new IllegalStateException("no place left");
            }
        };
        var failure = assertThrows(AssertionError.class, histories::historiesWithFreshSeedsAgreeWithTheModel);
        assertTrue(failure.getMessage().endsWith("no place left"), failure.getMessage());
        assertEquals(threads, places.get(), "each thread stops at the first failure");
    }

    private static String failure() {
        var histories = new RandomHistories() {
            @Override
            protected Supplier<Store> newPlace() {
                return BrokenStores.losesAnEffect();
            }
        };
        return assertThrows(AssertionError.class, histories::historiesWithFreshSeedsAgreeWithTheModel).getMessage();
    }

    private static void useSeed(String seed) {
        if (seed == null) {
            System.clearProperty("seed");
        } else {
            System.setProperty("seed", seed);
        }
    }
}
