// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.server.access.RealPort;
import dev.ocelle.kiblet.server.access.TestAddresses;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.common.McpTransportContext;
import io.modelcontextprotocol.server.McpStatelessServerHandler;
import io.modelcontextprotocol.spec.McpSchema;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.InstantSource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.mvc.method.RequestMappingInfoHandlerMapping;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/** The address over a real port, with whole answers. Section 4 of the contract for the tools has the rows. */
@ExtendWith(OutputCaptureExtension.class)
class McpAddressTest extends RealPort {

    private static final String JSON = "Content-Type: application/json";
    private static final String INVALID =
            "400 {\"jsonrpc\":\"2.0\",\"id\":null,\"error\":{\"code\":-32600,\"message\":\"Invalid request\"}}";
    private static final String TOO_LONG = "The call is too long. Nothing was done. Rules that you have still "
            + "count. Send less text. For get_rules leave out files: then no rule is left out because of a file.";
    private static final String MARK = "made-up-secret-text";

    private final JsonMapper json = new JsonMapper();

    @Autowired
    private WebApplicationContext context;

    /** The server is shared, so each test has a project of its own. */
    private String project;
    private String address;
    private String bearer;

    @BeforeEach
    void ownProject() {
        project = "agents-" + UUID.randomUUID();
        address = "/agents/" + project + "/mcp";
        var owner = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
        owner.makeProject(new ProjectId(project), "Example", Set.of(new WorkKind("docs")));
        owner.yes(owner.proposeRule(new Content("Use cents.", "Because.", null,
                new Reach.OneProject(new ProjectId(project)), Set.of(), Set.of(), List.of())).version());
        bearer = bearer(key(project));
    }

    private Received post(String content) throws Exception {
        return sendWith(content, "POST " + address, bearer, JSON);
    }

    /** Status and content. The other parts of the head are looked at once, in a test of their own. */
    private String answerTo(String content) throws Exception {
        var received = post(content);
        return received.status() + (received.content().isEmpty() ? "" : " " + received.content());
    }

    private String request(String method, Object params) {
        var request = new LinkedHashMap<String, Object>();
        request.put("jsonrpc", "2.0");
        request.put("id", 7);
        request.put("method", method);
        if (params != null) {
            request.put("params", params);
        }
        return json.writeValueAsString(request);
    }

    private String call(String tool, Map<String, Object> arguments) {
        return request("tools/call", Map.of("name", tool, "arguments", arguments));
    }

    private String said(String text, boolean isError) {
        return "200 {\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{\"content\":[{\"type\":\"text\",\"text\":"
                + json.writeValueAsString(text) + "}],\"isError\":" + isError + "}}";
    }

    private static String error(int code, String words) {
        return "200 {\"jsonrpc\":\"2.0\",\"id\":7,\"error\":{\"code\":" + code + ",\"message\":\"" + words + "\"}}";
    }

    private void assertHasRule(String answer) {
        assertTrue(answer.startsWith("200 ") && answer.contains("\\nRule: Use cents.\\n")
                && answer.contains("\"isError\":false"), answer);
    }

    // What works

