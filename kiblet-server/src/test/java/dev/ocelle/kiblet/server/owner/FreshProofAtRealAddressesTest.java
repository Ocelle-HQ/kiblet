// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.server.access.Secret;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * The real addresses behind the proof, with sign-ins and proofs that were given to the server only. No project here
 * has the identifier of an address of the tests.
 */
@ServerWithProjects
class FreshProofAtRealAddressesTest extends AgainstTheFile {

    private static final Duration TEN_MINUTES = Duration.ofMinutes(10);

    /** What each of these addresses is sent. One that is new in the file needs a line here. */
    private static final Map<String, String> CONTENT = Map.of(
            "DELETE /owner/projects/{project}/public", "",
            "POST /owner/projects/{project}/keys", "{\"name\":\"Example\",\"end\":\"2031-01-01T00:00:00Z\"}",
            "PUT /owner/versions/{version}", "{\"rule\":null,\"inForce\":null,\"text\":\"Example\","
                    + "\"reason\":\"Example\",\"priority\":\"P2\",\"kinds\":[],\"paths\":[],\"source\":null,"
                    + "\"links\":[],\"project\":\"{project}\",\"shownPublic\":true}",
            "PUT /owner/versions/{version}/approval", "{\"shownPublic\":true}",
            "PUT /owner/versions/{version}/public-approval", "",
            "PUT /owner/questions/{question}/accepted", "{\"seen\":\"{seen}\"}",
            "PUT /owner/exceptions/{exception}/approval", "");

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
    private String state(Prepared prepared, Secret signIn) throws IOException {
        var project = prepared.project();
        var all = new StringBuilder();
        for (var list : List.of("projects", "projects/" + project + "/keys", "proposals?project=" + project,
                "rules?project=" + project,
                "exceptions?project=" + project)) {
            var answer = ask("GET /owner/" + list, "", bearer(signIn));
            assertEquals(200, answer.status(), answer.content());
            all.append(answer.content());
        }
        if (prepared.question() != null) {
            // It is there until it is answered.
            all.append(ask("GET /owner/questions/" + prepared.question(), "", bearer(signIn)).content());
        }
        return all.toString();
    }

    /** @param question null if the address is not about one */
    private record Prepared(String project, String request, String content, String question) {}

    /** A request that needs only a proof to succeed. */
    private Prepared prepared(String address) throws Exception {
        var project = publicProject();
        if (address.contains("/questions/")) {
            var question = WithRecords.newQuestion(kiblet);
            var id = question.id().value().toString();
            return new Prepared(project, address.replace("{question}", id),
                    CONTENT.get(address).replace("{seen}", question.entry().value().toString()), id);
        }
        if (address.contains("/exceptions/")) {
            var id = new ProjectId(project);
            var rule = kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON))
                    .proposeRule(content(id));
            kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON)).yes(rule.version(), true);
            var asked = (AskAnswer.Waits) kiblet.forProject(id, new Identity("Example agent", Identity.Kind.AGENT))
                    .askException(rule.version(), new Case("Example", "Example"), "Example",
                            new RequestTexts("Example", "Example", Optional.empty()), _ -> {});
            return new Prepared(project, address.replace("{exception}", asked.id().value().toString()),
                    CONTENT.get(address), null);
        }
        var version = UUID.randomUUID().toString();
        if (address.endsWith("approval")) {
            var id = new ProjectId(project);
            var proposal = kiblet.forProject(id, new Identity("Example agent", Identity.Kind.AGENT))
                    .proposeRule(content(id)).version();
            version = proposal.value().toString();
            if (address.endsWith("/public-approval")) {
                kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON)).yes(proposal);
            }
        }
        return new Prepared(project, address.replace("{project}", project).replace("{version}", version),
                CONTENT.get(address).replace("{project}", project), null);
    }

    private static Content content(ProjectId project) {
        return new Content("Example", "Example", Priority.P2, new Reach.OneProject(project), Set.of(), Set.of(),
                List.of());
    }

    private Received send(Prepared prepared, Secret signIn) throws IOException {
        return ask(prepared.request(), prepared.content(), JSON, bearer(signIn));
    }

    @Test
    void theyWorkOnlyWithAProofThatWasGiven() throws Exception {
        var needProof = operations().entrySet().stream()
                .filter(operation -> FILE.at(operation.getValue()).path("x-fresh-proof").asBoolean(false))
                .map(Map.Entry::getKey).toList();
        assertFalse(needProof.isEmpty());
        for (var address : needProof) {
            assertNotNull(CONTENT.get(address), address);
            clock.set(NOW);
            var prepared = prepared(address);
            var second = prepared(address);
            var signIn = signedIn();
            var before = state(prepared, signIn);

            assertCode(403, "fresh-proof-needed", send(prepared, signIn));
            assertEquals(before, state(prepared, signIn), address);

            assertEquals(200, prove(signIn, PASSWORD).status());
            clock.set(NOW.plus(TEN_MINUTES));
            assertCode(403, "fresh-proof-needed", send(prepared, signIn));
            assertEquals(before, state(prepared, signIn), address);

            assertEquals(200, prove(signIn, PASSWORD).status());
            assertEquals(2, send(prepared, signIn).status() / 100, address);
            assertNotEquals(before, state(prepared, signIn), address);
            // One proof is for everything in its ten minutes.
            assertEquals(2, send(second, signIn).status() / 100, address);
        }
    }

    @Test
    void aYesThatWaitsForTheStoreCountsOnlyIfItsProofStillDoes() throws Exception {
        for (var address : List.of("PUT /owner/versions/{version}", "PUT /owner/versions/{version}/approval",
                "PUT /owner/versions/{version}/public-approval", "PUT /owner/questions/{question}/accepted",
                "PUT /owner/exceptions/{exception}/approval")) {
            clock.set(NOW);
            var prepared = prepared(address);
            var signIn = signedIn();
            assertEquals(200, prove(signIn, PASSWORD).status());
            var before = state(prepared, signIn);

            assertCode(403, "fresh-proof-needed", whileTheStoreIsHeld(prepared.request(), prepared.content(), signIn,
                    () -> clock.set(NOW.plus(TEN_MINUTES))));
            assertEquals(before, state(prepared, signIn), address);

            assertEquals(200, prove(signIn, PASSWORD).status());
            assertEquals(address.contains("/questions/") ? 204 : 200, send(prepared, signIn).status(), address);
            assertNotEquals(before, state(prepared, signIn), address);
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
