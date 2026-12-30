// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

@ServerWithProjects
class RuleAddressesTest extends WithRules {

    private static final String RULES = "/owner/rules";

    private static String of(ProjectId project) {
        return RULES + "?project=" + project.value();
    }

    private static String versions(UUID rule) {
        return RULES + "/" + rule + "/versions";
    }

    @Test
    void theRulesInForceAreListedAndWithEndedThoseThatWere() throws Exception {
        var project = project();
        var stays = approved(content(project, "stays"));
        desk().proposeVersion(stays.rule(), content(project, "stays, waiting"));
        var withdrawn = approved(content(project, "first"));
        var second = desk().proposeVersion(withdrawn.rule(), content(project, "second"));
        desk().yes(second.version());
        desk().withdraw(second.version());
        desk().proposeVersion(withdrawn.rule(), content(project, "third, waiting"));
        var replaced = approved(content(project, "replaced"));
        approved(content(project, "takes its place", new Link.Replaces(replaced.version(), Optional.empty())));
        desk().no(desk().proposeRule(content(project, "never in force")).version());
        desk().proposeRule(content(project, "still waiting"));

        var inForce = get(of(project));
        var ended = get(of(project) + "&ended=true");

        assertEquals(Set.of("stays", "takes its place"), Set.copyOf(each(inForce, "text")));
        assertEquals(inForce, get(of(project) + "&ended=false"));
        assertEquals(Set.of("second", "replaced"), Set.copyOf(each(ended, "text")));
        assertEquals(Set.of("withdrawn", "replaced"), Set.copyOf(each(ended, "state")));
    }

    /** By the priority of the version that is shown, not of a newer one. */
    @Test
    void endedRulesAreSortedByWhatTheyShow() throws Exception {
        var project = project();
        var later = approved(content(project, "later"));
        desk().withdraw(later.version());
        var first = approved(with(content(project, "first"), Priority.P0, Set.of()));
        desk().withdraw(first.version());
        desk().no(desk().proposeVersion(first.rule(), content(project, "never")).version());

        assertEquals(List.of("first", "later"), allPages(of(project) + "&ended=true&limit=1").stream()
                .map(item -> item.get("text").asString()).toList());
    }

    @Test
    void theFiltersLeaveOutWhatDoesNotFit() throws Exception {
        var project = project();
        approved(content(project, "of the project"));
        approved(content(project(), "of another project"));
        var everywhere = approved(content(null, "of all projects " + project.value()));
        try {
            assertEquals(List.of("of the project"), each(get(of(project)), "text"));
            var all = allPages(RULES + "?allProjects=true").stream().map(item -> item.get("text").asString()).toList();
            assertEquals(List.of("of all projects " + project.value()),
                    all.stream().filter(text -> text.endsWith(project.value()) || text.startsWith("of the")
                            || text.startsWith("of another")).toList());
            for (var query : List.of("project=" + project.value() + "&allProjects=true", "ended=yes", "limit=0")) {
                assertCode(400, "bad-request", ask("GET " + RULES + "?" + query, "", bearer(signIn())));
            }
            assertEquals("{\"items\":[],\"next\":null}", get(RULES + "?project=no-such-project").toString());
        } finally {
            // The other tests of this server share its rules for all projects.
            desk().withdraw(everywhere.version());
        }
    }

    @Test
    void theVersionsOfARuleAreNewestFirstWithTheirStates() throws Exception {
        var project = publicProject();
        var rule = desk().proposeRule(content(project, "one"));
        desk().yes(rule.version(), true);
        desk().no(desk().proposeVersion(rule.rule(), content(project, "two")).version());
        desk().proposeVersion(rule.rule(), content(project, "three"));
        var four = desk().proposeVersion(rule.rule(), content(project, "four"));
        desk().yes(four.version());
        desk().proposeVersion(rule.rule(), content(project, "five"));

        var all = allPages(versions(rule.rule().value()) + "?limit=2");

        assertEquals(List.of("5 waiting", "4 in-force", "3 outdated", "2 rejected", "1 replaced"), all.stream()
                .map(item -> item.get("number").asInt() + " " + item.get("state").asString()).toList());
        var first = all.getLast();
        var version = desk().rule(rule.rule()).versions().getFirst();
        var answered = version.answer().orElseThrow().at();
        var allowed = version.publicPermission().orElseThrow().at();
        assertEquals("{\"approved\":true,\"by\":\"Test Owner\",\"at\":\"" + answered + "\"}",
                first.get("answer").toString());
        assertEquals("{\"by\":\"Test Owner\",\"at\":\"" + allowed + "\"}", first.get("publicApproval").toString());
        assertEquals(false, all.get(3).get("answer").get("approved").asBoolean());
        assertEquals(true, first.get("appliesToPublicProject").asBoolean());
        assertEquals(true, first.get("project").get("public").asBoolean());
        assertEquals(false, first.get("proposedBy").get("agent").asBoolean());
    }

    @Test
    void anUnknownRuleIs404() throws Exception {
        for (var rule : List.of(UUID.randomUUID().toString(), "no-identifier")) {
            assertCode(404, "unknown-rule",
                    ask("GET " + RULES + "/" + rule + "/versions", "", bearer(signIn())));
        }
    }
}
