// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class PartsTest {

    private static final String CHANGED = "\nThis has changed since your last call, or the arguments are different. "
            + "Here is the beginning again.";
    private static final Pattern MORE = Pattern.compile(" and more=\"([^\"]*)\"\\.$");

    private static String entry(char letter, int length) {
        return String.valueOf(letter).repeat(length);
    }

    private static String part(List<String> entries, String more) {
        return Parts.of("get_made_up", "Head", entries, more);
    }

    /** Null if nothing is left. */
    private static String valueIn(String part) {
        var more = MORE.matcher(part);
        return more.find() ? more.group(1) : null;
    }

    /** All parts, one after the other. */
    private static List<String> parts(String head, List<String> entries) {
        var parts = new ArrayList<String>();
        String more = null;
        do {
            parts.add(Parts.of("get_made_up", head, entries, more));
            more = valueIn(parts.getLast());
        } while (more != null);
        return parts;
    }

    @Test
    void aShortAnswerIsWhole() {
        assertEquals("Head\none\ntwo", part(List.of("one", "two"), null));
        assertEquals("Head", part(List.of(), null));
    }

    /** Each entry counts with its line end. */
    @Test
    void aPartIsFullAtItsLimitAndNotBefore() {
        var a = entry('a', 9_999);
        var b = entry('b', 9_999);
        var tooLong = entry('b', 10_000);

        assertEquals("Head\n" + a + "\n" + b, part(List.of(a, b), null));

        var first = part(List.of(a, tooLong), null);
        assertEquals("Head\n" + a + "\n\nEntries 1 to 1 of 2. NOT COMPLETE: call get_made_up again with the same "
                + "arguments and more=\"" + valueIn(first) + "\".", first);
        assertEquals("Head\n" + tooLong + "\n\nEntries 2 to 2 of 2.", part(List.of(a, tooLong), valueIn(first)));
    }

    /** The first 16 digits of the SHA-256 of the entries with a line end between them, from another program. */
    @Test
    void theValueIsMadeOfWhatIsShown() {
        assertEquals("1-6ef5155315f48e03", valueIn(part(List.of(entry('a', 15_000), entry('b', 15_000)), null)));
    }

    @Test
    void anEntryLongerThanAPartIsGivenWholeAndAlone() {
        var parts = parts("Head", List.of("one", entry('b', 30_000), "three", "four"));

        assertEquals(3, parts.size());
        assertTrue(parts.get(0).startsWith("Head\none\n\nEntries 1 to 1 of 4. NOT"));
        assertTrue(parts.get(1).startsWith("Head\n" + entry('b', 30_000) + "\n\nEntries 2 to 2 of 4. NOT"));
        assertEquals("Head\nthree\nfour\n\nEntries 3 to 4 of 4.", parts.get(2));
        assertTrue(part(List.of(entry('a', 30_000), "two"), null)
                .startsWith("Head\n" + entry('a', 30_000) + "\n\nEntries 1 to 1 of 2. NOT"));
    }

    @Test
    void thePartsTogetherAreExactlyTheWhole() {
        var entries = IntStream.range(0, 400).mapToObj(number -> number + entry('x', number * 37 % 900)).toList();

        var parts = parts("Head", entries);

        assertTrue(parts.size() > 5, "too few parts");
        var together = new StringBuilder();
        for (var part : parts) {
            assertTrue(part.length() < 20_200, "too long: " + part.length());
            together.append(part, "Head".length(), part.lastIndexOf("\n\nEntries "));
        }
        assertEquals("\n" + String.join("\n", entries), together.toString());
    }

    @Test
    void aValueThatWasNotGivenForThisIsAnsweredWithTheBeginning() {
        var entries = List.of(entry('a', 15_000), entry('b', 15_000), entry('c', 15_000));
        var first = part(entries, null);
        var good = valueIn(first);
        var fingerprint = good.substring(1);
        var again = "Head" + CHANGED + first.substring("Head".length());

        assertEquals("Head\n" + entries.get(1), part(entries, good).split("\n\n")[0]);
        for (var wrong : List.of("", "made up", "1", "0" + fingerprint, "-1" + fingerprint, "3" + fingerprint,
                "4" + fingerprint, "99999999999999999999" + fingerprint, "01" + fingerprint, good + " ",
                good.toUpperCase(), "1-0000000000000000")) {
            assertEquals(again, part(entries, wrong), wrong);
        }
    }

    @Test
    void aValueIsOldAsSoonAsAnythingIsDifferent() {
        var a = entry('a', 15_000);
        var b = entry('b', 15_000);
        var good = valueIn(part(List.of(a, b), null));

        // The rest can be shown at once now, and there may be nothing at all.
        assertEquals("Head" + CHANGED + "\n" + a, part(List.of(a), good));
        assertEquals("Head" + CHANGED, part(List.of(), good));
        for (var changed : List.of(List.of(a, b + "."), List.of(b, a), List.of("new", a, b), List.of(a, b, "new"))) {
            assertTrue(part(changed, good).startsWith("Head" + CHANGED + "\n" + changed.getFirst()));
        }
    }

    /** Kinds and what could not be used can fill many lines. Then less goes into a part, and nothing is lost. */
    @Test
    void withALongHeadTheAnswerStillHasItsLimit() {
        var entries = IntStream.range(0, 100).mapToObj(number -> number + entry('x', 500)).toList();
        for (var length : new int[] {3_000, 3_700, 5_000, 17_000}) {
            var head = entry('h', length);
            var parts = parts(head, entries);
            for (var part : parts) {
                assertTrue(part.length() <= 24_000, length + ": " + part.length());
            }
            var withNotice = Parts.of("get_made_up", head, entries, "old");
            assertTrue(withNotice.length() <= 24_000, length + ": " + withNotice.length());
            assertTrue(parts.getLast().contains("\n99" + entry('x', 500)));
        }
    }
}