    @Test
    void aClientConnectsAndGetsRules() {
        var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + port).endpoint(address)
                .httpRequestCustomizer((request, _, _, _, _) ->
                        request.header("Authorization", bearer.substring("Authorization: ".length())))
                .openConnectionOnStartup(true).build();
        try (var client = McpClient.sync(transport).build()) {
            var server = client.initialize();
            assertEquals("kiblet", server.serverInfo().name());
            assertEquals(Tools.INSTRUCTIONS, server.instructions());
            assertEquals(List.of("get_rules", "waiting_records", "record_done", "propose_rule", "get_proposals",
                            "report_drift", "request_exception", "get_exceptions"),
                    client.listTools().tools().stream().map(McpSchema.Tool::name).toList());

            var result = client.callTool(McpSchema.CallToolRequest.builder("get_rules")
                    .arguments(Map.of("kinds", List.of("docs"), "files", List.of("docs/a.md"))).build());

            assertEquals(false, result.isError());
            assertTrue(((McpSchema.TextContent) result.content().getFirst()).text().startsWith("""
                    1 approved rule applies. Follow it.
                    This is for the kinds and files that you named. Ask again for others.
                    Kinds of work here: docs.

                    P0 rule """), result::toString);
        }
    }

    @Test
    void theAnswerIsOneMessageWithoutASession() throws Exception {
        var received = post(request("ping", null));

        assertEquals("{\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{}}", received.content());
        assertEquals("application/json", received.header("Content-Type"));
        assertNull(received.header("Mcp-Session-Id"));
        assertNull(received.header("Set-Cookie"));
        assertEquals("application/json", post("{}").header("Content-Type"));
    }

    @Test
    void whatIsSentWithoutARequestIsReceivedAndNothingRuns() throws Exception {
        for (var sent : List.of("{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}",
                "{\"jsonrpc\":\"2.0\",\"method\":\"made/up\",\"params\":{\"a\":1}}",
                "{\"jsonrpc\":\"2.0\",\"method\":\"tools/call\",\"params\":{\"name\":\"get_rules\"}}",
                "{\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{}}",
                "{\"jsonrpc\":\"2.0\",\"id\":7,\"error\":{\"code\":1,\"message\":\"a\"}}")) {
            assertEquals("202", answerTo(sent), sent);
        }
    }

    @Test
    void theArgumentsCanBeMissing() throws Exception {
        assertHasRule(answerTo(request("tools/call", Map.of("name", "get_rules"))));
        assertHasRule(answerTo("{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"get_rules\",\"arguments\":null}}"));
    }

    // From a proposal to a rule

    private String textOf(String tool, Map<String, Object> arguments) throws Exception {
        var received = post(call(tool, arguments));
        assertEquals(200, received.status(), received.content());
        var result = json.readTree(received.content()).get("result");
        assertFalse(result.get("isError").booleanValue(), received.content());
        return result.get("content").get(0).get("text").stringValue();
    }

    @Test
    void aProposalIsARuleAfterAPersonSaidYes() throws Exception {
        var proposal = Map.<String, Object>of("text", "Round down.", "reason", "The law.", "source", "a talk");

        assertTrue(textOf("propose_rule", proposal).startsWith("Proposed as rule "));
        assertTrue(textOf("get_proposals", Map.of()).contains(": waiting.\n> Round down.\n"));
        assertFalse(textOf("get_rules", Map.of()).contains("Round down."));
        var owner = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
        owner.yes(kiblet.forProject(new ProjectId(project), new Identity("x", Identity.Kind.AGENT)).proposals()
                .newest().getFirst().version());

        assertTrue(textOf("get_rules", Map.of()).contains("\nRule: Round down.\nWhy: The law.\nSource: a talk"));
        assertTrue(textOf("get_proposals", Map.of()).contains(": approved.\n> Round down."));
    }

    @Test
    void ofTwentyEqualProposalsAtOnceOneIsStored() throws Exception {
        var proposal = Map.<String, Object>of("text", "Once.", "reason", "Because.");
        try (var threads = Executors.newFixedThreadPool(20)) {
            var answers = threads.invokeAll(Collections.<Callable<String>>nCopies(20,
                    () -> textOf("propose_rule", proposal)));

            var stored = 0;
            for (var answer : answers) {
                stored += answer.get().startsWith("Proposed as rule ") ? 1 : 0;
            }
            assertEquals(1, stored);
        }
        assertEquals(1, kiblet.forProject(new ProjectId(project), new Identity("x", Identity.Kind.AGENT)).proposals()
                .newest().size());
    }

    @Test
    void aProposalWithoutItsTextSaysThatNothingWasStored() throws Exception {
        for (var sent : List.of(call("propose_rule", Map.of("reason", "Because.")),
                request("tools/call", Map.of("name", "propose_rule")))) {
            var answer = answerTo(sent);
            assertTrue(answer.contains("Nothing was stored. ") && answer.contains("\"isError\":true"), answer);
        }
    }

    // What the library cannot read

    @Test
    void whatIsNoRequestIsRefusedWithFixedWords(CapturedOutput output) throws Exception {
        for (var broken : List.of("{", MARK, "\"" + MARK + "\"", "null", "7", "{}", "\ufeff" + request("ping", null),
                request("ping", null) + "}", "[" + request("ping", null) + "]", "{\"" + MARK + "\":1}",
                "{\"jsonrpc\":\"2.0\",\"id\":null,\"method\":\"ping\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":[\"" + MARK + "\"],\"method\":\"ping\"}",
                "{\"jsonrpc\":\"2.0\",\"id\":7,\"method\":null}",
                "{\"id\":7,\"method\":\"ping\"}",
                request("tools/call", null), request("tools/call", List.of(MARK)), request("tools/call", MARK),
                request("tools/call", Map.of("name", "get_rules", "arguments", MARK)))) {
            assertEquals(INVALID, answerTo(broken), broken);
        }
        assertFalse(output.getAll().contains(MARK), "the log has what was sent");
    }

    @Test
    void contentThatIsTooLongOrNoTextHasTheAnswerOfEveryAddress() throws Exception {
        var badRequest = "400 {\"type\":\"about:blank\",\"title\":\"Bad Request\",\"status\":400,"
                + "\"code\":\"bad-request\"}";
        assertEquals(badRequest, answerTo(" ".repeat(262_145)));
        assertEquals(badRequest, answerTo(""));
        var received = sendRaw("POST " + address + " HTTP/1.1\r\nHost: 127.0.0.1\r\n" + bearer + "\r\n" + JSON
                + "\r\nContent-Length: 3\r\n\r\n\"\u00ff\"");
        assertEquals(badRequest, received.status() + " " + received.content());
    }

    @Test
    void onlyJsonIsPosted() throws Exception {
        var refusal = "{\"type\":\"about:blank\",\"title\":\"%s\",\"status\":%d,\"code\":\"%s\"}";
        for (var method : List.of("GET", "DELETE", "PUT")) {
            var received = send(method + " " + address, bearer, "Accept: text/event-stream, application/json");
            assertEquals("405 " + refusal.formatted("Method Not Allowed", 405, "method-not-allowed"),
                    received.status() + " " + received.content());
        }
        for (var type : List.of("text/plain", "application/example+json", "application/x-www-form-urlencoded")) {
            var received = sendWith(request("ping", null), "POST " + address, bearer, "Content-Type: " + type);
            assertEquals("415 " + refusal.formatted("Unsupported Media Type", 415, "unsupported-content"),
                    received.status() + " " + received.content());
        }
    }

    // Too much

    @Test
    void anIdentifierAndAMethodHaveALongestForm() throws Exception {
        var id = "i".repeat(200);
        var method = "m".repeat(200);
        var form = "{\"jsonrpc\":\"2.0\",\"id\":\"%s\",\"method\":\"%s\"}";
        assertEquals("200 {\"jsonrpc\":\"2.0\",\"id\":\"" + id + "\",\"error\":{\"code\":-32601,"
                + "\"message\":\"Kiblet does not have this method.\"}}", answerTo(form.formatted(id, method)));

        assertEquals(INVALID, answerTo(form.formatted(id + "i", "ping")));
        assertEquals(INVALID, answerTo(form.formatted(7, method + "m")));
        assertEquals(INVALID, answerTo("{\"jsonrpc\":\"2.0\",\"method\":\"" + method + "m\"}"));
        // It would stay in memory while the request waits for the store.
        assertEquals(INVALID, answerTo("{\"jsonrpc\":\"" + id + "i\",\"id\":7,\"method\":\"ping\"}"));
        assertEquals(INVALID, answerTo("{\"jsonrpc\":\"2.0\",\"id\":\"" + id + "i\",\"result\":{}}"));
    }

    /** Params with this many characters and values in all. Three values are the objects and the name of the tool. */
    private static Map<String, Object> params(int characters, int values) {
        var names = "namearguments_metaget_rulesab".length();
        return Map.of("name", "get_rules", "arguments", Map.of(), "_meta", Map.of(
                "a", "\u20ac".repeat(characters - names), "b", Collections.nCopies(values - 6, 1)));
    }

    @Test
    void theParamsHaveAMostOfCharactersAndOfValues() throws Exception {
        assertHasRule(answerTo(request("tools/call", params(50_000, 1_000))));

        for (var tooMuch : List.of(params(50_001, 1_000), params(50_000, 1_001))) {
            assertEquals(said(TOO_LONG, true), answerTo(request("tools/call", tooMuch)));
            assertEquals(INVALID, answerTo(request("tools/list", tooMuch)));
            assertEquals(INVALID, answerTo("{\"jsonrpc\":\"2.0\",\"method\":\"made/up\",\"params\":"
                    + json.writeValueAsString(tooMuch) + "}"));
        }
        // It is refused before anybody looks for the tool.
        assertEquals(said(TOO_LONG, true), answerTo(call("made_up", Map.of("a", "x".repeat(50_000)))));
    }

    @Test
    void contentWithVeryManyPartsIsNotRead() throws Exception {
        assertEquals(said(TOO_LONG, true),
                answerTo(call("get_rules", Map.of("a", Collections.nCopies(4_900, Map.of())))));
        assertEquals(INVALID, answerTo(call("get_rules", Map.of("a", Collections.nCopies(5_000, Map.of())))));
    }

    @Test
    void whatAnAgentCanNeedIsNotTooMuch() throws Exception {
        var kinds = Collections.nCopies(50, "k".repeat(63));
        assertTrue(answerTo(call("get_rules", Map.of("kinds", kinds, "files",
                Collections.nCopies(200, "d/" + "f".repeat(198))))).contains("50 of them are not in the list above."));
        assertTrue(answerTo(call("get_rules", Map.of("files", Collections.nCopies(201, "a.md"))))
                .contains("You sent more than 200."));
        assertEquals(said(TOO_LONG, true), answerTo(call("get_rules", Map.of("files",
                Collections.nCopies(200, "f".repeat(1_000))))));

        // 40,000 characters with as many kinds, paths and links as the core allows, and all of them far from ASCII.
        var id = UUID.randomUUID().toString();
        var paths = IntStream.range(10, 60).mapToObj(number -> number + "\u20ac".repeat(98)).toList();
        var proposal = new LinkedHashMap<String, Object>(Map.of("text", "\u20ac".repeat(10_000),
                "reason", "\u20ac".repeat(10_000), "source", "\u20ac".repeat(10_000), "priority", "P2",
                "kinds", kinds, "paths", paths, "for_all_projects", false, "new_version_of", id,
                "replaces", Collections.nCopies(49, id), "contradicts", Collections.nCopies(49, id)));
        proposal.put("more_text", "\u20ac".repeat(40_000 - 30_000 - 50 * 63 - 50 * 100));
        assertFalse(answerTo(call("propose_rule", proposal)).contains(TOO_LONG));
    }

    // What the library answers with an error

    @Test
    void anErrorOfTheLibraryHasFixedWords(CapturedOutput output) throws Exception {
        var info = Map.of("name", MARK, "version", "1");
        assertEquals("200 {\"jsonrpc\":\"2.0\",\"id\":7,\"result\":{\"protocolVersion\":\"2025-06-18\","
                + "\"capabilities\":{\"tools\":{\"listChanged\":false}},\"serverInfo\":{\"name\":\"kiblet\","
                + "\"version\":\"0.1\"},\"instructions\":" + json.writeValueAsString(Tools.INSTRUCTIONS) + "}}",
                answerTo(request("initialize", Map.of("protocolVersion", "2025-06-18", "capabilities", Map.of(),
                        "clientInfo", info))));

        var failed = error(-32603, "Kiblet could not do this. The params may be wrong.");
        assertEquals(failed, answerTo(request("initialize", null)));
        assertEquals(failed, answerTo(request("initialize", List.of(MARK))));
        assertEquals(failed, answerTo(request("initialize", Map.of("protocolVersion", Map.of(MARK, MARK)))));
        for (var method : List.of("made/" + MARK, "resources/list", "prompts/list", "completion/complete",
                "server/discover", "")) {
            assertEquals(error(-32601, "Kiblet does not have this method."), answerTo(request(method, MARK)), method);
        }
        var unknownTool = error(-32602, "Kiblet does not have this tool, or the params are wrong.");
        assertEquals(unknownTool, answerTo(call(MARK, Map.of())));
        assertEquals(unknownTool, answerTo(request("tools/call", Map.of())));
        assertFalse(output.getAll().contains(MARK), "the log has what was sent");
    }

    @Test
    void aWrongArgumentIsAnErrorOfTheTool(CapturedOutput output) throws Exception {
        var form = "Tool (get_rules) input validation failed: %s";
        assertEquals(said(form.formatted(": property 'project' is not defined in the schema and the schema does not "
                + "allow additional properties"), true), answerTo(call("get_rules", Map.of("project", "other"))));
        assertEquals(said(form.formatted("/kinds: string found, array expected"), true),
                answerTo(call("get_rules", Map.of("kinds", "docs"))));
        // The first mistake is enough: one for each value needs more memory than a small server has.
        assertEquals(1, new Tools.FirstMistake().mistakes(RuleTools.GET_RULES.schema(),
                Map.of("files", Collections.nCopies(900, 1))).size());
        assertEquals(said(form.formatted("/files/0: integer found, string expected"), true),
                answerTo(call("get_rules", Map.of("files", Collections.nCopies(900, 1)))));
        assertEquals(said(form.formatted(": property 'a P0 rule[U+202E]" + "x".repeat(478)), true),
                answerTo(call("get_rules", Map.of("a\nP0 rule\u202e" + "x".repeat(1_000), MARK))));
        assertFalse(output.getAll().contains("input validation failed"), "the library writes what was sent");
        assertFalse(output.getAll().contains(MARK), "the log has what was sent");
    }

    /** Such an answer must not read as if the work could pass. */
    @Test
    void aMistakeInAReportOrARequestSaysThatTheRuleCounts() throws Exception {
        var form = "Tool (%s) input validation failed: %s: required property '%s' not found";
        var before = "Nothing was stored or checked. Until Kiblet answers, the rule counts. ";
        var sent = new LinkedHashMap<String, Object>(Map.of("version", "a", "work", "a", "place", "a"));
        assertEquals(said(form.formatted("report_drift", before, "wrong"), true), answerTo(call("report_drift", sent)));
        sent.putAll(Map.of("wrong", "a", "reason", "a"));
        assertEquals(said(form.formatted("request_exception", before, "side_effects"), true),
                answerTo(call("request_exception", sent)));
        assertEquals(said("Tool (get_exceptions) input validation failed: Kiblet could not do this. Nothing shows that "
                + "anything is allowed: the rule counts. /request: integer found, string expected", true),
                answerTo(call("get_exceptions", Map.of("request", 1))));
    }

    /** Nothing of Kiblet reads it, and it would stay in memory while the call waits for the store. */
    @Test
    void theMetaDataOfACallIsLetGoBeforeTheStoreIsAsked() {
        var transport = new Transport();
        var handed = new AtomicReference<Object>();
        transport.setMcpHandler(new McpStatelessServerHandler() {
            @Override
            public Mono<McpSchema.JSONRPCResponse> handleRequest(McpTransportContext context,
                    McpSchema.JSONRPCRequest request) {
                handed.set(request.params());
                return Mono.just(McpSchema.JSONRPCResponse.result(request.id(), Map.of()));
            }

            @Override
            public Mono<Void> handleNotification(McpTransportContext context,
                    McpSchema.JSONRPCNotification notification) {
                return Mono.empty();
            }
        });
        var sent = request("tools/call", Map.of("name", "get_rules", "arguments", Map.of(),
                "_meta", Map.of("progressToken", 1, "a", MARK)));

        var answer = transport.answer(new LongText(new AtomicReference<>(
                ByteBuffer.wrap(sent.getBytes(StandardCharsets.UTF_8)))), McpTransportContext.EMPTY);

        assertEquals(200, answer.getStatusCode().value());
        assertEquals(Map.of("name", "get_rules", "arguments", Map.of()), handed.get());
    }

    @Test
    void aCallWithMetaDataGetsItsAnswer() throws Exception {
        assertHasRule(answerTo(request("tools/call", Map.of("name", "get_rules",
                "_meta", Map.of("progressToken", "p-1", "a", MARK)))));
    }

    // The door

    @Test
    void theDoorAnswersBeforeAnythingHere() throws Exception {
        var refusal = send("GET /unknown");
        assertEquals(401, refusal.status());
        var content = call("get_rules", Map.of());

        assertEquals(refusal, sendWith(content, "POST " + address, JSON));
        assertEquals(refusal, sendWith(content, "POST " + address, bearer + "x", JSON));
        assertEquals(refusal, sendWith(content, "POST " + address, bearer(key("other")), JSON));
        assertEquals(refusal, sendWith(content, "POST /agents/other/mcp", bearer, JSON));
        assertEquals(refusal, sendWith(content, "POST " + address, bearer(signIn()), JSON));
        assertEquals(refusal, sendWith(content, "POST " + address, bearer, JSON, "Origin: https://page.example"));
    }

    @Test
    void theAgentsHaveTwoAddresses() {
        var addresses = context.getBeansOfType(RequestMappingInfoHandlerMapping.class).values().stream()
                .flatMap(mapping -> mapping.getHandlerMethods().entrySet().stream())
                .filter(entry -> entry.getValue().getBeanType().getNestHost() != TestAddresses.class)
                .flatMap(entry -> entry.getKey().getPatternValues().stream()
                        .map(pattern -> entry.getKey().getMethodsCondition().getMethods() + " " + pattern))
                .filter(request -> request.contains(" /agents")).collect(Collectors.toSet());

        assertEquals(Set.of("[GET] /agents/{project}", "[POST] /agents/{project}/mcp"), addresses);
    }

    // What the shared server cannot show

    /** The thread that asked the store last. */
    private static final AtomicReference<Thread> ASKED = new AtomicReference<>();

    private static ProjectDesk deskOver(RuntimeException failure) {
        var store = (Store) Proxy.newProxyInstance(Store.class.getClassLoader(), new Class<?>[] {Store.class},
                (_, _, _) -> {
                    ASKED.set(Thread.currentThread());
                    throw failure;
                });
        return new Kiblet(store, () -> Instant.EPOCH, UUID::randomUUID)
                .forProject(new ProjectId("test"), new Identity("agent", Identity.Kind.AGENT));
    }

    private String answerOver(String tool, RuntimeException failure) {
        var content = call(tool, Map.of()).getBytes(StandardCharsets.UTF_8);
        var answer = new McpAddress(InstantSource.system())
                .message("test", new LongText(new AtomicReference<>(ByteBuffer.wrap(content))), deskOver(failure));
        return answer.getStatusCode().value() + " " + answer.getBody();
    }

    @Test
    void whatFailsInsideIsOnlyInOurLog(CapturedOutput output) {
        var library = (Logger) LoggerFactory.getLogger("io.modelcontextprotocol");
        var usual = library.getLevel();
        var lines = new ListAppender<ILoggingEvent>();
        lines.start();
        library.addAppender(lines);
        library.setLevel(Level.TRACE);
        try {
            assertEquals(said("Kiblet could not do this.", true),
                    answerOver("get_proposals", new IllegalStateException(MARK)));
            assertEquals(said("Kiblet could not do this. Nothing was stored. Try again later.", true),
                    answerOver("get_proposals", new StoreFailed(MARK, false, null)));
            for (var failure : List.of(new IllegalStateException(MARK), new StoreFailed(MARK, false, null),
                    new StoreFailed(MARK, true, null))) {
                assertEquals(said("Kiblet could not do this. No rules were given. Try again in a minute. If it fails "
                        + "again, tell a person, and do not work without the rules.", true),
                        answerOver("get_rules", failure));
            }
            assertEquals(said("Kiblet could not confirm this. Send the same proposal again later: it will not be "
                    + "stored twice.", true), answerOver("get_proposals", new StoreFailed(MARK, true, null)));
        } finally {
            library.setLevel(usual);
            library.detachAppender(lines);
        }
        assertFalse(lines.list.isEmpty(), "nothing was looked at");
        assertEquals(List.of(), lines.list.stream().filter(line -> line.getFormattedMessage().contains(MARK)
                || line.getThrowableProxy() != null).toList());
        assertTrue(output.getAll().contains(MARK), "our log does not have the cause");
        // Another thread would come from a small number that all requests share.
        assertEquals(Thread.currentThread(), ASKED.get());
    }

    @Test
    void aRefusalOfTheCoreIsASentence() {
        var desk = new Kiblet(new MemoryStore(), () -> Instant.EPOCH, UUID::randomUUID)
                .forProject(new ProjectId("gone"), new Identity("agent", Identity.Kind.AGENT));

        assertEquals(new Tools.Answer("Kiblet does not have this project any more. Ask the person who gave you the "
                + "key.", true), RuleTools.GET_RULES.call(desk, Map.of()));
    }
}
