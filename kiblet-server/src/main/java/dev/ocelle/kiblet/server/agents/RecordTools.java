// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static java.util.stream.Collectors.joining;

import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.Cause;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Report.Differs;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.server.agents.Tools.Argument;
import dev.ocelle.kiblet.server.agents.Tools.NotDone;
import dev.ocelle.kiblet.server.agents.Tools.Tool;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The tools for the reports about decision records. Every value of a report is shown through {@link Quoted}; the
 * other words here are Kiblet's own.
 */
final class RecordTools {

    private static final String LIST_TOOL = "waiting_records";
    /** The argument that names a report. */
    private static final String WHICH = "report";
    private static final int LONGEST_TITLE = 200;
    /** In place of the title and the text of a record that the owner once refused, if some of its decisions count. */
    private static final String PART = "Not every decision of this record counts. Only decisions that count are "
            + "given here with their words; the title and the rest of the text are not shown. The file can still have "
            + "them: do not take anything else in it as decided. The words are given without the marks of lists and "
            + "tables. If their meaning is not clear, ask a person before you propose a rule.";
    /** The same if none counts. */
    private static final String NONE = "Nothing in this record counts, so its title and text are not shown. The file "
            + "can still have them: do not take anything in it as decided.";

    static final Tool WAITING_RECORDS = new Tool(LIST_TOOL,
            "List what is new in this project's decision records and may need a rule. With `report` you get one of "
                    + "them.",
            List.of(Argument.text(WHICH, "The identifier of a report from the list."),
                    Argument.text("more", "The value from the last answer, for the next part. Send the same report "
                            + "with it.")),
            false, RecordTools::records);

    static final Tool RECORD_DONE = new Tool("record_done",
            "Say that you proposed everything that this report needs, or that it needs nothing.",
            List.of(Argument.text(WHICH, "The identifier of the report that you read.").required()),
            true, RecordTools::done);

    private RecordTools() {}

    private static String records(ProjectDesk desk, Map<String, Object> sent) {
        var reports = desk.reports();
        var more = (String) sent.get("more");
        if (sent.get(WHICH) instanceof String id) {
            return one(find(reports, id), more);
        }
        return list(reports, more);
    }

    static String list(List<WaitingReport> reports, String more) {
        if (reports.isEmpty()) {
            return "No report waits for this project.";
        }
        var head = (reports.size() == 1 ? "1 report waits" : reports.size() + " reports wait")
                + " for this project. Call " + LIST_TOOL + " with report to read one.\n" + Quoted.FROM_A_RECORD;
        return Parts.of(LIST_TOOL, head, reports.stream().map(RecordTools::listed).toList(), more);
    }

    private static String listed(WaitingReport waiting) {
        var shown = waiting.record();
        var lines = new ArrayList<String>();
        lines.add("\nReport " + waiting.id().value());
        value(lines, "Record " + shown.number() + ": " + words(waiting.report().kind()) + ". Its source"
                + (shown.title().isPresent() ? " and title:" : ":"), shown.source());
        shown.title().ifPresent(title -> lines.addAll(Quoted.lines(Words.cut(title, LONGEST_TITLE))));
        return String.join("\n", lines);
    }

    static String one(WaitingReport waiting, String more) {
        var shown = waiting.record();
        var lines = new ArrayList<String>();
        lines.add("This record " + switch (waiting.report().kind()) {
            case NEW -> "is new.";
            case CHANGED -> "has changed.";
            case NO_LONGER_COUNTS -> "no longer counts.";
        });
        shown.decisions().forEach(decision -> lines.add(standing(decision)));
        value(lines, "Source:", shown.source());
        boolean counts = shown.decisions().stream().anyMatch(decision -> decision.how() == How.COUNTS);
        shown.title().ifPresentOrElse(title -> value(lines, "Title:", title), () -> lines.add(counts ? PART : NONE));
        value(lines, "Revision:", shown.revision());
        value(lines, "File:", shown.file());
        value(lines, counts || shown.text().isPresent() ? "Link, to send as source with a proposal:" : "Link:",
                shown.link());
        differences(lines, waiting.report().differs());
        var unclear = shown.decisions().stream().filter(decision -> !decision.unclear().isEmpty()).toList();
        unclear.forEach(decision -> unclear(lines, decision));
        shown.decisions().forEach(decision -> decision.words().ifPresent(words ->
                value(lines, name(decision, "The record", "Decision ") + " says:", words)));
        shown.text().ifPresent(text -> value(lines, "Text:", text));
        if (!unclear.isEmpty()) {
            lines.add("Look whether a part is replaced before you propose a rule.");
        }
        var head = "Report " + waiting.id().value() + ", record " + shown.number() + ".\n" + Quoted.FROM_A_RECORD;
        return Parts.of(LIST_TOOL, head, lines, more);
    }

