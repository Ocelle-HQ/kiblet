// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.InstantSource;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * What an agent can do, against a list that a person has reviewed. A change of a tool needs a change of
 * {@code agents/tools.json}, and so a look at whether an agent can now do something that only a person may.
 */
class ToolListTest {

    private static final JsonMapper JSON = new JsonMapper();

    private static JsonNode result(String method) {
        var request = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + method + "\",\"params\":{\"protocolVersion\":"
                + "\"2025-11-25\",\"capabilities\":{},\"clientInfo\":{\"name\":\"a\",\"version\":\"1\"}}}";
        var desk = new Kiblet(new MemoryStore(), () -> Instant.EPOCH, UUID::randomUUID)
                .forProject(new ProjectId("test"), new Identity("agent", Identity.Kind.AGENT));
        var content = ByteBuffer.wrap(request.getBytes(StandardCharsets.UTF_8));
        var answer = new McpAddress(InstantSource.system())
                .message("test", new LongText(new AtomicReference<>(content)), desk);
        return JSON.readTree(answer.getBody()).get("result");
    }

    @Test
    void theToolsAreThoseOfTheReviewedList() throws IOException {
        try (var reviewed = ToolListTest.class.getResourceAsStream("/agents/tools.json")) {
            var pretty = JSON.writerWithDefaultPrettyPrinter();
            assertEquals(pretty.writeValueAsString(JSON.readTree(reviewed)),
                    pretty.writeValueAsString(result("tools/list").get("tools")));
        }
    }

    /** A token is about four characters. Every client pays for this in every session. */
    @Test
    void theToolsAndTheTextAtConnectingAreShort() {
        var characters = result("tools/list").toString().length()
                + result("initialize").get("instructions").stringValue().length();

        assertTrue(characters <= 4 * 2_200, "it has " + characters + " characters");
    }
}
