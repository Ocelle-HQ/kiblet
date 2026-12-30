// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Issue 9, criterion 7: what makes case 2 another case than case 1. */
class CaseTest {

    private static final String WORK = "https://example.org/shop-api/pull/42";
    private static final String PLACE = "src/export/Csv.java";

    @Test
    void bothPartsCount() {
        assertTrue(new Case(WORK, PLACE).isSame(new Case(WORK, PLACE)));
        assertFalse(new Case(WORK, PLACE).isSame(new Case("https://example.org/shop-api/pull/50", PLACE)));
        assertFalse(new Case(WORK, PLACE).isSame(new Case(WORK, "src/export/Xml.java")));
        assertFalse(new Case(WORK, PLACE).isSame(new Case(PLACE, WORK)));
    }

    @Test
    void theSamePlaceCanBeInOtherWork() {
        assertTrue(new Case(WORK, PLACE).isSamePlace(new Case("other", " " + PLACE)));
        assertFalse(new Case(WORK, PLACE).isSamePlace(new Case(WORK, "src/export/Xml.java")));
    }

    /** Space, tab, no-break space, ideographic space, line separator. */
    @ParameterizedTest
    @ValueSource(strings = {" ", "\t", "\u00A0", "\u3000", "\u2028", " \t\u00A0 "})
    void whiteSpaceAroundEitherPartDoesNotCount(String white) {
        assertSameWork("pull request 42", white + "pull request 42" + white);
        assertSamePlace("commit message", white + "commit message" + white);
    }

    @ParameterizedTest
    @ValueSource(strings = {"  ", "\t", "\u00A0", "\u3000", " \t\u00A0 "})
    void whiteSpaceInARowIsOneSpaceInWorkAndAsWrittenInPlace(String white) {
        assertSameWork("pull request 42", "pull" + white + "request 42");
        assertOtherPlace("commit message", "commit" + white + "message");
    }

    @Test
    void whiteSpaceThatSeparatesNothingElseStillCounts() {
        assertOtherWork("pull request 42", "pullrequest 42");
        assertOtherWork("pull request 42", "pull request 4 2");
        assertOtherPlace("commit message", "commitmessage");
    }

    @ParameterizedTest
    @CsvSource({"PR 42, pr 42", "#42, PR 42", "#42, 42", "#42, https://example.org/shop-api/pull/42",
            "https://example.org/shop-api/pull/42, https://example.org/shop-api/pull/42/",
            "https://example.org/shop-api/pull/42, http://example.org/shop-api/pull/42", "src/a.java, src/A.java",
            "src/a.java, ./src/a.java", "src/a.java, src/a.java:12"})
    void everyOtherCharacterCounts(String one, String other) {
        assertOtherWork(one, other);
        assertOtherPlace(one, other);
    }

    /** They look the same or like nothing, but they are no white space. In doubt the cases differ. */
    @ParameterizedTest
    @ValueSource(strings = {"caf\u00E9|cafe\u0301", "a|a\u200B", "a|a\uFEFF", "a|a\n", "a|\u0430", "a|\uFF41"})
    void charactersThatLookAlikeCount(String pair) {
        var both = pair.split("\\|");
        assertOtherWork(both[0], both[1]);
        assertOtherPlace(both[0], both[1]);
    }

    /** Both parts of the comparison take the same characters for white space. */
    @Test
    void whiteSpaceIsWhatUnicodeCallsASpaceAndTheTab() {
        for (var character = 0; character <= 0xFFFF; character++) {
            var isWhite = Character.isSpaceChar(character) || character == '\t';
            var text = String.valueOf((char) character);
            assertEquals(isWhite, new Case("a" + text + "b", PLACE).isSame(new Case("a b", PLACE)), text);
            assertEquals(isWhite, new Case(text, text).isSame(new Case("", "")), text);
        }
    }

    @Test
    void bothPartsStayAsWritten() {
        var written = new Case("  Pull  request 42 ", "\tsrc/a.java ");
        assertEquals("  Pull  request 42 ", written.work());
        assertEquals("\tsrc/a.java ", written.place());
    }

    private static void assertSameWork(String one, String other) {
        assertTrue(new Case(one, PLACE).isSame(new Case(other, PLACE)));
        assertTrue(new Case(other, PLACE).isSame(new Case(one, PLACE)));
    }

    private static void assertOtherWork(String one, String other) {
        assertFalse(new Case(one, PLACE).isSame(new Case(other, PLACE)));
        assertFalse(new Case(other, PLACE).isSame(new Case(one, PLACE)));
    }

    private static void assertSamePlace(String one, String other) {
        assertTrue(new Case(WORK, one).isSame(new Case(WORK, other)));
        assertTrue(new Case(WORK, other).isSamePlace(new Case(WORK, one)));
    }

    private static void assertOtherPlace(String one, String other) {
        assertFalse(new Case(WORK, one).isSame(new Case(WORK, other)));
        assertFalse(new Case(WORK, other).isSamePlace(new Case(WORK, one)));
    }
}
