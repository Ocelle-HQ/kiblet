// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.random.RandomGenerator;
import org.junit.jupiter.api.Test;

class ProjectIdPropertyTest {

    private static final String LETTERS_AND_DIGITS = "abcdefghijklmnopqrstuvwxyz0123456789";
    private static final String ALLOWED = LETTERS_AND_DIGITS + "-";

    @Test
    void everyValidTextIsAcceptedAndKeptUnchanged() {
        Property.check(random -> {
            var text = validText(random, 63);
            assertEquals(text, new ProjectId(text).value(), text);
        });
    }

    @Test
    void everyTextWithOneCharacterOutsideTheAllowedSetIsRefused() {
        Property.check(random -> {
            // At most 62 characters, so that a two-unit character does not make the text too long.
            var valid = validText(random, 62);
            int at = random.nextInt(valid.length());
            var text = valid.substring(0, at) + Character.toString(outsider(random)) + valid.substring(at + 1);
            assertThrows(IllegalArgumentException.class, () -> new ProjectId(text), text);
        });
    }

    @Test
    void equalTextsAreEqual() {
        Property.check(random -> {
            var text = validText(random, 63);
            var first = new ProjectId(text);
            var second = new ProjectId(new String(text));
            assertEquals(first, second, text);
            assertEquals(first.hashCode(), second.hashCode(), text);
        });
    }

    private static String validText(RandomGenerator random, int longest) {
        int length = random.nextInt(1, longest + 1);
        var text = new StringBuilder();
        for (int i = 0; i < length; i++) {
            var set = i == 0 || i == length - 1 ? LETTERS_AND_DIGITS : ALLOWED;
            text.append(set.charAt(random.nextInt(set.length())));
        }
        return text.toString();
    }

    /** Half from ASCII, where the near misses are, and half from all of Unicode. */
    private static int outsider(RandomGenerator random) {
        int bound = random.nextBoolean() ? 128 : Character.MAX_CODE_POINT + 1;
        int character;
        do {
            character = random.nextInt(bound);
        } while (ALLOWED.indexOf(character) >= 0);
        return character;
    }
}
