// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;

/** What a text asks a store for: at most 50 words, in the order of the text. A text of any kind is a question. */
public record Question(List<Word> words) {

    private static final int MAX_WORDS = 50;
    /** A shorter word is found only whole, and no ending is cut that leaves less. */
    private static final int MIN_LETTERS = 4;
    /** The usual endings of Dutch and English. The first that fits is cut. */
    private static final List<String> ENDINGS = List.of("ingen", "ing", "en", "es", "ed", "s", "e", "n");

    /**
     * Articles, prepositions, helping verbs, and words that join or point. Not here: a word that turns a
     * rule around, such as "not", "never" or "without".
     */
    private static final Set<String> SMALL = Set.of(
            "a", "an", "the",
            "about", "at", "by", "for", "from", "in", "into", "of", "on", "to", "with",
            "am", "are", "be", "been", "being", "can", "could", "did", "do", "does", "had", "has", "have", "is", "may",
            "might", "must", "shall", "should", "was", "were", "will", "would",
            "and", "as", "it", "its", "or", "that", "these", "this", "which",
            "de", "een", "het",
            "aan", "bij", "door", "met", "naar", "om", "op", "over", "te", "tot", "uit", "van", "via", "voor",
            "ben", "bent", "hadden", "heb", "hebben", "hebt", "heeft", "kan", "kon", "konden", "kunnen", "mag",
            "mocht", "moet", "moeten", "mogen", "waren", "wil", "willen", "worden", "wordt", "zal", "zijn", "zou",
            "zouden", "zullen",
            "als", "dat", "deze", "die", "dit", "en", "er", "je");

    /**
     * One word to ask.
     *
     * @param text        what a stored word must be or, if {@code isBeginning}, what it must begin with
     * @param isBeginning whether longer words count too; the text is then without its usual ending
     * @param isSmall     whether it says little, such as "the" or "een"
     */
    public record Word(String text, boolean isBeginning, boolean isSmall) {

        /** Whether a word that {@link Words} gave for a stored text is found. */
        public boolean matches(String stored) {
            return isBeginning ? stored.startsWith(text) : stored.equals(text);
        }
    }

    public Question {
        words = List.copyOf(words);
    }

    public static Question of(String text) {
        var words = new LinkedHashMap<String, Word>();
        for (var word : Words.in(text)) {
            var asked = asked(word);
            if (words.size() < MAX_WORDS || words.containsKey(asked.text())) {
                // "worden" and "words" ask for the same. One that is not small makes both count.
                words.merge(asked.text(), asked, (one, other) -> one.isSmall() ? other : one);
            }
        }
        return new Question(List.copyOf(words.values()));
    }

    /**
     * What is asked to find rules that may look alike. Small words are asked only if there is no other. A single
     * character of a script without spaces is no beginning here: so many words begin with it that it would say little
     * and cost much.
     */
    public Question forAlike() {
        var telling = words.stream().filter(word -> !word.isSmall()).toList();
        return new Question((telling.isEmpty() ? words : telling).stream()
                .map(word -> new Word(word.text(), word.isBeginning() && letters(word.text()) > 1, word.isSmall()))
                .toList());
    }

    private static Word asked(String word) {
        boolean isLong = letters(word) >= MIN_LETTERS;
        return new Word(isLong ? withoutEnding(word) : word, isLong || Words.isWithoutSpaces(word),
                SMALL.contains(word));
    }

    private static String withoutEnding(String word) {
        // "utf8s" is a name, which has no usual ending.
        if (word.codePoints().allMatch(Character::isLetter)) {
            for (var ending : ENDINGS) {
                if (word.endsWith(ending) && letters(word) - ending.length() >= MIN_LETTERS) {
                    return word.substring(0, word.length() - ending.length());
                }
            }
        }
        return word;
    }

    private static int letters(String word) {
        return word.codePointCount(0, word.length());
    }
}
