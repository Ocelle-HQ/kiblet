// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** issue 21 */
class ValuesTest {

    /** CRLF, LF, CR, VT, FF, NEL, U+2028 and U+2029. */
    static final List<String> LINE_ENDS = List.of("\r\n", "\n", "\r", "\u000b", "\f", "\u0085", "\u2028", "\u2029");

    @Test
    void everyFurtherLineBeginsWithTwoSpaces() {
        for (var end : LINE_ENDS) {
            assertEquals("one" + end + "  two", Values.indented("one" + end + "two"));
            assertEquals("one" + end + "  " + end + "  two", Values.indented("one" + end + end + "two"));
            assertEquals(end + "  one", Values.indented(end + "one"));
            assertEquals("one" + end + "  ", Values.indented("one" + end));
        }
    }

    /** CR and LF in the other order are two line ends. */
    @Test
    void onlyCrBeforeLfIsOneLineEndOfTwoCharacters() {
        assertEquals("one\n  \r  two", Values.indented("one\n\rtwo"));
        assertEquals("one\r  \r\n  two", Values.indented("one\r\r\ntwo"));
    }

    @Test
    void aValueWithoutALineEndStaysAsItIs() {
        for (var value : List.of("", "one", "  one\ttwo > three  ", "a\u00a0\u200d\ud83d\ude00b")) {
            assertEquals(value, Values.indented(value));
        }
    }
}
