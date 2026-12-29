// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static dev.ocelle.kiblet.core.source.StandingsTest.THREE;
import static dev.ocelle.kiblet.core.source.StandingsTest.file;
import static dev.ocelle.kiblet.core.source.StandingsTest.read;
import static dev.ocelle.kiblet.core.source.StandingsTest.says;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.RecordReader.TextStatus;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Every row of section 6 and every cell of section 2 of the contract "what Kiblet reads in a record". */
class ContractExamplesTest {

    private static final String X = "[ADR-0001](0001-r.md)";

    @ParameterizedTest
    @CsvSource(delimiter = '|', emptyValue = "", value = {
        "''|counts|counts",
        "Supersedes X.|no longer counts|counts",
        "Supersedes ADR-0001.|no longer counts|counts",
        "Supersedes decision 2 of X.|2 no longer counts|counts",
        "Supersedes decisions 1 and 3 of X.|1 and 3 no longer count|counts",
        "Supersedes decision 9 of X.|question, whole|counts",
        "Supersedes X in part.|question, whole|counts",
        "Supersedes X. Only for new sites.|question, whole|counts",
        "Supersedes X; only for sites that opt in.|question, whole|counts",
        "Supersedes X except decision 2.|question, whole|counts",
        "Supersedes X as set out in decision 3 below.|question, whole|counts",
        "Supersedes X; its decision 3 explains why.|question, whole|counts",
        "Reverses decision 1 of X and the default in its decision 2.|question about 1 and 2|counts",
        "X is superseded by this record.|question, whole|counts",
        "ADR-0001 is replaced by ADR-0002.|question, whole|counts",
        "Supercedes X.|no longer counts|counts",
        "Supersedes [ADR-0001](https://git.example/adr/0001-r.md).|question, whole|counts",
        "Supersedes [the cache lifetime](0001-r.md).|question, whole|counts",
        "Supersedes [ADR-0001](0001-r.md#part).|question, whole|counts",
        "Does not supersede X.|counts|counts",
        "Does not supersede X except decision 2.|question, whole|counts",
        "Amends decision 1 of X.|counts|counts",
        "Supersedes the previous logging decision.|counts|question, whole",
        "Supersedes ADRs 1 and 3.|counts|question, whole",
        "Supersedes ADR-0099.|counts|question, whole",
        "Superseded in part by ADR-0003.|counts|question, whole",
        "Builds on X. It supersedes that record.|counts|counts",
    })
    void whatRecordTwoSays(String says, String one, String two) {
        assertStand(says, one, two, "counts");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Does not supersede ADR-0003, but supersedes X.|question, whole|counts|question, whole",
        "Superseded, see ADR-0003.|counts|question, whole|question, whole",
    })
    void whatRecordTwoSaysAboutTwoRecords(String says, String one, String two, String three) {
        assertStand(says, one, two, three);
    }

    private static void assertStand(String says, String one, String two, String three) {
        var standings = read(file(1, "Accepted."), file(2, "Accepted. " + says.replace("X", X)),
                file(3, "Accepted."));

        assertEquals(one, says(standings, 1));
        assertEquals(two, says(standings, 2));
        assertEquals(three, says(standings, 3));
    }

    @Test
    void recordTwoIsProposed() {
        var standings = read(file(1, "Accepted."), file(2, "Proposed. Supersedes " + X + "."));

        assertEquals("counts", says(standings, 1));
        assertEquals("not accepted yet", says(standings, 2));
    }

    @Test
    void thePageStatusOfRecordTwoIsSuperseded() {
        var standings = read(file(1, "Accepted."), file(2, "superseded", "Accepted. Supersedes " + X + ".", THREE));

        assertEquals("question, whole", says(standings, 1));
        assertEquals("question, whole", says(standings, 2));
    }

    @Test
    void recordThreeSupersedesRecordTwo() {
        var standings = read(file(1, "Accepted."), file(2, "Accepted. Supersedes " + X + "."),
                file(3, "Accepted. Supersedes ADR-0002."));

        assertEquals("question, whole", says(standings, 1));
        assertEquals("no longer counts", says(standings, 2));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "question about 2|1. One.\n2. Two. Superseded by ADR-0002 (2026-05-01).\n3. Three.|",
        "2 no longer counts|1. One.\n2. Two. Superseded by ADR-0002 (2026-05-01).\n3. Three.|"
                + "Supersedes decision 2 of X.",
        "question, whole|One. Superseded by ADR-0002.|",
        "counts|1. One.\n2. Revoked keys are refused at once.|",
    })
    void whatRecordOneSaysAboutItself(String row) {
        var cells = row.split("\\|", -1);

        assertEquals(cells[0], says(read(file(1, "active", "Accepted.", cells[1]),
                file(2, "Accepted. " + cells[2].replace("X", X))), 1));
    }

    /** The table of section 2: the page status, then one cell for each text status. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "active|counts|not accepted yet|question|question|question|question",
        "durable|counts|question|question|question|question|question",
        "draft|question|not accepted yet|not accepted yet|question|question|question",
        "superseded|question|question|question|no longer counts|question|question",
        "deprecated|question|question|question|no longer counts|no longer counts|question",
    })
    void howARecordStands(String page, String accepted, String proposed, String draft, String superseded,
            String ended, String other) {
        assertCell(accepted, page, TextStatus.ACCEPTED, "Accepted.");
        assertCell(proposed, page, TextStatus.PROPOSED, "Proposed.");
        assertCell(draft, page, TextStatus.DRAFT, "Draft.");
        assertCell(superseded, page, TextStatus.SUPERSEDED_BY, "Superseded by ADR-0002.");
        for (var word : List.of("Deprecated.", "Rejected.", "Withdrawn.")) {
            assertCell(ended, page, TextStatus.ENDED, word);
        }
        assertCell(other, page, TextStatus.OTHER, "In force.");
    }

    private static void assertCell(String expected, String page, TextStatus textStatus, String status) {
        var standings = read(file(1, page, status, THREE), file(2, "Accepted."));

        assertEquals(textStatus, standings.records().get(1).adr().textStatus());
        assertEquals(expected.equals("question") ? "question, whole" : expected, says(standings, 1),
                page + ", " + status);
    }

    @Test
    void theThreeRealRecords() {
        var standings = read(real("0045-frame-width-token.md"), real("0064-default-frame-cap.md"),
                real("0095-full-width-frame-default.md"));

        assertEquals(List.of(), standings.messages());
        assertEquals("question about 1 and 2 and 3", says(standings, 45));
        assertEquals(6, standings.records().get(45).adr().decisions().size());
        assertEquals("question, whole", says(standings, 64));
        assertEquals("counts", says(standings, 95));
    }

    private static TextFile real(String name) {
        try (var in = ContractExamplesTest.class.getResourceAsStream("/doc-kitty/docs/adr/" + name)) {
            return new TextFile("docs/adr/" + name, new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
