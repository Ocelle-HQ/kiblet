// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.access.Secrets;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** What the owner writes and approves in one step. */
@ServerWithProjects
class WriteAddressTest extends WithRules {

    private static final int MOST = 262_144;

    private static VersionId newId() {
        return new VersionId(UUID.randomUUID());
    }

    private Received write(ObjectNode content) throws IOException {
        return asOwner(put(newId(), ""), content.toString());
    }

    private static void assertField(String field, Received answer) {
        assertEquals(field, contentOf(answer).get("field").asString(), answer::toString);
    }

    @Test
    void aNewRuleIsInForceAsItWasWritten() throws Exception {
        var project = project();
        var other = approved(content(project, "other"));
        var partly = approved(content(project, "partly replaced"));
        var id = newId();
        var content = written(project, "Write the tests first.").put("source", "a made-up note");
        content.putArray("kinds").add("docs").add("code").add("docs");
        content.putArray("paths").add("src").add("docs/a b");
        content.putArray("links").add(link("contradicts", other.rule(), null, null))
                .add(link("replaces", null, partly.version(), "the second half"));

        var version = succeeded(asOwner(put(id, ""), content.toString())).get("version");

        assertEquals(id.value().toString(), version.get("id").asString());
        assertEquals("in-force", version.get("state").asString());
        assertEquals(1, version.get("number").asInt());
        assertFalse(version.get("proposedBy").get("agent").asBoolean());
        assertTrue(version.get("answer").get("approved").asBoolean());
        assertEquals("[\"code\",\"docs\"]", version.get("kinds").toString());
        assertEquals("[\"docs/a b\",\"src\"]", version.get("paths").toString());
        for (var field : List.of("text", "reason", "priority", "source", "links")) {
            assertEquals(content.get(field), version.get(field), field);
        }
        assertEquals(project.value(), version.get("project").get("id").asString());
        // The order of links belongs to the content, and a repeat compares it.
        assertEquals(new Link.ComesFrom("a made-up note"), stored(id).content().links().getFirst());
        assertEquals(State.IN_FORCE, stored(partly.version()).state());
    }

    @Test
    void aChangedProposalEndsWhatWasSeen() throws Exception {
        var project = project();
        var rule = approved(content(project, "old"));
        var replaced = approved(content(project, "of another rule"));
        var waiting = desk().proposeVersion(rule.rule(), content(project, "waits")).version();
        // Also in upper case, as in an address.
        var content = written(project, "new").put("rule", rule.rule().value().toString().toUpperCase())
                .put("inForce", rule.version().value().toString()).put("priority", "P0");
        content.putArray("links").add(link("replaces", null, replaced.version(), null));

        var version = succeeded(write(content)).get("version");

        assertEquals(3, version.get("number").asInt());
        assertEquals("P0", version.get("priority").asString());
        assertEquals(List.of(State.REPLACED, State.REPLACED, State.OUTDATED),
                List.of(rule.version(), replaced.version(), waiting).stream()
                        .map(each -> stored(each).state()).toList());
    }

    @Test
    void whatAppliesToAllProjectsIsSaid() throws Exception {
        var everywhere = written(project(), "everywhere").put("allProjects", true);
        everywhere.remove("project");
        var version = succeeded(write(everywhere)).get("version");
        assertTrue(version.get("allProjects").asBoolean());
        // So that it is in no list of another test.
        desk().withdraw(new VersionId(UUID.fromString(version.get("id").asString())));

        assertFalse(succeeded(write(written(project(), "here").put("allProjects", false))).get("version")
                .get("allProjects").asBoolean());
    }

