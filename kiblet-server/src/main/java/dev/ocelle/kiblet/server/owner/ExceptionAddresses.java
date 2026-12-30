// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Asked;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RequestState;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.HashMap;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner sees the requests for an exception, and answers each on its own. */
@RestController
class ExceptionAddresses {

    /** @param place minus its position in the order of storing, so the newest comes first and no place ever changes */
    private record Stored(long place, Asked asked) {

        private long characters() {
            var request = asked.request();
            return (long) request.about().work().length() + request.about().place().length() + request.wrong().length();
        }
    }

    @GetMapping(path = "/owner/exceptions", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<ExceptionBody.Entry> exceptions(OwnerDesk desk, @RequestParam(required = false) String state,
            @RequestParam(required = false) String project, @RequestParam(required = false) String after,
            @RequestParam(required = false) String limit) {
        if (state != null && !"waiting".equals(state)) {
            throw Problem.badRequest();
        }
        var all = desk.exceptions();
        // Read after the requests: rules are only added, so the version of each request is there.
        var rules = new HashMap<VersionId, RuleId>();
        desk.rules().forEach(rule -> rule.versions().forEach(version -> rules.put(version.id(), rule.id())));
        var wanted = IntStream.range(0, all.size()).mapToObj(at -> new Stored(at - all.size() + 1L, all.get(at)))
                .filter(stored -> state == null || stored.asked().state() == RequestState.WAITING)
                .filter(stored -> project == null || stored.asked().request().project().value().equals(project));
        return Page.of(VersionBody.list("exceptions", state, project), wanted,
                        stored -> new Page.Place(stored.place(), ""), Stored::characters, after, limit)
                .map(stored -> ExceptionBody.Entry.of(stored.asked(),
                        rules.get(stored.asked().request().version())));
    }

    @GetMapping(path = "/owner/exceptions/{exception}", produces = MediaType.APPLICATION_JSON_VALUE)
    ExceptionBody exception(OwnerDesk desk, @PathVariable String exception) {
        return shown(desk, inAddress(exception));
    }

    @PutMapping(path = "/owner/exceptions/{exception}/approval", produces = MediaType.APPLICATION_JSON_VALUE)
    ExceptionBody approve(OwnerDesk desk, @PathVariable String exception,
            @RequestBody(required = false) LongText sent) {
        return answered(desk, exception, sent, desk::yes, Repeats::ofExceptionYes);
    }

    @PutMapping(path = "/owner/exceptions/{exception}/rejection", produces = MediaType.APPLICATION_JSON_VALUE)
    ExceptionBody reject(OwnerDesk desk, @PathVariable String exception,
            @RequestBody(required = false) LongText sent) {
        return answered(desk, exception, sent, desk::no, Repeats::ofExceptionNo);
    }

    @PutMapping(path = "/owner/exceptions/{exception}/withdrawal", produces = MediaType.APPLICATION_JSON_VALUE)
    ExceptionBody withdraw(OwnerDesk desk, @PathVariable String exception,
            @RequestBody(required = false) LongText sent) {
        return answered(desk, exception, sent, desk::withdraw, Repeats::ofExceptionWithdrawal);
    }

    /** Does it, or finds out that it is done already, and shows how the request stands now. */
    private static ExceptionBody answered(OwnerDesk desk, String exception, LongText sent,
            Consumer<ExceptionId> change, Predicate<Reason> isRepeat) {
        var id = inAddress(exception);
        if (sent != null) {
            // It knows no field, so there is nothing to take from it.
            StrictContent.read(sent, Set.of(), content -> content);
        }
        try {
            change.accept(id);
        } catch (Refused refused) {
            if (!isRepeat.test(refused.reason())) {
                throw refused;
            }
        }
        return shown(desk, id);
    }

    private static ExceptionBody shown(OwnerDesk desk, ExceptionId id) {
        var found = desk.exception(id);
        var version = new Look.Named(found.rule(), found.version());
        return ExceptionBody.of(found, VersionBody.of(version, VersionBody.projects(desk)));
    }

    private static ExceptionId inAddress(String exception) {
        return VersionAddresses.identifier(exception).map(ExceptionId::new)
                .orElseThrow(Problem::unknownExceptionRequest);
    }
}
