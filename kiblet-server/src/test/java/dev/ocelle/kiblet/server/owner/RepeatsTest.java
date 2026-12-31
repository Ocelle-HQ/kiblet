// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import tools.jackson.databind.JsonNode;

/** The table "Sent again" of the file: a repeat succeeds only if what it asks for is stored, and adds nothing. */
@ServerWithProjects
class RepeatsTest extends WithRules {

    private static final String SHOWN = "{\"shownPublic\":true}";

    /** Sends it again, and gives what was answered. */
    private JsonNode repeated(String request, String content) throws IOException {
        var before = desk().history();
        var answer = succeeded(asOwner(request, content));
        assertEquals(before, desk().history(), "a repeat adds nothing");
        return answer;
    }

    private Received refused(String code, String request, String content) throws IOException {
        var before = desk().history();
        var answer = asOwner(request, content);
        assertCode(409, code, answer);
        assertEquals(before, desk().history());
        return answer;
    }

    private static String state(JsonNode answer) {
        return answer.get("version").get("state").asString();
    }

    private Proposal waiting(ProjectId project) {
        return agent(project, "Example agent").proposeRule(content(project, "waits"));
    }

    // PUT /owner/exceptions/{exception}/...

    /** issue 9, criterion 12: the table holds for the three answers to a request. */
    @Test
    void anAnswerToARequestIsStoredOnce() throws Exception {
        var project = project();
        var rule = approved(content(project, "one"));
        var yes = asked(project, rule.version(), "Fix the clock", "shop/clock", "One.", texts("A test needs it."));
        var no = asked(project, rule.version(), "Fix the clock", "shop/clock", "Two.", texts("A test needs it."));
        var waits = asked(project, rule.version(), "Fix the clock", "shop/clock", "Three.",
                texts("A test needs it."));
        var approval = "PUT /owner/exceptions/" + yes.value() + "/approval";
        var rejection = "PUT /owner/exceptions/" + no.value() + "/rejection";
        var withdrawal = "PUT /owner/exceptions/" + yes.value() + "/withdrawal";
        succeeded(asOwner(approval, ""));
        succeeded(asOwner(rejection, ""));
        // With the time of the answer, so a second answer would show.
        var approved = get("/owner/exceptions/" + yes.value());
        var rejected = get("/owner/exceptions/" + no.value());

        assertEquals(approved, repeated(approval, ""));
        assertEquals(rejected, repeated(rejection, ""));
        var other = contentOf(refused("exception-answered", approval.replace(yes.value().toString(),
                no.value().toString()), ""));
        assertFalse(other.get("yes").asBoolean());
        assertEquals(OWNER, other.get("by").asString());
        assertFalse(other.get("withdrawn").asBoolean());
        refused("exception-answered", rejection.replace(no.value().toString(), yes.value().toString()), "");
        refused("exception-not-approved", withdrawal.replace(yes.value().toString(), no.value().toString()), "");
        refused("exception-not-approved", withdrawal.replace(yes.value().toString(), waits.value().toString()), "");

        var withdrawn = succeeded(asOwner(withdrawal, ""));
        assertEquals("withdrawn", withdrawn.get("state").asString());
        assertEquals(withdrawn, repeated(withdrawal, ""));
        // The same yes again approves nothing: the reply says how it stands.
        assertEquals(withdrawn, repeated(approval, ""));
        var late = contentOf(refused("exception-answered",
                rejection.replace(no.value().toString(), yes.value().toString()), ""));
        assertTrue(late.get("withdrawn").asBoolean());

        // A new version ends what was asked for the old one.
        var next = agent(project, "Example agent").proposeVersion(rule.rule(), content(project, "two"));
        desk().yes(next.version());
        assertEquals("ended", repeated(approval, "").get("state").asString());
        assertEquals("ended", repeated(rejection, "").get("state").asString());
        assertEquals("ended", repeated(withdrawal, "").get("state").asString());
        refused("exception-ended", approval.replace(yes.value().toString(), waits.value().toString()), "");
    }

    // PUT /owner/versions/{version}

    @Test
    void whatWasWrittenIsStoredOnceWhateverHappenedSince() throws Exception {
        var project = publicProject();
        var id = new VersionId(UUID.randomUUID());
        var content = written(project, "one").put("shownPublic", true).toString();
        var first = succeeded(asOwner(put(id, ""), content));

        assertEquals(first, repeated(put(id, ""), content));
        assertEquals(first, repeated(put(id, ""), written(project, "one").toString()));

        desk().setPublic(project, false);
        assertEquals("in-force", state(repeated(put(id, ""), content)));
        var rule = desk().look(id).rule();
        desk().writeAndApprove(new VersionId(UUID.randomUUID()), Optional.of(rule), Optional.of(id),
                content(project, "two"), false);
        var since = repeated(put(id, ""), content);
        assertEquals("replaced", state(since));
        assertEquals("[]", since.get("public").toString());
        assertEquals("replaced", state(repeated(put(id, ""),
                written(project, "one").put("rule", rule.value().toString()).toString())));
    }

