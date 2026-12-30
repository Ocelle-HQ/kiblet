// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SchemaRegistryConfig;
import com.networknt.schema.SpecificationVersion;
import dev.ocelle.kiblet.server.access.RealPort;
import dev.ocelle.kiblet.server.access.Secret;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * For tests of the owner's addresses: every answer to {@link #ask} must be as {@code openapi/owner.yaml} says, and so
 * must the content of each request that goes well.
 */
abstract class AgainstTheFile extends RealPort {

    protected static final String WRONG = "made-up wrong password";
    protected static final String JSON = "Content-Type: application/json";

    private static final AtomicInteger ADDRESSES = new AtomicInteger();
    private static final String NAME = "https://file.example/owner.yaml";
    static final JsonNode FILE = file();
    private static final SchemaRegistry SCHEMAS = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12,
            all -> all.schemas(Map.of(NAME, FILE.toString()))
                    .schemaRegistryConfig(SchemaRegistryConfig.builder().formatAssertionsEnabled(true).build()));
    /** The other keys of a path, such as {@code parameters}, are no operations. */
    private static final Set<String> METHODS =
            Set.of("get", "put", "post", "delete", "options", "head", "patch", "trace");
    /** The file says once for all operations that these can come. */
    private static final Map<Integer, String> FOR_EVERY_OPERATION = Map.of(404, "not-found",
            405, "method-not-allowed", 406, "not-acceptable", 415, "unsupported-content");

    private static JsonNode file() {
        try {
            var file = JsonMapper.shared().valueToTree(new Yaml().<Object>load(
                    Files.readString(Path.of("../openapi/owner.yaml"))));
            close(file);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** An app must accept fields that it does not know, but Kiblet sends none that the file does not name. */
    private static void close(JsonNode node) {
        if (node instanceof ObjectNode schema && schema.has("type") && schema.path("properties").isObject()) {
            schema.put("additionalProperties", false);
        }
        node.forEach(AgainstTheFile::close);
    }

    /** Where each operation stands in the file, by method and address as {@code DELETE /owner/sign-ins/{signIn}}. */
    static Map<String, String> operations() {
        var all = new TreeMap<String, String>();
        FILE.get("paths").properties().forEach(path -> path.getValue().properties().stream()
                .filter(operation -> METHODS.contains(operation.getKey()))
                .forEach(operation -> all.put(operation.getKey().toUpperCase() + " " + path.getKey(),
                        "/paths/" + escaped(path.getKey()) + "/" + operation.getKey())));
        return all;
    }

    /** Whether an app gets something to read when it goes well. False for what is not in the file. */
    static boolean hasAnswer(String request) {
        return operations().containsKey(request) && FILE.at(operations().get(request) + "/responses").properties()
                .stream().anyMatch(status -> status.getKey().startsWith("2") && status.getValue().has("content"));
    }

    private static String escaped(String name) {
        return name.replace("~", "~0").replace("/", "~1");
    }

    protected Received ask(String request, String content, String... headers) throws IOException {
        var answer = sendWith(content, request, headers);
        check(request, answer);
        if (answer.status() / 100 == 2) {
            checkContent(request, content);
        }
        return answer;
    }

    /** The server takes it, so an app that follows the file must be able to send it. */
    static void checkContent(String request, String content) {
        var body = placeOf(request) + "/requestBody";
        var schema = body + "/content/application~1json/schema";
        var leftOut = content.isEmpty() && !FILE.at(body + "/required").asBoolean(false);
        if (!FILE.at(schema).isMissingNode() && !leftOut) {
            assertFits(schema, content, request + " " + content);
        }
    }

    private static String placeOf(String request) {
        var address = request.replaceFirst("\\?.*", "");
        return operations().entrySet().stream()
                .filter(known -> address.matches(known.getKey().replaceAll("\\{\\w+}", "[^/]+")))
                .findFirst().orElseThrow(() -> new AssertionError(request + " is not in the file")).getValue();
    }

    static void check(String request, Received answer) {
        var operation = placeOf(request);
        var said = request + " " + answer;
        var place = operation + "/responses/" + answer.status();
        if (FILE.at(place).isMissingNode() && FOR_EVERY_OPERATION.containsKey(answer.status())) {
            assertEquals("application/problem+json", answer.header("Content-Type"), said);
            assertFits("/components/schemas/Problem", answer.content(), said);
            assertCodeIn(List.of(FOR_EVERY_OPERATION.get(answer.status())), answer);
            return;
        }
        if (FILE.at(place).has("$ref")) {
            place = FILE.at(place).get("$ref").asString().substring(1);
        }
        var response = FILE.at(place);
        assertFalse(response.isMissingNode(), () -> "this status is not in the file: " + said);
        response.path("headers").propertyNames().forEach(name -> assertNotNull(answer.header(name), said));
        if (response.has("content")) {
            var type = answer.header("Content-Type");
            assertNotNull(type, said);
            assertFalse(response.get("content").path(type).isMissingNode(), said);
            assertFits(place + "/content/" + escaped(type) + "/schema", answer.content(), said);
            if (answer.status() >= 400) {
                assertCodeIn(codes(response.get("content").get(type)), answer);
            }
        } else {
            assertEquals("", answer.content(), said);
        }
    }

    /** Every code of an answer has an example. */
    private static List<String> codes(JsonNode answer) {
        return Stream.concat(Stream.of(answer.path("example")),
                answer.path("examples").valueStream().map(example -> example.path("value")))
                .filter(example -> example.has("code")).map(example -> example.get("code").asString()).toList();
    }

    private static void assertCodeIn(List<String> codes, Received answer) {
        var content = contentOf(answer);
        assertTrue(codes.contains(content.get("code").asString()), () -> codes + " " + answer);
        assertEquals(answer.status(), content.get("status").asInt(), answer::toString);
    }

    private static void assertFits(String schema, String json, String said) {
        assertEquals(List.of(), SCHEMAS.getSchema(SchemaLocation.of(NAME + "#" + schema))
                .validate(json, InputFormat.JSON), said);
    }

    /**
     * For a server that names 127.0.0.1 as its proxy.
     *
     * @param from the address of the visitor
     * @param earlier null for an app that never signed in
     */
    protected Received askToSignIn(String from, String password, String earlier) throws IOException {
        var content = new HashMap<>(Map.of("password", password, "app", "Test app"));
        if (earlier != null) {
            content.put("earlier", earlier);
        }
        return ask("POST /owner/sign-ins", JsonMapper.shared().writeValueAsString(content), JSON,
                "X-Forwarded-For: " + from);
    }

    /**
     * For a place that more than one test uses: sets its count back. On the day before, no wait of another test has
     * begun yet, so the password is checked in any case.
     */
    protected void forgetWrongOnes(String from) throws IOException {
        clock.set(NOW.minus(Duration.ofDays(1)));
        assertEquals(201, askToSignIn(from, PASSWORD, null).status());
        clock.set(NOW);
    }

    protected Received prove(Secret signIn, String password) throws IOException {
        return ask("POST /owner/proof", "{\"password\":\"" + password + "\"}", JSON, bearer(signIn));
    }

    protected static void assertCode(int status, String code, Received answer) {
        assertEquals(status + " " + code, answer.status() + " " + codeOf(answer));
    }

    protected static JsonNode contentOf(Received answer) {
        return JsonMapper.shared().readTree(answer.content());
    }

    /** No other test has it, because the server keeps the counts of wrong passwords. */
    protected static String newAddress() {
        var number = ADDRESSES.incrementAndGet();
        return "198.18." + number / 256 + "." + number % 256;
    }
}
