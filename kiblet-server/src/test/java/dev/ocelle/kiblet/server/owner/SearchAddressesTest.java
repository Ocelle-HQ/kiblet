// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** The tests of this server share its rules, so each has words of its own. */
class SearchAddressesTest extends WithRules {

    private static final String SEARCH = "/owner/search?words=";
    private static final Limit NO_LIMIT = (_, _) -> { };

    private static List<String> shown(JsonNode hit) {
        return hit.get("versions").valueStream()
                .map(version -> version.get("number").asInt() + " " + version.get("state").asString()).toList();
    }

    private static List<String> rules(List<JsonNode> hits) {
        return hits.stream().map(hit -> hit.get("rule").asString()).toList();
    }

    /** issue 28, criterion 1: the states. Between equals, what is in force comes first and then what waits. */
    @Test
    void aHitSaysTheStateOfWhatCountsNowOrOfTheNewest() throws Exception {
        var project = publicProject();
        var waiting = desk().proposeRule(content(project, "tuinkabouter one"));
        var rule = approved(content(project, "tuinkabouter two"));
        desk().no(desk().proposeVersion(rule.rule(), content(project, "changed")).version());
        desk().proposeVersion(rule.rule(), content(project, "changed again"));
        var ended = approved(content(project, "tuinkabouter three"));
        desk().withdraw(ended.version());
        var rejected = desk().proposeRule(content(project, "tuinkabouter four"));
        desk().no(rejected.version());

        var page = get(SEARCH + "tuinkabouters");

        assertTrue(page.get("next").isNull());
        assertEquals(List.of(List.of("3 waiting", "1 in-force"), List.of("1 waiting"), List.of("1 rejected"),
                List.of("1 withdrawn")), items(page).stream().map(SearchAddressesTest::shown).toList());
        assertEquals(List.of(rule.rule(), waiting.rule(), rejected.rule(), ended.rule()).stream()
                .map(id -> id.value().toString()).toList(), rules(items(page)));
        // Each version is as at its own address.
        for (var hit : items(page)) {
            for (var version : hit.get("versions")) {
                assertEquals(get("/owner/versions/" + version.get("id").asString()).get("version"), version);
                assertEquals(hit.get("rule"), version.get("rule"));
            }
        }
    }

    @Test
    void thePagesTogetherAreTheWholeList() throws Exception {
        var project = project();
        IntStream.range(0, 7).forEach(number -> desk().proposeRule(content(project, "regenpijp " + number)));
        var all = items(get(SEARCH + "regenpijp"));
        assertEquals(7, all.size());

        assertEquals(all, allPages(SEARCH + "regenpijp&limit=3"));
        assertEquals(all, allPages(SEARCH + "regenpijp&limit=7"));
    }

    @Test
    void aMarkBelongsToItsWords() throws Exception {
        var project = project();
        IntStream.range(0, 2).forEach(number -> desk().proposeRule(content(project, "dakgoot dakkapel " + number)));
        var next = get(SEARCH + "dakgoot&limit=1").get("next").asString();
        // Only the owner can send it, but it must not be an error of Kiblet.
        var mark = new String(Base64.getUrlDecoder().decode(next));
        var negative = Base64.getUrlEncoder().withoutPadding().encodeToString(mark.replace(" 1 ", " -1 ").getBytes());

        assertEquals(1, items(get(SEARCH + "dakgoot&after=" + next)).size());
        assertEquals(2, items(get(SEARCH + "dakgoot&after=" + negative)).size());
        for (var query : List.of("dakkapel&after=" + next, "dakgoot&after=x", "dakgoot&limit=0", "dakgoot&limit=101")) {
            assertCode(400, "bad-request", ask("GET " + SEARCH + query, "", bearer(signIn())));
        }
    }

    @Test
    void aQuestionHasAtMost500CodePoints() throws Exception {
        var longest = "\ud83e\uddc0".repeat(490) + "vensterba";
        assertEquals("{\"items\":[],\"next\":null}", get(SEARCH + encoded(longest + "n")).toString());
        assertCode(400, "bad-request", ask("GET " + SEARCH + encoded(longest + "nk"), "", bearer(signIn())));
        assertEquals("{\"items\":[],\"next\":null}", get("/owner/search").toString());
        assertEquals("{\"items\":[],\"next\":null}", get("/owner/search?words=" + encoded(" ?!")).toString());
    }

    /** Two long versions are one hit, and the search words count too. */
    @Test
    void aPageEndsBeforeItsTextsAreTooLong() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        var words = IntStream.range(10, 50).mapToObj(number -> number + "w".repeat(58)).toList();
        for (var number = 0; number < 18; number++) {
            var name = "schoorsteen " + number + " ";
            var text = name + "t".repeat(9_000 - name.length());
            var rule = agent.proposeRule(longest(project, text), words, NO_LIMIT).own();
            desk().yes(rule.version());
            agent.proposeVersion(rule.rule(), longest(project, "Now " + text), words, NO_LIMIT);
        }

        // One hit has 2 * (27,000 + 2,400) characters.
        assertEquals(17, items(get(SEARCH + "schoorsteen&limit=18")).size());
        assertEquals(18, Set.copyOf(rules(allPages(SEARCH + "schoorsteen&limit=18"))).size());
    }

    private static Content longest(ProjectId project, String text) {
        return new Content(text, "r".repeat(9_000), Priority.P2, new Reach.OneProject(project), Set.of(), Set.of(),
                List.of(new Link.ComesFrom("s".repeat(9_000))));
    }
}
