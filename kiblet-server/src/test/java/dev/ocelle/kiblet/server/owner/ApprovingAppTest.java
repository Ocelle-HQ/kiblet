// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The whole way of an approving app, written from {@code openapi/owner.yaml} and {@code docs/approving-app.md}: each
 * request is found by its name in the file, and the file checks what is sent and what comes back. One rule goes the
 * whole way of Kiblet: an agent proposes it over MCP and gets it after the yes. All else that agents and the sources do
 * goes through the core.
 */
@ServerWithProjects
class ApprovingAppTest extends WithRecords {

    private static final String MARKUP = "<script>alert(1)</script> [https://example.org](https://example.com)";

    /** Null until the app has signed in. */
    private String secret;

    /** @param variable for the part of the path in braces, or else the query */
    private Received call(String operationId, String variable, Object content) throws IOException {
        var request = operations().entrySet().stream()
                .filter(known -> operationId.equals(FILE.at(known.getValue() + "/operationId").asString("")))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
        var address = request.contains("{") ? request.replaceFirst("\\{\\w+}", variable) : request + variable;
        var sent = content == null ? "" : JsonMapper.shared().writeValueAsString(content);
        return secret == null ? ask(address, sent, JSON) : ask(address, sent, JSON, "Authorization: Bearer " + secret);
    }

    /** What a request that must go well answers. */
    private JsonNode done(String operationId, String variable, Object content) throws IOException {
        var answer = call(operationId, variable, content);
        assertEquals(2, answer.status() / 100, operationId + " " + answer);
        return answer.content().isEmpty() ? null : contentOf(answer);
    }

    private void signsIn() throws IOException {
        secret = done("signIn", "", Map.of("password", PASSWORD, "app", "Example approval app"))
                .get("signIn").asString();
    }

    private void proves() throws IOException {
        done("proveOwner", "", Map.of("password", PASSWORD));
    }

    private String newProject() throws IOException {
        var id = "a-" + UUID.randomUUID();
        done("makeProject", "", Map.of("id", id, "name", "Example", "kinds", List.of()));
        return id;
    }

    private Proposal proposed(String project, String text) {
        return agent(new ProjectId(project), "Example agent").proposeRule(content(new ProjectId(project), text));
    }

    private static String id(Proposal proposal) {
        return proposal.version().value().toString();
    }

