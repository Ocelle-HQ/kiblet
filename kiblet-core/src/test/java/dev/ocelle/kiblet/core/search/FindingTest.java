// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Made-up rules in Dutch and English, with questions and the rule that each must find. */
class FindingTest {

    private record Asked(String question, String rule) {}

    private final Map<String, Set<String>> wordsOfRules = new LinkedHashMap<>();
    private final Map<String, Long> numbers = new HashMap<>();
    private final List<Asked> questions = new ArrayList<>();
    private final List<Asked> sentences = new ArrayList<>();
    private int withSearchWords;

    FindingTest() throws IOException {
        lines("/search/rules.txt").forEach(this::read);
        lines("/search/sentences.txt").forEach(line -> sentences.add(asked(line)));
    }

    private static List<String> lines(String file) throws IOException {
        try (var in = FindingTest.class.getResourceAsStream(file)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isEmpty() && !line.startsWith("#")).toList();
        }
    }

    private static Asked asked(String line) {
        var parts = line.split("\\|", -1);
        return new Asked(parts[0].strip(), parts[1].strip());
    }

    private void read(String line) {
        if (line.startsWith("?")) {
            questions.add(asked(line.substring(1)));
            return;
        }
        var parts = line.split("\\|", -1);
        var name = parts[0].strip();
        withSearchWords += parts[2].isBlank() ? 0 : 1;
        numbers.put(name, (long) numbers.size());
        wordsOfRules.put(name, Words.in(parts[1] + "\n" + parts[2]));
    }

    private Map<String, Long> find(Question.Word word) {
        var found = new HashMap<String, Long>();
        wordsOfRules.forEach((rule, words) -> {
            if (words.stream().anyMatch(word::matches)) {
                found.put(rule, numbers.get(rule));
            }
        });
        return found;
    }

    private List<String> firstTen(String question) {
        return Ranking.all(Question.of(question), this::find, _ -> Map.of()).stream().limit(10).toList();
    }

    /** SC-003 of the mission. Some of the words are only in the search words: issue 28, criterion 1. */
    @Test
    void eachQuestionFindsItsRuleAmongTheFirstTen() {
        assertTrue(wordsOfRules.size() >= 200, () -> wordsOfRules.size() + " rules");
        assertTrue(withSearchWords >= wordsOfRules.size() / 3, () -> withSearchWords + " with search words");
        assertTrue(questions.size() >= 20, () -> questions.size() + " questions");

        assertEquals(List.of(), questions.stream()
                .filter(asked -> !firstTen(asked.question()).contains(asked.rule())).toList());
    }

    /** Without a lower weight of small words such as "de" and "is", 28 of these 32 come first. */
    @Test
    void aWholeSentenceFindsItsRuleFirst() {
        assertEquals(32, sentences.size());
        assertEquals(List.of(), sentences.stream()
                .filter(asked -> !firstTen(asked.question()).contains(asked.rule())).toList());

        var notFirst = sentences.stream()
                .filter(asked -> !firstTen(asked.question()).getFirst().equals(asked.rule())).toList();
        assertTrue(notFirst.size() <= 2, notFirst::toString);
    }

    /** Issue 28, criterion 6: the opposite can be found, so nothing may call it the same. */
    @Test
    void theOppositeCanBeFound() {
        var opposite = Question.of("Always commit generated code, so that nobody has to build it again.");

        assertTrue(Ranking.alike(opposite, this::find, _ -> Map.of(), 10).contains("generated-ignored"));
    }
}
