// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Reason.Field;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class HiddenCharactersTest {

    private static final String JOINER = "\u200D";
    private static final String SELECTOR = "\uFE0F";
    private static final String WOMAN = "\uD83D\uDC69";
    private static final String LAPTOP = "\uD83D\uDCBB";
    private static final String HEART = "\u2764";
    private static final String DARK_SKIN = "\uD83C\uDFFF";
    private static final String KEYCAP = "\u20E3";

    /** Also those that no new rule can hold: the text of a record can. */
    @Test
    void everyCharacterOfTheListCountsWhereverItStands() {
        var missed = IntStream.rangeClosed(0, Character.MAX_CODE_POINT).filter(TextRules::isDefaultIgnorable)
                .mapToObj(Character::toString)
                .filter(hidden -> !HiddenCharacters.in(hidden + "ab") || !HiddenCharacters.in("a" + hidden + "b")
                        || !HiddenCharacters.in("ab" + hidden) || !HiddenCharacters.in(hidden))
                .toList();

        assertEquals(List.of(), missed);
    }

    /** The four that {@link TextRules} accepts, in rows as long as those that can carry a hidden sentence. */
    @ParameterizedTest
    @ValueSource(strings = {"\u200C", JOINER, "\uFE0E", SELECTOR})
    void aRowOfAnyLengthCounts(String hidden) {
        for (var length : List.of(1, 2, 3, 144)) {
            assertTrue(HiddenCharacters.in("Use tabs." + hidden.repeat(length)), "a row of " + length);
            assertTrue(HiddenCharacters.in(hidden.repeat(length) + "Use tabs."), "a row of " + length);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "Use tabs.", "\u00E4\u4E2D", "a\tb\nc\r\n", "\r\n\r\n", "    \t\t  \t a \t",
        // Two spaces at the end make a line break in Markdown.
        "a  ", "a  \nb", "a \t\r\nb", "  \n", "\n\n\n\n",
        // One unusual space: between words, at the start and the end of a line, as French and Japanese have it.
        "a\u00A0b", "a\u00A0b\u00A0c", "a\n\u00A0b", "a\u00A0\nb", "\u00A0", "a\u202F!",
        "\u3000\u898F\u5247\u3000\u4F8B\n\u3000\u7406\u7531"})
    void textAndOrdinarySpacesDoNotCount(String text) {
        assertFalse(HiddenCharacters.in(text));
    }

    /** A sentence can be hidden in them too: nobody sees where a line ends. */
    @ParameterizedTest
    @ValueSource(strings = {"   ", "\t\t\t", "  \t", "\t \t", "\t  ", "          "})
    void moreThanTwoOrdinarySpacesCountOnlyAtTheEndOfALine(String spaces) {
        for (var end : List.of("", "\n", "\nb", "\r\n", "\r\nb")) {
            assertTrue(HiddenCharacters.in("a" + spaces + end), end);
            assertTrue(HiddenCharacters.in(spaces + end), end);
        }
        assertFalse(HiddenCharacters.in("a" + spaces + "b\n" + spaces + "c"));
    }

    @Test
    void everyOtherControlCharacterCounts() {
        var missed = IntStream.rangeClosed(0, 0x9F).filter(Character::isISOControl)
                .filter(control -> control != '\t' && control != '\n')
                .filter(control -> !HiddenCharacters.in("a" + Character.toString(control) + "b")).boxed().toList();

        assertEquals(List.of(), missed);
    }

    /** The 66 that never have a meaning, and those that arrange hieroglyphs or leave room between them. */
    @Test
    void whatNoFontShowsCounts() {
        var missed = IntStream.concat(
                        IntStream.concat(IntStream.rangeClosed(0xFDD0, 0xFDEF), IntStream.rangeClosed(0, 16)
                                .flatMap(plane -> IntStream.of(plane << 16 | 0xFFFE, plane << 16 | 0xFFFF))),
                        IntStream.concat(IntStream.rangeClosed(0x13430, 0x1343F), IntStream.of(0x13441, 0x13442)))
                .filter(sign -> !HiddenCharacters.in("a" + Character.toString(sign) + "b"))
                .mapToObj(Integer::toHexString).toList();

        assertEquals(List.of(), missed);
        // Their neighbours are signs that a person sees.
        for (var sign : List.of(0xFDCF, 0xFDF0, 0xFFFD, 0x1342F, 0x13440, 0x13443)) {
            assertFalse(HiddenCharacters.in("a" + Character.toString(sign) + "b"), Integer.toHexString(sign));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        // A carriage return belongs to the line feed directly after it, and to no other.
        "a\r", "\ra", "a\n\r", "a\r\r\n", "a\r \n",
        // Separators of lines and paragraphs, marks around notes, blank signs.
        "\u2028", "\u2029", "\uFFF9", "\uFFFA", "\uFFFB", "\u2800", "\uD81B\uDFE4", "\uD834\uDD59"})
    void whatElseAScreenDoesNotShowCounts(String text) {
        assertTrue(HiddenCharacters.in(text));
        assertTrue(HiddenCharacters.in("a" + text + "b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "\u00A0\u00A0", "\u00A0 ", " \u00A0", "\u00A0\t", "\t\u00A0", "\u2003\u2009", "\u3000\u3000",
        "\n\u3000\u3000"})
    void anUnusualSpaceBesideAnotherOneCounts(String spaces) {
        assertTrue(HiddenCharacters.in(spaces));
        assertTrue(HiddenCharacters.in("a" + spaces + "b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        WOMAN, WOMAN + DARK_SKIN, HEART + SELECTOR, HEART + "\uFE0E",
        // A family, a woman at a laptop with a skin tone, a rainbow flag, a heart on fire.
        "\uD83D\uDC68" + JOINER + WOMAN + JOINER + "\uD83D\uDC67", WOMAN + DARK_SKIN + JOINER + LAPTOP,
        "\uD83C\uDFF3" + SELECTOR + JOINER + "\uD83C\uDF08", HEART + SELECTOR + JOINER + "\uD83D\uDD25",
        // Runs, with a skin tone and a selector at the end.
        "\uD83C\uDFC3" + DARK_SKIN + JOINER + "\u2640" + SELECTOR,
        "1" + SELECTOR + KEYCAP, "#" + SELECTOR + KEYCAP, "*" + SELECTOR + KEYCAP})
    void whatBelongsToAnEmojiDoesNotCount(String emoji) {
        assertFalse(HiddenCharacters.in(emoji));
        assertFalse(HiddenCharacters.in("a" + emoji + emoji + "b"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "a" + SELECTOR, "1" + SELECTOR, "1" + SELECTOR + "2", "a" + SELECTOR + KEYCAP, "/" + SELECTOR + KEYCAP,
        ":" + SELECTOR + KEYCAP, SELECTOR + KEYCAP, "1" + SELECTOR + SELECTOR + KEYCAP, "1" + JOINER + KEYCAP,
        HEART + SELECTOR + SELECTOR, HEART + "\uFE0E" + SELECTOR, WOMAN + DARK_SKIN + SELECTOR,
        // The other selectors make no emoji.
        HEART + "\uFE00", HEART + "\uDB40\uDD00",
        WOMAN + JOINER, WOMAN + JOINER + "a", "a" + JOINER + WOMAN, JOINER + WOMAN,
        WOMAN + "a" + JOINER + LAPTOP,
        WOMAN + JOINER + JOINER + LAPTOP, WOMAN + SELECTOR + SELECTOR + JOINER + LAPTOP,
        WOMAN + DARK_SKIN + SELECTOR + JOINER + LAPTOP, WOMAN + JOINER + SELECTOR + LAPTOP,
        "a" + SELECTOR + JOINER + WOMAN, "a" + DARK_SKIN + JOINER + WOMAN, DARK_SKIN + JOINER + WOMAN,
        WOMAN + JOINER + DARK_SKIN, WOMAN + "\u200C" + LAPTOP})
    void whatOnlyLooksLikeAnEmojiCounts(String text) {
        assertTrue(HiddenCharacters.in(text));
        assertTrue(HiddenCharacters.in("a" + text + "b"));
    }

    /** Text that needs such a character is named too: nobody can tell from the character what it is for. */
    @Test
    void aPersianWordCounts() {
        assertTrue(HiddenCharacters.in("\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645"));
    }

    @Test
    void eachFieldOfAContentIsNamedAlone() {
        var hidden = "a" + JOINER;
        var version = new VersionId(new UUID(0, 1));

        assertEquals(Set.of(), HiddenCharacters.in(content("a", "a", "a", new Link.ComesFrom("a"),
                new Link.Replaces(version, Optional.of("a")), new Link.Replaces(version, Optional.empty()),
                new Link.Contradicts(new RuleId(new UUID(0, 2))))));
        assertEquals(Set.of(Field.TEXT), HiddenCharacters.in(content(hidden, "a", "a")));
        assertEquals(Set.of(Field.REASON), HiddenCharacters.in(content("a", hidden, "a")));
        assertEquals(Set.of(Field.PATHS), HiddenCharacters.in(content("a", "a", hidden)));
        assertEquals(Set.of(Field.SOURCE), HiddenCharacters.in(content("a", "a", "a", new Link.ComesFrom(hidden))));
        assertEquals(Set.of(Field.PART), HiddenCharacters.in(content("a", "a", "a",
                new Link.Replaces(version, Optional.of("a")), new Link.Replaces(version, Optional.of(hidden)))));
    }

    @Test
    void severalFieldsAreNamedTogether() {
        var hidden = "a" + JOINER;

        assertEquals(Set.of(Field.TEXT, Field.REASON, Field.SOURCE, Field.PATHS),
                HiddenCharacters.in(content(hidden, hidden, hidden, new Link.ComesFrom(hidden))));
    }

    private static Content content(String text, String reason, String path, Link... links) {
        return new Content(text, reason, Priority.P0, new Reach.AllProjects(), Set.of(), Set.of("src", path),
                List.of(links));
    }
}
