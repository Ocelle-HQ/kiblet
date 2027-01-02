// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.problem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Reason.Field;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.RealPort;
import java.io.EOFException;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.catalina.connector.ClientAbortException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ApplicationContext;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.web.context.request.async.AsyncRequestNotUsableException;
import org.springframework.web.servlet.handler.SimpleUrlHandlerMapping;

@ExtendWith(OutputCaptureExtension.class)
class ProblemsTest extends RealPort {

    private static final String JSON = "Content-Type: application/json";
    private static final Identity OWNER = new Identity("Test Owner", Identity.Kind.PERSON);

    @Autowired
    private ApplicationContext context;

    private static Map<String, Object> content(String title, int status, String code, Map<String, Object> data) {
        var content = new LinkedHashMap<String, Object>(
                Map.of("type", "about:blank", "title", title, "status", status, "code", code));
        content.putAll(data);
        return content;
    }

    /** A new kind of reason makes this red until somebody has decided what its answer is. */
    @Test
    void everyReasonOfTheCoreHasItsAnswer() {
        var version = new VersionId(new UUID(0, 1));
        // Map.of takes no null.
        var withoutNewest = new HashMap<String, Object>();
        withoutNewest.put("newest", null);
        withoutNewest.put("answer", Map.of("approved", false, "by", "Test Owner", "at", NOW));
        var expected = new LinkedHashMap<Reason, List<Object>>();
        expected.put(new Reason.BadCharacter(Field.PROJECT_NAME, 3, 7),
                List.of(422, "bad-character", Map.of("field", "name", "position", 3)));
        expected.put(new Reason.TooLong(Field.IDENTITY_NAME, 100),
                List.of(422, "too-long", Map.of("field", "name", "limit", 100)));
        expected.put(new Reason.TooMany(Field.KINDS, 50),
                List.of(422, "too-many", Map.of("field", "kinds", "limit", 50)));
        expected.put(new Reason.Blank(Field.TEXT), List.of(422, "blank", Map.of("field", "text")));
        expected.put(new Reason.BadPath("made-up"), List.of(422, "bad-path", Map.of()));
        expected.put(new Reason.ProposalTooLong(40_000), List.of(422, "proposal-too-long", Map.of("limit", 40_000)));
        // Only a project is refused for this, never the owner.
        expected.put(new Reason.TooMuchNotApproved(5_000_000), List.of(422, "too-much-not-approved", Map.of()));
        expected.put(new Reason.NotAPerson(), List.of(422, "not-a-person", Map.of()));
        expected.put(new Reason.UnknownProject(new ProjectId("made-up")), List.of(404, "unknown-project", Map.of()));
        expected.put(new Reason.ProjectExists(new ProjectId("made-up")), List.of(409, "project-exists", Map.of()));
        expected.put(new Reason.UnknownKinds(Set.of(new WorkKind("made-up"), new WorkKind("code"))),
                List.of(422, "unknown-kinds", Map.of("kinds", List.of("code", "made-up"))));
        expected.put(new Reason.UnknownRule(new RuleId(new UUID(0, 1))), List.of(404, "unknown-rule", Map.of()));
        expected.put(new Reason.UnknownVersion(version), List.of(404, "unknown-version", Map.of()));
        expected.put(new Reason.ReachNotAllowed(), List.of(422, "reach-not-allowed", Map.of()));
        expected.put(new Reason.NewVersionsFromOwner(), List.of(422, "new-versions-from-owner", Map.of()));
        // Only a project is refused for this, never the owner.
        expected.put(new Reason.TooManyVersions(), List.of(422, "too-many-versions", Map.of()));
        expected.put(new Reason.Unchanged(), List.of(422, "unchanged", Map.of()));
        expected.put(new Reason.OwnRule(), List.of(422, "own-rule", Map.of()));
        expected.put(new Reason.NotInForce(version), List.of(409, "not-in-force", Map.of("version", version.value())));
        expected.put(new Reason.ReachNotCovered(version),
                List.of(422, "reach-not-covered", Map.of("version", version.value())));
        expected.put(new Reason.NotTheVersionInForce(Optional.empty()),
                List.of(409, "not-the-version-in-force", Collections.singletonMap("inForce", null)));
        expected.put(new Reason.NotTheVersionInForce(Optional.of(version)),
                List.of(409, "not-the-version-in-force", Map.of("inForce", version.value())));
        expected.put(new Reason.AlreadyAnswered(new Answer(false, OWNER, NOW), Optional.empty()),
                List.of(409, "already-answered", withoutNewest));
        expected.put(new Reason.AlreadyAnswered(new Answer(true, OWNER, NOW), Optional.of(version)),
                List.of(409, "already-answered", Map.of("newest", version.value(),
                        "answer", Map.of("approved", true, "by", "Test Owner", "at", NOW))));
        expected.put(new Reason.NotNewest(version), List.of(409, "not-newest", Map.of("newest", version.value())));
        expected.put(new Reason.RuleWithdrawn(), List.of(409, "rule-withdrawn", Map.of()));
        expected.put(new Reason.RuleReplaced(), List.of(409, "rule-replaced", Map.of()));
        expected.put(new Reason.AlreadyAllowed(), List.of(422, "already-allowed", Map.of()));
        expected.put(new Reason.UnknownReport(new EntryId(new UUID(0, 1))), List.of(404, "unknown-report", Map.of()));
        expected.put(new Reason.UnknownSource(new SourceKey("made-up", "/made-up", "main", ".", Optional.empty())),
                List.of(404, "unknown-source", Map.of()));
        expected.put(new Reason.UnknownQuestion(new QuestionId(new UUID(0, 1))),
                List.of(404, "unknown-question", Map.of()));
        expected.put(new Reason.QuestionAnswered(new Answer(true, OWNER, NOW)),
                List.of(409, "question-answered", Map.of("at", NOW, "by", "Test Owner", "yes", true)));
        expected.put(new Reason.RecordChanged(), List.of(409, "record-changed", Map.of()));
        expected.put(new Reason.VersionExists(version), List.of(409, "version-exists", Map.of()));
        expected.put(new Reason.NeedsSeparateYes(), List.of(409, "needs-separate-yes", Map.of()));

        var request = new ExceptionId(new UUID(0, 1));
        expected.put(new Reason.UnknownExceptionRequest(request), List.of(404, "unknown-exception-request", Map.of()));
        expected.put(new Reason.ExceptionAnswered(new Answer(true, OWNER, NOW), true), List.of(409,
                "exception-answered", Map.of("yes", true, "by", "Test Owner", "at", NOW, "withdrawn", true)));
        expected.put(new Reason.ExceptionEnded(request), List.of(409, "exception-ended", Map.of()));
        expected.put(new Reason.ExceptionNotApproved(request), List.of(409, "exception-not-approved", Map.of()));
        // Only a project is refused for this, never the owner.
        expected.put(new Reason.TooManyWaiting(20), List.of(422, "too-many-waiting", Map.of()));

        expected.forEach((reason, answer) -> {
            var problem = Problem.of(reason);
            assertEquals(answer, List.of(problem.status().value(), problem.getMessage(), problem.data()));
        });
        assertEquals(Arrays.stream(Reason.class.getPermittedSubclasses()).collect(Collectors.toSet()),
                expected.keySet().stream().map(Object::getClass).collect(Collectors.toSet()));
    }