    @Test
    void shownPublicAlsoApprovesForThePublicProject() throws Exception {
        var project = publicProject();

        var shown = succeeded(write(written(project, "shown").put("shownPublic", true)));
        assertEquals("Test Owner", shown.get("version").get("publicApproval").get("by").asString());
        assertEquals("shown", shown.get("public").get(0).get("rule").get("text").asString());

        for (var content : List.of(written(project, "one"), written(project, "two").put("shownPublic", false))) {
            var notShown = succeeded(write(content));
            assertTrue(notShown.get("version").get("publicApproval").isNull());
            assertTrue(notShown.get("version").get("appliesToPublicProject").asBoolean());
            assertEquals("[]", notShown.get("public").toString());
        }
        assertEquals(1, agent(project, "Example agent").rules().size());
    }

    // What an app forgot or sent wrongly

    /**
     * Writes a rule, changed by the test, and expects that it is no request and that nothing is stored.
     *
     * @param good what would be stored; it stays as it is
     */
    private void assertBad(ObjectNode good, String said, Consumer<ObjectNode> change) throws IOException {
        var content = good.deepCopy();
        change.accept(content);
        var id = newId();

        var answer = asOwner(put(id, ""), content.toString());

        assertEquals("400 bad-request", answer.status() + " " + codeOf(answer), said);
        assertCode(404, "unknown-version", asOwner("GET /owner/versions/" + id.value(), ""));
    }

    private ObjectNode withLink(ProjectId project) {
        var content = written(project, "Write the tests first.").put("shownPublic", false);
        content.putArray("links").add(link("contradicts", approved(content(project, "other")).rule(), null, null));
        return content;
    }

    private static ObjectNode linkIn(ObjectNode content) {
        return (ObjectNode) content.get("links").get(0);
    }

    @Test
    void aFieldThatIsMissingIsNeverGuessed() throws Exception {
        var good = withLink(project());
        assertEquals(200, write(good).status());
        for (var field : good.propertyNames()) {
            if (!field.equals("shownPublic")) {
                assertBad(good, field + " is missing", content -> content.remove(field));
            }
        }
        for (var field : linkIn(good).propertyNames()) {
            assertBad(good, field + " is missing in a link", content -> linkIn(content).remove(field));
        }
    }

    @Test
    void aFieldIsNullOnlyWhereTheFileSaysSo() throws Exception {
        var good = withLink(project());
        var mayBeNull = Set.of("rule", "inForce", "source");
        for (var field : good.propertyNames()) {
            if (!mayBeNull.contains(field)) {
                assertBad(good, field + " is null", content -> content.putNull(field));
            }
        }
        assertBad(good, "no text in a list", content -> content.putArray("paths").addNull());
        assertBad(good, "no kind in a list", content -> content.putArray("kinds").addNull());
        assertBad(good, "no link in a list", content -> content.putArray("links").addNull());
        assertBad(good, "a link without a kind", content -> linkIn(content).putNull("kind"));
        assertBad(good, "a link to no rule", content -> linkIn(content).putNull("rule"));
        assertBad(good, "all projects is null", content -> content.putNull("allProjects"));
    }

    @Test
    void aFieldOfAnotherTypeIsNotConverted() throws Exception {
        var good = withLink(project());
        for (var field : good.propertyNames()) {
            assertBad(good, field + " is a number", content -> content.put(field, 1));
            assertBad(good, field + " is an object", content -> content.putObject(field));
            if (!Set.of("kinds", "paths", "links").contains(field)) {
                assertBad(good, field + " is a list", content -> content.putArray(field));
            }
        }
        for (var text : List.of("", "true", "false")) {
            assertBad(good, "shownPublic is text", content -> content.put("shownPublic", text));
            assertBad(good, "allProjects is text", content -> content.put("allProjects", text));
        }
        assertBad(good, "a number in a list", content -> content.putArray("paths").add(1));
        assertBad(good, "a list as a link", content -> content.putArray("links").addArray());
        assertBad(good, "another priority", content -> content.put("priority", "P1"));
        assertBad(good, "a priority in small letters", content -> content.put("priority", "p0"));
        for (var field : List.of("kind", "rule", "version", "part")) {
            assertBad(good, field + " of a link is a number", content -> linkIn(content).put(field, 1));
        }
    }

