// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import java.time.Duration;

/**
 * The limits that an operator or a test can change.
 *
 * @param fetch   the most bytes of one fetch
 * @param time    the longest time of one reading
 * @param files   the most ".md" files in a folder
 * @param text    the most bytes of all these files together
 * @param entries the most entries of the folder and everything below it
 */
record Limits(long fetch, Duration time, int files, long text, int entries) {

    static Limits of(long fetch, Duration time) {
        return new Limits(fetch, time, 2_000, 32L << 20, 1_000_000);
    }
}
