// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.search.Question.Word;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class QuestionTest {

    private static List<String> asked(String text) {
        return Question.of(text).words().stream().map(Word::text).toList();
    }

    private static boolean finds(String question, String text) {
        return Question.of(question).words().stream().anyMatch(word -> Words.in(text).stream().anyMatch(word::matches));
    }

    @ParameterizedTest
    @CsvSource({"lijst, lijsten", "lijsten, lijst", "import, importeren", "geimporteerde, Geïmporteerde",
        "node, nodes", "nodes, node", "utf8, utf8mb4", "C++, c++", "設, 設定", "コー, コーヒー", "ก, กฎ",
        "tested, tests", "vergaderingen, vergadering", "dingen, ding", "one, ONE", "28, #28", "#28, 28",
        "write, read+write", "c++, C++版"})
    void findsAnotherFormOfAWord(String question, String text) {
        assertTrue(finds(question, text));
    }

    @ParameterizedTest
    @CsvSource({"api, apis", "c++, c++11", "c, c#", "kop, standaardkop", "boom, bomen", "utf8s, utf8mb4",
        "c+++s, c+++", "used, use", "定, 設定"})
    void doesNotFindWhatItDoesNotPromise(String question, String text) {
        assertFalse(finds(question, text));
    }

    @ParameterizedTest
    @CsvSource({"regelingen, regel", "wijziging, wijzig", "boeken, boek", "matches, match", "tested, test",
        "nodes, node", "tijden, tijd", "kaarten, kaart", "goede, goed", "zones, zone", "rules, rule", "rule, rule",
        "𐐨abce, 𐐨abc", "𐐨abe, 𐐨abe"})
    void theFirstEndingThatLeavesFourLettersIsCut(String word, String beginning) {
        assertEquals(List.of(new Word(beginning, true, false)), Question.of(word).words());
    }

    @Test
    void wordsWithTheSameBeginningAreOne() {
        assertEquals(List.of("regel", "lijst"), asked("regels lijst regel lijsten"));
    }

    @Test
    void asksTheFirst50Words() {
        var numbers = IntStream.range(1_000, 1_060).mapToObj(Integer::toString).toList();

        // The first two are one word, so the 50 are 49 numbers and it.
        var asked = asked("regel regels " + String.join(" ", numbers));

        assertEquals(50, asked.size());
        assertEquals("regel", asked.getFirst());
        assertEquals(numbers.subList(0, 49), asked.subList(1, 50));
    }

    @Test
    void aTextWithoutAWordAsksNothing() {
        assertEquals(List.of(), asked(" \"*\" "));
    }

    @ParameterizedTest
    @ValueSource(strings = {"the", "a", "een", "het", "with", "voor", "should", "worden", "is", "and", "that", "en",
        "dat"})
    void whatSaysLittleIsSmall(String word) {
        assertTrue(Question.of(word).words().getFirst().isSmall());
    }

    @ParameterizedTest
    @ValueSource(strings = {"not", "no", "never", "always", "niet", "geen", "nooit", "altijd", "zonder", "rule"})
    void whatChangesTheMeaningIsNotSmall(String word) {
        assertFalse(Question.of(word).words().getFirst().isSmall());
    }

    @Test
    void aWordThatIsNotSmallKeepsItsWeightBesideASmallOneWithItsBeginning() {
        var expected = List.of(new Word("word", true, false));

        assertEquals(expected, Question.of("worden words").words());
        assertEquals(expected, Question.of("words worden").words());
        // Also if it comes after the first 50 words.
        var numbers = IntStream.range(1_000, 1_049).mapToObj(Integer::toString).collect(Collectors.joining(" "));
        assertEquals(expected.getFirst(), Question.of("worden " + numbers + " words").words().getFirst());
    }

    @Test
    void forAlikeAsksSmallWordsOnlyIfThereIsNoOther() {
        assertEquals(List.of("regel", "lijst"), Question.of("de regel van een lijst").forAlike().words().stream()
                .map(Word::text).toList());
        assertEquals(Question.of("de van het"), Question.of("de van het").forAlike());
    }

    /** One character is the beginning of very many words, so a proposal of 50 of them took a second. */
    @Test
    void forAlikeASingleCharacterIsNoBeginning() {
        assertEquals(List.of(new Word("設", true, false), new Word("規則", true, false), new Word("word", true, false)),
                Question.of("設 規則 words").words());
        assertEquals(List.of(new Word("設", false, false), new Word("規則", true, false), new Word("word", true, false)),
                Question.of("設 規則 words").forAlike().words());
        // It takes two chars and is still one character.
        assertEquals(List.of(new Word("𠮷", false, false)), Question.of("𠮷").forAlike().words());
    }

    @Test
    void whatIsAskedIsFoundInItsOwnText() {
        var text = "Schrijf de namen van alle lijsten, tabellen en 設定 in C++ of utf8; don't use a_b.";

        assertEquals("", Question.of(text).words().stream().filter(word -> Words.in(text).stream()
                .noneMatch(word::matches)).map(Word::text).collect(Collectors.joining(" ")));
    }
}
