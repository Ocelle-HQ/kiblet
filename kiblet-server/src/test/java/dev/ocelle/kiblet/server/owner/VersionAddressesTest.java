// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Limit;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

@ServerWithProjects
class VersionAddressesTest extends WithRules {

    private static String at(VersionId version) {
        return "/owner/versions/" + version.value();
    }

    private static final Limit NO_LIMIT = (_, _) -> { };

    private static String preview(VersionId version) {
        return at(version) + "/public-preview";
    }

    private static List<String> ids(JsonNode list) {
        return list.valueStream().map(item -> item.isString() ? item.asString() : item.get("id").asString()).toList();
    }

    /** The one preview that names the project. */
    private JsonNode previewFor(JsonNode previews, ProjectId project) {
        var found = items(previews).stream()
                .filter(item -> ids(item.get("projects")).contains(project.value())).toList();
        assertEquals(1, found.size(), previews::toString);
        return found.getFirst();
    }

    @Test
    void aChangeOfThePathsAloneIsNamed() throws Exception {
        var project = project();
        var first = approved(content(project, "Write the tests first."));
        var next = desk().proposeVersion(first.rule(),
                with(content(project, "Write the tests first."), Priority.P2, Set.of("src")));

        var look = get(at(next.version()));

        assertEquals("[\"paths\"]", look.get("differs").toString());
        assertEquals(first.version().value().toString(), look.get("inForce").get("id").asString());
        assertEquals("[]", look.get("ends").toString());
        assertEquals("[]", look.get("others").toString());
    }

    /** They are no part of the rule, so they are not in what differs. */
    @Test
    void theSearchWordsAreThereWithTheirHiddenCharacters() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        var first = agent.proposeRule(content(project, "one"), List.of("zuivel", "ken\u200Cmerk"), NO_LIMIT).own();
        desk().yes(first.version());
        var next = agent.proposeVersion(first.rule(), content(project, "two"), List.of("dairy"), NO_LIMIT).own();

        var look = get(at(next.version()));

