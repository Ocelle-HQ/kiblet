// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The owner's yes and no to a version that is stored, and taking one out of force. */
@ServerWithProjects
class AnswerAddressesTest extends WithRules {

    private static final String APPROVAL = "/approval";
    private static final String REJECTION = "/rejection";
    private static final String WITHDRAWAL = "/withdrawal";
    private static final String FOR_PUBLIC = "/public-approval";
    private static final String SHOWN = "{\"shownPublic\":true}";

    /** Each time another text: the same one again would be the same proposal. */
    private VersionId proposed(ProjectId project, Link... links) {
        return agent(project, "Example agent").proposeRule(content(project, "Test " + UUID.randomUUID(), links))
                .version();
    }

    private Received reject(List<String> versions) throws IOException {
        return asOwner("POST /owner/rejections",
                "{\"versions\":" + JsonMapper.shared().writeValueAsString(versions) + "}");
    }

    private static String text(VersionId version) {
        return version.value().toString();
    }

    // The yes

    @Test
    void aYesCountsForThisVersion() throws Exception {
        var project = project();
        var version = proposed(project);

        var answer = succeeded(asOwner(put(version, APPROVAL), ""));

        assertEquals(text(version), answer.get("version").get("id").asString());
        assertEquals("in-force", answer.get("version").get("state").asString());
        assertTrue(answer.get("version").get("answer").get("approved").asBoolean());
        assertEquals("Test Owner", answer.get("version").get("answer").get("by").asString());
        assertEquals("[]", answer.get("public").toString());
        assertEquals(stored(version).content().text(),
                agent(project, "Example agent").rules().getFirst().content().text());
    }

    @Test
    void contentThatIsEmptyIsAPlainYes() throws Exception {
        // Neither has content; the first does not say of which type it would be.
        var withoutType = proposed(project());
        assertEquals(200, ask(put(withoutType, APPROVAL), "", bearer(proven())).status());
        for (var content : List.of("", "{}", "{\"shownPublic\":false}")) {
            var project = publicProject();
            var answer = succeeded(asOwner(put(proposed(project), APPROVAL), content));

            assertTrue(answer.get("version").get("publicApproval").isNull(), content);
            assertTrue(answer.get("version").get("appliesToPublicProject").asBoolean());
            assertEquals("[]", answer.get("public").toString());
            assertEquals(List.of(), agent(project, "Example agent").rules());
        }
    }

    @Test
    void whoWasShownThatTheProjectIsPublicApprovesForItToo() throws Exception {
        var project = publicProject();

        var version = proposed(project);

        var answer = succeeded(asOwner(put(version, APPROVAL), SHOWN));

        assertEquals("Test Owner", answer.get("version").get("publicApproval").get("by").asString());
        assertEquals("[\"" + project.value() + "\"]", answer.get("public").get(0).get("projects").toString());
        assertEquals(stored(version).content().text(),
                answer.get("public").get(0).get("rule").get("text").asString());
        assertEquals(1, agent(project, "Example agent").rules().size());
    }

    @Test
    void aProjectThatBecamePublicAfterTheLookGetsNothing() throws Exception {
        var project = project();
        var version = proposed(project);
        assertFalse(get("/owner/versions/" + text(version)).get("version").get("appliesToPublicProject").asBoolean());
        desk().setPublic(project, true);

        var answer = succeeded(asOwner(put(version, APPROVAL), ""));

        assertTrue(answer.get("version").get("publicApproval").isNull());
        assertTrue(answer.get("version").get("appliesToPublicProject").asBoolean());
        assertEquals("[]", answer.get("public").toString());
    }

    @Test
    void shownPublicWhereNothingIsPublicStoresNothing() throws Exception {
        var version = proposed(project());

        assertCode(409, "needs-separate-yes", asOwner(put(version, APPROVAL), SHOWN));

        assertEquals(State.WAITING, stored(version).state());
    }

    @Test
    void whatIsNotKnownIsRefusedAndStoresNothing() throws Exception {
        var waiting = proposed(publicProject());
        for (var content : List.of("{\"shownpublic\":true}", "{\"shownPublic\":true,\"more\":1}", "[]", "[true]",
                "true", "null", " ", "{\"shownPublic\":1}", "{\"shownPublic\":\"true\"}", "{\"shownPublic\":\"\"}",
                "{\"shownPublic\":null}", "{\"shownPublic\":false,\"shownPublic\":true}")) {
            assertCode(400, "bad-request", asOwner(put(waiting, APPROVAL), content));
        }
        assertEquals(State.WAITING, stored(waiting).state());

        var inForce = approved(content(publicProject(), "in force")).version();
        for (var content : List.of("{\"shownPublic\":true}", "[]", "null")) {
            assertCode(400, "bad-request", asOwner(put(inForce, FOR_PUBLIC), content));
        }
        assertEquals(Optional.empty(), stored(inForce).publicPermission());
    }