    @Test
    void whatIsNotKnownIsRefused() throws Exception {
        var good = withLink(project());
        assertBad(good, "unknown", content -> content.put("more", 1));
        assertBad(good, "misspelt", content -> content.put("shownpublic", true));
        assertBad(good, "unknown in a link", content -> linkIn(content).put("more", 1));
        assertBad(good, "source is no link", content -> linkIn(content).put("kind", "source"));
        assertBad(good, "a contradiction with a version",
                content -> linkIn(content).put("version", UUID.randomUUID().toString()));
        assertBad(good, "a contradiction with a part", content -> linkIn(content).put("part", "a part"));
        assertBad(good, "a replacement of a rule", content -> linkIn(content).put("kind", "replaces")
                .put("version", UUID.randomUUID().toString()));
        assertBad(good, "a replacement of nothing", content -> linkIn(content).put("kind", "replaces").putNull("rule"));
    }

    @Test
    void itIsForOneProjectOrForAllAndNeverForBoth() throws Exception {
        var good = withLink(project());
        assertBad(good, "both", content -> content.put("allProjects", true));
        assertBad(good, "neither", content -> content.put("allProjects", false).remove("project"));
    }

    @Test
    void anIdentifierOfAWrongFormIsNamed() throws Exception {
        var project = project();
        for (var field : List.of("rule", "inForce", "project")) {
            var answer = write(written(project, "new").put(field, "1-2-3-4-5-"));
            assertCode(422, "bad-identifier", answer);
            assertField(field, answer);
        }
        var kinds = written(project, "new");
        kinds.putArray("kinds").add("No Kind");
        var links = withLink(project);
        linkIn(links).put("rule", "1-2-3-4-5");
        for (var wrong : Map.of("kinds", kinds, "rule", links).entrySet()) {
            var answer = write(wrong.getValue());
            assertCode(422, "bad-identifier", answer);
            assertField(wrong.getKey(), answer);
        }
        for (var id : List.of("no-identifier", "1-2-3-4-5")) {
            assertCode(400, "bad-request",
                    asOwner("PUT /owner/versions/" + id, written(project, "new").toString()));
        }
        assertEquals(0, desk().rules().stream().flatMap(rule -> rule.versions().stream())
                .filter(version -> version.content().equals(content(project, "new"))).count());
    }

    // What the core refuses

    @Test
    void whatTheTextMayNotHoldIsNamedWithItsField() throws Exception {
        var project = project();
        var tooLong = write(written(project, "a".repeat(60_000)));
        assertCode(422, "too-long", tooLong);
        assertField("text", tooLong);
        assertEquals(10_000, contentOf(tooLong).get("limit").asInt());
        var blank = write(written(project, "new").put("reason", " "));
        assertCode(422, "blank", blank);
        assertField("reason", blank);
        var hidden = write(written(project, "new").put("source", "ab\u202Ec"));
        assertCode(422, "bad-character", hidden);
        assertField("source", hidden);
        var part = withLink(project);
        part.putArray("links").add(link("replaces", null, newId(), ""));
        var emptyPart = write(part);
        assertCode(422, "blank", emptyPart);
        assertField("part", emptyPart);
        var path = written(project, "new");
        path.putArray("paths").add("../up");
        assertCode(422, "bad-path", write(path));

        // Fifty links are allowed, and the source counts as one.
        var links = written(project, "new").put("source", "a made-up note");
        var other = approved(content(project, "other")).rule();
        IntStream.range(0, 50).forEach(_ -> links.withArray("links").add(link("contradicts", other, null, null)));
        var tooMany = write(links);
        assertCode(422, "too-many", tooMany);
        assertField("links", tooMany);
        // Far more are too many tokens, and then nobody counts them.
        IntStream.range(50, 199).forEach(_ -> links.withArray("links").add(link("contradicts", other, null, null)));
        assertCode(400, "bad-request", write(links));
    }

