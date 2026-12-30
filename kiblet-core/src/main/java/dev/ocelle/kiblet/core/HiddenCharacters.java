// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.Reason.Field;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * Finds characters that a screen normally does not show, so that a person can be told of them before a yes. A text
 * can carry a sentence in them that only a program reads. Those that belong to an emoji do not count, and neither does
 * one unusual space alone. Ordinary spaces and tabs count only at the end of a line or of the text, and only more than
 * two: two make a line break in Markdown. Inside a line a person sees the gap. A language that needs such a character
 * is named too: the character does not tell what it is there for.
 */
public final class HiddenCharacters {

    private static final int JOINER = 0x200D;
    private static final int KEYCAP = 0x20E3;

    private HiddenCharacters() {}

    public static boolean in(String text) {
        var characters = text.codePoints().toArray();
        return IntStream.range(0, characters.length).anyMatch(at -> isHidden(characters, at));
    }

    /** The fields that have one: {@code TEXT}, {@code REASON}, {@code SOURCE}, {@code PART} and {@code PATHS}. */
    public static Set<Field> in(Content content) {
        var fields = EnumSet.noneOf(Field.class);
        if (in(content.text())) {
            fields.add(Field.TEXT);
        }
        if (in(content.reason())) {
            fields.add(Field.REASON);
        }
        if (content.paths().stream().anyMatch(HiddenCharacters::in)) {
            fields.add(Field.PATHS);
        }
        content.links().stream().flatMap(link -> in(link).stream()).forEach(fields::add);
        return fields;
    }

    private static Optional<Field> in(Link link) {
        return switch (link) {
            case Link.ComesFrom from -> Optional.of(Field.SOURCE).filter(_ -> in(from.text()));
            case Link.Replaces replaces -> replaces.part().filter(HiddenCharacters::in).map(_ -> Field.PART);
            case Link.Contradicts _ -> Optional.empty();
        };
    }

    private static boolean isHidden(int[] characters, int at) {
        var character = characters[at];
        return switch (character) {
            case '\n' -> false;
            case ' ', '\t' -> isLineEnd(characters, at + 1) && isTabOrSpace(characters, at - 1)
                    && isTabOrSpace(characters, at - 2);
            case '\r' -> at + 1 == characters.length || characters[at + 1] != '\n';
            // Separators of lines and paragraphs, marks around notes, signs that are blank.
            case 0x2028, 0x2029, 0xFFF9, 0xFFFA, 0xFFFB, 0x2800, 0x13441, 0x13442, 0x16FE4, 0x1D159 -> true;
            default -> Character.isISOControl(character) || TextRules.isHieroglyphControl(character)
                    || TextRules.isNoncharacter(character)
                    || Character.isSpaceChar(character) && (isSpace(characters, at - 1) || isSpace(characters, at + 1))
                    || TextRules.isDefaultIgnorable(character) && !belongsToAnEmoji(characters, at);
        };
    }

    /** A carriage return counts itself if no line feed follows it, so it is enough to look at one character. */
    private static boolean isLineEnd(int[] characters, int at) {
        return at == characters.length || characters[at] == '\n' || characters[at] == '\r';
    }

    private static boolean isTabOrSpace(int[] characters, int at) {
        return at >= 0 && (characters[at] == '\t' || characters[at] == ' ');
    }

    private static boolean isSpace(int[] characters, int at) {
        return at >= 0 && at < characters.length
                && (characters[at] == '\t' || Character.isSpaceChar(characters[at]));
    }

    private static boolean belongsToAnEmoji(int[] characters, int at) {
        if (isSelector(characters[at])) {
            return isPictograph(characters, at - 1) || isInAKeycap(characters, at);
        }
        return characters[at] == JOINER && isPictograph(characters, at + 1) && endsAPictograph(characters, at - 1);
    }

    private static boolean endsAPictograph(int[] characters, int at) {
        return isPictograph(characters, at) || isPictograph(characters, at - 1)
                && (isSelector(characters[at]) || Character.isEmojiModifier(characters[at]));
    }

    private static boolean isInAKeycap(int[] characters, int at) {
        return at > 0 && at + 1 < characters.length && characters[at + 1] == KEYCAP
                && "0123456789#*".indexOf(characters[at - 1]) >= 0;
    }

    private static boolean isPictograph(int[] characters, int at) {
        return at >= 0 && at < characters.length && Character.isExtendedPictographic(characters[at]);
    }

    private static boolean isSelector(int character) {
        return character == 0xFE0E || character == 0xFE0F;
    }
}