    @Test
    void everyCodeOfTheServerHasItsAnswer() {
        assertEquals(content("Forbidden", 403, "wrong-password", Map.of()), Problem.wrongPassword().content());
        assertEquals(content("Too Many Requests", 429, "wait", Map.of("retryAfterSeconds", 7L)),
                Problem.waiting(7).content());
        assertEquals(content("Bad Request", 400, "bad-request", Map.of()), Problem.badRequest().content());
        assertEquals(content("Unprocessable Content", 422, "bad-identifier", Map.of("field", "kinds")),
                Problem.badIdentifier("kinds").content());
        assertEquals(content("Unprocessable Content", 422, "end-not-later", Map.of("field", "end")),
                Problem.endNotLater("end").content());
        assertEquals(content("Not Found", 404, "unknown-key", Map.of()), Problem.unknownKey().content());
        assertEquals(content("Not Found", 404, "unknown-project", Map.of()), Problem.unknownProject().content());
        assertEquals(Problem.of(new Reason.UnknownProject(new ProjectId("made-up"))).content(),
                Problem.unknownProject().content());
        assertEquals(content("Not Found", 404, "unknown-rule", Map.of()), Problem.unknownRule().content());
        assertEquals(content("Not Found", 404, "unknown-version", Map.of()), Problem.unknownVersion().content());
        assertEquals(content("Not Found", 404, "unknown-question", Map.of()), Problem.unknownQuestion().content());
        assertEquals(content("Not Found", 404, "unknown-report", Map.of()), Problem.unknownReport().content());
        assertEquals(content("Not Found", 404, "unknown-item", Map.of()), Problem.unknownItem().content());
        assertEquals(content("Not Found", 404, "unknown-charter", Map.of()), Problem.unknownCharter().content());
        assertEquals(content("Not Found", 404, "unknown-exception-request", Map.of()),
                Problem.unknownExceptionRequest().content());
        assertEquals(content("Unprocessable Content", 422, "too-many", Map.of("field", "versions", "limit", 100)),
                Problem.tooMany("versions", 100).content());
        assertEquals(content("Unprocessable Content", 422, "too-long", Map.of("field", "app", "limit", 100)),
                Problem.of(new Reason.TooLong(Field.IDENTITY_NAME, 100)).inField("app").content());

        var proxy = Problem.proxySetting();
        assertEquals(403, proxy.status().value());
        assertEquals("proxy-setting", proxy.getMessage());
        assertTrue(proxy.content().get("detail").toString().contains("kiblet.proxies"));
    }

