// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProjectIdTest {

    private static final String RULE =
            "a project id has 1 to 63 characters, only a-z, 0-9 and hyphens, with a letter or digit first and last";

    @ParameterizedTest
    @ValueSource(strings = {"a", "7", "kiblet", "a-b", "a--b",
            "abcdefghij-abcdefghij-abcdefghij-abcdefghij-abcdefghij-abcdefgh"})
    void acceptsAValidTextUnchanged(String text) {
        assertEquals(text, new ProjectId(text).value());
    }

    @Test
    void theLongestAcceptedExampleHas63Characters() {
        assertEquals("a".repeat(63), new ProjectId("a".repeat(63)).value());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "-a", "a-", "A", "a_b", "a b", "\u00e4", "a\u0663", "kiblet\n"})
    void refusesAnythingElseAndStatesTheRule(String text) {
        assertEquals(RULE, assertThrows(IllegalArgumentException.class, () -> new ProjectId(text)).getMessage());
    }

    @Test
    void refuses64CharactersWithoutRepeatingThem() {
        var text = "a".repeat(64);
        assertEquals(RULE, assertThrows(IllegalArgumentException.class, () -> new ProjectId(text)).getMessage());
    }

    @Test
    void equalTextMeansEqualIdentifier() {
        var first = new ProjectId("kiblet");
        var second = new ProjectId(new String("kiblet"));

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }
}
