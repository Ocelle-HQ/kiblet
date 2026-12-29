// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.random.RandomGenerator;

/** Runs a property many times with values from one seeded generator. */
final class Property {

    static final int RUNS = 1000;

    private Property() {
    }

    /** The seed is {@code -Pseed=<number>} when given, and fresh otherwise. */
    static void check(Consumer<RandomGenerator> property) {
        var given = System.getProperty("seed");
        check(given == null ? ThreadLocalRandom.current().nextLong() : Long.parseLong(given), property);
    }

    static void check(long seed, Consumer<RandomGenerator> property) {
        var random = new SplittableRandom(seed);
        for (int run = 1; run <= RUNS; run++) {
            try {
                property.accept(random);
            } catch (RuntimeException | Error failure) {
                throw new AssertionError(
                        "property failed in run " + run + " with seed=" + seed + "; repeat with -Pseed=" + seed,
                        failure);
            }
        }
    }
}
