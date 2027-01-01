// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import dev.ocelle.kiblet.core.search.Question.Word;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Puts what a store finds in order. A store gives for one word of the question everything that has it, each with a
 * number that is higher the later it was stored: that of the last version that has the word. Each word that something
 * has adds to its score, a rarer one more. For equal scores the {@link Standing} decides, and then what has the highest
 * number comes first. No two things share a number, or their order would be left to chance.
 *
 * <p>The order rests on nothing but what the store gives. So a store gives only what the one who asks may see, and
 * leaves out here, not afterwards, what must not count.
 *
 * <p>A store is asked for the standings at most once, and only for those whose order depends on them.
 */
public final class Ranking {

    /** What a small word weighs for the owner beside another word, against one that is not small. */
    private static final double SMALL_WEIGHT = 0.1;

    /** What was found, by how many words, and the highest of its numbers. */
    private record Hit<T>(T found, double score, int words, long last) {

        Hit<T> and(Hit<T> other) {
            return new Hit<>(found, score + other.score, words + other.words, Math.max(last, other.last));
        }
    }

    /** What has one word, and what the word weighs. */
    private record Weighed<T>(Map<T, Long> found, double weight) {}

    private Ranking() {}

    /** Everything that has a word of the question, best first. A small word weighs little if there is another. */
    public static <T> List<T> all(Question question, Function<Word, Map<T, Long>> find,
            Function<Set<T>, Map<T, Standing>> standings) {
        double small = question.words().stream().allMatch(Word::isSmall) ? 1 : SMALL_WEIGHT;
        return bestFirst(hits(question, find, small), standings, Integer.MAX_VALUE).toList();
    }

    /**
     * At most {@code most} that may look alike, best first. Only the words of {@link Question#forAlike()} are asked.
     * Each has two of them, or the only one, and at least a third of the best score among those.
     */
    public static <T> List<T> alike(Question question, Function<Word, Map<T, Long>> find,
            Function<Set<T>, Map<T, Standing>> standings, int most) {
        var asked = question.forAlike();
        var enough = hits(asked, find, 1).stream()
                .filter(hit -> hit.words() >= Math.min(2, asked.words().size())).toList();
        double best = enough.stream().mapToDouble(Hit::score).max().orElse(0);
        return bestFirst(enough.stream().filter(hit -> hit.score() * 3 >= best).toList(), standings, most)
                .limit(most).toList();
    }

    private static <T> List<Hit<T>> hits(Question question, Function<Word, Map<T, Long>> find, double small) {
        var hits = new HashMap<T, Hit<T>>();
        // Heavy words first, so that equal weights are added in the same order and give exactly equal scores.
        question.words().stream().map(word -> weighed(find.apply(word), word.isSmall() ? small : 1))
                .sorted(Comparator.<Weighed<T>>comparingDouble(Weighed::weight).reversed())
                .forEach(word -> word.found().forEach((one, number) ->
                        hits.merge(one, new Hit<>(one, word.weight(), 1, number), Hit::and)));
        return List.copyOf(hits.values());
    }

    private static <T> Weighed<T> weighed(Map<T, Long> found, double factor) {
        // What is nowhere adds nothing. Its weight would be infinite.
        return new Weighed<>(found, found.isEmpty() ? 0 : factor / (1 + Math.log(found.size())));
    }

    private static <T> Stream<T> bestFirst(List<Hit<T>> hits, Function<Set<T>, Map<T, Standing>> standings,
            int most) {
        var equal = withEqual(hits, most);
        var standing = equal.isEmpty() ? Map.<T, Standing>of() : standings.apply(equal);
        return hits.stream().sorted(Comparator.<Hit<T>>comparingDouble(Hit::score).reversed()
                .thenComparing(hit -> standing.getOrDefault(hit.found(), Standing.CLOSED))
                .thenComparing(Comparator.<Hit<T>>comparingLong(Hit::last).reversed())).map(Hit::found);
    }

    /** What shares its score with another, as far as that decides about the first {@code most}. */
    private static <T> Set<T> withEqual(List<Hit<T>> hits, int most) {
        double lowest = hits.stream().map(Hit::score).sorted(Comparator.reverseOrder()).skip(most - 1L).findFirst()
                .orElse(0.0);
        return hits.stream().filter(hit -> hit.score() >= lowest).collect(Collectors.groupingBy(Hit::score)).values()
                .stream().filter(group -> group.size() > 1).flatMap(List::stream).map(Hit::found)
                .collect(Collectors.toSet());
    }
}
