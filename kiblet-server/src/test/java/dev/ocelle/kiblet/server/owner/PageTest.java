// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.server.problem.Problem;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The size of a page, where the texts are made up: a server would take long to get so many. */
class PageTest {

    private record Entry(int number, String text) {}

    private static Page<Entry> page(List<Entry> all, String after) {
        return page("made-up list", all, after);
    }

    private static Page<Entry> page(String list, List<Entry> all, String after) {
        return Page.of(list, all.stream(), entry -> new Page.Place(entry.number(), ""),
                entry -> entry.text().length(), after, null);
    }

    private static List<Entry> entries(int... characters) {
        return Stream.iterate(0, at -> at < characters.length, at -> at + 1)
                .map(at -> new Entry(at, "a".repeat(characters[at]))).toList();
    }

    @Test
    void aPageEndsWhenItsTextsPassOneMillionCharacters() {
        var all = entries(400_000, 400_000, 400_000);

        var first = page(all, null);
        var second = page(all, first.next());

        assertEquals(all.subList(0, 2), first.items());
        assertNotNull(first.next());
        assertEquals(all.subList(2, 3), second.items());
        assertNull(second.next());
    }

    @Test
    void oneMillionCharactersFitOnOnePage() {
        var all = entries(600_000, 400_000);

        assertEquals(all, page(all, null).items());
    }

    @Test
    void anEntryThatIsLargerComesAloneAndWhole() {
        var all = entries(2_000_000, 1);

        var first = page(all, null);

        assertEquals(all.subList(0, 1), first.items());
        assertEquals(all.subList(1, 2), page(all, first.next()).items());
    }

    /** Each differs from the mark of a page in one thing only. */
    @Test
    void onlyTheExactMarkOfAPageCounts() {
        var all = entries(1_000_000, 1);
        var mark = page(all, null).next();
        var written = new String(Base64.getUrlDecoder().decode(mark), StandardCharsets.UTF_8);
        var digest = written.substring(0, written.indexOf(' '));
        assertEquals(digest + " 0 ", written);
        assertEquals(all.subList(1, 2), page(all, mark).items());

        var wrong = Stream.of("", digest, digest + " 0", digest + " x ", digest + " +0 ", digest + " -0 ",
                digest + " 00 ", digest + " \u0660 ", "0 " + written)
                .map(text -> encoded(text.getBytes(StandardCharsets.UTF_8))).toList();
        var notUtf8 = Arrays.copyOf(written.getBytes(StandardCharsets.UTF_8), written.length() + 1);
        notUtf8[written.length()] = (byte) 0xFF;
        for (var other : Stream.concat(wrong.stream(), Stream.of("*", mark + "=", encoded(notUtf8))).toList()) {
            var refused = assertThrows(Problem.class, () -> page(all, other), other);
            assertEquals("bad-request", refused.getMessage());
        }
        assertThrows(Problem.class, () -> page("another list", all, mark));
    }

    @Test
    void aMarkDoesNotGrowWithItsList() {
        var all = entries(1_000_000, 1);

        assertEquals(page("a", all, null).next().length(), page("a".repeat(5_000), all, null).next().length());
    }

    /** A page can wait for the store. If it kept the whole list meanwhile, a few calls would fill the memory. */
    @Test
    void aPageDoesNotKeepTheEntriesThatAreNotOnIt() {
        var items = page(entries(1_000_000, 1), null).items();

        // Java copies a part of another list here, but gives a list back that holds only its own entries.
        assertSame(items, List.copyOf(items));
    }

    private static String encoded(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
