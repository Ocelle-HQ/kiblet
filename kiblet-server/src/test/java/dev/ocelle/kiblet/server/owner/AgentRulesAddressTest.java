// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.WorkKind;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@ServerWithProjects
class AgentRulesAddressTest extends WithRules {

    /** With a query, so that more can be added. */
    private static String of(ProjectId project, String... kinds) {
        return "/owner/projects/" + project.value() + "/agent-rules?"
                + Stream.of(kinds).map(kind -> "kind=" + kind).collect(joining("&"));
    }

    private static Content forKinds(Content content, String... kinds) {
        return new Content(content.text(), content.reason(), content.priority(), content.reach(),
                Stream.of(kinds).map(WorkKind::new).collect(Collectors.toSet()), content.paths(), content.links());
    }

    private Proposal released(Proposal approved) {
        desk().allowInPublic(approved.version());
        return approved;
    }

    /** The answer of the tool, from the line about the kinds of the project on. */
    private String getRules(ProjectId project, String... kinds) throws IOException {
        var request = Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call",
                "params", Map.of("name", "get_rules", "arguments", Map.of("kinds", List.of(kinds))));
        var answer = sendWith(JsonMapper.shared().writeValueAsString(request),
                "POST /agents/" + project.value() + "/mcp", JSON, bearer(key(project.value())));
        var result = contentOf(answer).get("result");
        assertFalse(result.get("isError").asBoolean(), answer::toString);
        var text = result.at("/content/0/text").asString();
        return text.substring(text.indexOf("Kinds of work here: "));
    }

    /** What the tool says if it gives what stands in this answer of the address. */
    private static String asTheToolSays(JsonNode answer) {
        return "Kinds of work here: " + joined(answer.get("kinds")) + ".\n" + items(answer).stream().map(rule ->
                "\n" + rule.get("priority").asString() + " rule " + rule.get("rule").asString() + ", version "
                        + rule.get("number").asInt() + " (" + rule.get("version").asString() + ")\n"
                        + "Rule: " + rule.get("text").asString() + "\nWhy: " + rule.get("reason").asString()
                        + (rule.get("allProjects").asBoolean() ? "\nFor all projects." : "")
                        + (rule.get("kinds").isEmpty() ? "" : "\nFor kinds: " + joined(rule.get("kinds")))
                        + (rule.get("paths").isEmpty() ? "" : "\nFor paths: " + joined(rule.get("paths")))
                        + (rule.get("source").isNull() ? "" : "\nSource: " + rule.get("source").asString())
                        + rule.get("links").valueStream().map(AgentRulesAddressTest::link).collect(joining()))
                .collect(joining("\n"));
    }

    private static String joined(JsonNode texts) {
        return texts.valueStream().map(JsonNode::asString).collect(joining(", "));
    }

    private static String link(JsonNode link) {
        if (link.get("kind").asString().equals("contradicts")) {
            return "\nContradicts rule " + link.get("rule").asString();
        }
        var version = link.get("version").asString();
        return link.get("part").isNull() ? "\nReplaces version " + version
                : "\nReplaces a part of version " + version + ": " + link.get("part").asString();
    }

    /** Issue 24, criterion 8. */
    @Test
    void everyFieldIsThatOfGetRules() throws Exception {
        var project = project();
        var old = released(approved(content(project, "old")));
        var other = approved(content(project, "other"));
        var links = new Link[] {new Link.ComesFrom("a talk"), new Link.Replaces(old.version(), Optional.empty()),
                new Link.Replaces(other.version(), Optional.of("the end")), new Link.Contradicts(other.rule())};
        var first = released(approved(content(project, "first", links)));
        released(yes(desk().proposeVersion(first.rule(), with(forKinds(content(project, "all fields", links),
                "docs", "code"), Priority.P0, Set.of("src", "docs/**")))));
        released(approved(forKinds(content(project, "docs only"), "docs")));
        var everywhere = released(approved(content(null, "of all projects")));
        try {
            var toPrivate = get(of(project, "code"));

            assertEquals(getRules(project, "code"), asTheToolSays(toPrivate));
            assertEquals("{\"forKinds\":1,\"asPublic\":0}", toPrivate.get("leftOut").toString());
            assertEquals("a talk", items(toPrivate).getFirst().get("source").asString());
            assertEquals(3, items(toPrivate).getFirst().get("links").size());

            desk().setPublic(project, true);
            var toPublic = get(of(project, "code"));

            assertEquals(getRules(project, "code"), asTheToolSays(toPublic));
            assertEquals("{\"forKinds\":1,\"asPublic\":1}", toPublic.get("leftOut").toString());
            assertEquals("all fields", items(toPublic).getFirst().get("text").asString());
            assertEquals(true, items(toPublic).getFirst().get("source").isNull());
            assertEquals(1, items(toPublic).getFirst().get("links").size());
        } finally {
            // The other tests of this server share its rules for all projects.
            desk().withdraw(everywhere.version());
        }
    }

    /** issue 28: agents do not get search words, so the list of what they get has none. */
    @Test
    void noSearchWordIsInWhatAgentsGet() throws Exception {
        var project = project();
        var proposal = agent(project, "Example agent")
                .proposeRule(content(project, "counted"), List.of("xylograaf"), (_, _) -> {}).own();
        desk().yes(proposal.version());

        var answer = get(of(project)).toString();

        assertEquals("[\"xylograaf\"]",
                get("/owner/versions/" + proposal.version().value()).at("/version/searchWords").toString(),
                "the word was not stored");
        assertTrue(answer.contains("counted"), answer);
        assertFalse(answer.contains("xylograaf"), answer);
    }

    private Proposal yes(Proposal proposal) {
        desk().yes(proposal.version());
        return proposal;
    }

    @Test
    void kindsThatCannotBeUsedAreSaidAndLeaveNothingOut() throws Exception {
        var project = project();
        approved(forKinds(content(project, "docs"), "docs"));

        assertEquals("[\"code\",\"docs\"] true 1", said(get(of(project))));
        assertEquals("[\"code\",\"docs\"] true 0", said(get(of(project, "code"))));
        assertEquals("[\"code\",\"docs\"] true 1", said(get(of(project, "code", "docs"))));
        assertEquals("[\"code\",\"docs\"] true 0", said(get(of(project, copies(50)))));
        assertEquals("[\"code\",\"docs\"] false 1", said(get(of(project, copies(51)))));
        assertEquals("[\"code\",\"docs\"] false 1", said(get(of(project, "code", "unknown"))));
        assertEquals("[\"code\",\"docs\"] false 1", said(get(of(project, ""))));
    }

    private static String[] copies(int count) {
        return Collections.nCopies(count, "code").toArray(String[]::new);
    }

    private static String said(JsonNode answer) {
        return answer.get("kinds") + " " + answer.get("kindsUsed") + " " + items(answer).size();
    }

    /** A single value is one kind, as in {@code get_rules}. */
    @Test
    void aKindWithACommaIsOneThatCannotBeUsed() throws Exception {
        var project = project();
        approved(forKinds(content(project, "docs"), "docs"));

        assertEquals("[\"code\",\"docs\"] false 1", said(get(of(project, "code,code"))));
        assertEquals(asTheToolSays(get(of(project))), asTheToolSays(get(of(project, "code,code"))));
    }

    @Test
    void theNumbersAreTheSameOnEachPage() throws Exception {
        var project = publicProject();
        approved(content(project, "hidden"));
        released(approved(forKinds(content(project, "docs"), "docs")));
        for (var text : List.of("a", "b", "c")) {
            released(approved(content(project, text)));
        }

        var whole = get(of(project, "code"));
        var first = get(of(project, "code") + "&limit=2");
        var second = get(of(project, "code") + "&limit=2&after=" + first.get("next").asString());

        assertEquals(3, items(whole).size());
        assertEquals(items(whole), Stream.concat(items(first).stream(), items(second).stream()).toList());
        for (var page : List.of(whole, first, second)) {
            assertEquals("{\"forKinds\":1,\"asPublic\":1}", page.get("leftOut").toString());
        }
        assertEquals(true, second.get("next").isNull());
    }

    @Test
    void aMarkOfAnotherProjectOrOtherKindsIsRefused() throws Exception {
        var project = project();
        approved(content(project, "a"));
        approved(content(project, "b"));
        var mark = "&limit=1&after=" + get(of(project, "docs", "code") + "&limit=1").get("next").asString();

        assertEquals(1, items(get(of(project, "docs", "code") + mark)).size());
        // The same kinds, so the same list.
        assertEquals(1, items(get(of(project, "code", "docs") + mark)).size());
        for (var other : List.of(of(project(), "docs", "code"), of(project), of(project, "docs"),
                of(project, "docs,code"))) {
            assertCode(400, "bad-request", ask("GET " + other + mark, "", bearer(signIn())));
        }
    }

    @Test
    void anUnknownProjectIs404AndAnAgentIsRefused() throws Exception {
        for (var unknown : List.of("no-such-project", "No%20Identifier")) {
            assertCode(404, "unknown-project",
                    ask("GET /owner/projects/" + unknown + "/agent-rules", "", bearer(signIn())));
        }
        var project = project();
        var refusal = send("GET /unknown");

        assertEquals(refusal, send("GET " + of(project), bearer(key(project.value()))));
        assertNotEquals(refusal, send("GET " + of(project), bearer(signIn())));
    }
}
