// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class WordsTest {

    private static List<String> words(String text) {
        return List.copyOf(Words.in(text));
    }

    /** Issue 28, criterion 7, with the next test: any text gives words. They are separated by a space here. */
    @ParameterizedTest
    @CsvSource(quoteCharacter = '"', value = {
        "De GEÏMPORTEERDE lijst; de geimporteerde Lijst, de geimporteerde lijst",
        "don't don’t don＇t, dont",
        "C++ c# F#., c++ c# f#",
        "c++11 read+write #28 ++x 1+1=2 c#-y# d+#, c 11 read write 28 x 1 2 c# y# d+#",
        "c+'d e+\u200Df, c d e f",
        "foo:bar foo_bar a.b/c, foo bar a b c",
        "-x --y NEAR(z*), x y near z",
        "utf8 2026 ½, utf8 2026 1 2",
        "ﬁets ＡＢＣ Ⅷ, fiets abc viii",
        "İstanbul, istanbul",
        "ΟΔΟΣ οδος, οδοσ",
        "हिन्दी, हनद",
        "한국어 규칙, 한국어 규칙"})
    void aWordIsPlainAndComesOnce(String text, String expected) {
        assertEquals(List.of(expected.split(" ")), words(text));
    }

    /** One text for each step that could change: signs, marks, capitals, forms, pairs, digits and the end of a word. */
    @Test
    void whatIsStoredInAnIndexStaysTheSame() {
        var text = "Don't sort the GEÏMPORTEERDE lijsten_op ﬁets, C++ or #1! ΟΔΟΣ 規則を Javaの한국 " + "a".repeat(70);

        assertEquals(List.of("dont", "sort", "the", "geimporteerde", "lijsten", "op", "fiets", "c++", "or", "1",
                "οδοσ", "規則", "則を", "java", "の", "한국", "a".repeat(64)), words(text),
                "Stores keep these words. If you change them, add a step to the SQLite layout that fills the index "
                        + "again, and tell the authors of adapters in docs/adapters.md");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "+ ++ # +#", "\"*-(){}:^_", "'’\u0301\u200D", "\uD800", "\uD83D\uDE00"})
    void aTextWithoutLettersOrDigitsHasNone(String text) {
        assertEquals(List.of(), words(text));
    }

    @Test
    void whatNobodySeesDoesNotSplitAWordAndWhatIsBrokenDoes() {
        assertEquals(List.of("regel"), words("re\u200Dg\u00ADe\u2060l"));
        assertEquals(List.of("one", "two", "three"), words("one\u2028two\nthree"));
        assertEquals(List.of("one", "two"), words("one\uD800two\uDC00"));
        // Two halves that stand together only after the mark is gone are no letter.
        assertEquals(List.of("one", "two"), words("one\uD835\u0301\uDC00two"));
    }

    /** A Korean text can come in parts of syllables, also with a filler that nobody sees. */
    @Test
    void koreanIsComposedAgain() {
        assertEquals(List.of("한국"), words("\u1112\u1161\u11AB\u1100\u116E\u11A8"));
        assertEquals(List.of("가"), words("\u1100\u115F\u1161"));
    }

    @ParameterizedTest
    @CsvSource({
        "規則を設定, 規則 則を を設 設定",
        "กฎใหม่, กฎ ฎใ ให หม",
        "ກົດໝາຍ, ກດ ດຫ ຫມ ມາ າຍ",
        "ច្បាប់, ចប បប",
        "字, 字",
        "Javaの設定, java の設 設定",
        "コーヒー, コー ーヒ ヒー",
        "第3章C++版, 第 3 章 c++ 版",
        "ーカa, ーカ a",
        "aーカ, aー カ",
        "ーー, ーー",
        "ー+, ー+",
        "規則+版#, 規則 版",
        "人々, 人々",
        "𠮷野家, 𠮷野 野家",
        "𗀀𗀁𗀂, 𗀀𗀁 𗀁𗀂"})
    void aScriptWithoutSpacesGivesPairs(String text, String expected) {
        assertEquals(List.of(expected.split(" ")), words(text));
    }

    @Test
    void allPairsOfALongRunCount() {
        // 300 different letters, so 299 pairs, and what is asked stands at the end.
        var text = IntStream.range(0x4E00, 0x4E00 + 298).mapToObj(Character::toString).collect(Collectors.joining())
                + "設定";

        var words = words(text);

        assertEquals(299, words.size());
        assertEquals("設定", words.getLast());
    }

    @Test
    void aLongWordIsCut() {
        assertEquals(List.of("a".repeat(64), "b"), words("a".repeat(1_000) + " b"));
        // The letter takes two chars, of which the first would be the 64th.
        assertEquals(List.of("a".repeat(63)), words("a".repeat(63) + "\uD801\uDC28"));
        assertEquals(List.of("a".repeat(62) + "\uD801\uDC28"), words("a".repeat(62) + "\uD801\uDC28b"));
        assertEquals(List.of("a"), words("+".repeat(64) + "a"));
        assertEquals(List.of("a".repeat(63) + "+"), words("a".repeat(63) + "++"));
    }

    @Test
    void aTextOf40000CharactersHasAllItsWords() {
        var numbers = IntStream.range(10_000, 16_666).mapToObj(Integer::toString).toList();
        var text = String.join(" ", numbers) + " end";

        assertEquals(39_999, text.length());
        assertEquals(6_667, words(text).size());
        assertEquals("end", words(text).getLast());
    }

    /** Whether a sigma ends a word depends on all that follows, so looking for that took 16 seconds here. */
    @ParameterizedTest
    @ValueSource(strings = {"Σ.", "Σ'"})
    void aTextOf40000CharactersTakesNoLongTime(String part) {
        var text = part.repeat(20_000);

        assertFalse(assertTimeoutPreemptively(Duration.ofSeconds(5), () -> words(text)).isEmpty());
    }

    /** A store puts names before the words, so a sign in one would break them. */
    @Test
    void everyWordOfRandomTextIsItsOwnOnlyWord() {
        var random = new SplittableRandom(28);
        for (int run = 0; run < 2_000; run++) {
            // Letters of all kinds, with signs and single surrogates between them.
            var text = random.ints(60, 0, 100).map(kind -> kind < 30 ? random.nextInt(0x80)
                            : kind < 60 ? random.nextInt(0x3400)
                            : kind < 90 ? random.nextInt(0xA000, 0x10000) : random.nextInt(0x10000, 0x32000))
                    .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString();
            for (var word : words(text)) {
                assertEquals(List.of(word), words(word), () -> "in " + text);
                assertTrue(word.length() <= 64 && word.chars().allMatch(c -> c >= 0x80 || c >= 'a' && c <= 'z'
                        || c >= '0' && c <= '9' || c == '+' || c == '#'), word);
            }
        }
    }
}