    private Received fails(String how) throws Exception {
        return send("GET /owner/test/fails/" + how, bearer(signIn()));
    }

    private static void assertProblem(int status, String code, Received received) {
        assertEquals(status, received.status(), received.content());
        assertEquals(code, codeOf(received));
        assertTrue(received.content().startsWith("{\"type\":\"about:blank\",\"title\":\""), received.content());
        assertTrue(received.content().contains("\"status\":" + status + ","), received.content());
        assertEquals("application/problem+json", received.header("Content-Type"));
    }

    @Test
    void whatAnAddressThrowsBecomesAnAnswer(CapturedOutput output) throws Exception {
        assertEquals("{\"type\":\"about:blank\",\"title\":\"Too Many Requests\",\"status\":429,\"code\":\"wait\","
                + "\"retryAfterSeconds\":7}", fails("wait").content());
        assertEquals("7", fails("wait").header("Retry-After"));
        assertProblem(422, "too-long", fails("core"));
        assertProblem(503, "storage-failed", fails("storage"));
        assertProblem(500, "failed", fails("mistake"));
        assertFalse(fails("mistake").content().contains("made-up-cause"));
        assertTrue(output.getAll().contains("made-up-cause"), "the log has the cause");
        assertEquals(send("GET /unknown"), fails("refusal"));
    }

    @Test
    void onlyAConnectionThatAVisitorClosedIsNoMistake(CapturedOutput output) {
        var problems = new Problems();
        var closed = new ClientAbortException(new IOException("made-up: Broken pipe"));

        // Never a success, whoever still reads it.
        for (var failure : List.of(closed, new HttpMessageNotWritableException("made-up", closed),
                new AsyncRequestNotUsableException("made-up", closed))) {
            assertEquals(500, problems.other(failure).getStatusCode().value());
        }
        assertFalse(output.getAll().contains("made-up"), output.getAll());

        // Between the server and something else, such as the database of an adapter.
        for (var fault : List.of(new EOFException("made-up-end"), new IOException("made-up: Connection reset by peer"),
                new IllegalStateException(new IOException("made-up: Broken pipe")))) {
            var before = output.getAll().length();
            assertEquals(500, problems.other(fault).getStatusCode().value());
            assertTrue(output.getAll().substring(before).contains("made-up"), fault.toString());
        }
        problems.storeFailed(new StoreFailed("made-up-store", false, closed));
        assertTrue(output.getAll().contains("made-up-store"));
    }

