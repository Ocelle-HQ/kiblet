// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.Look;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.server.problem.Problem;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner reads the rules and their versions. */
@RestController
class RuleAddresses {

    @GetMapping(path = "/owner/rules", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<VersionBody> rules(OwnerDesk desk, @RequestParam(required = false) String ended,
            @RequestParam(required = false) String project, @RequestParam(required = false) String allProjects,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var wanted = ProposalAddresses.reach(project, allProjects);
        var onlyEnded = ProposalAddresses.isTrue(ended);
        var list = VersionBody.list("rules", String.valueOf(onlyEnded), project,
                String.valueOf(ProposalAddresses.isTrue(allProjects)));
        var shown = onlyEnded
                ? desk.rules().stream().flatMap(RuleAddresses::lastInForce)
                : desk.rulesInForce().stream()
                        .map(rule -> new Look.Named(rule.id(), rule.versions().getFirst()));
        return VersionBody.page(desk, list, shown.filter(named -> wanted.test(named.version().content())),
                VersionBody::byPriority, after, limit);
    }

    @GetMapping(path = "/owner/rules/{rule}/versions", produces = MediaType.APPLICATION_JSON_VALUE)
    Page<VersionBody> versions(OwnerDesk desk, @PathVariable String rule,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var found = desk.rule(VersionAddresses.identifier(rule).map(RuleId::new).orElseThrow(Problem::unknownRule));
        // Newest first.
        return VersionBody.page(desk, VersionBody.list("versions", found.id().value().toString()),
                found.versions().stream().map(version -> new Look.Named(found.id(), version)),
                named -> new Page.Place(-named.version().number(), ""), after, limit);
    }

    /** For a rule that ended, the version that was in force last. */
    private static Stream<Look.Named> lastInForce(Rule rule) {
        if (rule.versions().stream().anyMatch(version -> version.state() == State.IN_FORCE)) {
            return Stream.empty();
        }
        // The versions are sorted by number.
        return rule.versions().stream()
                .filter(version -> version.state() == State.REPLACED || version.state() == State.WITHDRAWN)
                .reduce((_, later) -> later).stream().map(version -> new Look.Named(rule.id(), version));
    }
}