    private Received replacing(ProjectId project, VersionId version) throws IOException {
        var content = written(project, "new");
        content.putArray("links").add(link("replaces", null, version, null));
        return write(content);
    }

    @Test
    void whatIsNotThereOrNotPossibleIsRefused() throws Exception {
        var project = project();
        var rule = approved(content(project, "in force"));
        var ofRule = written(project, "new").put("rule", rule.rule().value().toString())
                .put("inForce", rule.version().value().toString());

        assertCode(404, "unknown-rule", write(written(project, "new").put("rule", UUID.randomUUID().toString())));
        assertCode(404, "unknown-project", write(written(new ProjectId("no-such-project"), "new")));
        assertCode(404, "unknown-version", replacing(project, newId()));
        assertCode(422, "unchanged", write(ofRule.deepCopy().put("text", "in force")));
        var own = ofRule.deepCopy();
        own.putArray("links").add(link("contradicts", rule.rule(), null, null));
        assertCode(422, "own-rule", write(own));
        assertCode(409, "needs-separate-yes", write(ofRule.deepCopy().put("shownPublic", true)));

        var elsewhere = approved(content(project(), "elsewhere")).version();
        var notCovered = replacing(project, elsewhere);
        assertCode(422, "reach-not-covered", notCovered);
        assertEquals(elsewhere.value().toString(), contentOf(notCovered).get("version").asString());
        desk().withdraw(elsewhere);
        var notInForce = replacing(project, elsewhere);
        assertCode(409, "not-in-force", notInForce);
        assertEquals(elsewhere.value().toString(), contentOf(notInForce).get("version").asString());

        var kinds = written(project, "new");
        kinds.putArray("kinds").add("paint");
        var unknownKinds = write(kinds);
        assertCode(422, "unknown-kinds", unknownKinds);
        assertEquals("[\"code\",\"docs\"]", contentOf(unknownKinds).get("kinds").toString());

        assertEquals(List.of(rule.version()), desk().rule(rule.rule()).versions().stream()
                .map(version -> version.id()).toList());
    }

    @Test
    void anotherVersionInForceThanTheOneSeenIsNamed() throws Exception {
        var project = project();
        var rule = approved(content(project, "in force"));
        var ofRule = written(project, "new").put("rule", rule.rule().value().toString());

        // A forgotten proposal is not the version in force either.
        for (var seen : List.of(Optional.<String>empty(), Optional.of(UUID.randomUUID().toString()))) {
            var answer = write(ofRule.put("inForce", seen.orElse(null)));
            assertCode(409, "not-the-version-in-force", answer);
            assertEquals(rule.version().value().toString(), contentOf(answer).get("inForce").asString());
        }
        desk().withdraw(rule.version());
        var answer = write(ofRule.put("inForce", rule.version().value().toString()));
        assertCode(409, "not-the-version-in-force", answer);
        assertTrue(contentOf(answer).get("inForce").isNull());
        assertEquals(200, write(ofRule.putNull("inForce")).status());
    }

    // Long content

    private static String escaped(String text) {
        return text.chars().mapToObj("\\u%04x"::formatted).collect(Collectors.joining());
    }

    /** 40,000 characters in the longest form of JSON, and as many links as the core takes beside a source. */
    @Test
    void theLargestRuleGetsIn() throws Exception {
        var project = project();
        var other = approved(content(project, "other"));
        var long10000 = "\u00e9".repeat(10_000);
        var paths = IntStream.range(0, 50).mapToObj(number -> "\u00e9".repeat(197) + (100 + number)).toList();
        var links = IntStream.range(0, 49).mapToObj(_ -> link("contradicts", other.rule(), null, null).toString())
                .collect(Collectors.joining(",", "[", "]"));
        var content = "{\"rule\":null,\"inForce\":null,\"priority\":\"P2\",\"kinds\":[],\"project\":\""
                + project.value() + "\",\"links\":" + links + ",\"text\":\"" + escaped(long10000)
                + "\",\"reason\":\"" + escaped(long10000) + "\",\"source\":\"" + escaped(long10000) + "\",\"paths\":"
                + paths.stream().map(path -> "\"" + escaped(path) + "\"")
                        .collect(Collectors.joining(",", "[", "]")) + "}";
        assertTrue(content.length() > 240_000);

        var version = succeeded(asOwner(put(newId(), ""), content)).get("version");

        for (var field : List.of("text", "reason", "source")) {
            assertEquals(long10000, version.get(field).asString());
        }
        assertEquals(paths, version.get("paths").valueStream().map(JsonNode::asString).toList());
        assertEquals(49, version.get("links").size());
    }

