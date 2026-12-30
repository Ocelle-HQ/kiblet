// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.RuleId;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class ProposalLimitsTest {

    private static final Instant START = Instant.parse("2030-01-01T10:00:00.250Z");
    private static final Identity KEY = new Identity("one (1)", Identity.Kind.AGENT);
    private static final Identity OTHER = new Identity("two (2)", Identity.Kind.AGENT);
    private static final Optional<RuleId> NEW = Optional.empty();
    private static final Optional<RuleId> OF_ONE = Optional.of(new RuleId(new UUID(0, 1)));
    private static final Optional<RuleId> OF_TWO = Optional.of(new RuleId(new UUID(0, 2)));

    private final AtomicReference<Instant> now = new AtomicReference<>(START);
    private final ProposalLimits limits = new ProposalLimits(now::get);

    private void count(int times, Identity by, Optional<RuleId> newVersionOf) {
        for (var time = 0; time < times; time++) {
            limits.count(by, newVersionOf);
        }
    }

    private String refused(Identity by, Optional<RuleId> newVersionOf) {
        return assertThrows(Tools.NotDone.class, () -> limits.count(by, newVersionOf)).getMessage();
    }

    private static String words(String limit, String next) {
        return "The limit is reached: one key can store " + limit + " in 24 hours. The next is possible at " + next
                + " (UTC). Nothing was stored. If a report is not finished, do not mark it as done.";
    }

    @Test
    void aKeyStoresTwoHundredInADay() {
        count(199, KEY, NEW);
        count(1, KEY, OF_ONE);

        assertEquals(words("200 proposals", "2030-01-02T10:00:01Z"), refused(KEY, NEW));
        assertEquals(200, limits.size());
        assertDoesNotThrow(() -> count(200, OTHER, NEW));
    }

    @Test
    void fiveOfThemCanBeNewVersionsOfOneRule() {
        count(5, KEY, OF_ONE);

        assertEquals(words("5 new versions of one rule", "2030-01-02T10:00:01Z"), refused(KEY, OF_ONE));
        assertDoesNotThrow(() -> count(5, KEY, OF_TWO));
        assertDoesNotThrow(() -> count(9, KEY, NEW));
        assertDoesNotThrow(() -> count(5, OTHER, OF_ONE));
        assertEquals(24, limits.size(), "a refusal is not counted");
    }

    @Test
    void theNextOneIsPossibleAtTheTimeThatIsTold() {
        count(1, KEY, OF_ONE);
        now.set(START.plusSeconds(60));
        count(4, KEY, OF_ONE);

        now.set(Instant.parse("2030-01-02T10:00:00.249Z"));
        refused(KEY, OF_ONE);
        now.set(Instant.parse("2030-01-02T10:00:00.250Z"));
        count(1, KEY, OF_ONE);
        assertEquals(words("5 new versions of one rule", "2030-01-02T10:01:01Z"), refused(KEY, OF_ONE));
    }

    @Test
    void ofBothLimitsTheOneThatLastsLongerIsTold() {
        count(1, KEY, NEW);
        now.set(START.plus(Duration.ofHours(1)));
        count(5, KEY, OF_ONE);
        count(194, KEY, NEW);

        assertEquals(words("5 new versions of one rule", "2030-01-02T11:00:01Z"), refused(KEY, OF_ONE));
        assertEquals(words("200 proposals", "2030-01-02T10:00:01Z"), refused(KEY, OF_TWO));

        count(5, OTHER, OF_ONE);
        count(195, OTHER, NEW);
        assertEquals(words("200 proposals", "2030-01-02T11:00:01Z"), refused(OTHER, OF_ONE));
    }

    @Test
    void whatIsOlderThanADayIsDroppedForEveryKey() {
        count(100, KEY, NEW);
        count(100, OTHER, NEW);
        now.set(START.plus(Duration.ofHours(24)));

        count(1, KEY, NEW);

        assertEquals(1, limits.size());
    }

    /** Many rounds: two calls that look before either of them has counted are not seen every time. */
    @Test
    void callsAtOnceCannotBothTakeTheLastPlace() throws Exception {
        var threads = 4;
        var together = new CyclicBarrier(threads);
        try (var calls = Executors.newFixedThreadPool(threads)) {
            for (var round = 0; round < 500; round++) {
                var full = new ProposalLimits(now::get);
                for (var time = 0; time < 199; time++) {
                    full.count(KEY, NEW);
                }
                Callable<Boolean> takes = () -> {
                    together.await();
                    try {
                        full.count(KEY, NEW);
                        return true;
                    } catch (Tools.NotDone _) {
                        return false;
                    }
                };
                var taken = 0;
                for (var call : calls.invokeAll(Collections.nCopies(threads, takes))) {
                    taken += call.get() ? 1 : 0;
                }
                assertEquals(1, taken);
            }
        }
    }
}
