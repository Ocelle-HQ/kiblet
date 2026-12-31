// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.SourceState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * What is kept about one source: every entry, in the order added, and the last state. It never changes; adding gives a
 * new one.
 */
record Records(List<Line> lines, Optional<SourceState> state) {

    /** An entry and its time, with the answer if the owner's answer added it. */
    record Line(Instant at, Noticed entry, Optional<Answer> answer) {}

    static final Records NONE = new Records(List.of(), Optional.empty());

    Records with(Instant at, Noticed entry, Optional<Answer> answer) {
        var more = new ArrayList<>(lines);
        more.add(new Line(at, entry, answer));
        return new Records(List.copyOf(more), state);
    }

    Records with(SourceState newState) {
        return new Records(lines, Optional.of(newState));
    }

    /** The last entry of each number. */
    Map<Integer, Noticed> newest() {
        return last(entry -> true);
    }

    /** The last entry with a report, of each number that has one. */
    Map<Integer, Noticed> reported() {
        return last(entry -> entry.report().isPresent());
    }

    /** The numbers of the records that ever got a no, whatever came later. */
    Set<Integer> refused() {
        return lines.stream().filter(line -> line.answer().filter(answer -> !answer.yes()).isPresent())
                .map(line -> line.entry().number()).collect(Collectors.toSet());
    }

    /** What a reading of this source and the owner see. */
    KnownSource known(SourceKey key, Map<EntryId, Map<Optional<ProjectId>, Mark>> marks) {
        var reported = reported();
        var times = new HashMap<EntryId, Instant>();
        var asked = new HashMap<QuestionId, Instant>();
        for (var line : lines) {
            times.put(line.entry().id(), line.at());
            line.entry().question().ifPresent(question -> asked.putIfAbsent(question, line.at()));
        }
        var records = newest().entrySet().stream()
                .map(newest -> {
                    var report = Optional.ofNullable(reported.get(newest.getKey()));
                    List<Mark> ofReport = report
                            .map(entry -> List.copyOf(marks.getOrDefault(entry.id(), Map.of()).values()))
                            .orElse(List.of());
                    return new KnownRecord(newest.getValue(), report,
                            report.map(entry -> times.get(entry.id())),
                            newest.getValue().question().map(asked::get), answers(newest.getKey()), ofReport);
                })
                .toList();
        return new KnownSource(key, state, records);
    }

    private Map<Integer, Noticed> last(Predicate<Noticed> wanted) {
        var last = new HashMap<Integer, Noticed>();
        for (var line : lines) {
            if (wanted.test(line.entry())) {
                last.put(line.entry().number(), line.entry());
            }
        }
        return last;
    }

    /** Every answer that the record ever got, by question. */
    private Map<QuestionId, Answer> answers(int number) {
        var answers = new HashMap<QuestionId, Answer>();
        for (var line : lines) {
            if (line.entry().number() == number) {
                line.answer().ifPresent(answer -> answers.put(line.entry().question().orElseThrow(), answer));
            }
        }
        return answers;
    }
}
