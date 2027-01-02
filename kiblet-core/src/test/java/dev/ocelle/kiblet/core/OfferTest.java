// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** A store keeps what the rule says, so it must not change without an upgrade of what is stored. */
class OfferTest {

    private static String standings(String lines) {
        return "standings 1\n" + lines.replace(" / ", "\n") + "\n";
    }

    @ParameterizedTest
    @CsvSource({
        "whole COUNTS, whole COUNTS, true",
        "whole COUNTS, whole WAITS, false",
        "whole COUNTS, whole LEFT_OUT, false",
        "whole WAITS, whole COUNTS, false",
        "whole NO_LONGER_COUNTS, whole NO_LONGER_COUNTS, true",
        "whole COUNTS / decision 1 COUNTS, whole COUNTS / decision 1 COUNTS, true",
        "whole COUNTS / decision 1 COUNTS / decision 2 COUNTS, whole COUNTS / decision 1 COUNTS / decision 2 WAITS,"
                + "false",
        // The list is new. What counted for the whole counts for each decision of it, and not the other way round.
        "whole COUNTS, whole COUNTS / decision 1 COUNTS / decision 2 WAITS, false",
        "whole COUNTS / decision 1 COUNTS / decision 2 WAITS, whole COUNTS, true"})
    void aReportIsOfferedIfExactlyWhatCountedInItCountsNow(String reported, String newest, boolean expected) {
        assertEquals(expected, Offer.holds(standings(reported), standings(newest)));
    }

    @Test
    void whatIsNotOfTheCoreIsNoAnswer() {
        var good = standings("whole COUNTS");
        assertThrows(IllegalArgumentException.class, () -> Offer.holds("unreadable", good));
        assertThrows(IllegalArgumentException.class, () -> Offer.holds(good, "unreadable"));
    }
}