    @Test
    void anotherContentOrRuleIsNoRepeat() throws Exception {
        var project = publicProject();
        var id = new VersionId(UUID.randomUUID());
        var content = written(project, "one");
        assertEquals(200, asOwner(put(id, ""), content.toString()).status());
        var other = approved(content(project, "other")).rule();

        refused("version-exists", put(id, ""), content.deepCopy().put("text", "two").toString());
        refused("version-exists", put(id, ""), content.deepCopy().put("source", "a made-up note").toString());
        refused("version-exists", put(id, ""), content.deepCopy().put("rule", other.value().toString()).toString());
        // It is approved, but not for public projects, and the app must not hear that it is.
        refused("version-exists", put(id, ""), content.deepCopy().put("shownPublic", true).toString());

        var second = new VersionId(UUID.randomUUID());
        var ofRule = content.deepCopy().put("text", "two").put("inForce", id.value().toString())
                .put("rule", desk().look(id).rule().value().toString());
        assertEquals(200, asOwner(put(second, ""), ofRule.toString()).status());
        assertEquals("in-force", state(repeated(put(second, ""), ofRule.toString())));
        // A new rule was asked for, and this is the second version of an old one.
        refused("version-exists", put(second, ""), ofRule.deepCopy().putNull("rule").toString());
    }

    /** An app that takes the identifier of a proposal does not hear that its own text is stored. */
    @Test
    void whatTheOwnerDidNotWriteAndApproveIsNoRepeat() throws Exception {
        var project = project();
        var content = written(project, "waits").toString();
        var ofAnAgent = waiting(project).version();
        refused("version-exists", put(ofAnAgent, ""), content);
        desk().yes(ofAnAgent);
        refused("version-exists", put(ofAnAgent, ""), content);

        var ofTheOwner = desk().proposeRule(content(project, "waits")).version();
        refused("version-exists", put(ofTheOwner, ""), content);
        desk().no(ofTheOwner);
        refused("version-exists", put(ofTheOwner, ""), content);
    }

    // PUT .../approval

    @Test
    void aYesIsStoredWhateverHappenedSince() throws Exception {
        var project = publicProject();
        var rule = waiting(project);
        var yes = put(rule.version(), "/approval");
        var first = succeeded(asOwner(yes, SHOWN));

        assertEquals(first, repeated(yes, SHOWN));
        assertEquals(first, repeated(yes, ""));

        desk().setPublic(project, false);
        assertEquals("in-force", state(repeated(yes, SHOWN)));
        var next = desk().proposeVersion(rule.rule(), content(project, "two")).version();
        assertEquals("in-force", state(repeated(yes, "")));
        desk().yes(next);
        assertEquals("replaced", state(repeated(yes, SHOWN)));
        assertEquals(State.IN_FORCE, stored(next).state());
    }

    @Test
    void aYesWithoutPublicProjectsIsNotOneWithThem() throws Exception {
        var version = waiting(publicProject()).version();
        desk().yes(version);

        var answer = refused("already-answered", put(version, "/approval"), SHOWN);

        assertTrue(contentOf(answer).get("answer").get("approved").asBoolean());
        assertTrue(contentOf(answer).get("newest").isNull());
    }

    // PUT .../rejection and POST /owner/rejections

    @Test
    void aNoIsStoredWhateverHappenedSince() throws Exception {
        var project = project();
        var rule = waiting(project);
        var no = put(rule.version(), "/rejection");
        var many = "{\"versions\":[\"" + rule.version().value() + "\"]}";
        var first = succeeded(asOwner(no, ""));

        assertEquals(first, repeated(no, ""));
        desk().proposeVersion(rule.rule(), content(project, "two"));
        assertEquals("rejected", repeated(no, "").get("state").asString());
        assertEquals("{\"items\":[{\"version\":\"" + rule.version().value() + "\",\"rejected\":true,"
                + "\"problem\":null}]}", repeated("POST /owner/rejections", many).toString());
    }

    // PUT .../withdrawal

    @Test
    void aWithdrawalIsStoredWhateverHappenedSince() throws Exception {
        var project = project();
        var rule = approved(content(project, "one"));
        var withdrawal = put(rule.version(), "/withdrawal");
        var first = succeeded(asOwner(withdrawal, ""));

        assertEquals(first, repeated(withdrawal, ""));
        var next = desk().proposeVersion(rule.rule(), content(project, "two")).version();
        desk().yes(next);
        assertEquals("withdrawn", repeated(withdrawal, "").get("state").asString());
        assertEquals(State.IN_FORCE, stored(next).state());
    }

