// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class PropertyTest {

    private final String givenSeed = System.getProperty("seed");

    @AfterEach
    void restoreTheSeed() {
        if (givenSeed == null) {
            System.clearProperty("seed");
        } else {
            System.setProperty("seed", givenSeed);
        }
    }

    @Test
    void aFailureShowsItsSeedAndKeepsTheCause() {
        var cause = new AssertionError("never holds");

        var failure = assertThrows(AssertionError.class, () -> Property.check(17L, random -> {
            throw cause;
        }));

        assertTrue(failure.getMessage().contains("seed=17"), failure.getMessage());
        assertTrue(failure.getMessage().contains("-Pseed=17"), failure.getMessage());
        assertSame(cause, failure.getCause());
    }

    @Test
    void anErrorShowsItsSeedToo() {
        var failure = assertThrows(AssertionError.class, () -> Property.check(17L, random -> {
            throw new StackOverflowError();
        }));

        assertTrue(failure.getMessage().contains("seed=17"), failure.getMessage());
    }

    @Test
    void theSameSeedGivesTheSameValues() {
        assertEquals(values(5L), values(5L));
        assertNotEquals(values(5L), values(6L));
    }

    @Test
    void theSeedPropertySetsTheSeed() {
        System.setProperty("seed", "42");

        assertEquals(values(42L), values());
    }

    @Test
    void withoutTheSeedPropertyEachRunHasAFreshSeed() {
        System.clearProperty("seed");

        assertNotEquals(values(), values());
    }

    private static List<Long> values(long seed) {
        var values = new ArrayList<Long>();
        Property.check(seed, random -> values.add(random.nextLong()));
        return values;
    }

    private static List<Long> values() {
        var values = new ArrayList<Long>();
        Property.check(random -> values.add(random.nextLong()));
        return values;
    }
}
