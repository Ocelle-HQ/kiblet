// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** A server of its own: other tests count the projects of theirs. */
@TestPropertySource(properties = "made-up.server=projects")
class ProjectAddressesTest extends AgainstTheFile {

    private static final String PROJECTS = "/owner/projects";

    private static String newId() {
        return "p-" + UUID.randomUUID();
    }

    private static String json(Object content) {
        return JsonMapper.shared().writeValueAsString(content);
    }

    private Received asOwner(String request, Object content) throws IOException {
        var proven = signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW));
        return ask(request, content == null ? "" : json(content), JSON, bearer(proven));
    }

    private Received make(String id, String name, List<String> kinds) throws IOException {
        return asOwner("POST " + PROJECTS, Map.of("id", id, "name", name, "kinds", kinds));
    }

    private Received change(String id, String name, List<String> kinds) throws IOException {
        return asOwner("PUT " + PROJECTS + "/" + id, Map.of("name", name, "kinds", kinds));
    }

    private String made() throws IOException {
        var id = newId();
        assertEquals(201, make(id, "Example shop", List.of("code")).status());
        return id;
    }

    private List<JsonNode> list() throws IOException {
        return contentOf(asOwner("GET " + PROJECTS, null)).get("items").valueStream().toList();
    }

    private Optional<JsonNode> listed(String id) throws IOException {
        return list().stream().filter(project -> project.get("id").asString().equals(id)).findFirst();
    }

    /** As left behind when the rules database was removed and the access file kept. */
    private Secret leftOverKey(String project) {
        var secret = Secrets.newKey();
        Keys.add(access, new AgentKey(UUID.randomUUID(), Secrets.fingerprint(secret), new ProjectId(project), "Old key",
                NOW.minus(TWELVE_HOURS), NOW.plus(TWELVE_HOURS), Optional.empty()));
        return secret;
    }

    private Received connect(String project, Secret key) throws IOException {
        return send("GET /agents/" + project, bearer(key));
    }

    private boolean isWithdrawn(Secret key) {
        return access.key(Secrets.fingerprint(key)).orElseThrow().withdrawnAt().isPresent();
    }

    private static void sql(Path file, String statement) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
                var run = connection.createStatement()) {
            run.execute(statement);
        }
    }

    @Test
    void aNewProjectIsPrivateAndInTheList() throws Exception {
        var id = newId();

        var answer = make(id, "Example shop", List.of("docs", "code", "docs"));

        assertEquals(201, answer.status(), answer.content());
        assertEquals("{\"id\":\"" + id + "\",\"name\":\"Example shop\",\"public\":false,\"kinds\":[\"code\",\"docs\"]}",
                answer.content());
        assertEquals(contentOf(answer), listed(id).orElseThrow());
    }

    @Test
    void theListIsSortedByIdentifier() throws Exception {
        for (var id : List.of("zz-" + newId(), "aa-" + newId(), "mm-" + newId())) {
            make(id, "Example", List.of());
        }

        var ids = list().stream().map(project -> project.get("id").asString()).toList();

        assertTrue(ids.size() >= 3);
        assertEquals(ids.stream().sorted().toList(), ids);
    }

    @Test
    void aProjectCanHaveNoKinds() throws Exception {
        var id = newId();

        assertEquals("[]", contentOf(make(id, "Example", List.of())).get("kinds").toString());
        assertEquals("[]", contentOf(change(id, "Example", List.of())).get("kinds").toString());
    }

    @Test
    void anOldKeyDoesNotOpenANewProjectWithTheSameIdentifier() throws Exception {
        var id = newId();
        var old = leftOverKey(id);

        assertEquals(201, make(id, "Example", List.of()).status());

        assertTrue(isWithdrawn(old));
        assertEquals(401, connect(id, old).status());
    }

    @Test
    void anIdentifierThatIsTakenChangesNoKey() throws Exception {
        var id = made();
        var key = key(id);

        assertCode(409, "project-exists", make(id, "Another", List.of()));

        assertEquals(200, connect(id, key).status());
        assertEquals("Example shop", listed(id).orElseThrow().get("name").asString());
    }

    @Test
    void aStoreThatFailsAtTheWithdrawalLeavesNoProject() throws Exception {
        var id = newId();
        var old = leftOverKey(id);
        sql(accessFile(), "CREATE TRIGGER made_to_fail BEFORE UPDATE ON agent_key "
                + "BEGIN SELECT RAISE(ABORT, 'made to fail'); END");
        try {
            assertCode(503, "storage-failed", make(id, "Example", List.of()));
            assertEquals(Optional.empty(), listed(id));
        } finally {
            sql(accessFile(), "DROP TRIGGER made_to_fail");
        }

        assertEquals(201, make(id, "Example", List.of()).status());
        assertTrue(isWithdrawn(old));
    }

    @Test
    void aStoreThatFailsAfterTheWithdrawalLeavesNoProject() throws Exception {
        var id = newId();
        var old = leftOverKey(id);
        sql(database, "CREATE TRIGGER made_to_fail BEFORE INSERT ON history "
                + "BEGIN SELECT RAISE(ABORT, 'made to fail'); END");
        try {
            assertCode(503, "storage-failed", make(id, "Example", List.of()));
            assertEquals(Optional.empty(), listed(id));
            assertTrue(isWithdrawn(old));
        } finally {
            sql(database, "DROP TRIGGER made_to_fail");
        }

        assertEquals(201, make(id, "Example", List.of()).status());
        assertEquals(401, connect(id, old).status());
    }

    private static void await(BooleanSupplier condition) {
        var deadline = System.nanoTime() + Duration.ofMinutes(1).toNanos();
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "it did not happen");
            Thread.onSpinWait();
        }
    }

    /** The first stands still after its withdrawal. The second must not withdraw: a key could be there by then. */
    @Test
    void twoRequestsForTheSameIdentifierWithdrawOnlyOnce() throws Exception {
        var withdrawals = new AtomicInteger();
        var goOn = new CountDownLatch(1);
        var slow = (AccessStore) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {AccessStore.class},
                (proxy, method, arguments) -> {
                    assertEquals("withdrawKeys", method.getName());
                    if (withdrawals.incrementAndGet() == 1) {
                        assertTrue(goOn.await(1, TimeUnit.MINUTES));
                    }
                    return null;
                });
        var addresses = new ProjectAddresses(slow, clock);
        var desk = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
        var sent = new ProjectAddresses.NewProject(newId(), "Example", List.of());
        var first = new FutureTask<>(() -> addresses.make(desk, sent));
        var second = new FutureTask<>(() -> addresses.make(desk, sent));

        Thread.ofPlatform().start(first);
        await(() -> withdrawals.get() == 1);
        var waiting = Thread.ofPlatform().start(second);
        await(() -> waiting.getState() == Thread.State.BLOCKED || second.isDone());
        goOn.countDown();

        assertEquals(sent.id(), first.get(1, TimeUnit.MINUTES).id());
        var failed = assertThrows(ExecutionException.class, () -> second.get(1, TimeUnit.MINUTES));
        var refused = assertInstanceOf(Refused.class, failed.getCause());
        assertInstanceOf(Reason.ProjectExists.class, refused.reason());
        assertEquals(1, withdrawals.get());
    }

    private static String saidBy(Received answer) {
        assertEquals(422, answer.status(), answer.content());
        var content = contentOf(answer);
        return String.join(" ", List.of("code", "field", "position", "limit").stream()
                .map(name -> content.has(name) ? content.get(name).asString() : "null").toList());
    }

    @Test
    void whatIsRefusedHasItsCodeAndItsData() throws Exception {
        var existing = made();
        var kinds = IntStream.range(0, 51).mapToObj(i -> "kind-" + i).toList();
        record Case(String name, List<String> kinds, String said) {}
        var cases = List.of(new Case("a\u0007", List.of(), "bad-character name 2 null"),
                new Case("  ", List.of(), "blank name null null"),
                new Case("x".repeat(10_001), List.of(), "too-long name null 10000"),
                new Case("Example", kinds, "too-many kinds null 50"),
                new Case("Example", List.of("No Kind"), "bad-identifier kinds null null"));
        for (var one : cases) {
            var id = newId();
            var old = leftOverKey(id);

            assertEquals(one.said(), saidBy(make(id, one.name(), one.kinds())));
            assertEquals(one.said(), saidBy(change(existing, one.name(), one.kinds())));
            // Text and limits are looked at first, also when the identifier is taken.
            assertEquals(one.said(), saidBy(make(existing, one.name(), one.kinds())));

            assertEquals(Optional.empty(), listed(id));
            assertTrue(!isWithdrawn(old), "a refused request changes no key");
        }
        var fifty = new ArrayList<>(kinds.subList(0, 50));
        fifty.add("kind-0");
        // Not through ask: the file is stricter than the server, its maxItems counts a doubled kind twice.
        var twice = sendWith(json(Map.of("name", "x".repeat(9_000), "kinds", fifty)), "PUT " + PROJECTS + "/" + existing,
                JSON, bearer(signIn()));
        assertEquals(200, twice.status(), twice.content());
    }

    @Test
    void anIdentifierOfAWrongFormIsRefused() throws Exception {
        var existing = made();
        for (var wrong : List.of("", "Example", "-a", "a_b", "x".repeat(64))) {
            assertEquals("bad-identifier id null null", saidBy(make(wrong, "Example", List.of())));
        }
        for (var wrong : List.of(existing.toUpperCase(), "a_b", "x".repeat(64), newId())) {
            assertCode(404, "unknown-project", change(wrong, "Example", List.of()));
            assertCode(404, "unknown-project", asOwner("PUT " + PROJECTS + "/" + wrong + "/public", null));
            assertCode(404, "unknown-project", asOwner("DELETE " + PROJECTS + "/" + wrong + "/public", null));
        }
    }

    @Test
    void contentThatDoesNotFitIsABadRequest() throws Exception {
        var existing = made();
        var owner = bearer(signIn());
        for (var content : List.of("", "{}", "null", "{\"name\":\"Example\"}", "{\"kinds\":[]}",
                "{\"name\":null,\"kinds\":[]}", "{\"name\":\"Example\",\"kinds\":null}",
                "{\"name\":\"Example\",\"kinds\":[null]}", "{\"name\":\"Example\",\"kinds\":{}}")) {
            assertCode(400, "bad-request", ask("PUT " + PROJECTS + "/" + existing, content, JSON, owner));
            assertCode(400, "bad-request", ask("POST " + PROJECTS, content, JSON, owner));
        }
        assertCode(400, "bad-request",
                ask("POST " + PROJECTS, "{\"name\":\"Example\",\"kinds\":[]}", JSON, owner));
        // The content has a limit of its own.
        assertCode(400, "bad-request", make(newId(), "x".repeat(17_000), List.of()));
    }

    @Test
    void anAnswerThatTheAppCannotReadMakesNoProject() throws Exception {
        var id = newId();

        assertCode(406, "not-acceptable", ask("POST " + PROJECTS,
                json(Map.of("id", id, "name", "Example", "kinds", List.of())), JSON, bearer(signIn()),
                "Accept: text/plain"));

        assertEquals(Optional.empty(), listed(id));
    }

    @Test
    void aFormThatWasOpenedEarlierDoesNotChangeWhetherItIsPublic() throws Exception {
        var id = made();
        for (var method : List.of("PUT", "DELETE")) {
            var earlier = listed(id).orElseThrow();
            assertEquals(204, asOwner(method + " " + PROJECTS + "/" + id + "/public", null).status());

            var answer = change(id, earlier.get("name").asString(), List.of("code"));

            assertEquals("PUT".equals(method), contentOf(answer).get("public").asBoolean());
            assertEquals("PUT".equals(method), listed(id).orElseThrow().get("public").asBoolean());
        }
    }

    @Test
    void nameAndKindsStayWhenItIsMadePublicOrPrivate() throws Exception {
        var id = made();
        for (var method : List.of("PUT", "PUT", "DELETE", "DELETE")) {
            assertEquals(204, asOwner(method + " " + PROJECTS + "/" + id + "/public", null).status());

            var project = listed(id).orElseThrow();
            assertEquals("Example shop [\"code\"] " + "PUT".equals(method), project.get("name").asString() + " "
                    + project.get("kinds") + " " + project.get("public").asBoolean());
        }
    }
}
