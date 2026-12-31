// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.GivenRule;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * What Kiblet relies on in the charter service. It runs against {@link StandIn} with the other tests, and against a
 * released service with {@code ./gradlew charterTest}. Each test uses a new project, so that it can run again.
 */
abstract class CharterServiceContract {

    private static final HttpClient HTTP = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY)
            .version(HttpClient.Version.HTTP_1_1).build();
    private static final JsonMapper JSON = JsonMapper.shared();
    private static final int ENOUGH = 600;

    private final ProjectId project = new ProjectId("zz-test-" + UUID.randomUUID().toString().substring(0, 8));
    private final String name = PackContent.name(project);
    private final String pack = "/api/v1/packs/" + name;
    private final String activation = "/api/v1/activations/" + name;
    private final String document = "{\"schemaVersion\":2,\"packs\":[{\"packId\":\"" + name + "\"}]}";
    private final ProjectId neighbour = new ProjectId(project.value() + "-b");
    private final String other = PackContent.name(neighbour);

    record Got(int status, JsonNode body, Optional<String> tag, Optional<String> location) {

        String text(String field) {
            return body.path(field).stringValue("");
        }
    }

    abstract URI address();

    abstract String token();

    @AfterEach
    void removeWhatWasMade() throws Exception {
        for (var one : List.of(other, name)) {
            ask("DELETE", "/api/v1/activations/" + one, "", "If-Match", "*");
            ask("DELETE", "/api/v1/packs/" + one, "", "If-Match", "*");
        }
    }

    private Got ask(String method, String path, String body, String... headers) throws Exception {
        return ask(address(), token(), method, path, body.getBytes(), "application/json", headers);
    }

    static Got ask(URI address, String token, String method, String path, byte[] body, String type,
            String... headers) throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(URI.create(address + path))
                .method(method, body.length == 0 ? BodyPublishers.noBody() : BodyPublishers.ofByteArray(body))
                .headers("Authorization", "Bearer " + token, "Content-Type", type);
        if (headers.length > 0) {
            request.headers(headers);
        }
        var answer = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
        return new Got(answer.statusCode(), JSON.readTree(answer.body()), answer.headers().firstValue("ETag"),
                answer.headers().firstValue("Location"));
    }

    // Packs of Kiblet

    private static GivenRule rule(int id, String text) {
        return new GivenRule(new RuleId(new UUID(1, id)), new VersionId(new UUID(2, id)), 1,
                new Content(text, "Because.", Priority.P0, new Reach.AllProjects(), Set.of(), Set.of(), List.of()));
    }

    private static PackContent content(ProjectId project, String number, String... texts) {
        return PackContent.of(project, Set.of(), IntStream.range(0, texts.length)
                .mapToObj(id -> rule(id, texts[id])).toList(), number).orElseThrow();
    }

    private Got send(PackContent content, String... condition) throws Exception {
        return ask(address(), token(), "PUT", "/api/v1/packs/" + content.name(),
                PackArchive.of(content.name(), content.files()),
                "application/gzip", condition);
    }

    /** The end of an upload, as {@code problem} has it: 200 if it succeeded. */
    private int end(Got accepted) throws Exception {
        return ended(accepted).path("problem").path("status").intValue(200);
    }

    private JsonNode ended(Got accepted) throws Exception {
        if (accepted.status() != 202) {
            return JSON.createObjectNode().set("problem", accepted.body());
        }
        var location = accepted.location().orElseThrow();
        var id = location.substring(location.lastIndexOf('/') + 1);
        assertTrue(id.matches("[0-9A-HJKMNP-TV-Z]{26}"), id);
        for (var asked = 0; asked < ENOUGH; asked++) {
            var now = ask("GET", "/api/v1/pack-registrations/" + id, "");
            assertEquals(200, now.status());
            if (List.of("succeeded", "refused").contains(now.text("state"))) {
                return now.body();
            }
            assertTrue(List.of("pending", "running").contains(now.text("state")), now::toString);
            Thread.sleep(50);
        }
        throw new AssertionError("no end");
    }

    private void stored(PackContent content, String... condition) throws Exception {
        assertEquals(200, end(send(content, condition)));
    }

    private String[] same(Got read) {
        return new String[] {"If-Match", '"' + read.text("revision") + '"'};
    }

    private String refusedWith(Got accepted) throws Exception {
        var problem = ended(accepted).path("problem");
        return problem.path("status").intValue(0) + " " + problem.path("code").stringValue("no code");
    }

    // What there is

    @Test
    void itTellsItsVersion() throws Exception {
        var info = ask("GET", "/api/v1/info", "");
        assertEquals(200, info.status());
        assertTrue(info.text("serviceVersion").matches("0\\.[23]\\.\\d+"), info::toString);
    }

    @Test
    void anotherTokenIsRefused() throws Exception {
        assertEquals(401, ask("GET", "/api/v1/info", "", "Authorization", "Bearer x").status());
    }

    @Test
    void whatIsMissingIs404() throws Exception {
        assertEquals(404, ask("GET", pack, "").status());
        assertEquals(404, ask("GET", activation, "").status());
        var forgotten = ask("GET", "/api/v1/pack-registrations/01M4P01D5TWB5FKZGNNQG3943Z", "");
        assertEquals("404 registration_not_found", forgotten.status() + " " + forgotten.text("code"));
    }

    @Test
    void aPackIsStoredAsItWasSent() throws Exception {
        var content = content(project, "1.5", "One.");
        stored(content, "If-None-Match", "*");

        var read = ask("GET", pack, "");
        assertEquals(200, read.status());
        assertEquals(List.of(name, PackContent.packId(project), content.version(), "registered"),
                Stream.of("packId", "descriptorPackId", "version", "registrationState").map(read::text).toList());
        assertEquals(Optional.of('"' + read.text("revision") + '"'), read.tag());
    }

    @Test
    void aPackWithoutRulesIsAccepted() throws Exception {
        stored(content(project, "1.5"), "If-None-Match", "*");
        assertEquals("registered", ask("GET", pack, "").text("registrationState"));
    }

    // Conditions

    @Test
    void aPackIsMadeOnlyIfThereIsNoneAndReplacedOnlyIfItIsTheOneThatWasRead() throws Exception {
        stored(content(project, "1.5", "One."), "If-None-Match", "*");
        var first = ask("GET", pack, "");

        assertEquals(412, end(send(content(project, "1.6", "Two."), "If-None-Match", "*")));
        stored(content(project, "1.6", "Two."), same(first));
        assertEquals("412 no code", refusedWith(send(content(project, "1.7", "Three."), same(first))));
        assertEquals(content(project, "1.6", "Two.").version(), ask("GET", pack, "").text("version"));

        remove();
        assertEquals(412, end(send(content(project, "1.8", "Four."), same(first))));
    }

    /** At once or as the end of the upload. */
    @Test
    void ofTwoUploadsOverTheSamePackOneWins() throws Exception {
        stored(content(project, "1.5", "One."), "If-None-Match", "*");
        var read = ask("GET", pack, "");

        var one = send(content(project, "1.6", "Two."), same(read));
        var second = send(content(project, "1.7", "Three."), same(read));

        assertEquals(List.of(200, 412), Stream.of(end(one), end(second)).sorted().toList());
    }

    private void remove() throws Exception {
        assertEquals(204, ask("DELETE", pack, "", "If-Match", "*").status());
    }

    // Versions

    @Test
    void aVersionHasToBeHigherAndANumberIsUsedOnce() throws Exception {
        stored(content(project, "1.50", "One."));
        assertEquals("409 pack_version_conflict", refusedWith(send(content(project, "1.50", "Two."))));
        assertEquals("409 pack_version_conflict", refusedWith(send(content(project, "1.49", "Two."))));
        stored(content(project, "1.51", "Two."));

        remove();
        assertEquals("409 pack_version_conflict", refusedWith(send(content(project, "1.50", "Three."))));
        stored(content(project, "1.40", "Three."));
    }

    @Test
    void theNextNumberIsHigherThanAnyThatAPersonGave() throws Exception {
        for (var given : List.of("2.5rc1.dev3", "9999!1.0", "9".repeat(60) + "!1.0")) {
            stored(content(project, given, given));
            var version = ask("GET", pack, "").text("version");
            assertEquals(content(project, given, given).version(), version);
            stored(content(project, PackVersion.next(version, 7).orElseThrow(), "Back."));
        }
    }

    // What stands in the way

    @Test
    void onlyItsOwnPackCanBeReplacedAndOnlyOnePackHasAnIdentifier() throws Exception {
        stored(content(project, "1.5", "One."));

        assertEquals("422 validation_failed", refusedWith(send(of(content(project, "1.6"), "pack_id",
                PackContent.packId(neighbour)))));
        assertEquals("409 registration_conflict", refusedWith(send(of(content(neighbour, "1.6"), "pack_id",
                PackContent.packId(project)))));
    }

    @Test
    void anotherPackCanHoldTheVersion() throws Exception {
        stored(content(project, "1.5", "One."));
        var needed = JSON.createObjectNode().put("pack_id", PackContent.packId(project)).put("range", "==1.5");
        stored(of(content(neighbour, "1.5"), "depends_on", JSON.createArrayNode().add(needed)));
        assertEquals(201, ask("PUT", "/api/v1/activations/" + other, document.replace(name, other)).status());

        assertEquals("422 pack_dependency_out_of_range", refusedWith(send(content(project, "1.6", "Two."))));
        assertEquals("1.5", PackVersion.numberOf(ask("GET", pack, "").text("version")));
    }

    private static PackContent of(PackContent content, String field, Object value) {
        var files = new TreeMap<>(content.files());
        var descriptor = (ObjectNode) JSON.readTree(files.get("pack.yaml"));
        descriptor.set(field, JSON.valueToTree(value));
        files.put("pack.yaml", JSON.writeValueAsBytes(descriptor));
        return new PackContent(content.name(), content.version(), files);
    }

    /** Kiblet counts only the content of the files, so the service can refuse a little less. */
    @Test
    void tooMuchIsToldAsAViolation() throws Exception {
        var files = new TreeMap<>(content(project, "1.5").files());
        for (var id = 0; id < 33; id++) {
            files.put("directives/RULE-" + id + ".directive.yaml", JSON.writeValueAsBytes(Map.of("schema_version",
                    "1.0", "id", "RULE-" + id, "title", "Long", "intent", "x".repeat(1024 * 1024))));
        }

        assertEquals("expanded_too_large", ended(send(new PackContent(name, "1.5", files))).path("problem")
                .path("violations").path(0).path("code").stringValue(""));
    }

    // Changed by hand

    @Test
    void anEditedPackIsCalledModifiedAndCanBePutBack() throws Exception {
        stored(content(project, "1.5", "One."));
        assertEquals(201, ask("PUT", pack + "/artifacts/directive/RULE-Z", "{\"schemaVersion\":\"1.0\","
                + "\"title\":\"By hand\",\"intent\":\"By hand.\",\"enforcement\":\"required\"}").status());
        var edited = ask("GET", pack, "");
        assertEquals("modified", edited.text("registrationState"));
        assertEquals(content(project, "1.5", "One.").version(), edited.text("version"));

        stored(content(project, "1.6", "One."), same(edited));
        assertEquals("registered", ask("GET", pack, "").text("registrationState"));
    }

    // Activations

    @Test
    void anActivationIsReadAsItWasWritten() throws Exception {
        assertEquals(422, ask("PUT", activation, document, "If-None-Match", "*").status());
        stored(content(project, "1.5", "One."));

        assertEquals(201, ask("PUT", activation, document, "If-None-Match", "*").status());
        assertEquals(412, ask("PUT", activation, document, "If-None-Match", "*").status());

        var read = ask("GET", activation, "");
        assertEquals(name, read.text("activationId"));
        assertEquals(JSON.readTree(document), read.body().get("config"));
        assertEquals(409, ask("DELETE", pack, "", "If-Match", "*").status());
    }

    /** So Kiblet names the revision of the body, never the tag. */
    @Test
    void theRevisionOfAnActivationStaysWhenThePackChangesAndItsTagDoesNot() throws Exception {
        stored(content(project, "1.5", "One."));
        ask("PUT", activation, document);
        var before = ask("GET", activation, "");
        stored(content(project, "1.6", "Two."));

        assertNotEquals(before.tag(), ask("GET", activation, "").tag());
        assertEquals(412, ask("PUT", activation, document, "If-Match", before.tag().orElseThrow()).status());
        assertEquals(200, ask("PUT", activation, document, same(before)).status());
    }
}