    @Test
    void anotherTypeOfContentIsRefusedAndStoresNothing() throws Exception {
        var version = proposed(publicProject());

        assertCode(415, "unsupported-content", ask(put(version, APPROVAL), "{}",
                "Content-Type: application/example+json", bearer(proven())));

        assertEquals(State.WAITING, stored(version).state());
    }

    @Test
    void aVersionThatDoesNotWaitGetsNoYes() throws Exception {
        var project = project();
        var agent = agent(project, "Example agent");
        var rejected = proposed(project);
        desk().no(rejected);
        var answered = asOwner(put(rejected, APPROVAL), "");
        assertCode(409, "already-answered", answered);
        assertFalse(contentOf(answered).get("answer").get("approved").asBoolean());
        assertTrue(contentOf(answered).get("newest").isNull());

        var rule = agent.proposeRule(content(project, "one"));
        var newest = desk().proposeVersion(rule.rule(), content(project, "two")).version();
        assertNewest(newest, asOwner(put(rule.version(), APPROVAL), ""));
        assertNewest(newest, asOwner(put(rule.version(), REJECTION), ""));

        var withdrawn = approved(content(project, "withdrawn"));
        var waiting = desk().proposeVersion(withdrawn.rule(), content(project, "waits")).version();
        desk().withdraw(withdrawn.version());
        var replaced = approved(content(project, "replaced"));
        var alsoWaiting = desk().proposeVersion(replaced.rule(), content(project, "waits too")).version();
        desk().yes(proposed(project, new Link.Replaces(replaced.version(), Optional.empty())));
        for (var what : List.of(APPROVAL, REJECTION)) {
            assertCode(409, "rule-withdrawn", asOwner(put(waiting, what), ""));
            assertCode(409, "rule-replaced", asOwner(put(alsoWaiting, what), ""));
        }
    }

    private static void assertNewest(VersionId newest, Received answer) {
        assertCode(409, "not-newest", answer);
        assertEquals(text(newest), contentOf(answer).get("newest").asString());
    }

    @Test
    void aReplacementThatIsNotPossibleAnyMoreGetsNoYes() throws Exception {
        var project = project();
        var ended = approved(content(project, "of this project")).version();
        var waiting = proposed(project, new Link.Replaces(ended, Optional.empty()));
        desk().withdraw(ended);

        var answer = asOwner(put(waiting, APPROVAL), "");
        assertCode(409, "not-in-force", answer);
        assertEquals(text(ended), contentOf(answer).get("version").asString());
        assertEquals(State.WAITING, stored(waiting).state());
    }

    @Test
    void severalVersionsAtOnceGetNoYes() throws Exception {
        var project = project();
        var first = proposed(project);
        var second = proposed(project);
        var both = "{\"versions\":[\"" + text(first) + "\",\"" + text(second) + "\"]}";

        assertCode(400, "bad-request", asOwner(put(first, APPROVAL), both));
        // Not through ask, which allows no address that is not in the file.
        assertCode(404, "not-found", sendWith(both, "POST /owner/approvals", JSON, bearer(proven())));

        assertEquals(List.of(State.WAITING, State.WAITING),
                List.of(stored(first).state(), stored(second).state()));
    }

    // The no

    @Test
    void aNoRejectsAndLeavesWhatIsInForce() throws Exception {
        var project = project();
        var rule = approved(content(project, "in force"));
        var waiting = desk().proposeVersion(rule.rule(), content(project, "waits")).version();

        var answer = succeeded(asOwner(put(waiting, REJECTION), ""));

        assertEquals("rejected", answer.get("state").asString());
        assertFalse(answer.get("answer").get("approved").asBoolean());
        assertEquals(State.IN_FORCE, stored(rule.version()).state());

        var refused = asOwner(put(rule.version(), REJECTION), "");
        assertCode(409, "already-answered", refused);
        assertTrue(contentOf(refused).get("answer").get("approved").asBoolean());
        assertEquals(text(waiting), contentOf(refused).get("newest").asString());
    }

    @Test
    void aWithdrawnVersionIsOutOfForce() throws Exception {
        var project = project();
        var rule = approved(content(project, "in force"));
        var waiting = desk().proposeVersion(rule.rule(), content(project, "waits")).version();

        var refused = asOwner(put(waiting, WITHDRAWAL), "");
        assertCode(409, "not-the-version-in-force", refused);
        assertEquals(text(rule.version()), contentOf(refused).get("inForce").asString());
        assertEquals("withdrawn",
                succeeded(asOwner(put(rule.version(), WITHDRAWAL), "")).get("state").asString());

        assertEquals(State.OUTDATED, stored(waiting).state());
        var nothing = asOwner(put(waiting, WITHDRAWAL), "");
        assertCode(409, "not-the-version-in-force", nothing);
        assertTrue(contentOf(nothing).get("inForce").isNull());
    }

    // For public projects

