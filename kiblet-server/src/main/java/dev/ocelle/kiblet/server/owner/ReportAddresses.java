// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.server.problem.Problem;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner sees which reports wait for an agent. */
@RestController
class ReportAddresses {

    /** A report as the file calls it. */
    record Waiting(UUID id, String kind, String source, int number, String title, String file, String revision,
            String link, List<Stands> decisions, Instant since, String text) {

        static Waiting of(WaitingReport report) {
            var shown = report.record();
            return new Waiting(report.id().value(), SourceBody.code(report.report().kind()), shown.source(),
                    shown.number(), shown.title(), shown.file(), shown.revision(), shown.link(),
                    shown.decisions().stream().map(Stands::of).toList(), report.since().orElseThrow(), shown.text());
        }

        private long characters() {
            return (long) title.length() + text.length() + decisions.stream()
                    .flatMap(decision -> decision.unclear().stream())
                    .flatMap(why -> Stream.of(why.words(), why.sentence()))
                    .filter(Objects::nonNull).mapToLong(String::length).sum();
        }
    }

    /**
     * @param number null for the whole record
     * @param unclear empty if no person had to say that it counts
     */
    record Stands(Integer number, String stands, List<Integer> replacedBy, List<Unclear> unclear) {

        static Stands of(WaitingReport.Decision decision) {
            var number = decision.point().decision();
            return new Stands(number.isPresent() ? number.getAsInt() : null, SourceBody.code(decision.how()),
                    decision.replacedBy(), decision.unclear().stream().map(Unclear::of).toList());
        }
    }

    /**
     * Why it was unclear, in the words of the question.
     *
     * @param record the number of the one that the sentence is from; null if there is no sentence
     */
    record Unclear(Integer record, String words, String sentence) {

        static Unclear of(WaitingReport.Why why) {
            var number = why.number();
            return new Unclear(number.isPresent() ? number.getAsInt() : null, words(why), why.sentence().orElse(null));
        }

        private static String words(WaitingReport.Why why) {
            var other = why.number().isPresent() ? "ADR-" + why.number().getAsInt() : "Another record";
            return switch (why.kind()) {
                case REPLACED -> other + " replaces it.";
                case HAD_REPLACED -> other + " replaced it before, but does not any more.";
                case ASKED -> other + " says something about it that is not clear.";
                case STATUSES -> "The page status and the text of \"Status\" do not agree.";
                case ITSELF -> "Its sentence is not clear, or the record that it names is missing or cannot be read.";
                case NO_FILE -> "Its file is gone or broken, or two files have its number.";
                case MANY -> "There are too many reasons to show each.";
            };
        }
    }

    @GetMapping(path = "/owner/reports", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<Waiting> reports(OwnerDesk desk, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        var all = desk.sources().stream().flatMap(source -> source.reports().stream()).map(Waiting::of);
        return Page.of("reports", all, report -> new Page.Place(report.number(), report.source()), Waiting::characters,
                after, limit);
    }

    // The core takes a mark that is there already, so a repeat is a success.
    @PutMapping(path = "/owner/reports/{report}/dealt-with")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dealtWith(OwnerDesk desk, @PathVariable String report) {
        desk.dealtWith(
                VersionAddresses.identifier(report).map(EntryId::new).orElseThrow(Problem::unknownReport));
    }
}
