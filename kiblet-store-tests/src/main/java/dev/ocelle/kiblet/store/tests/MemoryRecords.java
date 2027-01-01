// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Offer;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.LastReport;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.SourceState;
import dev.ocelle.kiblet.core.store.VisibleReport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What {@link MemoryStore} keeps about sources, in the order stored, and the views of it. */
final class MemoryRecords {

    sealed interface Kept {}

    /** An entry; with an answer if the owner's answer made it. */
    record Entered(SourceKey source, Instant at, Noticed entry, Optional<Answer> answer) implements Kept {

        Past past() {
            return new Past(source, entry, answer.map(Answer::yes));
        }
    }

    record Stated(SourceKey source, SourceState state) implements Kept {}

    record Marked(EntryId report, Mark mark) implements Kept {}

    private MemoryRecords() {}

    /** The entries about records, in the order added. */
    static Stream<Entered> entered(List<Kept> kept) {
        return kept.stream().filter(Entered.class::isInstance).map(Entered.class::cast);
    }

    static List<KnownSource> sources(List<Kept> kept) {
        var keys = new LinkedHashSet<SourceKey>();
        for (var item : kept) {
            if (item instanceof Entered entered) {
                keys.add(entered.source());
            } else if (item instanceof Stated stated) {
                keys.add(stated.source());
            }
        }
        return keys.stream().map(key -> known(kept, key)).toList().reversed();
    }

    static KnownSource known(List<Kept> kept, SourceKey key) {
        Optional<SourceState> state = Optional.empty();
        var newest = new LinkedHashMap<Integer, Noticed>();
        var reported = new HashMap<Integer, Entered>();
        var asked = new HashMap<QuestionId, Instant>();
        var answers = new HashMap<Integer, Map<QuestionId, Answer>>();
        for (var item : kept) {
            if (item instanceof Stated stated && stated.source().equals(key)) {
                state = Optional.of(stated.state());
            } else if (item instanceof Entered entered && entered.source().equals(key)) {
                var entry = entered.entry();
                newest.put(entry.number(), entry);
                if (entry.report().isPresent()) {
                    reported.put(entry.number(), entered);
                }
                entry.question().ifPresent(question -> asked.putIfAbsent(question, entered.at()));
                entered.answer().ifPresent(answer -> answers
                        .computeIfAbsent(entry.number(), number -> new HashMap<>())
                        .put(entry.question().orElseThrow(), answer));
            }
        }
        var records = newest.entrySet().stream()
                .map(record -> {
                    var last = Optional.ofNullable(reported.get(record.getKey()));
                    var report = last.map(Entered::entry);
                    return new KnownRecord(record.getValue(), report, last.map(Entered::at),
                            record.getValue().question().map(asked::get),
                            answers.getOrDefault(record.getKey(), Map.of()),
                            report.map(entry -> marks(kept, entry.id())).orElse(List.of()));
                })
                .toList();
        return new KnownSource(key, state, records.reversed());
    }

    static List<VisibleReport> reports(List<Kept> kept, ProjectId asker) {
        var reports = new ArrayList<VisibleReport>();
        for (var source : sources(kept)) {
            if (source.key().project().map(asker::equals).orElse(true)) {
                for (var record : source.records()) {
                    record.reported().filter(_ -> mayBeNamed(record)).ifPresent(reported -> reports.add(
                            new VisibleReport(source.key(), reported, record.newest(), record.marks().stream()
                                    .anyMatch(mark -> mark.project().map(asker::equals).orElse(true)))));
                }
            }
        }
        return reports;
    }

    private static boolean mayBeNamed(KnownRecord record) {
        return record.reported().filter(reported -> Offer.holds(reported.standings(), record.newest().standings()))
                .isPresent();
    }

    /** The one with this identifier, or else the first. It asks the rule each time; a store in a database keeps it. */
    static Optional<LastReport> report(List<Kept> kept, Set<SourceKey> among, EntryId report) {
        var reports = sources(kept).stream().filter(source -> among.contains(source.key()))
                .flatMap(source -> source.records().stream().flatMap(record -> record.reported().stream()
                        .map(reported -> new LastReport(source.key(), reported.number(), reported.id(),
                                mayBeNamed(record))))).toList();
        return reports.stream().filter(last -> last.id().equals(report)).findFirst()
                .or(() -> reports.stream().findFirst());
    }

    /** Strict, so that a test of the core finds an item that no entry made. */
    static void checkItems(List<Kept> kept, Act act) {
        if (act instanceof Act.Proposed proposed && !proposed.madeFrom().isEmpty()) {
            var known = entered(kept)
                    .map(entered -> new Item(ItemKind.RECORD,
                            ItemId.ofRecord(entered.source(), entered.entry().number())))
                    .collect(Collectors.toSet());
            if (!known.containsAll(proposed.madeFrom())) {
                throw new IllegalArgumentException("a version is made from an item that has no entry");
            }
        }
    }

    /** The records that ever got a no, by source. */
    static Map<SourceKey, Set<Integer>> refused(List<Kept> kept, ProjectId asker) {
        var refused = new HashMap<SourceKey, Set<Integer>>();
        for (var item : kept) {
            if (item instanceof Entered entered && entered.answer().filter(answer -> !answer.yes()).isPresent()
                    && entered.source().project().map(asker::equals).orElse(true)) {
                refused.computeIfAbsent(entered.source(), key -> new HashSet<>()).add(entered.entry().number());
            }
        }
        return refused;
    }

    static Map<Integer, EntryId> leftOut(List<Kept> kept, SourceKey reader, Predicate<SourceKey> which) {
        var newest = new HashMap<Integer, EntryId>();
        var refused = new HashSet<Integer>();
        for (var entered : siblings(kept, reader, which)) {
            var entry = entered.entry();
            newest.put(entry.number(), entry.id());
            if (entered.answer().filter(answer -> !answer.yes()).isPresent()) {
                refused.add(entry.number());
            }
        }
        newest.keySet().retainAll(refused);
        return newest;
    }

    static Stream<Past> past(List<Kept> kept, SourceKey reader, int number, Predicate<SourceKey> which) {
        return siblings(kept, reader, which).stream()
                .filter(entered -> entered.entry().number() == number)
                .map(Entered::past);
    }

    /** The entries of the sources with the same project setting as the reader that {@code which} accepts. */
    private static List<Entered> siblings(List<Kept> kept, SourceKey reader, Predicate<SourceKey> which) {
        return entered(kept)
                .filter(entered -> entered.source().project().equals(reader.project()) && which.test(entered.source()))
                .toList();
    }

    /** A second mark of the same asker changes nothing. */
    static void mark(List<Kept> kept, EntryId report, Mark mark) {
        if (kept.stream().noneMatch(item -> item instanceof Entered entered && entered.entry().id().equals(report))) {
            throw new IllegalArgumentException("there is no such entry to mark");
        }
        if (marks(kept, report).stream().noneMatch(other -> other.project().equals(mark.project()))) {
            kept.add(new Marked(report, mark));
        }
    }

    private static List<Mark> marks(List<Kept> kept, EntryId report) {
        var marks = new ArrayList<Mark>();
        for (var item : kept) {
            if (item instanceof Marked marked && marked.report().equals(report)) {
                marks.add(marked.mark());
            }
        }
        return marks.reversed();
    }
}
