// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.Records.NOTHING;

import dev.ocelle.kiblet.core.WaitingReport.Decision;
import dev.ocelle.kiblet.core.WaitingReport.Shown;
import dev.ocelle.kiblet.core.WaitingReport.Why;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.RecordReader;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Report.Differs;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Takes out of a report for a project what the owner refused. The report of a record that ever got a no comes whole
 * if each of its decisions counts, in part if some do, and else without any words. From the report of every other
 * record only sentences of refused records are taken. The owner's reports do not pass here.
 *
 * @param refused the numbers of the records that ever got a no in the source of the report or in one that shares its
 *     answers with it
 */
record Withheld(Set<Integer> refused) {

    /**
     * @param text that of the report; empty if today's rules cannot read it
     * @param newest how the record stands in its newest entry
     * @param sameWords whether the report shows the words of that entry. Its reasons are always from there, so if not,
     *     a sentence of the record itself can be from a refused text
     */
    WaitingReport from(WaitingReport report, Optional<RecordReader.Adr> text, List<Standing> newest,
            boolean sameWords) {
        var record = report.record();
        if (!refused.contains(record.number())) {
            return with(report, record.title(), record.text(), report.report().differs(), decisions(record, true));
        }
        var counting = counting(record, newest);
        if (counting.isEmpty()) {
            return with(report, Optional.empty(), Optional.empty(), NOTHING, record.decisions().stream()
                    .map(d -> new Decision(d.point(), d.how(), d.replacedBy(), List.of(), Optional.empty())).toList());
        }
        // The line of the whole record beside a list is not asked: each decision also has the reasons of the whole
        // record, so if each one counts, the record does too. A yes to a missing file lets it count if any does.
        if (counting.size() == record.decisions().size()) {
            var sections = text.stream().flatMap(adr -> adr.sections().stream()).map(RecordReader.Section::name)
                    .collect(Collectors.toSet());
            return with(report, record.title(), record.text(), differs(report.report(), counting, sections),
                    decisions(record, sameWords));
        }
        var words = words(record, text);
        var decisions = decisions(record, false).stream().map(d -> new Decision(d.point(), d.how(), d.replacedBy(),
                d.unclear(), Optional.ofNullable(words.get(d.point())).filter(_ -> counting.contains(d.point()))))
                .toList();
        return with(report, Optional.empty(), Optional.empty(),
                ofDecisions(differs(report.report(), counting, Set.of())), decisions);
    }

    private static WaitingReport with(WaitingReport report, Optional<String> title, Optional<String> text,
            Differs differs, List<Decision> decisions) {
        var record = report.record();
        return new WaitingReport(report.id(), new Report(report.report().kind(), differs),
                new Shown(record.source(), record.number(), title, decisions, record.revision(), record.file(), text,
                        record.link()), report.since());
    }

    /** What counts in the shown entry and in the newest one, where the whole record stands for what is not there. */
    private static Set<Point> counting(Shown record, List<Standing> newest) {
        var hows = newest.stream().collect(Collectors.toMap(Standing::point, Standing::how));
        return record.decisions().stream().filter(decision -> decision.how() == How.COUNTS
                        && hows.getOrDefault(decision.point(), hows.get(Point.WHOLE)) == How.COUNTS)
                .map(Decision::point).collect(Collectors.toSet());
    }

    /** Only what the shown words have. A new report names nothing: the last one was about other words. */
    private static Differs differs(Report report, Set<Point> shown, Set<String> sections) {
        var differs = report.differs();
        return report.kind() == ReportKind.NEW ? NOTHING : new Differs(differs.title(), differs.pageStatus(),
                differs.sections().stream().filter(sections::contains).toList(),
                differs.decisions().stream().filter(number -> shown.contains(Point.of(number))).toList(),
                differs.standings());
    }

    private static Differs ofDecisions(Differs differs) {
        return new Differs(false, false, List.of(), differs.decisions(), differs.standings());
    }

    /** None if the text is read otherwise today: a number could then stand for other words than the owner answered. */
    private static Map<Point, String> words(Shown record, Optional<RecordReader.Adr> text) {
        var words = new HashMap<Point, String>();
        text.ifPresent(adr -> adr.decisions().forEach(d -> words.put(Point.of(d.number()), d.text())));
        return words.keySet().equals(record.decisions().stream().map(Decision::point).collect(Collectors.toSet()))
                ? words : Map.of();
    }

    /** @param own whether the sentences of the record itself are given */
    private List<Decision> decisions(Shown record, boolean own) {
        return record.decisions().stream().map(decision -> new Decision(decision.point(), decision.how(),
                decision.replacedBy(), decision.unclear().stream().map(why -> why(why, record.number(), own)).toList(),
                decision.words())).toList();
    }

    private Why why(Why why, int record, boolean own) {
        if (why.number().equals(OptionalInt.of(record))) {
            return own ? why : new Why(why.kind(), OptionalInt.empty(), Optional.empty());
        }
        return why.number().isPresent() && refused.contains(why.number().getAsInt())
                ? new Why(why.kind(), why.number(), Optional.empty()) : why;
    }
}
