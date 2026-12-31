// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.search;

import dev.ocelle.kiblet.core.search.Question.Word;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Puts what a store finds in order. A store gives for one word of the question everything that has it, each with a
 * number that is higher the later it was stored: that of the last version that has the word. Each word that something
 * has adds to its score, a rarer one more. For equal scores, what has the highest number comes first. No two things
 * share a number, or their order would be left to chance.
 *
 * <p>The order rests on nothing but what the store gives. So a store gives only what the one who asks may see, and
 * leaves out here, not afterwards, what must not count.
 */
public final class Ranking {

    /** What was found, by how many words, and the highest of its numbers. */
    private record Hit<T>(T found, double score, int words, long last) {

        Hit<T> and(Hit<T> other) {
            return new Hit<>(found, score + other.score, words + other.words, Math.max(last, other.last));
        }
    }

    private Ranking() {}

    /** Everything that has a word of the question, best first. */
    public static <T> List<T> all(Question question, Function<Word, Map<T, Long>> find) {
        return bestFirst(hits(question.words(), find).stream()).toList();
    }

    /**
     * At most {@code most} that may look alike, best first. Small words are asked only if there is no other. Each has
     * two of the asked words, or the only one, and at least a third of the best score among those.
     */
    public static <T> List<T> alike(Question question, Function<Word, Map<T, Long>> find, int most) {
        var telling = question.words().stream().filter(word -> !word.isSmall()).toList();
        var asked = telling.isEmpty() ? question.words() : telling;
        var enough = hits(asked, find).stream().filter(hit -> hit.words() >= Math.min(2, asked.size())).toList();
        double best = enough.stream().mapToDouble(Hit::score).max().orElse(0);
        return bestFirst(enough.stream().filter(hit -> hit.score() * 3 >= best)).limit(most).toList();
    }

    private static <T> List<Hit<T>> hits(List<Word> words, Function<Word, Map<T, Long>> find) {
        var hits = new HashMap<T, Hit<T>>();
        // Rare words first, so that equal weights are added in the same order and give exactly equal scores.
        words.stream().map(find).sorted(Comparator.comparingInt(Map::size)).forEach(found -> {
            double weight = 1 / (1 + Math.log(found.size()));
            found.forEach((one, number) -> hits.merge(one, new Hit<>(one, weight, 1, number), Hit::and));
        });
        return List.copyOf(hits.values());
    }

    private static <T> Stream<T> bestFirst(Stream<Hit<T>> hits) {
        return hits.sorted(Comparator.<Hit<T>>comparingDouble(Hit::score).thenComparingLong(Hit::last).reversed())
                .map(Hit::found);
    }
}
