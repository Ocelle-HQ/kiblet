// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * An app written from {@code openapi/owner.yaml} alone: methods, paths, the header for the sign-in and the names of
 * the fields are read from the file. Only the agents' address at the end is not part of it.
 */
@TestPropertySource(properties = "made-up.server=projects")
class OwnerClientTest extends AgainstTheFile {

    private JsonNode followed(JsonNode node) {
        return node.has("$ref") ? FILE.at(node.get("$ref").asString().substring(1)) : node;
    }

    /**
     * Sends what the operation requires, and gives the fields of its answer.
     *
     * @param values by the name of the field or of the part of the path
     */
    private Map<String, JsonNode> call(String operationId, Map<String, ?> values, String signIn) throws IOException {
        for (var path : FILE.get("paths").properties()) {
            for (var method : path.getValue().properties()) {
                var operation = method.getValue();
                if (operationId.equals(operation.path("operationId").asString(""))) {
                    return call(method.getKey().toUpperCase(), path.getKey(), operation, values, signIn);
                }
            }
        }
        throw new AssertionError("not in the file: " + operationId);
    }

    private Map<String, JsonNode> call(String method, String path, JsonNode operation, Map<String, ?> values,
            String signIn) throws IOException {
        for (var value : values.entrySet()) {
            path = path.replace("{" + value.getKey() + "}", String.valueOf(value.getValue()));
        }
        var content = new LinkedHashMap<String, Object>();
        for (var name : operation.at("/requestBody/content/application~1json/schema/required")) {
            var value = values.get(name.asString());
            assertNotNull(value, "the client has no value for " + name);
            content.put(name.asString(), value);
        }
        var headers = new ArrayList<>(List.of(JSON));
        var security = operation.has("security") ? operation.get("security") : FILE.get("security");
        for (var needed : security) {
            var scheme = FILE.at("/components/securitySchemes/" + needed.propertyNames().iterator().next());
            assertEquals("http bearer", scheme.get("type").asString() + " " + scheme.get("scheme").asString());
            headers.add("Authorization: Bearer " + signIn);
        }

        var answer = ask(method + " " + path,
                content.isEmpty() ? "" : JsonMapper.shared().writeValueAsString(content),
                headers.toArray(String[]::new));

        var success = operation.get("responses").properties().stream()
                .filter(status -> status.getKey().startsWith("2")).findFirst().orElseThrow();
        assertEquals(success.getKey(), String.valueOf(answer.status()), answer.content());
        var schema = followed(followed(success.getValue()).at("/content/application~1json/schema"));
        var fields = new LinkedHashMap<String, JsonNode>();
        for (var name : schema.path("required")) {
            var field = contentOf(answer).get(name.asString());
            assertNotNull(field, name.asString());
            fields.put(name.asString(), field);
        }
        return fields;
    }

    @Test
    void itSignsInProvesTheOwnerAndMakesAKeyThatGetsIn() throws Exception {
        var project = "c-" + UUID.randomUUID();

        var signIn = call("signIn", Map.of("password", PASSWORD, "app", "Example app"), null)
                .get("signIn").asString();
        call("proveOwner", Map.of("password", PASSWORD), signIn);
        call("makeProject", Map.of("id", project, "name", "Example", "kinds", List.of("code")), signIn);
        var key = call("makeKey", Map.of("project", project, "name", "Example agent",
                "end", NOW.plus(Duration.ofDays(1)).toString()), signIn).get("key").asString();

        var connection = send("GET /agents/" + project, "Authorization: Bearer " + key);
        assertEquals(200, connection.status(), connection.content());
        assertTrue(connection.content().contains(project), connection.content());
    }
}
