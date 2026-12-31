// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import dev.ocelle.kiblet.core.Asked;
import dev.ocelle.kiblet.core.HiddenCharacters;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.RuleId;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * A request for an exception as the file calls it. The owner answers what stands here, so every part of it is here,
 * and nothing is shortened.
 *
 * @param refutation null if nobody tried, which is not an empty text
 */
record ExceptionBody(@JsonUnwrapped Entry entry, String reason, String sideEffects, String refutation,
        VersionBody ruleVersion, List<Entry> others, int othersMore) {

    /** What a list shows: without the long texts. */
    record Entry(UUID id, String state, String project, UUID rule, UUID version, String work, String place,
            String wrong, VersionBody.Proposer askedBy, Instant askedAt, VersionBody.Answered answer,
            Withdrawn withdrawn, List<String> hiddenCharacters) {

        static Entry of(Asked asked, RuleId rule) {
            return of(asked, rule, hidden(asked));
        }

        private static Entry of(Asked asked, RuleId rule, List<String> hiddenCharacters) {
            var request = asked.request();
            return new Entry(request.id().value(), SourceBody.code(asked.state()), request.project().value(),
                    rule.value(), request.version().value(), request.about().work(), request.about().place(),
                    request.wrong(),
                    new VersionBody.Proposer(request.by().name(), request.by().kind() == Identity.Kind.AGENT),
                    request.at(),
                    request.answer().map(answer ->
                            new VersionBody.Answered(answer.yes(), answer.by().name(), answer.at())).orElse(null),
                    request.withdrawn().map(taken -> new Withdrawn(taken.by().name(), taken.at())).orElse(null),
                    hiddenCharacters);
        }

        private static List<String> hidden(Asked asked) {
            var request = asked.request();
            return named(Stream.of(Map.entry("work", request.about().work()),
                    Map.entry("place", request.about().place()), Map.entry("wrong", request.wrong())));
        }
    }

    record Withdrawn(String by, Instant at) {}

    static ExceptionBody of(Asked.ForOwner found, VersionBody ruleVersion) {
        var texts = found.texts();
        var refutation = texts.refutation().orElse(null);
        var hidden = new ArrayList<>(Entry.hidden(found.asked()));
        hidden.addAll(named(Stream.of(Map.entry("reason", texts.reason()),
                Map.entry("sideEffects", texts.sideEffects()),
                Map.entry("refutation", texts.refutation().orElse("")))));
        return new ExceptionBody(Entry.of(found.asked(), found.rule(), hidden), texts.reason(), texts.sideEffects(),
                refutation, ruleVersion,
                found.others().stream().map(other -> Entry.of(other, found.rule())).toList(), found.more());
    }

    /** The names of the fields that have a character that a screen does not show. */
    static List<String> named(Stream<Map.Entry<String, String>> fields) {
        return fields.filter(field -> HiddenCharacters.in(field.getValue())).map(Map.Entry::getKey).toList();
    }
}
