// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import dev.ocelle.kiblet.core.TextRules;
import java.text.Normalizer;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The words by which a text is found. The same for what is stored and for what is asked.
 *
 * <p>The index of a store keeps what {@link #in} gives. So a change of its result needs a new step of the SQLite
 * layout that fills the index again, or what was stored before is no longer found. An adapter that stores these words
 * must fill its index again too.
 */
public final class Words {

    private static final int MAX_CHARS = 64;

    /** What a character is for the run that it stands in. */
    private enum Side { SEPARATOR, WITH_SPACES, WITHOUT_SPACES, EITHER }

    private Words() {}

    /**
     * The different words of any text, in their order. A word has small letters without marks and digits, no other
     * ASCII character but {@code +} and {@code #} at its end, as in {@code c++}, and at most 64 {@code char}s. A script
     * without spaces gives each pair of neighbouring letters.
     */
    public static Set<String> in(String text) {
        var words = new LinkedHashSet<String>();
        var plain = plain(text);
        int at = 0;
        while (at < plain.length()) {
            int start = at;
            var run = Side.EITHER;
            while (at < plain.length()) {
                int character = plain.codePointAt(at);
                var side = side(character);
                if (side == Side.SEPARATOR || side != run && side != Side.EITHER && run != Side.EITHER) {
                    break;
                }
                run = side == Side.EITHER ? run : side;
                at += Character.charCount(character);
            }
            if (at == start) {
                at += Character.charCount(plain.codePointAt(at));
            } else if (run == Side.WITHOUT_SPACES) {
                addPairs(plain.substring(start, at), words);
            } else {
                at = afterSigns(plain, at);
                addWord(plain.substring(start, at), words);
            }
        }
        return Collections.unmodifiableSet(words);
    }

    /** Whether the word is of a script without spaces, so that it is found although it is short. */
    static boolean isWithoutSpaces(String word) {
        return word.codePoints().anyMatch(character -> side(character) == Side.WITHOUT_SPACES);
    }

    private static String plain(String text) {
        var letters = Normalizer.normalize(text, Normalizer.Form.NFKD).codePoints()
                .filter(character -> !isLeftOut(character)).map(Words::small)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append);
        // Korean letters become syllables again.
        return Normalizer.normalize(letters, Normalizer.Form.NFC);
    }

    /** One character at a time: for a whole text Java looks around each sigma, which takes long. */
    private static int small(int character) {
        if (Character.getType(character) == Character.SURROGATE) {
            // Half a pair must not find another half when what stood between them is gone.
            return ' ';
        }
        // The sigma at the end of a word is the same letter.
        return character == 'ς' ? 'σ' : Character.toLowerCase(character);
    }

    /** These do not split a word: marks, apostrophes, and what nobody sees. */
    private static boolean isLeftOut(int character) {
        if (character < 0x80) {
            return character == '\'';
        }
        return switch (Character.getType(character)) {
            case Character.NON_SPACING_MARK, Character.COMBINING_SPACING_MARK, Character.ENCLOSING_MARK -> true;
            default -> character == '’' || TextRules.isDefaultIgnorable(character);
        };
    }

    /** The signs of "c++" and "c#" belong to the word. Those of "c++11" and "read+write" separate. */
    private static int afterSigns(String plain, int end) {
        int after = end;
        while (after < plain.length() && (plain.charAt(after) == '+' || plain.charAt(after) == '#')) {
            after++;
        }
        var next = after < plain.length() ? side(plain.codePointAt(after)) : Side.SEPARATOR;
        return next == Side.SEPARATOR || next == Side.WITHOUT_SPACES ? after : end;
    }

    private static Side side(int character) {
        if (Character.isDigit(character)) {
            return Side.WITH_SPACES;
        }
        if (!Character.isLetter(character)) {
            return Side.SEPARATOR;
        }
        if (Character.isIdeographic(character)) {
            return Side.WITHOUT_SPACES;
        }
        return switch (Character.UnicodeScript.of(character)) {
            case HAN, HIRAGANA, KATAKANA, THAI, LAO, KHMER, MYANMAR -> Side.WITHOUT_SPACES;
            // A letter of no script of its own, such as the long sound of Japanese, belongs to its neighbours.
            case COMMON, INHERITED -> Side.EITHER;
            default -> Side.WITH_SPACES;
        };
    }

    private static void addPairs(String run, Set<String> words) {
        int second = run.offsetByCodePoints(0, 1);
        if (second == run.length()) {
            words.add(run);
        }
        int first = 0;
        while (second < run.length()) {
            int end = run.offsetByCodePoints(second, 1);
            words.add(run.substring(first, end));
            first = second;
            second = end;
        }
    }

    private static void addWord(String run, Set<String> words) {
        int end = Math.min(run.length(), MAX_CHARS);
        if (end < run.length() && Character.isSurrogatePair(run.charAt(end - 1), run.charAt(end))) {
            end--;
        }
        words.add(run.substring(0, end));
    }
}
