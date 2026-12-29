// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.source.Cause.Kind;
import dev.ocelle.kiblet.core.source.Standing.How;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class StandingsTextTest {

    private static final Report.Differs NOTHING =
            new Report.Differs(false, false, List.of(), List.of(), List.of());

    /** Form 1 of the standings. Stores hold such texts: nobody may change this example, only add another. */
    private static final String STANDINGS_1 = "standings 1\n"
            + "whole COUNTS\n"
            + "decision 1 WAITS given\n"
            + "  ASKED 64 Reverses decision 1 of ADR-0045 and the default in its decision 2.\n"
            + "  ITSELF - Superseded in part by ADR-0064.\n"
            + "decision 2 NO_LONGER_COUNTS\n"
            + "  REPLACED 64 Supersedes decision 2 of ADR-0045.\n"
            + "decision 4 COUNTS given\n"
            + "differs section Context\n"
            + "differs section \n"
            + "differs decision 1\n"
            + "differs title\n"
            + "differs page-status\n"
            + "differs standing 4\n"
            + "earlier-question 5f0c0000-0000-0000-0000-000000000001\n";

    /** Form 1 of the messages. Stores hold such texts: nobody may change this example, only add another. */
    private static final String MESSAGES_1 = "messages 1\n"
            + "TOO_LARGE docs/adr/0007-x.md\n"
            + "NUMBER_TWICE docs/adr/0008 with spaces.md\n";

    private static Cause cause(Kind kind, int other, String sentence) {
        return new Cause(kind, OptionalInt.of(other), Optional.of(sentence));
    }

    @Test
    void theFixedExampleOfTheStandingsIsReadAndWritten() {
        var text = new StandingsText(List.of(
                new Standing(Point.WHOLE, How.COUNTS, List.of(), false),
                new Standing(Point.of(1), How.WAITS, List.of(
                        cause(Kind.ASKED, 64, "Reverses decision 1 of ADR-0045 and the default in its decision 2."),
                        new Cause(Kind.ITSELF, OptionalInt.empty(),
                                Optional.of("Superseded in part by ADR-0064."))), true),
                new Standing(Point.of(2), How.NO_LONGER_COUNTS,
                        List.of(cause(Kind.REPLACED, 64, "Supersedes decision 2 of ADR-0045.")), false),
                new Standing(Point.of(4), How.COUNTS, List.of(), true)),
                new Report.Differs(true, true, List.of("Context", ""), List.of(1), List.of(4)),
                Optional.of(new QuestionId(UUID.fromString("5f0c0000-0000-0000-0000-000000000001"))));

        assertEquals(text, StandingsText.read(STANDINGS_1));
        assertEquals(STANDINGS_1, text.write());
    }

    @Test
    void theFixedExampleOfTheMessagesIsReadAndWritten() {
        var messages = List.of(new Standings.Message("docs/adr/0007-x.md", FileFault.TOO_LARGE),
                new Standings.Message("docs/adr/0008 with spaces.md", FileFault.NUMBER_TWICE));

        assertEquals(messages, StandingsText.readMessages(MESSAGES_1));
        assertEquals(MESSAGES_1, StandingsText.writeMessages(messages));
        assertEquals(List.of(), StandingsText.readMessages(StandingsText.writeMessages(List.of())));
    }

    /** Form 1 with a word that came later. Stores hold such texts: nobody may change this example either. */
    @Test
    void theFixedExampleOfManyReasonsIsReadAndWritten() {
        var written = "standings 1\nwhole WAITS\n  MANY - 21 reasons (5f0c0000-0000-3000-8000-000000000001)\n";
        var text = new StandingsText(List.of(new Standing(Point.WHOLE, How.WAITS, List.of(new Cause(Kind.MANY,
                OptionalInt.empty(), Optional.of("21 reasons (5f0c0000-0000-3000-8000-000000000001)"))), false)),
                NOTHING, Optional.empty());

        assertEquals(text, StandingsText.read(written));
        assertEquals(written, text.write());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a\nwhole COUNTS given", "a\rb", "a\u0000b", "a\u0085b"})
    void aLineBreakOrControlCharacterIsNotWritten(String written) {
        var reason = new StandingsText(List.of(new Standing(Point.WHOLE, How.WAITS,
                List.of(cause(Kind.ASKED, 2, written)), false)), NOTHING, Optional.empty());
        assertThrows(IllegalArgumentException.class, reason::write);

        var messages = List.of(new Standings.Message(written, FileFault.TOO_LARGE));
        assertThrows(IllegalArgumentException.class, () -> StandingsText.writeMessages(messages));
    }

    /** A heading of a file can have a control character, but never a line break. */
    @Test
    void theNameOfASectionHasNoLineBreak() {
        assertThrows(IllegalArgumentException.class, section("a\nb")::write);
        assertEquals(section("a\u0001b"), StandingsText.read(section("a\u0001b").write()));
    }

    private static StandingsText section(String name) {
        return new StandingsText(List.of(), new Report.Differs(false, false, List.of(name), List.of(), List.of()),
                Optional.empty());
    }

    @ParameterizedTest
    @EnumSource(How.class)
    void everyWordForHowAPointStandsComesBack(How how) {
        assertComesBack(new Standing(Point.WHOLE, how, List.of(), true));
    }

    @ParameterizedTest
    @EnumSource(Kind.class)
    void everyKindOfReasonComesBack(Kind kind) {
        assertComesBack(new Standing(Point.WHOLE, How.WAITS,
                List.of(Cause.of(kind), cause(kind, 0, "  - 7 given  ")), false));
    }

    private static void assertComesBack(Standing standing) {
        var text = new StandingsText(List.of(standing), NOTHING, Optional.empty());

        assertEquals(text, StandingsText.read(text.write()));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "",
        "standings 1",
        "standings 2\nwhole COUNTS\n",
        "messages 1\nwhole COUNTS\n",
        "standings 1\nwhole COUNTS",
        "standings 1\nwhole\n",
        "standings 1\nwhole MAYBE\n",
        "standings 1\nwhole COUNTS taken\n",
        "standings 1\nwhole COUNTS given more\n",
        "standings 1\npart COUNTS\n",
        "standings 1\ndecision COUNTS\n",
        "standings 1\ndecision x COUNTS\n",
        "standings 1\n  ASKED 1 No point above.\n",
        "standings 1\nwhole WAITS\n  GUESSED 1 a\n",
        "standings 1\nwhole WAITS\n  ASKED\n",
        "standings 1\nwhole WAITS\n  ASKED x a\n",
        "standings 1\nwhole COUNTS\ndiffers colour\n",
        "standings 1\nwhole COUNTS\ndiffers decision x\n",
        "standings 1\nwhole COUNTS\nearlier-question 7\n",
        "standings 1\nwhole COUNTS\n\n",
    })
    void whatIsNotKnownIsAFailure(String text) {
        assertThrows(IllegalArgumentException.class, () -> StandingsText.read(text));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "messages 2\n", "standings 1\n", "messages 1\nLOST a.md\n", "messages 1\nTOO_LARGE\n",
        "messages 1\nTOO_LARGE a.md"})
    void messagesThatAreNotKnownAreAFailure(String text) {
        assertThrows(IllegalArgumentException.class, () -> StandingsText.readMessages(text));
    }
}