    /** Together 40,001, with a part of a link and two paths; the test above has as many as go in. */
    @Test
    void oneCharacterMoreInAllStoresNothing() throws Exception {
        var project = project();
        var partly = approved(content(project, "partly replaced")).version();
        var content = written(project, "t".repeat(10_000)).put("reason", "r".repeat(10_000))
                .put("source", "s".repeat(10_000));
        content.putArray("links").add(link("replaces", null, partly, "p".repeat(5_000)));
        content.putArray("paths").add("a".repeat(2_500)).add("b".repeat(2_501));
        var id = newId();

        var answer = asOwner(put(id, ""), content.toString());

        assertCode(422, "proposal-too-long", answer);
        assertEquals(40_000, contentOf(answer).get("limit").asInt());
        assertCode(404, "unknown-version", asOwner("GET /owner/versions/" + id.value(), ""));
    }

    @Test
    void oneByteMoreThanTheMostIsRefused() throws Exception {
        var id = newId();
        var content = written(project(), "new").toString();
        var spaces = " ".repeat(MOST - content.getBytes(StandardCharsets.UTF_8).length);

        assertCode(400, "bad-request", asOwner(put(id, ""), content + spaces + " "));

        assertCode(404, "unknown-version", asOwner("GET /owner/versions/" + id.value(), ""));
        assertEquals(200, asOwner(put(id, ""), content + spaces).status());
    }

    @Test
    void onlyJsonIsRead() throws Exception {
        var id = newId();
        var content = written(project(), "new").toString();

        for (var type : List.of("application/example+json", "text/plain")) {
            assertCode(415, "unsupported-content",
                    ask(put(id, ""), content, "Content-Type: " + type, bearer(proven())));
        }
        assertCode(400, "bad-request", asOwner(put(id, ""), ""));
        assertCode(400, "bad-request", asOwner(put(id, ""), "\ufeff" + content));

        assertCode(404, "unknown-version", asOwner("GET /owner/versions/" + id.value(), ""));
    }

    // What ends while the content is on its way

    @Test
    void aSignInThatEndsBeforeTheLastByteStoresNothing() throws Exception {
        var project = publicProject();
        var waiting = agent(project, "Example agent").proposeRule(content(project, "waits")).version();
        var inForce = approved(content(project, "in force")).version();
        var id = newId();
        var requests = new ArrayList<Map.Entry<String, String>>();
        requests.add(Map.entry(put(waiting, "/approval"), "{\"shownPublic\":true}"));
        requests.add(Map.entry(put(inForce, "/public-approval"), "{}"));
        requests.add(Map.entry(put(id, ""), written(project, "new").toString()));

        for (var request : requests) {
            var signIn = proven();
            assertCode(401, "refused", whileTheLastByteIsHeld(request.getKey(), request.getValue(), signIn,
                    () -> access.endSignIn(access.signIn(Secrets.fingerprint(signIn)).orElseThrow().id())));
        }

        assertEquals(State.WAITING, stored(waiting).state());
        assertEquals(Optional.empty(), stored(inForce).publicPermission());
        assertCode(404, "unknown-version", asOwner("GET /owner/versions/" + id.value(), ""));
    }
}