    private static void value(List<String> lines, String label, String value) {
        lines.add(label);
        lines.addAll(Quoted.lines(value));
    }

    private static String standing(WaitingReport.Decision decision) {
        var replaced = decision.replacedBy().isEmpty() ? "" : ", replaced by record "
                + decision.replacedBy().stream().map(String::valueOf).collect(joining(" and "));
        return name(decision, "The record", "Decision ") + " " + words(decision.how()) + replaced + ".";
    }

    private static String name(WaitingReport.Decision decision, String whole, String numbered) {
        var number = decision.point().decision();
        return number.isPresent() ? numbered + number.getAsInt() : whole;
    }

    private static void differences(List<String> lines, Differs differs) {
        var found = new ArrayList<String>();
        if (differs.title()) {
            found.add("The title.");
        }
        if (differs.pageStatus()) {
            found.add("The status of the page.");
        }
        if (!differs.decisions().isEmpty()) {
            found.add("The words of these decisions: " + numbers(differs.decisions()) + ".");
        }
        if (!differs.standings().isEmpty()) {
            found.add("How these decisions stand: " + numbers(differs.standings()) + ".");
        }
        for (var section : differs.sections()) {
            if (section.isEmpty()) {
                found.add("The text outside all sections.");
            } else {
                value(found, "The section with this name:", section);
            }
        }
        if (!found.isEmpty()) {
            lines.add("What differs from the last report:");
            lines.addAll(found);
        }
    }

    private static String numbers(List<Integer> numbers) {
        return numbers.stream().map(String::valueOf).collect(joining(", "));
    }

    private static void unclear(List<String> lines, WaitingReport.Decision decision) {
        lines.add("A person said that " + name(decision, "this record", "decision ")
                + " counts, although this was not clear:");
        for (var why : decision.unclear()) {
            lines.add(words(why.kind()));
            why.sentence().ifPresentOrElse(sentence -> {
                why.number().ifPresent(number -> lines.add("ADR-" + number + " says:"));
                lines.addAll(Quoted.lines(sentence));
            }, () -> why.number().ifPresent(number ->
                    lines.add("It comes from ADR-" + number + ". Its sentence is not shown.")));
        }
    }

    private static String words(ReportKind kind) {
        return switch (kind) {
            case NEW -> "new";
            case CHANGED -> "changed";
            case NO_LONGER_COUNTS -> "no longer counts";
        };
    }

    private static String words(How how) {
        return switch (how) {
            case COUNTS -> "counts";
            case NOT_ACCEPTED_YET -> "is not accepted yet";
            case NO_LONGER_COUNTS -> "no longer counts";
            case WAITS -> "waits for a person";
            case LEFT_OUT -> "was left out";
        };
    }

    private static String words(Cause.Kind kind) {
        return switch (kind) {
            case REPLACED -> "Another record replaces it.";
            case HAD_REPLACED -> "Another record replaced it once.";
            case ASKED -> "A sentence of another record is not clear.";
            case STATUSES -> "The two statuses of the record do not agree.";
            case ITSELF -> "A sentence of the record itself is not clear.";
            case NO_FILE -> "Its file is gone or broken, or two files have its number.";
            case MANY -> "There are very many reasons.";
            case LEFT_OUT_BEFORE -> "A person left out the same text before.";
        };
    }

    private static String done(ProjectDesk desk, Map<String, Object> sent) {
        var id = (String) sent.get(WHICH);
        // Only a report that the project can list, or could before it was done, is accepted by the core.
        desk.dealtWith(Tools.identifier(id).map(EntryId::new).orElseThrow(RecordTools::unknown));
        return "Done. This report no longer waits for this project.";
    }

    private static WaitingReport find(List<WaitingReport> reports, String id) {
        var wanted = Tools.identifier(id).map(EntryId::new).orElseThrow(RecordTools::unknown);
        return reports.stream().filter(waiting -> waiting.id().equals(wanted)).findFirst()
                .orElseThrow(RecordTools::unknown);
    }

    /** The same for a report that is hidden, of another project, done, made up or no identifier at all. */
    private static NotDone unknown() {
        return new NotDone(Words.of(new Reason.UnknownReport(new EntryId(new UUID(0, 0)))));
    }
}
