// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.State;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StandingTest {

    @Test
    void forTheOwnerTheBestVersionDecides() {
        assertEquals(Standing.IN_FORCE, Standing.forOwner(List.of(State.WAITING, State.IN_FORCE, State.REPLACED)));
        assertEquals(Standing.WAITING, Standing.forOwner(List.of(State.REJECTED, State.WAITING)));
        assertEquals(Standing.CLOSED, Standing.forOwner(List.of(State.REJECTED, State.OUTDATED, State.WITHDRAWN)));
    }

    /** A yes that the project does not know of looks like none: its proposal still waits. */
    @ParameterizedTest
    @CsvSource({"WAITING, true, WAITING", "WAITING, false, WAITING", "REJECTED, false, CLOSED",
        "OUTDATED, true, CLOSED", "OUTDATED, false, CLOSED", "IN_FORCE, false, WAITING",
        "REPLACED, false, WAITING", "WITHDRAWN, false, WAITING",
        "IN_FORCE, true, CLOSED", "REPLACED, true, CLOSED", "WITHDRAWN, true, CLOSED"})
    void forAProjectAHiddenYesLooksLikeNone(State newest, boolean knowsOfAYes, Standing expected) {
        assertEquals(expected, Standing.ofProposal(newest, knowsOfAYes));
    }
}