    @Test
    void theApprovalForPublicProjectsShowsWhatTheyGet() throws Exception {
        var project = publicProject();
        for (var content : List.of("", "{}")) {
            var version = approved(content(project, "in force" + content, new Link.ComesFrom("a made-up note")))
                    .version();

            var answer = succeeded(asOwner(put(version, FOR_PUBLIC), content));

            assertEquals("Test Owner", answer.get("version").get("publicApproval").get("by").asString());
            assertTrue(answer.get("public").get(0).get("sourceLeftOut").asBoolean());
        }
        assertEquals(2, agent(project, "Example agent").rules().size());
    }

    @Test
    void onlyAVersionInForceIsApprovedForPublicProjects() throws Exception {
        var version = proposed(publicProject());

        var answer = asOwner(put(version, FOR_PUBLIC), "");

        assertCode(409, "not-in-force", answer);
        assertEquals(text(version), contentOf(answer).get("version").asString());
        assertEquals(State.WAITING, stored(version).state());
    }

    @Test
    void anUnknownVersionIs404() throws Exception {
        for (var version : List.of(UUID.randomUUID().toString(), "no-identifier", "1-2-3-4-5")) {
            for (var what : List.of(APPROVAL, REJECTION, WITHDRAWAL, FOR_PUBLIC)) {
                assertCode(404, "unknown-version", asOwner("PUT /owner/versions/" + version + what, ""));
            }
        }
    }

    // Many at once

    @Test
    void oneThatCannotBeRejectedDoesNotStopTheOthers() throws Exception {
        var project = project();
        var first = proposed(project);
        var overtaken = desk().proposeRule(content(project, "one"));
        var newest = desk().proposeVersion(overtaken.rule(), content(project, "two")).version();
        var last = proposed(project);
        var unknown = UUID.randomUUID().toString();

        var items = items(succeeded(reject(List.of(text(first), text(overtaken.version()), "No-Identifier", unknown,
                text(last).toUpperCase(), text(first)))));

        assertEquals(List.of(text(first), text(overtaken.version()), "No-Identifier", unknown,
                text(last).toUpperCase()), items.stream().map(item -> item.get("version").asString()).toList());
        assertEquals(List.of(true, false, false, false, true),
                items.stream().map(item -> item.get("rejected").asBoolean()).toList());
        assertTrue(items.getFirst().get("problem").isNull());
        assertEquals("{\"type\":\"about:blank\",\"title\":\"Conflict\",\"status\":409,\"code\":\"not-newest\","
                + "\"newest\":\"" + text(newest) + "\"}", items.get(1).get("problem").toString());
        for (var item : items.subList(2, 4)) {
            assertEquals("unknown-version", item.get("problem").get("code").asString());
        }
        assertEquals(List.of(State.REJECTED, State.OUTDATED, State.WAITING, State.REJECTED),
                List.of(first, overtaken.version(), newest, last).stream()
                        .map(version -> stored(version).state()).toList());
    }

    @Test
    void eachProblemIsTheOneThatRejectingItAloneGives() throws Exception {
        var inForce = approved(content(project(), "in force")).version();

        var item = items(succeeded(reject(List.of(text(inForce))))).getFirst();

        assertFalse(item.get("rejected").asBoolean());
        assertEquals(contentOf(asOwner(put(inForce, REJECTION), "")), item.get("problem"));
        assertTrue(item.get("problem").get("answer").get("approved").asBoolean());
        assertTrue(item.get("problem").get("newest").isNull());
    }

    @Test
    void atMostOneHundredAtOnce() throws Exception {
        var version = proposed(project());
        var hundred = new ArrayList<>(Collections.nCopies(99, "no-identifier"));
        hundred.addFirst(text(version));
        var more = new ArrayList<>(hundred);
        more.add("no-identifier");

        var answer = reject(more);
        assertCode(422, "too-many", answer);
        assertEquals("versions", contentOf(answer).get("field").asString());
        assertEquals(100, contentOf(answer).get("limit").asInt());
        for (var content : List.of("{}", "{\"versions\":null}", "{\"versions\":[]}",
                "{\"versions\":[\"" + text(version) + "\",null]}", "")) {
            assertCode(400, "bad-request", asOwner("POST /owner/rejections", content));
        }
        assertEquals(State.WAITING, stored(version).state());

        assertEquals(2, items(succeeded(reject(hundred))).size());
        assertEquals(State.REJECTED, stored(version).state());
    }

    /** Only the three addresses with a proof take long content and are strict. */
    @Test
    void theContentOfARejectionIsReadAsAnyOther() throws Exception {
        var version = proposed(project());
        var start = "{\"made-up\":1,\"versions\":[\"" + text(version) + "\"]";

        assertCode(400, "bad-request",
                asOwner("POST /owner/rejections", start + " ".repeat(16_384 - start.length()) + "}"));
        assertEquals(State.WAITING, stored(version).state());

        // Not through ask, which allows no field that is not in the file.
        assertEquals(200, sendWith(start + " ".repeat(16_383 - start.length()) + "}", "POST /owner/rejections", JSON,
                bearer(signIn())).status());
        assertEquals(State.REJECTED, stored(version).state());
    }
}
