// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PasswordsTest {

    private final Passwords passwords = new Passwords(4);

    @Test
    void aPasswordMatchesOnlyItsOwnHash() {
        var hash = passwords.hash(new Secret("fake password 1"));

        assertTrue(hash.startsWith("$2a$04$"), hash);
        assertFalse(hash.contains("fake"));
        assertTrue(passwords.matches(new Secret("fake password 1"), hash));
        assertFalse(passwords.matches(new Secret("fake password 2"), hash));
        assertNotEquals(hash, passwords.hash(new Secret("fake password 1")));
    }

    @Test
    void charactersAreCodePointsAndBytesAreUtf8() {
        var smile = "\uD83D\uDE00";

        assertFalse(passwords.isAllowed(new Secret("x".repeat(14))));
        assertTrue(passwords.isAllowed(new Secret("x".repeat(15))));
        assertFalse(passwords.isAllowed(new Secret(smile.repeat(14))));
        assertTrue(passwords.isAllowed(new Secret(smile.repeat(15))));

        assertTrue(passwords.isAllowed(new Secret("x".repeat(72))));
        assertFalse(passwords.isAllowed(new Secret("x".repeat(73))));
        assertTrue(passwords.isAllowed(new Secret(smile.repeat(18))));
        assertFalse(passwords.isAllowed(new Secret(smile.repeat(18) + "x")));
    }

    @Test
    void bothUnicodeFormsOfALetterAreOnePassword() {
        var one = new Secret("fake caf\u00E9 12345");
        var two = new Secret("fake cafe\u0301 12345");

        assertTrue(passwords.matches(two, passwords.hash(one)));
        assertTrue(passwords.matches(one, passwords.hash(two)));
        // 14 characters and an accent of its own are still 14.
        assertFalse(passwords.isAllowed(new Secret("x".repeat(13) + "e\u0301")));
    }

    /** BCrypt alone looks at the first 72 bytes only. */
    @Test
    void whatComesAfterByte72IsNotOverlooked() {
        var hash = passwords.hash(new Secret("x".repeat(72)));

        assertFalse(passwords.matches(new Secret("x".repeat(72) + "a"), hash));
        assertFalse(passwords.matches(new Secret("x".repeat(72) + "b"), hash));
    }

    /** A check against this hash would take minutes. */
    @ParameterizedTest
    @ValueSource(ints = {0, 14, 73})
    void noHashIsComputedForAPasswordThatBreaksTheRule(int length) {
        var slow = passwords.hash(new Secret("x".repeat(15))).replace("$04$", "$22$");

        assertFalse(assertTimeoutPreemptively(Duration.ofSeconds(30),
                () -> passwords.matches(new Secret("x".repeat(length)), slow)));
    }

    /** Bringing this text into one form takes 40 seconds on a fast computer. */
    @Test
    void aFarTooLongPasswordIsRefusedBeforeItIsBroughtIntoOneForm() {
        var hash = passwords.hash(new Secret("x".repeat(15)));
        var slow = new Secret("a" + "\u0315".repeat(130_000) + "\u0316".repeat(130_000));

        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            assertFalse(passwords.matches(slow, hash));
            assertFalse(passwords.isAllowed(slow));
            assertThrows(IllegalArgumentException.class, () -> passwords.hash(slow));
        });
    }

    /** No letter has more parts than this one: 4, and 3 bytes when they are one. */
    @Test
    void aPasswordOfLettersInPartsIsMeasuredInOneForm() {
        var letter = "\u03B1\u0313\u0300\u0345";

        assertTrue(passwords.isAllowed(new Secret(letter.repeat(24))));
        assertFalse(passwords.isAllowed(new Secret(letter.repeat(25))));
    }

    @Test
    void aPasswordThatBreaksTheRuleGetsNoHashAndIsNotInTheMessage() {
        var failure = assertThrows(IllegalArgumentException.class, () -> passwords.hash(new Secret("fake short")));

        assertFalse(failure.getMessage().contains("fake short"));
    }

    @Test
    void theTextFormOfASecretShowsNothing() {
        assertEquals("Secret[]", new Secret("fake password 1").toString());
        assertEquals("fake password 1", new Secret("fake password 1").text());
    }
}
