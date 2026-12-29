// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import dev.ocelle.kiblet.server.access.Secret;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

/**
 * The real addresses behind the proof, with sign-ins and proofs that were given to the server only. No project here
 * has the identifier of an address of the tests.
 */
@TestPropertySource(properties = "made-up.server=projects")
class FreshProofAtRealAddressesTest extends AgainstTheFile {

    /** What each of these addresses is sent. One that is new in the file needs a line here. */
    private static final Map<String, String> CONTENT = Map.of(
            "DELETE /owner/projects/{project}/public", "",
            "POST /owner/projects/{project}/keys", "{\"name\":\"Example\",\"end\":\"2031-01-01T00:00:00Z\"}");

    private Secret signedIn() throws IOException {
        var answer = ask("POST /owner/sign-ins",
                "{\"password\":\"" + PASSWORD + "\",\"app\":\"Test app\"}", JSON);
        assertEquals(201, answer.status(), answer.content());
        return new Secret(contentOf(answer).get("signIn").asString());
    }

    /** A public project with a key, made through the addresses. */
    private String publicProject() throws IOException {
        var id = "f-" + UUID.randomUUID();
        var signIn = signedIn();
        assertEquals(201, ask("POST /owner/projects",
                "{\"id\":\"" + id + "\",\"name\":\"Example\",\"kinds\":[]}", JSON, bearer(signIn)).status());
        assertEquals(204, ask("PUT /owner/projects/" + id + "/public", "", bearer(signIn)).status());
        return id;
    }

    /** Everything that one of these addresses could have changed. */
    private String state(String project, Secret signIn) throws IOException {
        return ask("GET /owner/projects", "", bearer(signIn)).content()
                + ask("GET /owner/projects/" + project + "/keys", "", bearer(signIn)).content();
    }

    @Test
    void theyWorkOnlyWithAProofThatWasGiven() throws Exception {
        var needProof = operations().entrySet().stream()
                .filter(operation -> FILE.at(operation.getValue()).path("x-fresh-proof").asBoolean(false))
                .map(Map.Entry::getKey).toList();
        assertFalse(needProof.isEmpty());
        for (var address : needProof) {
            var content = CONTENT.get(address);
            assertNotNull(content, address);
            var project = publicProject();
            var request = address.replace("{project}", project);
            var signIn = signedIn();
            var before = state(project, signIn);

            assertCode(403, "fresh-proof-needed", ask(request, content, JSON, bearer(signIn)));
            assertEquals(before, state(project, signIn), address);

            assertEquals(200, prove(signIn, PASSWORD).status());
            assertEquals(2, ask(request, content, JSON, bearer(signIn)).status() / 100, address);
            assertNotEquals(before, state(project, signIn), address);
        }
    }

    @Test
    void noOtherAddressAsksForOne() throws Exception {
        var project = publicProject();
        var asked = 0;
        for (var operation : operations().entrySet()) {
            var address = operation.getKey();
            var said = FILE.at(operation.getValue());
            var needsNoSignIn = said.has("security") && said.get("security").isEmpty();
            if (needsNoSignIn || "POST /owner/proof".equals(address)
                    || said.path("x-fresh-proof").asBoolean(false)) {
                continue;
            }
            var request = address.replace("{project}", project).replaceAll("\\{\\w+}", UUID.randomUUID().toString());

            var answer = ask(request, "", bearer(signedIn()));

            assertNotEquals(401, answer.status(), address);
            assertNotEquals("fresh-proof-needed", codeOf(answer), address);
            asked++;
        }
        assertEquals(operations().size() - CONTENT.size() - 2, asked);
    }
}
