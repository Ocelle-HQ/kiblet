// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.server.access.RealPort;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The key of one project, used against another one: at its address, and with its identifiers. */
class OtherProjectTest extends RealPort {

    /** Those that store something last, so that the lists do not change meanwhile. */
    private static final List<Tools.Tool> TOOLS = Tools.all(Instant::now).stream()
            .sorted(Comparator.comparing(Tools.Tool::changes)).toList();
    private static final Pattern RULE = Pattern.compile("Rule ([0-9a-f-]{36}) version");
    /** Also as it stands in JSON. */
    private static final Pattern MORE = Pattern.compile("and more=\\\\?\"([^\"\\\\]*)");
    private static final String MADE_UP = "11111111-2222-4333-8444-555555555555";

    private final JsonMapper json = new JsonMapper();

    /** The server is shared, so each test has two projects of its own. */
    private final ProjectId mine = new ProjectId("mine-" + UUID.randomUUID());
    private final ProjectId theirs = new ProjectId("theirs-" + UUID.randomUUID());
    private OwnerDesk owner;

    @BeforeEach
    void twoProjects() {
        owner = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
        owner.makeProject(mine, "Mine", Set.of());
        owner.makeProject(theirs, "Theirs", Set.of());
    }

    @FunctionalInterface
    private interface Agent {
        String ask(String tool, Map<String, Object> sent) throws Exception;
    }

    private Received post(ProjectId project, String key, String tool, Map<String, Object> sent) throws Exception {
        var request = json.writeValueAsString(Map.of("jsonrpc", "2.0", "id", 1, "method", "tools/call",
                "params", Map.of("name", tool, "arguments", sent)));
        return sendWith(request, "POST /agents/" + project.value() + "/mcp", key, "Content-Type: application/json");
    }

    private Agent agentOf(ProjectId project) {
        var key = bearer(key(project.value()));
        return (tool, sent) -> post(project, key, tool, sent).content();
    }

    /** What a tool needs, and this value for one argument more. */
    private static Map<String, Object> arguments(Tools.Tool tool, String name, Object value) {
        var sent = new HashMap<String, Object>();
        tool.arguments().stream().filter(Tools.Argument::needed)
                .forEach(argument -> sent.put(argument.name(), "needed"));
        sent.put(name, value);
        return sent;
    }

    // The address

    @Test
    void aKeyOpensNoToolOfAnotherProject() throws Exception {
        var refusal = send("GET /unknown");
        assertEquals(401, refusal.status());
        var over = NOW.plusSeconds(9);
        var doNotFit = Map.of(
                mine, List.of(key(theirs.value()), key(mine.value(), NOW, Optional.empty()),
                        key(mine.value(), over, Optional.of(NOW)), signIn()),
                theirs, List.of(key(mine.value())));
        for (var tool : TOOLS) {
            var sent = arguments(tool, tool.arguments().getFirst().name(),
                    tool.name().equals("get_rules") ? List.of() : "needed");
            for (var project : doNotFit.keySet()) {
                for (var key : doNotFit.get(project)) {
                    assertEquals(refusal, post(project, bearer(key), tool.name(), sent), tool.name());
                }
                assertEquals(refusal, post(project, bearer(key(project.value())) + "x", tool.name(), sent));
            }
        }
        assertEquals("Nothing was proposed for this project.", textOf(agentOf(mine).ask("get_proposals", Map.of())));
        assertEquals("Nothing was proposed for this project.", textOf(agentOf(theirs).ask("get_proposals", Map.of())));

        for (var tool : TOOLS) {
            var sent = arguments(tool, tool.arguments().getFirst().name(),
                    tool.name().equals("get_rules") ? List.of() : "needed");
            assertEquals(200, post(mine, bearer(key(mine.value())), tool.name(), sent).status());
        }
    }

    private String textOf(String answer) {
        return json.readTree(answer).get("result").get("content").get(0).get("text").stringValue();
    }

    // Identifiers

    /** Each as each argument that takes text, also one that a later tool brings. */
    private static void assertLikeAMadeUpOne(Agent agent, List<String> identifiers) throws Exception {
        var asked = 0;
        for (var tool : TOOLS) {
            for (var argument : tool.arguments()) {
                var isList = argument.form().get("type").equals("array");
                if (!isList && !argument.form().get("type").equals("string") || argument.form().containsKey("enum")) {
                    continue;
                }
                var expected = answer(agent, tool, argument, isList, MADE_UP);
                assertFalse(expected.isBlank());
                for (var identifier : identifiers) {
                    assertEquals(expected, answer(agent, tool, argument, isList, identifier),
                            tool.name() + " " + argument.name());
                    asked++;
                }
            }
        }
        assertEquals(identifiers.size() * 33, asked);
    }

    /** The answer without the value that was sent, and without the names of what was stored now. */
    private static String answer(Agent agent, Tools.Tool tool, Tools.Argument argument, boolean isList,
            String identifier) throws Exception {
        var sent = arguments(tool, argument.name(), isList ? List.of(identifier) : identifier);
        // Otherwise the second one is a repeat of the first.
        if (sent.containsKey("text") && !argument.name().equals("text")) {
            sent.put("text", argument.name() + " " + identifier);
        }
        return withoutOwnAlike(agent, agent.ask(tool.name(), sent)).replace(identifier, "SENT")
                .replaceFirst("Proposed as rule [0-9a-f-]{36} version 1 \\([0-9a-f-]{36}\\)", "Proposed as NEW");
    }

