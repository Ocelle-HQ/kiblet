// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Where the owner reads what an agent of a project gets. */
@RestController
class AgentRulesAddress {

    /** A rule as the project gets it. */
    record Given(UUID rule, UUID version, int number, String priority, String text, String reason,
            boolean allProjects, List<String> kinds, List<String> paths, String source,
            List<VersionBody.LinkBody> links) {

        private static Given of(GivenRule given) {
            var content = given.content();
            return new Given(given.rule().value(), given.version().value(), given.number(),
                    content.priority().name(), content.text(), content.reason(),
                    content.reach() instanceof Reach.AllProjects, VersionBody.kinds(content),
                    VersionBody.paths(content), VersionBody.source(content), VersionBody.LinkBody.of(content.links()));
        }
    }

    record LeftOut(int forKinds, int asPublic) {}

    record AgentRules(List<String> kinds, boolean kindsUsed, List<Given> items, LeftOut leftOut, String next) {}

    /** @param query for the kinds: as a list of its own, Spring would divide a single one at its commas */
    @GetMapping(path = "/owner/projects/{project}/agent-rules", produces = MediaType.APPLICATION_JSON_VALUE)
    AgentRules rules(OwnerDesk desk, @PathVariable String project, @RequestParam MultiValueMap<String, String> query,
            @RequestParam(required = false) String after, @RequestParam(required = false) String limit) {
        var kinds = query.getOrDefault("kind", List.of());
        var gets = desk.whatAgentsGet(ProjectAddresses.inAddress(project), kinds);
        var applying = gets.applying();
        var list = VersionBody.list("agent-rules",
                Stream.concat(Stream.of(project), kinds.stream().sorted()).toArray(String[]::new));
        var page = Page.of(list, applying.rules().stream(), AgentRulesAddress::byPriority,
                given -> VersionBody.characters(given.content()), after, limit).map(Given::of);
        return new AgentRules(applying.kinds().stream().map(WorkKind::value).sorted().toList(),
                applying.kindsNotNamed().isEmpty(), page.items(),
                new LeftOut(gets.leftOutForKinds(), gets.leftOutAsPublic()), page.next());
    }

    /** The order of {@code get_rules}. */
    private static Page.Place byPriority(GivenRule given) {
        return new Page.Place(given.content().priority().ordinal(), given.rule().value().toString());
    }
}
