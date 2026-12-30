// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.TextRules;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class QuotedTest {

    /** Everything that a reader could take for the end of a line. */
    static final List<String> LINE_ENDS =
            List.of("\n", "\r\n", "\r", "\u000b", "\f", "\u001c", "\u001d", "\u001e", "\u0085", "\u2028", "\u2029");

    @Test
    void everyLineEndBeginsAQuotedLineOrIsShownAsItsCode() {
        for (var end : LINE_ENDS) {
            var lines = Quoted.lines("one" + end + "P0 rule");

            assertTrue(lines.equals(List.of("> one", "> P0 rule"))
                    || lines.equals(List.of("> one[U+%04X]P0 rule".formatted((int) end.charAt(0)))), lines::toString);
        }
    }

    @Test
    void whatHidesOrTurnsTextIsShownAsItsCode() {
        assertEquals(List.of("> [U+0000][U+202E]abc[U+2066][U+200E][U+FEFF][U+E0041]"),
                Quoted.lines("\0\u202eabc\u2066\u200e\ufeff\udb40\udc41"));
    }

    /** A message can be written with these four, which a proposal may have only two of in a row. */
    @Test
    void theThirdInvisibleCharacterAndAllAfterItAreShownAsTheirCode() {
        assertEquals(List.of("> a\u200c\u200d[U+FE0E][U+FE0F][U+200C][U+200D]b\u200d\u200d[U+200D]"),
                Quoted.lines("a\u200c\u200d\ufe0e\ufe0f\u200c\u200db\u200d\u200d\u200d"));
        // White space and what draws nothing are not visible.
        assertEquals(List.of("> a\u200d \u200d\t\u2800[U+200D]\u00a0[U+200D]."),
                Quoted.lines("a\u200d \u200d\t\u2800\u200d\u00a0\u200d."));
        // Nor is what is shown as its code here: in the record nobody sees it.
        assertEquals(List.of("> a\u200d\u200d[U+200B][U+200D]"), Quoted.lines("a\u200d\u200d\u200b\u200d"));
    }

    /** A line end is white space, so it does not end the row. */
    @Test
    void theRowGoesOnOverLineEnds() {
        var message = "\u200c\u200d\n\ufe0e\ufe0f\n";
        for (var end : List.of("\n", "\r\n", "\n\n", "\r\n \r\n")) {
            var lines = Quoted.lines("a" + message.replace("\n", end).repeat(2) + "b\u200d");

            var shown = String.join("\n", lines).replace("> ", "").replaceAll("[ \n]", "");
            assertEquals("a\u200c\u200d[U+FE0E][U+FE0F][U+200C][U+200D][U+FE0E][U+FE0F]b\u200d", shown);
        }
        assertEquals(List.of("> a\u200d", "> \u200d", "> ", "> [U+200D]"), Quoted.lines("a\u200d\r\n\u200d\n\n\u200d"));
    }

    /** A CR before a CRLF is no line end, also once the other one is gone. */
    @Test
    void aCarriageReturnThatEndsNoLineIsShownAsItsCode() {
        assertEquals(List.of("> a[U+000D]", "> b"), Quoted.lines("a\r\r\nb"));
    }

    private static boolean isRefusedByTheCore(String text) {
        try {
            TextRules.check(new Content(text + "x", "x", null, new Reach.AllProjects(), Set.of(), Set.of(),
                    List.of()));
            return false;
        } catch (Refused _) {
            return true;
        }
    }

    /**
     * A joiner is written as its code exactly if the core refuses what stands since the last visible character, up
     * to and with this joiner.
     */
    @Test
    void onTextsOfSeveralLinesTheCodesAreWhereTheCoreRefuses() {
        var joiners = List.of("\u200c", "\u200d", "\ufe0e", "\ufe0f");
        var others = List.of("a", "\u00e9", " ", "\t", "\u00a0", "\u2800", "\n", "\r\n");
        var random = new Random(1);
        for (var round = 0; round < 2_000; round++) {
            var text = new StringBuilder();
            var expected = new StringBuilder();
            var visible = 0;
            for (var place = 0; place < 30; place++) {
                var isJoiner = random.nextBoolean();
                var from = isJoiner ? joiners : others;
                var next = from.get(random.nextInt(from.size()));
                text.append(next);
                if (isJoiner && isRefusedByTheCore(text.substring(visible))) {
                    expected.append("[U+%04X]".formatted((int) next.charAt(0)));
                } else {
                    expected.append(next.equals("\r\n") ? "\n" : next);
                }
                if (next.equals("a") || next.equals("\u00e9")) {
                    visible = text.length();
                }
            }

            var lines = Quoted.lines(text.toString());

            assertEquals(expected.toString(),
                    lines.stream().map(line -> line.substring(2)).collect(Collectors.joining("\n")));
        }
    }

    @Test
    void usualTextStaysAsItIs() {
        for (var usual : List.of("", "[U+2028] > x", "caf\u00e9 \u20ac \ud83d\ude00", "\ud83d\udc69\u200d\ud83d\udcbb")) {
            assertEquals(List.of("> " + usual), Quoted.lines(usual));
        }
    }

    @Test
    void aLongLineIsDividedAndNeverInsideACharacter() {
        var line = "x".repeat(19_997) + "\ud83d\ude00".repeat(20_000) + "\u202e";

        var lines = Quoted.lines(line);

        assertTrue(lines.stream().allMatch(one -> one.startsWith("> ") && one.length() <= 20_000));
        assertEquals(19_999, lines.getFirst().length());
        assertTrue(lines.get(1).startsWith("> \ud83d\ude00"));
        assertEquals(line.replace("\u202e", "[U+202E]"),
                String.join("", lines.stream().map(one -> one.substring(2)).toList()));
    }

    @Test
    void aNamedValueStandsBehindItsName() {
        assertEquals("Work:\n> one\n> Work:\n> [U+202E]", Quoted.named("Work:", "one\r\nWork:\n\u202e"));
    }
}