    /**
     * What may look alike grows with each proposal of this test. So it is left out, after a look that each rule in it
     * is one that the project proposed itself.
     */
    private static String withoutOwnAlike(Agent agent, String answer) throws Exception {
        var parts = answer.split("(\\\\n|\n){2}" + Twins.ALIKE, 2);
        if (parts.length == 1) {
            return answer;
        }
        var own = new HashSet<String>();
        for (Map<String, Object> next = Map.of(); next != null; ) {
            var part = agent.ask("get_proposals", next);
            own.addAll(rulesIn(part));
            var more = MORE.matcher(part);
            next = more.find() ? Map.of("more", more.group(1)) : null;
        }
        assertTrue(own.containsAll(rulesIn(parts[1])), () -> "a rule that this project did not propose: " + answer);
        // The end of the JSON, if it is one.
        var end = parts[1].lastIndexOf("\"}]");
        return end < 0 ? parts[0] : parts[0] + parts[1].substring(end);
    }

    /** Those of the lines of Kiblet, not those that a text names: this test sends identifiers as texts. */
    private static List<String> rulesIn(String answer) {
        return RULE.matcher(answer).results().map(found -> found.group(1)).toList();
    }

    private static Stream<String> identifiersOf(Proposal proposal) {
        return Stream.of(proposal.rule().value(), proposal.version().value()).map(UUID::toString);
    }

    @Test
    void anIdentifierOfAnotherProjectIsLikeAMadeUpOne() throws Exception {
        var desk = kiblet.forProject(theirs, new Identity("their key", Identity.Kind.AGENT));
        var forThem = desk.proposeRule(Twins.rule("Theirs.", new Reach.OneProject(theirs)));
        owner.yes(forThem.version());
        var forAll = desk.proposeRule(Twins.rule("Theirs, for all.", new Reach.AllProjects()));
        var rejected = desk.proposeRule(Twins.rule("Theirs, rejected.", new Reach.AllProjects()));
        owner.no(rejected.version());
        var asked = (AskAnswer.Waits) desk.askException(forThem.version(), new Case("needed", "needed"), "needed",
                new RequestTexts("needed", "needed", Optional.empty()), _ -> { });
        owner.yes(asked.id());
        var identifiers = Stream.concat(Stream.of(forThem, forAll, rejected).flatMap(OtherProjectTest::identifiersOf),
                Stream.of(asked.id().value().toString())).toList();

        kiblet.forProject(mine, new Identity("my key", Identity.Kind.AGENT))
                .proposeRule(Twins.rule("Mine.", new Reach.OneProject(mine)));

        assertLikeAMadeUpOne(agentOf(mine), identifiers);
        // The other project does get an answer of its own with them.
        assertTrue(agentOf(theirs).ask("propose_rule", Map.of("text", "New.", "reason", "Because.", "new_version_of",
                identifiers.getFirst())).contains("Proposed as rule "));
        assertTrue(agentOf(theirs).ask("get_exceptions", Map.of("request", identifiers.getLast()))
                .contains(": approved."));
        assertTrue(agentOf(theirs).ask("get_exceptions", Map.of("version", identifiers.get(1)))
                .contains(": approved."));
    }

    /** The shared server has no source, so this is on the tools alone. */
    @Test
    void aReportOfAnotherProjectIsLikeAMadeUpOne() throws Exception {
        var identifiers = new ArrayList<String>();
        var server = new Twins.Server(true, story -> {
            for (var source : List.of(Twins.OF_OTHER, Twins.CLOSED)) {
                story.put(source, 9, "Accepted.", "Short.");
                story.readSecretly(source);
            }
            story.other.reports().stream().filter(report -> report.record().number() == 9).forEach(report -> {
                identifiers.add(report.id().value().toString());
                story.other.dealtWith(report.id());
            });
        }, Twins.Leak.NONE);
        assertEquals(2, identifiers.size());

        assertLikeAMadeUpOne(server::ask, identifiers);
    }

    /** issue 32, criterion 2: a UUID is the same one in capital letters, for a hidden report and for a good one. */
    @Test
    void anIdentifierInCapitalLettersTellsNoMore() {
        var hidden = new ArrayList<String>();
        var good = new ArrayList<String>();
        var server = new Twins.Server(true, story -> {
            for (var source : List.of(Twins.OF_OTHER, Twins.OPEN)) {
                // So many that some identifiers have letters.
                IntStream.range(10, 30).forEach(number -> story.put(source, number, "Accepted.", "Short."));
                story.readSecretly(source);
            }
            story.shop.reports().forEach(report -> good.add(report.id().value().toString()));
            story.other.reports().forEach(report -> hidden.add(report.id().value().toString()));
            hidden.removeAll(good);
        }, Twins.Leak.NONE);

        for (var identifiers : List.of(hidden, good)) {
            identifiers.removeIf(id -> id.equals(id.toUpperCase(Locale.ROOT)));
            assertFalse(identifiers.isEmpty());
        }
        var expected = proposeFrom(server, MADE_UP);
        assertTrue(expected.contains(Twins.NO_REPORT), expected);
        for (var id : hidden) {
            assertEquals(expected, proposeFrom(server, id));
            assertEquals(expected, proposeFrom(server, id.toUpperCase(Locale.ROOT)));
        }
        var stored = proposeFrom(server, good.getFirst().toUpperCase(Locale.ROOT));
        assertTrue(stored.contains("Proposed as rule "), stored);
    }

    private static String proposeFrom(Twins.Server server, String report) {
        return server.ask("propose_rule", Map.of("text", "New.", "reason", "Because.", "report", report));
    }
}