    /** What a tool says to an agent of this project, over MCP. */
    private String asAgent(String project, String tool, Map<String, ?> arguments) throws IOException {
        var request = Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call",
                "params", Map.of("name", tool, "arguments", arguments));
        var answer = sendWith(JsonMapper.shared().writeValueAsString(request), "POST /agents/" + project + "/mcp", JSON,
                bearer(key(project)));
        var result = contentOf(answer).get("result");
        assertFalse(result.get("isError").asBoolean(), answer::toString);
        return result.at("/content/0/text").asString();
    }

    private static void assertAsWritten(JsonNode version) {
        for (var field : List.of("text", "reason", "source")) {
            assertEquals(MARKUP, version.get(field).asString(), field);
        }
    }

    @Test
    void itReadsAnswersAndWritesRules() throws Exception {
        signsIn();
        var project = newProject();
        var agent = agent(new ProjectId(project), "Example agent");
        asAgent(project, "propose_rule", Map.of("text", MARKUP, "reason", MARKUP, "source", MARKUP));

        var listed = call("listProposals", "?project=" + project, null);
        assertEquals("application/json", listed.header("Content-Type"));
        var waiting = items(contentOf(listed)).getFirst();
        assertAsWritten(waiting);
        var first = waiting.get("id").asString();
        var rule = new RuleId(UUID.fromString(waiting.get("rule").asString()));
        var looked = call("lookAtVersion", first, null);
        assertEquals("application/json", looked.header("Content-Type"));
        assertAsWritten(contentOf(looked).get("version"));

        assertCode(403, "fresh-proof-needed", call("approveVersion", first, null));
        assertFalse(asAgent(project, "get_rules", Map.of()).contains(MARKUP));
        proves();
        assertEquals("in-force", done("approveVersion", first, null).at("/version/state").asString());
        assertTrue(asAgent(project, "get_rules", Map.of()).contains("\nRule: " + MARKUP + "\nWhy: " + MARKUP));

        // The app shows a proposal, the agent proposes again, and the owner saves a changed text all the same.
        var second = agent.proposeVersion(rule, content(new ProjectId(project), "Use spaces."));
        var inForce = done("lookAtVersion", id(second), null).at("/inForce/id").asString();
        var third = agent.proposeVersion(rule, content(new ProjectId(project), "Use two spaces."));
        var saved = UUID.randomUUID().toString();
        var changed = written(new ProjectId(project), "Use four spaces.")
                .put("rule", rule.value().toString()).put("inForce", inForce);
        done("writeAndApproveVersion", saved, changed);
        var late = call("approveVersion", id(third), null);
        assertCode(409, "not-newest", late);
        assertEquals(saved, contentOf(late).get("newest").asString());

        var byHand = UUID.randomUUID().toString();
        done("writeAndApproveVersion", byHand, written(new ProjectId(project), "Write the tests first."));
        assertEquals(Set.of(saved, byHand), Set.copyOf(each(done("listRules", "?project=" + project, null), "id")));
        var replacing = id(agent.proposeRule(content(new ProjectId(project), "Test last.",
                new Link.Replaces(new VersionId(UUID.fromString(byHand)), Optional.empty()))));
        assertEquals(byHand, done("lookAtVersion", replacing, null).at("/ends/0").asString());
        assertEquals("withdrawn", done("withdrawVersion", byHand, null).get("state").asString());
        // Read again after the click: the yes would not end that rule any more, and can no longer be given.
        var again = done("lookAtVersion", replacing, null);
        assertTrue(again.get("ends").isEmpty());
        assertEquals("withdrawn", again.at("/others/0/state").asString());
        assertCode(409, "not-in-force", call("approveVersion", replacing, null));
        assertEquals(List.of(byHand),
                each(done("listRules", "?ended=true&project=" + project, null), "id"));

        var rejected = done("rejectVersions", "", Map.of("versions",
                List.of(id(proposed(project, "No tabs.")), id(proposed(project, "No semicolons.")), saved)));
        assertEquals(List.of("true", "true", "false"), each(rejected, "rejected"));
    }

    private List<String> found(String words) throws IOException {
        return done("searchRules", "?words=" + encoded(words), null).get("items").valueStream()
                .map(hit -> hit.get("rule").asString()).toList();
    }

    /** issue 28, criteria 1 and 2. */
    @Test
    void itFindsARuleByWordsThatAreNotInItsText() throws Exception {
        signsIn();
        var project = newProject();
        asAgent(project, "propose_rule", Map.of("text", "Houd de melk koud.", "reason", "Anders bederft zij.",
                "search_words", List.of("botervloot", "butterdish")));
        asAgent(project, "propose_rule", Map.of("text", "Veeg de schuurdeuren.", "reason", "Zij zijn stoffig."));
        var proposed = done("listProposals", "?project=" + project, null);
        var first = items(proposed).stream().filter(item -> !item.get("searchWords").isEmpty()).findFirst()
                .orElseThrow();
        assertEquals("[\"botervloot\",\"butterdish\"]", first.get("searchWords").toString());
        var second = items(proposed).stream().filter(item -> item.get("searchWords").isEmpty()).findFirst()
                .orElseThrow();

        for (var words : List.of("botervloot", "Butterdish")) {
            assertEquals(List.of(first.get("rule").asString()), found(words), words);
        }
        assertEquals(List.of(second.get("rule").asString()), found("schuurdeur"));
    }

    /** issue 28, criterion 7: each goes in by the tool and by the address, as a text and as search words. */
    @Test
    void anyTextCanBeSearchedFor() throws Exception {
        signsIn();
        var project = newProject();
        for (var text : List.of("C++", "don't", "foo:bar", "-x", "\"", "\"open", "*", "^a", "NEAR(", "AND", "a OR",
                "(a", "{a} : b", "not", "no niet geen", "de het een", "%", "'; DROP TABLE version; --", "o_kaas",
                "\u6f22\u5b57\u691c\u7d22", "\u043a\u043b\u044e\u0447", "\u00e9\u00e9n", "e\u0301\u0301",
                "\ud83e\uddc0", "!?", "x".repeat(60))) {
            var said = asAgent(project, "propose_rule", Map.of("text", text, "reason", "Because.", "search_words",
                    List.of(text)));
            assertTrue(said.startsWith("Proposed as rule "), text + " " + said);
            var hits = found(text);
            var hasAWord = !List.of("\"", "*", "%", "!?", "\ud83e\uddc0").contains(text);
            assertEquals(hasAWord, !hits.isEmpty(), text);
        }
        var longest = "kaasmarkt \"* ".repeat(800).strip();
        assertTrue(asAgent(project, "propose_rule", Map.of("text", longest.substring(0, 9_999), "reason", "Because."))
                .startsWith("Proposed as rule "));
        assertEquals(1, found("kaasmarkt").size());
        for (var empty : List.of("", "   ", "\u0000", "\ud83e\uddc0")) {
            assertEquals(List.of(), found(empty));
        }
    }

    @Test
    void itShowsWhatPublicProjectsGetAndAnswersForRecords() throws Exception {
        signsIn();
        proves();
        var project = newProject();
        done("makeProjectPublic", project, null);
        var proposal = proposed(project, "Write in plain English.");

        var preview = done("previewForPublicProjects", id(proposal), null).get("items").get(0);
        assertEquals(project, preview.at("/projects/0").asString());
        assertEquals("Write in plain English.", preview.at("/rule/text").asString());
        var approved = done("approveVersion", id(proposal), Map.of("shownPublic", true));
        assertEquals(preview, approved.at("/public/0"));
        // The screen did not say that the project is public: approved, and no public project gets it yet.
        var hidden = proposed(project, "Name images in words.");
        assertTrue(done("approveVersion", id(hidden), null).get("public").isEmpty());
        assertFalse(done("approveForPublicProjects", id(hidden), null).get("public").isEmpty());

        var asked = number();
        putUnclear(TEAM, asked, "We do.");
        var reported = number();
        put(TEAM, reported, "We log.");
        read(TEAM);
        var question = listed("questions", asked).getFirst().get("id").asString();
        var seen = done("getQuestion", question, null).get("seen").asString();
        done("treatRecordAsAccepted", question, Map.of("seen", seen));
        assertTrue(listed("questions", asked).isEmpty());

        done("markReportDealtWith", listed("reports", reported).getFirst().get("id").asString(), null);
        assertTrue(listed("reports", reported).isEmpty());
    }

    /** issue 9, criterion 12: the whole way of a request for an exception, as the guide says it. */
    @Test
    void itShowsARequestForAnExceptionAndSaysYes() throws Exception {
        signsIn();
        var project = newProject();
        var rule = approved(content(new ProjectId(project), "Use the clock of the shop."));
        var id = asked(new ProjectId(project), rule.version(), "Fix the clock", "shop/clock",
                "Read the clock of the computer.", texts("A test needs it.")).value().toString();

        var waiting = done("listExceptions", "?state=waiting&project=" + project, null);
        assertEquals(List.of(id), each(waiting, "id"));
        var looked = done("lookAtException", id, null);
        assertEquals("Use the clock of the shop.", looked.at("/ruleVersion/text").asString());
        assertTrue(looked.get("refutation").isNull());

        assertCode(403, "fresh-proof-needed", call("approveException", id, null));
        proves();
        assertEquals("approved", done("approveException", id, null).get("state").asString());
        assertEquals("withdrawn", done("withdrawException", id, null).get("state").asString());
        assertTrue(done("listDrift", "?project=" + project, null).get("items").isEmpty());
    }
}