    /** These go through the page for errors, which stays closed when it is asked directly. */
    @Test
    void whatTheServerRefusesHasTheSameShape() throws Exception {
        assertProblem(404, "not-found", fails("404"));
        assertProblem(400, "bad-request", fails("418"));
        assertProblem(500, "failed", fails("500"));
        assertProblem(500, "failed", fails("302"));
        assertFalse(fails("500").content().contains("made-up-cause"));
        assertEquals(send("GET /unknown"), send("GET /error", bearer(signIn())));
    }

    @Test
    void whatSpringRefusesHasTheSameShapeAndNothingThatWasSent() throws Exception {
        var signIn = bearer(signIn());

        assertProblem(404, "not-found", send("GET /owner/unknown", signIn));
        assertProblem(406, "not-acceptable", send("GET /agents/test", bearer(key("test")), "Accept: application/pdf"));
        assertProblem(406, "not-acceptable", send("GET /agents/test", bearer(key("test")), "Accept: made-up/["));
        assertProblem(400, "bad-request", send("GET /actuator/health?made-up=%zz"));
        assertProblem(415, "unsupported-content", sendWith("x", "POST /owner/test/content", signIn));
        assertProblem(400, "bad-request", send("POST /owner/test/content", signIn, JSON));
        assertProblem(400, "bad-request", send("POST /owner/test/form", signIn));
        var wrongMethod = send("GET /owner/test/content", signIn);
        assertProblem(405, "method-not-allowed", wrongMethod);
        assertEquals("POST", wrongMethod.header("Allow"));
        for (var content : List.of("{\"made-up", "made-up", "{\"number\":\"made-up\"}", "[\"made-up\"]")) {
            var received = sendWith(content, "POST /owner/test/content", signIn, JSON);
            assertProblem(400, "bad-request", received);
            assertFalse(received.content().contains("made-up"), received.content());
        }
    }

    /** Without the setting, unpacking this fails before anybody sees that it is no JSON. */
    @Test
    void anUploadIsNotUnpacked() throws Exception {
        assertProblem(415, "unsupported-content", sendWith("made-up", "POST /owner/test/content", bearer(signIn()),
                "Content-Type: multipart/form-data"));
    }

    @Test
    void contentThatIsTooLongIsRefusedWhileItIsRead() throws Exception {
        var signIn = bearer(signIn());
        var start = "{\"secret\":\"";

        assertEquals(200, sendWith(start + "x".repeat(16_000) + "\"}", "POST /owner/test/content", signIn, JSON)
                .status());
        assertProblem(400, "bad-request", sendWith(start + "x".repeat(16_384) + "\"}", "POST /owner/test/content",
                signIn, JSON));
        var part = Integer.toHexString(1_000_000) + "\r\n" + "x".repeat(1_000_000) + "\r\n";
        assertProblem(400, "bad-request", sendRaw("POST /owner/test/content HTTP/1.1\r\nHost: 127.0.0.1\r\n" + signIn
                + "\r\n" + JSON + "\r\nTransfer-Encoding: chunked\r\n\r\n"
                + Integer.toHexString(start.length()) + "\r\n" + start + "\r\n" + part));
    }

    @Test
    void noFilesAreHandedOut() {
        context.getBeansOfType(SimpleUrlHandlerMapping.class).forEach((name, files) ->
                assertEquals(Map.of(), files.getUrlMap(), name));
    }
}
