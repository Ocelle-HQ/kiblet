// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.RecordReader.Adr;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.Past;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Which texts of one record the owner left out, as the last answer about each says. It goes through the entries of the
 * record in the source of a reader and in its siblings, one after the other. A text is here the set of its words, as
 * {@link Adr#words} gives them: a "word" is a whole sentence with the targets of its links, or a line of code.
 *
 * <p>A decision is refused if a no left out exactly this one, or at least one of its words while all of them stood in
 * the section "Decision", and it has not counted. A word that another decision had too was not left out by itself. It
 * <em>has counted</em> if these words counted, or if the section now is one in which this decision counted, and no
 * later no was about exactly these words or this section.
 *
 * <p>Words that are struck out can turn the meaning. So a refused text is found with and without these marks, but a yes
 * to a text with struck-out words ends only a no to the text with exactly them.
 *
 * <p>A record can have many long texts. So each word is kept once, and a text is the numbers of its words.
 */
final class LeftOut {

    /**
     * @param section all words of the section at the no, as if nothing were struck out
     * @param refused the words that only decisions had that it left out, without those that got a yes since
     */
    private record No(BitSet section, BitSet refused) {}

    /** An entry. {@code words} is empty if today's rules cannot read it, or find other decisions than it has. */
    private record Seen(Map<Point, BitSet> words, List<Standing> standings) {

        static final Seen NOTHING = new Seen(Map.of(), List.of());

        /** The decisions, or the whole record if it has no list. */
        List<Standing> decisions() {
            return standings.size() > 1 ? standings.subList(1, standings.size()) : standings;
        }

        Set<Point> that(How how) {
            return decisions().stream().filter(standing -> standing.how() == how).map(Standing::point)
                    .collect(Collectors.toSet());
        }

        /** Whether no decision counts beside those that a no left out. */
        boolean leavesAllOut() {
            return that(How.COUNTS).isEmpty();
        }

        /** The words beside the list, if the whole record is left out: then these are left out too. */
        BitSet leftOutBesideTheList() {
            var beside = new BitSet();
            if (!standings.isEmpty() && standings.getFirst().how() == How.LEFT_OUT) {
                beside.or(section());
                beside.andNot(words(decisions().stream().map(Standing::point).toList()));
            }
            return beside;
        }

        BitSet section() {
            return words(Point.WHOLE);
        }

        BitSet words(Point point) {
            return words.getOrDefault(point, new BitSet());
        }

        /** The words of these decisions together. */
        BitSet words(Collection<Point> points) {
            var all = new BitSet();
            points.forEach(point -> all.or(words(point)));
            return all;
        }
    }

    private final SourceKey reader;
    private final Map<String, Integer> numbers = new HashMap<>();
    /** By the number of a word with a part that is struck out that of the same word as if it were not. */
    private final Map<Integer, Integer> struck = new HashMap<>();
    private final List<No> noes = new ArrayList<>();
    /** The words of each decision that a no left out, with those that got no yes since. */
    private final Map<BitSet, BitSet> leftOut = new HashMap<>();
    private final Set<BitSet> counted = new HashSet<>();
    /** The same, also if a later no was about them. */
    private final Set<BitSet> onceCounted = new HashSet<>();
    /** All words of the sections in which a decision ever counted. */
    private final BitSet onceInSection = new BitSet();
    /** By the words of a section the decisions that counted in it. */
    private final Map<BitSet, Set<BitSet>> sections = new HashMap<>();
    /** The sections about which the last answer was a no: they only return after a yes. */
    private final Set<BitSet> leftSections = new HashSet<>();
    /** The decisions that a no left out for their own words: others counted, or it was about nothing new. */
    private final Set<BitSet> leftOutAlone = new HashSet<>();
    private final Map<SourceKey, Seen> newest = new HashMap<>();
    private final Map<SourceKey, Seen> reported = new HashMap<>();
    /** By a question of the reader the texts that it was last about only because they were left out before. */
    private final Map<QuestionId, Set<BitSet>> asked = new HashMap<>();
    /** The text of the last entry and its words: an answer has the text of its question. */
    private String text = "";
    private Map<Point, BitSet> words = Map.of();

    LeftOut(SourceKey reader) {
        this.reader = reader;
    }

    /** @param past gives every entry of the record */
    static LeftOut of(SourceKey reader, Consumer<Consumer<Past>> past) {
        var found = new LeftOut(reader);
        past.accept(found::take);
        return found;
    }

    private void take(Past past) {
        var kept = Records.Kept.of(past.entry());
        var seen = seen(kept);
        var before = newest.getOrDefault(past.source(), Seen.NOTHING);
        var inQuestion = past.answer().isPresent() ? before.that(How.WAITS) : Set.<Point>of();
        if (kept.hasNoFile()) {
            past.answer().ifPresent(yes -> answerWithoutFile(yes, seen, inQuestion,
                    reported.getOrDefault(past.source(), Seen.NOTHING)));
        } else {
            past.answer().ifPresent(yes -> answer(yes, seen, inQuestion));
            seen.that(How.COUNTS).stream()
                    .filter(point -> !inQuestion.contains(point) && !isRefused(seen.words(), point))
                    .forEach(point -> count(seen, point));
            past.entry().question().filter(_ -> past.source().equals(reader))
                    .ifPresent(question -> asked.put(question, onlyLeftOut(seen.words(), seen.standings())));
        }
        newest.put(past.source(), seen);
        if (past.entry().report().isPresent()) {
            reported.put(past.source(), seen);
        }
    }

    private Seen seen(Records.Kept kept) {
        if (!kept.entry().text().equals(text)) {
            text = kept.entry().text();
            words = kept.page().adr().map(this::numbered).orElse(Map.of());
        }
        var standings = kept.standings();
        return new Seen(standings.stream().map(Standing::point).collect(Collectors.toSet()).equals(words.keySet())
                ? words : Map.of(), standings);
    }

    private Map<Point, BitSet> numbered(Adr adr) {
        var numbered = new HashMap<Point, BitSet>();
        adr.words().forEach((point, all) -> {
            var set = new BitSet();
            all.forEach(word -> set.set(number(word)));
            numbered.put(point, set);
        });
        return numbered;
    }

    private int number(String word) {
        int number = numbers.computeIfAbsent(word, _ -> numbers.size());
        var plain = Adr.withoutStrikes(word);
        if (!plain.equals(word)) {
            struck.put(number, number(plain));
        }
        return number;
    }

    /** The same words as if nothing were struck out. */
    private BitSet plain(BitSet words) {
        if (struck.isEmpty()) {
            return words;
        }
        var plain = new BitSet();
        words.stream().forEach(word -> plain.set(struck.getOrDefault(word, word)));
        return plain;
    }

    private void answer(boolean yes, Seen seen, Set<Point> points) {
        if (yes) {
            yes(seen, points);
        } else {
            no(seen, points, !seen.leavesAllOut() || haveCounted(seen, points));
        }
    }

    /** A yes gives agents again what counted in the last report, and nothing else. A no is about that text too. */
    private void answerWithoutFile(boolean yes, Seen seen, Set<Point> points, Seen last) {
        if (yes) {
            yes(last, last.that(How.COUNTS));
        } else {
            var given = last.that(How.COUNTS);
            boolean alone = !seen.leavesAllOut() || haveCounted(last, given) && haveCounted(seen, points);
            no(last, given, alone);
            no(seen, points, alone);
        }
    }

    /** Whether nothing was new in what a no left out. */
    private boolean haveCounted(Seen seen, Set<Point> points) {
        return points.stream().map(seen::words).allMatch(onceCounted::contains)
                && isIn(seen.leftOutBesideTheList(), onceInSection);
    }

    private void yes(Seen seen, Set<Point> points) {
        var all = seen.words(points);
        noes.forEach(no -> no.refused().andNot(all));
        noes.removeIf(no -> no.refused().isEmpty());
        leftOut.values().forEach(rest -> rest.andNot(all));
        leftOut.values().removeIf(BitSet::isEmpty);
        leftSections.remove(seen.section());
        points.forEach(point -> {
            leftOutAlone.remove(seen.words(point));
            count(seen, point);
        });
    }

    /**
     * A no is not about a decision whose words another one has that still counts.
     *
     * @param alone whether it was about the words of each decision, and not about a changed list
     */
    private void no(Seen seen, Set<Point> about, boolean alone) {
        var counting = seen.that(How.COUNTS).stream().filter(point -> !about.contains(point)).map(seen::words)
                .collect(Collectors.toSet());
        var points = about.stream().filter(point -> !counting.contains(seen.words(point))).collect(Collectors.toSet());
        if (points.isEmpty()) {
            return;
        }
        sections.remove(seen.section());
        leftSections.add(seen.section());
        for (var point : points) {
            counted.remove(seen.words(point));
            if (!seen.words(point).isEmpty()) {
                leftOut.put(seen.words(point), seen.words(Set.of(point)));
            }
            if (alone) {
                leftOutAlone.add(seen.words(point));
            }
        }
        var refused = seen.words(points);
        counting.forEach(refused::andNot);
        if (!refused.isEmpty()) {
            noes.add(new No(plain(seen.section()), refused));
        }
    }

    private void count(Seen seen, Point point) {
        counted.add(seen.words(point));
        onceCounted.add(seen.words(point));
        onceInSection.or(seen.section());
        if (!leftSections.contains(seen.section())) {
            sections.computeIfAbsent(seen.section(), _ -> new HashSet<>()).add(seen.words(point));
        }
    }

    private boolean isRefused(Map<Point, BitSet> decisions, Point point) {
        var decision = decisions.getOrDefault(point, new BitSet());
        var plain = plain(decision);
        return (leftOut.keySet().stream().anyMatch(one -> plain(one).equals(plain))
                        || noes.stream().anyMatch(no -> isIn(plain, no.section())
                                && plain(no.refused()).intersects(plain)))
                && !counted.contains(decision)
                && !isReturned(decisions.get(Point.WHOLE), decision);
    }

    private boolean isReturned(BitSet section, BitSet decision) {
        return sections.getOrDefault(section, Set.of()).contains(decision) && !leftOutAlone.contains(decision);
    }

    private static boolean isIn(BitSet part, BitSet all) {
        var rest = (BitSet) part.clone();
        rest.andNot(all);
        return rest.isEmpty();
    }

    /** The decisions of this text that are refused now; the whole record if it has no list. */
    Set<Point> refused(Adr adr) {
        return noes.isEmpty() && leftOut.isEmpty() ? Set.of() : refused(numbered(adr));
    }

    private Set<Point> refused(Map<Point, BitSet> decisions) {
        return decisions.keySet().stream().filter(point -> decisions.size() == 1 || !point.equals(Point.WHOLE))
                .filter(point -> isRefused(decisions, point)).collect(Collectors.toSet());
    }

    /** The same for the newest text of the reader's own source. */
    Set<Point> refusedInNewest() {
        return refused(newest.getOrDefault(reader, Seen.NOTHING).words());
    }

    /** Whether a decision that counted in the last report of the reader's own source is refused now. */
    boolean isReportRefused() {
        var last = reported.getOrDefault(reader, Seen.NOTHING);
        return last.that(How.COUNTS).stream().anyMatch(point -> isRefused(last.words(), point));
    }

    /**
     * Whether each decision that waits only because it was left out before was in this question for the same reason,
     * under whatever number.
     */
    boolean wereAsked(QuestionId question, Adr adr, List<Standing> open) {
        return open.stream().noneMatch(LeftOut::isLeftOutBefore)
                || asked.getOrDefault(question, Set.of()).containsAll(onlyLeftOut(numbered(adr), open));
    }

    /** The texts of the decisions that a question is about only because they were left out before. */
    private Set<BitSet> onlyLeftOut(Map<Point, BitSet> decisions, List<Standing> standings) {
        if (!otherReasons(standings.getFirst()).isEmpty()) {
            return Set.of();
        }
        return standings.stream().filter(standing -> isLeftOutBefore(standing) && !hasEnded(standing)
                        && otherReasons(standing).isEmpty())
                .map(standing -> plain(decisions.getOrDefault(standing.point(), new BitSet())))
                .collect(Collectors.toSet());
    }

    static boolean isLeftOutBefore(Standing standing) {
        return standing.reasons().stream().anyMatch(cause -> cause.kind() == Cause.Kind.LEFT_OUT_BEFORE);
    }

    static boolean hasEnded(Standing standing) {
        return standing.how() == How.NO_LONGER_COUNTS || standing.how() == How.NOT_ACCEPTED_YET;
    }

    /** The reasons that files and records give. */
    static Set<Cause> otherReasons(Standing standing) {
        return standing.reasons().stream().filter(cause -> cause.kind() != Cause.Kind.NO_FILE
                && cause.kind() != Cause.Kind.LEFT_OUT_BEFORE).collect(Collectors.toSet());
    }
}
