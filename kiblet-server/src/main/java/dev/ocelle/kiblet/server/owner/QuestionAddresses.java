// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.ocelle.kiblet.core.HiddenCharacters;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.SourceView;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.server.problem.Problem;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Where the owner sees which records wait for an answer, and answers for exactly the text that was shown. Each request
 * asks for the sources once, because that reads everything.
 */
@RestController
class QuestionAddresses {

    /** A question in the list: without the texts and what belongs to an answer. */
    record Listed(UUID id, String source, int number, String title, String file, String revision, String link,
            List<Integer> decisions, List<Why> reasons, Instant since) {

        static Listed of(SourceView.Question question) {
            var shown = question.record();
            // A question about the whole record can also be about each of its decisions.
            var decisions = question.about().contains(Point.WHOLE) ? List.<Integer>of()
                    : question.about().stream().map(point -> point.decision().getAsInt()).toList();
            return new Listed(question.id().value(), shown.source(), shown.number(), shown.title(), shown.file(),
                    shown.revision(), shown.link(), decisions, question.reasons().stream().map(Why::of).toList(),
                    question.since());
        }

        private long characters() {
            return title.length() + reasons.stream()
                    .flatMap(why -> Stream.of(why.words(), why.sentence()))
                    .filter(Objects::nonNull).mapToLong(String::length).sum();
        }
    }

    record Why(Integer decision, String words, String sentence) {

        static Why of(SourceView.Why why) {
            OptionalInt decision = why.point().decision();
            return new Why(decision.isPresent() ? decision.getAsInt() : null, why.words(),
                    why.sentence().orElse(null));
        }
    }

    /** @param seen names the text that is shown here; the answer must name it */
    record Shown(@JsonUnwrapped Listed question, UUID seen, String text, String earlierText,
            List<String> hiddenCharacters) {

        static Shown of(SourceView.Question question) {
            var shown = question.record();
            var earlier = question.yesGives().map(WaitingReport.Shown::text).orElse(null);
            var hidden = Stream.of(Map.entry("title", shown.title()), Map.entry("text", shown.text()),
                            Map.entry("earlierText", earlier == null ? "" : earlier))
                    .filter(field -> HiddenCharacters.in(field.getValue())).map(Map.Entry::getKey).toList();
            return new Shown(Listed.of(question), question.entry().value(), shown.text(), earlier, hidden);
        }
    }

    record Seen(String seen) {}

    record Sources(List<SourceBody> items) {}

    @GetMapping(path = "/owner/questions", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<Listed> questions(OwnerDesk desk, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        return Page.of("questions", open(desk).map(Listed::of),
                question -> new Page.Place(question.number(), question.source()), Listed::characters, after, limit);
    }

    @GetMapping(path = "/owner/questions/{question}", produces = MediaType.APPLICATION_JSON_VALUE)
    Shown question(OwnerDesk desk, @PathVariable String question) {
        var id = inAddress(question);
        return open(desk).filter(open -> open.id().equals(id)).findFirst().map(Shown::of)
                .orElseThrow(Problem::unknownQuestion);
    }

    @PutMapping(path = "/owner/questions/{question}/accepted")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accept(OwnerDesk desk, @PathVariable String question, @RequestBody Seen sent) {
        answer(desk, question, sent, true);
    }

    @PutMapping(path = "/owner/questions/{question}/left-out")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void leaveOut(OwnerDesk desk, @PathVariable String question, @RequestBody Seen sent) {
        answer(desk, question, sent, false);
    }

    @GetMapping(path = "/owner/sources", produces = MediaType.APPLICATION_JSON_VALUE)
    Sources sources(OwnerDesk desk) {
        return new Sources(desk.sources().stream().map(SourceBody::of).toList());
    }

    private static Stream<SourceView.Question> open(OwnerDesk desk) {
        return desk.sources().stream().flatMap(source -> source.questions().stream());
    }

    private static QuestionId inAddress(String question) {
        return VersionAddresses.identifier(question).map(QuestionId::new).orElseThrow(Problem::unknownQuestion);
    }

    private static void answer(OwnerDesk desk, String question, Seen sent, boolean yes) {
        var id = inAddress(question);
        if (sent.seen() == null) {
            throw Problem.badRequest();
        }
        var seen = VersionAddresses.identifier(sent.seen()).map(EntryId::new)
                .orElseThrow(() -> Problem.badIdentifier("seen"));
        try {
            desk.answer(id, seen, yes);
        } catch (Refused refused) {
            if (!Repeats.ofAnswer(refused.reason(), yes)) {
                throw refused;
            }
        }
    }
}