        assertEquals("[\"dairy\"]", look.at("/version/searchWords").toString());
        assertEquals("false", look.at("/version/searchWordsHiddenCharacters").toString());
        assertEquals("[\"zuivel\",\"ken\u200Cmerk\"]", look.at("/inForce/searchWords").toString());
        assertEquals("true", look.at("/inForce/searchWordsHiddenCharacters").toString());
        assertEquals("[]", look.at("/inForce/hiddenCharacters").toString());
        assertEquals("[\"text\"]", look.get("differs").toString());
    }

    @Test
    void everyFieldOfTheContentThatDiffersIsNamed() throws Exception {
        var project = project();
        var other = approved(content(project, "other"));
        var first = approved(content(project, "one", new Link.ComesFrom("a meeting")));
        var next = desk().proposeVersion(first.rule(), new Content("two", "Another reason.", Priority.P0,
                new Reach.AllProjects(), Set.of(new WorkKind("code")), Set.of("src"),
                List.of(new Link.Contradicts(other.rule()))));

        var look = get(at(next.version()));

        assertEquals("[\"text\",\"reason\",\"priority\",\"allProjects\",\"project\",\"kinds\",\"paths\",\"source\","
                + "\"links\"]", look.get("differs").toString());
        assertEquals("two", look.get("version").get("text").asString());
        assertEquals("one", look.get("inForce").get("text").asString());
    }

    @Test
    void aNewRuleHasNothingToDifferFrom() throws Exception {
        var proposal = desk().proposeRule(content(project(), "new"));

        var look = get(at(proposal.version()));

        assertTrue(look.get("inForce").isNull());
        assertEquals("[]", look.get("differs").toString());
    }

    @Test
    void whatAYesEndsIsThereInFull() throws Exception {
        var project = project();
        var text = "The old rule. ".repeat(700);
        var old = approved(content(project, text));
        var waiting = desk().proposeVersion(old.rule(), content(project, "the old rule, waiting"));
        var contradicted = approved(content(project, "contradicted, in force"));
        desk().proposeVersion(contradicted.rule(), content(project, "contradicted, waiting"));
        var never = desk().proposeRule(content(project, "contradicted, never in force"));
        var proposal = desk().proposeRule(content(project, "new", new Link.Replaces(old.version(), Optional.empty()),
                new Link.Contradicts(contradicted.rule()), new Link.Contradicts(never.rule())));

        var look = get(at(proposal.version()));

        assertEquals(List.of(old.version().value().toString()), ids(look.get("ends")));
        assertEquals(List.of(old.version().value().toString(), waiting.version().value().toString(),
                contradicted.version().value().toString(), never.version().value().toString()),
                ids(look.get("others")));
        assertEquals(text, look.get("others").get(0).get("text").asString());
        assertTrue(look.get("version").get("links").get(0).get("part").isNull());
    }

    @Test
    void anUnknownVersionIs404() throws Exception {
        for (var version : List.of(UUID.randomUUID().toString(), "no-identifier")) {
            for (var address : List.of("/owner/versions/" + version,
                    "/owner/versions/" + version + "/public-preview")) {
                assertCode(404, "unknown-version", ask("GET " + address, "", bearer(signIn())));
            }
        }
    }

    @Test
    void onlyTheUsualFormOfAnIdentifierFindsSomething() throws Exception {
        var project = project();
        var id = "0a1b2c3d-0000-4000-8000-0000000000df";
        desk().writeAndApprove(new VersionId(UUID.fromString(id)), Optional.empty(), Optional.empty(),
                content(project, "found"), false);
        // Also a rule whose identifier has a zero that can be left out.
        var rule = Stream.iterate(0, number -> number + 1)
                .map(number -> desk().proposeRule(content(project, "rule " + number)).rule().value().toString())
                .filter(each -> each.startsWith("0")).findFirst().orElseThrow();

        // Java reads both as the identifier above.
        for (var other : List.of("a1b2c3d-0-4000-8000-0000000000df", "f0a1b2c3d-0-4000-8000-0000000000df")) {
            for (var address : List.of(other, other + "/public-preview")) {
                assertCode(404, "unknown-version",
                        ask("GET /owner/versions/" + address, "", bearer(signIn())));
            }
        }
        assertCode(404, "unknown-rule",
                ask("GET /owner/rules/" + rule.substring(1) + "/versions", "", bearer(signIn())));
        assertEquals(id, get("/owner/versions/" + id.toUpperCase()).get("version").get("id").asString());
        assertEquals(1, items(get("/owner/rules/" + rule.toUpperCase() + "/versions")).size());
    }

    @Test
    void aRuleForAllProjectsAppliesToAPublicOne() throws Exception {
        publicProject();
        var proposal = desk().proposeRule(content(null, "everywhere"));

        assertTrue(get(at(proposal.version())).get("version").get("appliesToPublicProject").asBoolean());
    }

    @Test
    void aPreviewHasTheKindsAndSaysWhatCannotAppear() throws Exception {
        var project = project();
        var old = approved(content(project, "old"));
        var proposal = desk().proposeRule(new Content("new", "Mistakes show early.", Priority.P2,
                new Reach.OneProject(project), Set.of(new WorkKind("docs"), new WorkKind("code")), Set.of(),
                List.of(new Link.Replaces(old.version(), Optional.empty()))));

        var preview = previewFor(get(preview(proposal.version())), project);

        assertEquals("[\"code\",\"docs\"]", preview.get("rule").get("kinds").toString());
        // The old version was never approved for public projects, and the yes ends it.
        assertEquals(false, preview.get("leftOut").get(0).get("canAppear").asBoolean());
    }

    @Test
    void whatAProjectMadeLaterGetsIsThereIfNoOtherGetsIt() throws Exception {
        // Every public project that is there would get what a later one gets.
        desk().projects().stream().filter(Project::isPublic)
                .forEach(each -> desk().setPublic(each.id(), false));
        var sees = publicProject();
        var contradicted = desk().proposeRule(content(sees, "of one project"));
        desk().yes(contradicted.version(), true);
        var proposal = desk().proposeRule(content(null, "new", new Link.Contradicts(contradicted.rule())));

        var previews = items(get(preview(proposal.version())));

        assertEquals(List.of(List.of(sees.value()), List.of()),
                previews.stream().map(item -> ids(item.get("projects"))).toList());
    }

    @Test
    void twoGroupsOfProjectsGetTwoPreviews() throws Exception {
        var sees = publicProject();
        var other = publicProject();
        var contradicted = desk().proposeRule(content(sees, "of one project"));
        desk().yes(contradicted.version(), true);
        var proposal = desk().proposeRule(content(null, "Use\u200C tabs.", new Link.ComesFrom("a made-up note"),
                new Link.Contradicts(contradicted.rule())));
        var link = "{\"kind\":\"contradicts\",\"rule\":\"" + contradicted.rule().value()
                + "\",\"version\":null,\"part\":null}";

        var previews = get(preview(proposal.version()));

        var with = previewFor(previews, sees);
        var without = previewFor(previews, other);
        assertEquals("[" + link + "]", with.get("rule").get("links").toString());
        assertEquals("[]", with.get("leftOut").toString());
        assertEquals("[]", without.get("rule").get("links").toString());
        assertEquals("[{\"link\":" + link + ",\"canAppear\":true}]", without.get("leftOut").toString());
        for (var item : List.of(with, without)) {
            assertEquals(true, item.get("sourceLeftOut").asBoolean());
            assertEquals("Use\u200C tabs.", item.get("rule").get("text").asString());
            assertEquals("[\"text\"]", item.get("rule").get("hiddenCharacters").toString());
            assertEquals(true, item.get("rule").get("allProjects").asBoolean());
        }
    }

    @Test
    void aRuleWithoutASourceLeavesNoneOut() throws Exception {
        var project = project();
        var proposal = desk().proposeRule(with(content(project, "private"), Priority.P0, Set.of("src")));

        assertEquals("{\"items\":[{\"projects\":[\"" + project.value() + "\"],\"rule\":{\"text\":\"private\","
                + "\"reason\":\"Mistakes show early.\",\"priority\":\"P0\",\"allProjects\":false,\"kinds\":[],"
                + "\"paths\":[\"src\"],\"links\":[],\"hiddenCharacters\":[]},\"sourceLeftOut\":false,"
                + "\"leftOut\":[]}]}", get(preview(proposal.version())).toString());
    }

    @Test
    void aVersionThatCannotGetAYesHasNoPreview() throws IOException {
        var proposal = desk().proposeRule(content(project(), "rejected"));
        desk().no(proposal.version());

        var answer = ask("GET " + preview(proposal.version()), "", bearer(signIn()));

        assertCode(409, "not-in-force", answer);
        assertEquals(proposal.version().value().toString(), contentOf(answer).get("version").asString());
    }
}
