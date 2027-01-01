// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class RankingTest {

    /** For each word of a question where it is found. A thing with a higher number was stored later. */
    private final Map<String, Map<String, Long>> found = new HashMap<>();
    private final Map<String, Standing> standings = new HashMap<>();
    /** For which things a standing was asked, each time. */
    private final List<Set<String>> equal = new ArrayList<>();

    private void found(String word, Map<String, Long> where) {
        found.put(word, where);
    }

    /** Things that are found by a word and are of no other interest. */
    private static Map<String, Long> others(int count, String... more) {
        var others = new HashMap<String, Long>();
        IntStream.range(0, count).forEach(i -> others.put("other" + i, (long) i));
        for (var one : more) {
            others.put(one, 1_000L);
        }
        return others;
    }

    private Map<String, Long> find(Question.Word word) {
        return found.getOrDefault(word.text(), Map.of());
    }

    private Map<String, Standing> standings(Set<String> things) {
        equal.add(things);
        return things.stream().collect(Collectors.toMap(Function.identity(),
                thing -> standings.getOrDefault(thing, Standing.WAITING)));
    }

    private List<String> all(String question) {
        return Ranking.all(Question.of(question), this::find, this::standings);
    }

    private List<String> alike(String question) {
        return alike(question, 10);
    }

    private List<String> alike(String question, int most) {
        return Ranking.alike(Question.of(question), this::find, this::standings, most);
    }

    @Test
    void allGivesEverythingThatIsFound() {
        found("red", Map.of("one", 1L, "both", 2L));
        found("blue", Map.of("both", 2L));
        found("the", Map.of("small", 3L));

        // Also what has only a small word, but that says less than the common "red".
        assertEquals(List.of("both", "one", "small"), all("the red blue green"));
    }

    @Test
    void aSmallWordWeighsLittleForTheOwnerIfThereIsAnother() {
        found("red", others(9, "common"));
        found("the", Map.of("small", 1L, "both", 1L));
        found("with", Map.of("small", 1L));
        found("blue", Map.of("both", 1L, "blue", 2L));

        // It still decides between two that are else the same. "red" weighs 1/(1+ln 10) = 0.30.
        assertEquals(List.of("both", "blue", "common"), all("with the red blue").subList(0, 3));
        assertEquals("small", all("with the red blue").getLast());
        // Without another word each counts in full.
        assertEquals(List.of("small", "both"), all("with the"));
    }

    @Test
    void ofEqualScoresWhatIsInForceComesFirstThenWhatWaits() {
        var things = Map.of("closed", 9L, "waits", 8L, "old", 1L, "new", 2L);
        found("red", things);
        found("blue", things);
        standings.putAll(Map.of("closed", Standing.CLOSED, "waits", Standing.WAITING, "old", Standing.IN_FORCE,
                "new", Standing.IN_FORCE));

        assertEquals(List.of("new", "old", "waits", "closed"), all("red blue"));
        assertEquals(List.of("new", "old", "waits", "closed"), alike("red blue"));
        assertEquals(List.of("new"), alike("red blue", 1));
        assertEquals(List.of(things.keySet(), things.keySet(), things.keySet()), equal);
    }

    /** The question for the standings takes time. */
    @Test
    void theStandingIsAskedOnlyIfItDecides() {
        found("w1", Map.of("best", 1L, "b", 2L, "c", 3L, "d", 4L, "e", 5L));
        found("w2", Map.of("best", 1L, "b", 2L, "c", 3L, "d", 4L));
        found("w3", Map.of("best", 1L, "b", 2L));
        found("w4", Map.of("best", 1L));

        // The scores of c and d are equal, and those of all others differ.
        assertEquals(List.of("best", "b"), alike("w1 w2 w3 w4", 2));
        assertEquals(List.of(), equal);
        assertEquals(List.of("best", "b", "d"), alike("w1 w2 w3 w4", 3));
        assertEquals(List.of(Set.of("c", "d")), equal);
        assertEquals(List.of("best", "b", "d", "c", "e"), all("w1 w2 w3 w4"));
        assertEquals(List.of(Set.of("c", "d"), Set.of("c", "d")), equal);
    }

    @Test
    void aRareWordWeighsMoreThanACommonOne() {
        found("red", others(9, "common"));
        found("blue", Map.of("rare", 1L));

        assertEquals("rare", all("red blue").getFirst());
    }

    @Test
    void ofEqualScoresTheOneThatWasStoredLastComesFirst() {
        // Each has one version with "red" and one with "blue"; the later of the two counts.
        found("red", Map.of("a", 1L, "b", 4L, "c", 5L));
        found("blue", Map.of("a", 6L, "b", 3L, "c", 2L));

        assertEquals(List.of("a", "c", "b"), all("red blue"));
        assertEquals(List.of("a", "c", "b"), alike("red blue"));
    }

    @Test
    void theOrderOfTheWordsDoesNotChangeAScore() {
        // The same three weights for both, but not in the same order of the question.
        found("w1", Map.of("early", 1L, "x1", 1L));
        found("w2", Map.of("early", 1L, "late", 2L, "x2", 1L, "x3", 1L, "x4", 1L));
        found("w3", Map.of("late", 2L, "x5", 1L));
        found("w4", Map.of("early", 1L, "x6", 1L, "x7", 1L));
        found("w5", Map.of("late", 2L, "x8", 1L, "x9", 1L));

        for (var question : List.of("w1 w2 w3 w4 w5", "w4 w1 w2 w5 w3", "w3 w5 w2 w4 w1", "w2 w1 w4 w5 w3")) {
            assertEquals(List.of("late", "early"), all(question).subList(0, 2), question);
        }
    }

    @Test
    void alikeNeedsTwoWords() {
        found("red", Map.of("one", 1L, "both", 2L));
        found("blue", Map.of("both", 2L));

        assertEquals(List.of("both"), alike("red blue"));
    }

    @Test
    void alikeNeedsAThirdOfTheBestScore() {
        // The best shares six words that only it has, so its score is 6 and more. A word that n have weighs 1/(1+ln n).
        for (int i = 0; i < 6; i++) {
            found("w" + i, Map.of("best", 1L));
        }
        found("two", Map.of("above", 1L, "below", 1L));
        found("one", Map.of("above", 1L));
        found("far", others(50, "below"));

        // above: 1/(1+ln 2) + 1 = 1.59; below: 0.59 + 0.20. A third of 6 is 2, of 4 it is 1.33.
        assertEquals(List.of("best"), alike("w0 w1 w2 w3 w4 w5 two one far"));
        assertEquals(List.of("best", "above"), alike("w0 w1 w2 w3 two one far"));
    }

    /** With a weight of 1/n the common words would be worth too little. */
    @Test
    void aWordThatFourHaveIsStillWorthFourTenths() {
        found("w1", Map.of("best", 1L));
        found("w2", Map.of("best", 1L));
        found("red", others(3, "common"));
        found("blue", Map.of("common", 1_000L, "x1", 1L, "x2", 1L, "x3", 1L));

        // common: 2/(1+ln 4) = 0.84, and a third of the best is 0.67. With 1/n it would be 0.5.
        assertEquals(List.of("best", "common"), alike("w1 w2 red blue"));
    }

    @Test
    void exactlyAThirdIsEnough() {
        for (int i = 0; i < 6; i++) {
            found("w" + i, Map.of("best", 1L));
        }
        found("x1", Map.of("third", 1L));
        found("x2", Map.of("third", 1L));

        assertEquals(List.of("best", "third"), alike("w0 w1 w2 w3 w4 w5 x1 x2"));
    }

    /** One rare word would set a best score that no two common words reach. */
    @Test
    void theBestIsOneThatSharesEnough() {
        found("rare", Map.of("onlyRare", 1L));
        found("red", others(199, "wanted"));
        found("blue", new HashMap<>(Map.of("wanted", 1L)));
        IntStream.range(1, 200).forEach(i -> found.get("blue").put("b" + i, 1L));

        // wanted: 0.16 + 0.16, less than a third of the 1 of the rare word.
        assertEquals(List.of("wanted"), alike("rare red blue"));
    }

    @Test
    void aQuestionOfOneWordNeedsOnlyThat() {
        found("red", Map.of("one", 1L));

        assertEquals(List.of("one"), alike("red"));
        assertEquals(List.of("one"), alike("the red"));
        // Two words, of which nobody has the second.
        assertEquals(List.of(), alike("red green"));
    }

    @Test
    void smallWordsCountOnlyIfThereIsNoOther() {
        found("the", Map.of("a", 1L, "b", 2L));
        found("with", Map.of("a", 1L));
        found("red", Map.of("a", 1L, "b", 2L));
        found("not", Map.of("b", 2L));

        assertEquals(List.of("a"), alike("with the"));
        assertEquals(List.of(), alike("with the green"));
        assertEquals(List.of("b"), alike("with the red not"));
    }

    @Test
    void aWordThatNobodyHasChangesNothingBesideTwoOthers() {
        found("red", Map.of("one", 1L, "both", 2L));
        found("blue", Map.of("both", 2L));

        assertEquals(alike("red blue"), alike("red blue green"));
        assertEquals(all("red blue"), all("red blue green"));
    }

    @Test
    void alikeGivesAtMostSoMany() {
        found("red", others(30));
        found("blue", others(30));

        assertEquals(List.of("other29", "other28", "other27"),
                alike("red blue", 3));
        assertEquals(30, all("red blue").size());
    }

    @Test
    void nothingFoundIsNothing() {
        assertEquals(List.of(), all("red blue"));
        assertEquals(List.of(), alike("red blue"));
        assertEquals(List.of(), alike(""));
    }

    @Test
    void asksEachWordOnceAndNoSmallOneInVain() {
        var asked = new ArrayList<String>();

        Ranking.alike(Question.of("the red with blue"), word -> {
            asked.add(word.text());
            return Map.<String, Long>of();
        }, this::standings, 10);

        assertEquals(List.of("red", "blue"), asked);
    }
}
