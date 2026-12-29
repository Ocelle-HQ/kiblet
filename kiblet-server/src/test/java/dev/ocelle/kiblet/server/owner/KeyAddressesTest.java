// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@TestPropertySource(properties = "made-up.server=projects")
class KeyAddressesTest extends AgainstTheFile {

    private static final Instant END = NOW.plus(Duration.ofDays(30));

    private String newProject() {
        var id = "k-" + UUID.randomUUID();
        kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON)).makeProject(new ProjectId(id), "Example",
                Set.of());
        return id;
    }

    private static String keys(String project) {
        return "/owner/projects/" + project + "/keys";
    }

    private Received asOwner(String request, String content) throws IOException {
        var proven = signIn(clock.instant().plus(TWELVE_HOURS), Optional.of(clock.instant()));
        return ask(request, content, JSON, bearer(proven));
    }

    private Received make(String project, Object name, Object end) throws IOException {
        return asOwner("POST " + keys(project),
                JsonMapper.shared().writeValueAsString(Map.of("name", name, "end", end)));
    }

    private JsonNode made(String project) throws IOException {
        var answer = make(project, "Example agent", END.toString());
        assertEquals(201, answer.status(), answer.content());
        return contentOf(answer);
    }

    private Received list(String project) throws IOException {
        return asOwner("GET " + keys(project), "");
    }

    private List<JsonNode> listed(String project) throws IOException {
        var answer = list(project);
        assertEquals(200, answer.status(), answer.content());
        return contentOf(answer).get("items").valueStream().toList();
    }

    private Received withdraw(String project, String key) throws IOException {
        return asOwner("DELETE " + keys(project) + "/" + key, "");
    }

    private Received connect(String project, Secret key) throws IOException {
        return send("GET /agents/" + project, bearer(key));
    }

    private static Secret secretOf(JsonNode made) {
        return new Secret(made.get("key").asString());
    }

    @Test
    void theKeyIsInOneAnswerOnly() throws Exception {
        var project = newProject();
        clock.set(NOW.plusNanos(1_999_999));

        var made = made(project);

        var key = secretOf(made);
        var id = made.get("id").asString();
        assertTrue(key.text().startsWith("kiblet_key_"));
        assertEquals("Example agent", made.get("name").asString());
        assertEquals(project, made.get("project").asString());
        assertEquals(NOW.plusMillis(1).toString(), made.get("begin").asString());
        assertEquals(END.toString(), made.get("end").asString());
        assertTrue(made.get("withdrawnAt").isNull());
        var entry = ((ObjectNode) made).deepCopy();
        entry.remove("key");
        var list = list(project);
        assertEquals(List.of(entry), contentOf(list).get("items").valueStream().toList());
        for (var later : List.of(list, connect(project, key), withdraw(project, id), list(project),
                withdraw(project, id))) {
            assertFalse(later.toString().contains(key.text()), later::toString);
            assertFalse(later.toString().contains(Secrets.fingerprint(key).value()), later::toString);
        }
    }

    @Test
    void theNameInTheHistoryIsTheOneThatARequestWithTheKeyHas() throws Exception {
        var project = newProject();
        var made = made(project);

        var connection = contentOf(connect(project, secretOf(made)));

        assertEquals("Example agent (" + made.get("id").asString() + ")", made.get("nameInHistory").asString());
        assertEquals(made.get("nameInHistory"), connection.get("nameInHistory"));
        assertEquals(made.get("nameInHistory"), listed(project).getFirst().get("nameInHistory"));
    }

    @Test
    void aKeyWorksOnItsProjectOnlyAndNotFromItsEndOn() throws Exception {
        var project = newProject();
        var other = newProject();
        var key = secretOf(made(project));

        assertEquals(200, connect(project, key).status());
        assertEquals(401, connect(other, key).status());
        clock.set(END.minusMillis(1));
        assertEquals(200, connect(project, key).status());
        clock.set(END);
        assertEquals(401, connect(project, key).status());
        assertEquals(1, listed(project).size(), "an expired key stays in the list");
    }

    @Test
    void theEndMustBeLaterThanNow() throws Exception {
        var project = newProject();
        for (var end : List.of(NOW.toString(), NOW.plusNanos(999_999).toString(), NOW.minusMillis(1).toString(),
                "-0001-01-01T00:00:00Z")) {
            var answer = make(project, "Example agent", end);
            assertCode(422, "end-not-later", answer);
            assertEquals("end", contentOf(answer).get("field").asString());
        }
        assertEquals(List.of(), listed(project));

        assertEquals(201, make(project, "Example agent", NOW.plusMillis(1).toString()).status());
        var offset = make(project, "Example agent", "2031-06-30T12:00:00+02:00");
        assertEquals("2031-06-30T10:00:00Z", contentOf(offset).get("end").asString());
        assertEquals(201, make(project, "Example agent", "9999-12-31T23:59:59Z").status());
    }

    @Test
    void anEndThatIsNoTimeWithAnOffsetIsABadRequest() throws Exception {
        var project = newProject();
        // The last one is in the year 10000 in UTC, which no answer could say.
        for (var end : List.of("", "tomorrow", "2031-06-30", "2031-06-30T12:00:00", "+10000-01-01T00:00:00Z",
                "9999-12-31T23:59:59-01:00", "+1000000000-12-31T23:59:59Z")) {
            assertCode(400, "bad-request", make(project, "Example agent", end));
        }
        for (var content : List.of("", "{}", "null", "{\"name\":\"Example\"}", "{\"end\":\"" + END + "\"}",
                "{\"name\":null,\"end\":\"" + END + "\"}", "{\"name\":\"Example\",\"end\":null}",
                "{\"name\":\"Example\",\"end\":1900000000}")) {
            assertCode(400, "bad-request", asOwner("POST " + keys(project), content));
        }
        assertEquals(List.of(), listed(project));
    }

    @Test
    void theNameHasTheRulesOfEveryName() throws Exception {
        var project = newProject();
        record Case(String name, String code, String data) {}
        for (var one : List.of(new Case("x".repeat(101), "too-long", "\"limit\":100"),
                new Case("a\u0007", "bad-character", "\"position\":2"), new Case(" ", "blank", ""))) {
            var answer = make(project, one.name(), END.toString());

            assertCode(422, one.code(), answer);
            assertTrue(answer.content().contains("\"field\":\"name\""), answer.content());
            assertTrue(answer.content().contains(one.data()), answer.content());
        }
        assertEquals(List.of(), listed(project));

        // 100 code points are 200 char here.
        assertEquals(201, make(project, "\ud83d\ude00".repeat(100), END.toString()).status());
    }

    @Test
    void anAnswerThatTheAppCannotReadMakesNoKey() throws Exception {
        var project = newProject();
        var proven = signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW));

        assertCode(406, "not-acceptable", ask("POST " + keys(project),
                "{\"name\":\"Example\",\"end\":\"" + END + "\"}", JSON, bearer(proven), "Accept: text/plain"));

        assertEquals(List.of(), listed(project));
    }

    @Test
    void makingAKeyNeedsAFreshProof() throws Exception {
        var project = newProject();

        assertCode(403, "fresh-proof-needed", ask("POST " + keys(project),
                "{\"name\":\"Example\",\"end\":\"" + END + "\"}", JSON, bearer(signIn())));

        assertEquals(List.of(), listed(project));
    }

    @Test
    void aProjectThatIsNotThereHasNoKeys() throws Exception {
        var project = newProject();
        var leftOver = "gone-" + UUID.randomUUID();
        var old = UUID.randomUUID();
        Keys.add(access, new AgentKey(old, Secrets.fingerprint(Secrets.newKey()), new ProjectId(leftOver), "Old key",
                NOW, END, Optional.empty()));
        for (var wrong : List.of(leftOver, project.toUpperCase(), "a_b", "x".repeat(64))) {
            assertCode(404, "unknown-project", list(wrong));
            assertCode(404, "unknown-project", make(wrong, "Example", END.toString()));
            assertCode(404, "unknown-key", withdraw(wrong, old.toString()));
        }
        assertEquals(List.of(), access.keys(new ProjectId(leftOver)).stream()
                .flatMap(key -> key.withdrawnAt().stream()).toList());
    }

    @Test
    void aWithdrawnKeyIsRefusedAtOnceAndStaysInTheList() throws Exception {
        var project = newProject();
        var made = made(project);
        var id = made.get("id").asString();

        // Without a fresh proof.
        assertEquals(204, ask("DELETE " + keys(project) + "/" + id, "", bearer(signIn())).status());

        assertEquals(401, connect(project, secretOf(made)).status());
        clock.set(NOW.plusSeconds(60));
        assertEquals(204, withdraw(project, id).status());
        assertEquals(NOW.toString(), listed(project).getFirst().get("withdrawnAt").asString());
    }

    @Test
    void anIdentifierInCapitalsWithdrawsTheKey() throws Exception {
        var project = newProject();
        var made = made(project);

        assertEquals(204, withdraw(project, made.get("id").asString().toUpperCase()).status());

        assertEquals(401, connect(project, secretOf(made)).status());
    }

    @Test
    void thereIsNoOtherKeyInAProject() throws Exception {
        var project = newProject();
        var other = newProject();
        var made = made(project);
        var id = made.get("id").asString();
        for (var wrong : List.of("1-2-3-4-5", "not-a-key", UUID.randomUUID().toString())) {
            assertCode(404, "unknown-key", withdraw(project, wrong));
        }
        assertCode(404, "unknown-key", withdraw(other, id));
        assertEquals(200, connect(project, secretOf(made)).status());
        assertEquals(List.of(), listed(other));
    }

    @Test
    void theNewestKeyComesFirstAndThenByIdentifier() throws Exception {
        var project = newProject();
        for (var second : List.of(2, 1, 3, 1, 1)) {
            clock.set(NOW.plusSeconds(second));
            made(project);
        }

        var order = listed(project).stream()
                .map(key -> key.get("begin").asString() + " " + key.get("id").asString()).toList();

        var expected = order.stream().sorted((one, two) -> {
            var begin = two.substring(0, two.indexOf(' ')).compareTo(one.substring(0, one.indexOf(' ')));
            return begin != 0 ? begin : one.compareTo(two);
        }).toList();
        assertEquals(5, order.size());
        assertEquals(expected, order);
    }
}
