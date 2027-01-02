// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.map.ItemId;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** What hangs on a record. Who may ask is in {@link MapAddressesTest}, a plain count in {@link MapNumbersTest}. */
@ServerWithProjects
class HangingAddressTest extends WithRecords {

    private static final String RULES = "/owner/map/rules/";

    private ProjectId project;

    @BeforeEach
    void makeProject() {
        project = project();
    }

    private static String items(int number) {
        return "/owner/map/items/" + ItemId.ofRecord(TEAM, number).value();
    }

    private static String hanging(int number) {
        return items(number) + "/hanging";
    }

    private int recorded() {
        var number = number();
        put(TEAM, number, "We do.");
        read(TEAM);
        return number;
    }

    private RuleId clashing(String text, RuleId with) {
        return approved(content(project, text, new Link.Contradicts(with))).rule();
    }

    /** "2 RULE replaces-part" for two steps. */
    private static List<String> ways(JsonNode page) {
        return items(page).stream().map(entry -> entry.get("steps") + " " + entry.get("from").asString("-") + " "
                + entry.get("by").asString()).toList();
    }

    private static JsonNode withoutTheWay(JsonNode entry) {
        return ((ObjectNode) entry.deepCopy()).remove(List.of("steps", "from", "by"));
    }

    private void assertRefused(int status, String code, String address) throws IOException {
        assertCode(status, code, ask("GET " + address, "", bearer(signIn())));
    }

    /** From the record to a rule, to one that replaces a part of it, and to one that clashes with that. */
    @Test
    void eachRuleComesWithItsStepsTheRuleThatItHangsOnAndTheKindOfConnection() throws Exception {
        var number = recorded();
        var origin = proposedFrom(TEAM, number, project, content(project, "a"));
        var exception = approved(content(project, "b",
                new Link.Replaces(origin.version(), Optional.of("The first sentence.")))).rule();
        var last = clashing("c", exception);

        var page = get(hanging(number));

        assertEquals(List.of("3 " + exception.value() + " clash", "2 " + origin.rule().value() + " replaces-part",
                "1 - comes-from"), ways(page));
        assertTrue(items(page).getLast().get("from").isNull());
        var rules = List.of(last, exception, origin.rule());
        for (var index = 0; index < rules.size(); index++) {
            assertEquals(get(RULES + rules.get(index).value()).get("rule"), withoutTheWay(items(page).get(index)));
        }
        assertEquals("null true", page.get("next") + " " + page.get("isNewest"));
        assertEquals(get(items(number)).get("upTo"), page.get("upTo"));
    }

    /** The last rule clashes with the first, and replaces a part of the one between. */
    @Test
    void withoutClashesTheWayIsLongerAndTrueIsTheSameAsLeavingItOut() throws Exception {
        var number = recorded();
        var first = proposedFrom(TEAM, number, project, content(project, "a"));
        var part = Optional.of("The first sentence.");
        var between = approved(content(project, "b", new Link.Replaces(first.version(), part)));
        approved(content(project, "c", new Link.Contradicts(first.rule()), new Link.Replaces(between.version(), part)));

        assertEquals("2 " + first.rule().value() + " clash", ways(get(hanging(number))).getFirst());
        assertEquals(get(hanging(number)), get(hanging(number) + "?clashes=true"));
        assertEquals("3 " + between.rule().value() + " replaces-part",
                ways(get(hanging(number) + "?clashes=false")).getFirst());
    }

    @Test
    void nothingHangsOnARecordWithoutARuleAndAnUnknownOneIsNotFound() throws Exception {
        var number = recorded();

        assertEquals(List.of(), items(get(hanging(number))));
        for (var wrong : List.of(UUID.randomUUID().toString(), "x")) {
            assertRefused(404, "unknown-item", "/owner/map/items/" + wrong + "/hanging");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"clashes=", "clashes=no", "clashes=0", "clashes=true&clashes=false", "limit=0", "after=x"})
    void aWrongValueIsABadRequest(String query) throws Exception {
        assertRefused(400, "bad-request", hanging(recorded()) + "?" + query);
    }

    /** Without clashes the rest of the list is another one. */
    @Test
    void theListComesInPartsAndAMarkIsForOneRecordAndOneValueOfClashes() throws Exception {
        var number = recorded();
        var first = proposedFrom(TEAM, number, project, content(project, "a")).rule();
        clashing("c", clashing("b", first));

        var next = "&after=" + get(hanging(number) + "?limit=1").get("next").asString();

        assertEquals(items(get(hanging(number))), allPages(hanging(number) + "?limit=1"));
        assertEquals(2, items(get(hanging(number) + "?clashes=true" + next)).size());
        for (var other : List.of(hanging(number) + "?clashes=false", items(number) + "/rules?limit=1",
                hanging(recorded()) + "?limit=1")) {
            assertRefused(400, "bad-request", other + next);
        }
    }

    /** Only the name of a project makes rules so long: 50 of them have a million characters. */
    @Test
    void aPartEndsWhenItsTextsAreTooLong() throws Exception {
        var number = recorded();
        var longName = new ProjectId("p-" + UUID.randomUUID());
        desk().makeProject(longName, "\ud83e\uddc0".repeat(10_000), Set.of());
        var first = proposedFrom(TEAM, number, longName, content(longName, "a")).rule();
        for (var other = 0; other < 50; other++) {
            approved(content(longName, "b " + other, new Link.Contradicts(first)));
        }

        assertEquals(49, items(get(hanging(number) + "?limit=100")).size());
        assertEquals(51, allPages(hanging(number) + "?limit=100").size());
    }
}