    @Test
    void aVersionThatWasReplacedIsNotWithdrawn() throws Exception {
        var project = project();
        var rule = approved(content(project, "one"));
        var next = desk().proposeVersion(rule.rule(), content(project, "two")).version();
        desk().yes(next);

        var answer = refused("not-the-version-in-force", put(rule.version(), "/withdrawal"), "");

        assertEquals(next.value().toString(), contentOf(answer).get("inForce").asString());
    }

    // PUT .../public-approval

    @Test
    void anApprovalForPublicProjectsIsStoredWhateverHappenedSince() throws Exception {
        var project = publicProject();
        var version = approved(content(project, "one")).version();
        var approval = put(version, "/public-approval");
        var first = succeeded(asOwner(approval, ""));

        assertEquals(first, repeated(approval, ""));
        desk().setPublic(project, false);
        assertEquals("in-force", state(repeated(approval, "{}")));
        desk().withdraw(version);
        assertEquals("withdrawn", state(repeated(approval, "")));
    }

    @Test
    void aVersionThatEndedWithoutItIsNoRepeat() throws Exception {
        var version = approved(content(publicProject(), "one")).version();
        desk().withdraw(version);

        var answer = refused("not-in-force", put(version, "/public-approval"), "");

        assertEquals(version.value().toString(), contentOf(answer).get("version").asString());
    }

    // With a store that the test can disturb

    private static LongText sent(String content) {
        return new LongText(new AtomicReference<>(ByteBuffer.wrap(content.getBytes(StandardCharsets.UTF_8))));
    }

    /** The desk of the owner. After each call of the store it does what the test says for the kind of call. */
    private static OwnerDesk disturbed(AtomicReference<Consumer<String>> after) {
        var store = new MemoryStore();
        var disturbed = (Store) Proxy.newProxyInstance(Store.class.getClassLoader(), new Class<?>[] {Store.class},
                (_, method, arguments) -> {
                    try {
                        var result = method.invoke(store, arguments);
                        after.get().accept(method.getName());
                        return result;
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        return new Kiblet(disturbed, InstantSource.system(), UUID::randomUUID)
                .forOwner(new Identity(OWNER, Identity.Kind.PERSON));
    }

    @Test
    void afterAFailedStoreNobodyHearsOfASuccess() {
        var after = new AtomicReference<Consumer<String>>(_ -> {});
        var desk = disturbed(after);
        var project = new ProjectId("example");
        desk.makeProject(project, "Example shop", Set.of());
        var addresses = new AnswerAddresses();
        Function<Content, String> proposed = content -> desk.proposeRule(content).version().value().toString();
        var approved = proposed.apply(content(project, "approved"));
        var rejected = proposed.apply(content(project, "rejected"));
        var inForce = desk.writeAndApprove(new VersionId(UUID.randomUUID()), Optional.empty(), Optional.empty(),
                content(project, "in force"), false).version().value().toString();
        var id = UUID.randomUUID().toString();
        var content = written(project, "written").toString();

        // It has stored the change and cannot tell, as after a fault of its disk.
        after.set(call -> {
            if (call.equals("change")) {
                throw new StoreFailed("made to fail", true, null);
            }
        });
        for (var change : List.<Executable>of(() -> addresses.approve(desk, approved, null),
                () -> addresses.reject(desk, rejected),
                () -> addresses.approveForPublic(desk, inForce, null),
                () -> addresses.withdraw(desk, inForce),
                () -> addresses.write(desk, id, sent(content)))) {
            assertThrows(StoreFailed.class, change);
        }

        // All of it was stored, so the same again is a repeat.
        after.set(_ -> {});
        assertHistoryStays(desk, () -> {
            assertEquals("in-force", addresses.approve(desk, approved, null).version().state());
            assertEquals("rejected", addresses.reject(desk, rejected).state());
            assertEquals("withdrawn", addresses.approveForPublic(desk, inForce, null).version().state());
            assertEquals("withdrawn", addresses.withdraw(desk, inForce).state());
            assertEquals("in-force", addresses.write(desk, id, sent(content)).version().state());
        });
    }

    /** The preview is asked first, so the answer never shows public projects something that is not in force. */
    @Test
    void aVersionThatEndsWhileTheAnswerIsMadeIsShownAsEnded() {
        var after = new AtomicReference<Consumer<String>>(_ -> {});
        var desk = disturbed(after);
        var project = new ProjectId("example");
        desk.makeProject(project, "Example shop", Set.of());
        desk.setPublic(project, true);
        var version = desk.proposeRule(content(project, "waits")).version();
        after.set(call -> {
            if (call.equals("ask")) {
                after.set(_ -> {});
                desk.withdraw(version);
            }
        });

        var answer = new AnswerAddresses().approve(desk, version.value().toString(), sent(SHOWN));

        assertEquals("withdrawn", answer.version().state());
        assertEquals(List.of(), answer.inPublic());
    }

    private static void assertHistoryStays(OwnerDesk desk, Runnable repeats) {
        var before = desk.history();
        repeats.run();
        assertEquals(before, desk.history());
    }
}
