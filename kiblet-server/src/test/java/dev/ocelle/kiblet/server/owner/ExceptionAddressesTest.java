// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.ExceptionRequest;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.access.Secrets;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** What the owner sees of requests for an exception, and how they are answered. */
@ServerWithProjects
class ExceptionAddressesTest extends WithRules {

    private static final String JOINED = "a\u200Db";

    /** A project with one rule of its own. */
    private record Setup(ProjectId project, Proposal rule) {

        private VersionId version() {
            return rule.version();
        }
    }

    private Setup setup() {
        var project = project();
        return new Setup(project, approved(content(project, "Use the clock of the shop.")));
    }

    private ExceptionId asked(Setup setup, String wrong) {
        return asked(setup.project(), setup.version(), "Fix the clock", "shop/clock", wrong, texts("A test needs it."));
    }

    private static String address(ExceptionId id) {
        return "/owner/exceptions/" + id.value();
    }

    private static String listOf(Setup setup) {
        return "/owner/exceptions?project=" + setup.project().value();
    }

    private static List<String> ids(List<JsonNode> entries) {
        return entries.stream().map(entry -> entry.get("id").asString()).toList();
    }

    private static List<String> names(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    private static String value(ExceptionId id) {
        return id.value().toString();
    }

    private void answerAs(ExceptionId id, String what) throws IOException {
        succeeded(asOwner("PUT " + address(id) + "/" + what, ""));
    }

    private ExceptionRequest stored(ExceptionId id) {
        return desk().exception(id).asked().request();
    }

    /** So that two times that follow each other differ. */
    private static void waitUntilAfter(Instant time) {
        while (!Instant.now().truncatedTo(ChronoUnit.MILLIS).isAfter(time)) {
            Thread.onSpinWait();
        }
    }

    /** issue 9, criterion 7 */
    @Test
    void theListHasAllFieldsOfARequest() throws Exception {
        var setup = setup();
        var id = asked(setup, "Read the clock of the computer.");

        var entry = items(get(listOf(setup))).getFirst();

        assertEquals(value(id), entry.get("id").asString());
        assertEquals("waiting", entry.get("state").asString());
        assertEquals(setup.project().value(), entry.get("project").asString());
        assertEquals(setup.rule().rule().value().toString(), entry.get("rule").asString());
        assertEquals(setup.version().value().toString(), entry.get("version").asString());
        assertEquals("Fix the clock", entry.get("work").asString());
        assertEquals("shop/clock", entry.get("place").asString());
        assertEquals("Read the clock of the computer.", entry.get("wrong").asString());
        assertEquals("Example agent", entry.at("/askedBy/name").asString());
        assertTrue(entry.at("/askedBy/agent").asBoolean());
        assertNotNull(Instant.parse(entry.get("askedAt").asString()));
        assertTrue(entry.get("answer").isNull());
        assertTrue(entry.get("withdrawn").isNull());
        assertEquals(List.of(), names(entry.get("hiddenCharacters")));
    }

    @Test
    void oneRequestHasItsTextsAndTheWholeRule() throws Exception {
        var setup = setup();
        var without = asked(setup, "One.");
        var with = asked(setup.project(), setup.version(), "Fix the clock", "shop/clock", "Two.",
                new RequestTexts("A test needs it.", "The log shows other times.", Optional.of("It can wait.")));

        var first = get(address(without));
        var second = get(address(with));

        assertEquals("A test needs it.", first.get("reason").asString());
        assertEquals("Nothing else changes.", first.get("sideEffects").asString());
        // Nobody tried: not an empty text.
        assertTrue(first.get("refutation").isNull());
        assertEquals("It can wait.", second.get("refutation").asString());
        assertEquals("The log shows other times.", second.get("sideEffects").asString());
        assertEquals(setup.rule().rule().value().toString(), first.at("/ruleVersion/rule").asString());
        assertEquals(setup.version().value().toString(), first.at("/ruleVersion/id").asString());
        assertEquals("Use the clock of the shop.", first.at("/ruleVersion/text").asString());
        assertEquals("Mistakes show early.", first.at("/ruleVersion/reason").asString());
        assertEquals("in-force", first.at("/ruleVersion/state").asString());
        assertEquals(value(with), first.at("/others/0/id").asString());
        assertEquals("Two.", first.at("/others/0/wrong").asString());
        assertEquals(setup.rule().rule().value().toString(), first.at("/others/0/rule").asString());
        assertEquals(0, first.get("othersMore").asInt());
    }

    @Test
    void theOtherRequestsOfTheCaseAreFiveAtMostWithTheApprovedFirst() throws Exception {
        var setup = setup();
        var approved = asked(setup, "Approved long ago.");
        answerAs(approved, "approval");
        var later = new ArrayList<String>();
        for (var number = 1; number <= 6; number++) {
            var other = asked(setup, "Number " + number + ".");
            answerAs(other, "rejection");
            later.addFirst(value(other));
        }
        var looked = asked(setup, "The one that is looked at.");

        var shown = get(address(looked));

        var others = shown.get("others").valueStream().toList();
        assertEquals(value(approved), others.getFirst().get("id").asString());
        assertEquals("approved", others.getFirst().get("state").asString());
        assertEquals(later.subList(0, 4), ids(others.subList(1, 5)));
        assertEquals(2, shown.get("othersMore").asInt());
    }

    @Test
    void theListIsNewestFirstAndCanShowOnlyWhatWaits() throws Exception {
        var setup = setup();
        var other = setup();
        var first = asked(setup, "First.");
        var second = asked(setup, "Second.");
        asked(other, "Of another project.");
        answerAs(first, "rejection");

        assertEquals(List.of(value(second), value(first)), ids(items(get(listOf(setup)))));
        assertEquals(List.of(value(second)), ids(items(get(listOf(setup) + "&state=waiting"))));
        assertTrue(ids(items(get("/owner/exceptions?limit=100"))).contains(value(second)));
        assertEquals(List.of(), items(get("/owner/exceptions?project=no-such-project")));
        assertCode(400, "bad-request", ask("GET " + listOf(setup) + "&state=approved", "", bearer(signIn())));
        assertCode(400, "bad-request", ask("GET " + listOf(setup) + "&limit=0", "", bearer(signIn())));
    }

    @Test
    void pagesStayRightWhileRequestsComeInAndAreAnswered() throws Exception {
        var setup = setup();
        var made = new ArrayList<ExceptionId>();
        for (var number = 1; number <= 3; number++) {
            made.add(asked(setup, "Number " + number + "."));
        }
        var waiting = listOf(setup) + "&state=waiting&limit=1";
        var whole = listOf(setup) + "&limit=1";

        var before = get(whole);
        // A newer one does not move what comes after the mark.
        var added = asked(setup.project(), setup.version(), "Fix the log", "shop/log", "Number 4.",
                texts("A test needs it."));
        assertEquals(List.of(value(made.get(2))), ids(items(before)));
        assertEquals(List.of(value(made.get(1))), ids(items(get(whole + "&after=" + before.get("next").asString()))));
        answerAs(added, "rejection");

        var first = get(waiting);
        // What the first page showed leaves the list, and a newer one comes.
        answerAs(made.get(2), "rejection");
        var newest = asked(setup, "Number 5.");
        var second = get(waiting + "&after=" + first.get("next").asString());
        var third = get(waiting + "&after=" + second.get("next").asString());

        assertEquals(List.of(value(made.get(2))), ids(items(first)));
        assertEquals(List.of(value(made.get(1))), ids(items(second)));
        assertEquals(List.of(value(made.get(0))), ids(items(third)));
        assertTrue(third.get("next").isNull());
        assertEquals(value(newest), ids(items(get(listOf(setup)))).getFirst());
        // A mark of another list would pass over entries unseen.
        assertCode(400, "bad-request", ask("GET " + listOf(setup) + "&limit=1&after="
                + first.get("next").asString(), "", bearer(signIn())));
        assertCode(400, "bad-request", ask("GET " + listOf(setup()) + "&state=waiting&limit=1&after="
                + first.get("next").asString(), "", bearer(signIn())));
    }

    /** One field at a time has a joiner between two letters. */
    @Test
    void aRequestNamesExactlyTheFieldWithAHiddenCharacter() throws Exception {
        for (var field : List.of("work", "place", "wrong", "reason", "sideEffects", "refutation")) {
            var setup = setup();
            var work = "work".equals(field) ? JOINED : "Fix the clock";
            var place = "place".equals(field) ? JOINED : "shop/clock";
            var texts = new RequestTexts("reason".equals(field) ? JOINED : "A test needs it.",
                    "sideEffects".equals(field) ? JOINED : "Nothing else changes.",
                    Optional.of("refutation".equals(field) ? JOINED : "It can wait."));
            var marked = asked(setup.project(), setup.version(), work, place,
                    "wrong".equals(field) ? JOINED : "One.", texts);
            var looked = asked(setup.project(), setup.version(), work, place, "Two.", texts("Another reason."));
            var inEntry = List.of("work", "place", "wrong").contains(field) ? List.of(field) : List.<String>of();

            assertEquals(List.of(field), names(get(address(marked)).get("hiddenCharacters")), field);
            var entry = items(get(listOf(setup))).get(1);
            assertEquals(value(marked), entry.get("id").asString());
            assertEquals(inEntry, names(entry.get("hiddenCharacters")), field);
            var other = get(address(looked)).at("/others/0");
            assertEquals(value(marked), other.get("id").asString());
            assertEquals(inEntry, names(other.get("hiddenCharacters")), field);
        }
    }

    @Test
    void whatIsNoRequestIsUnknown() throws Exception {
        for (var id : List.of(UUID.randomUUID().toString(), "no-identifier", "1-1-1-1-1")) {
            var address = "/owner/exceptions/" + id;
            assertCode(404, "unknown-exception-request", ask("GET " + address, "", bearer(signIn())));
            for (var what : List.of("approval", "rejection", "withdrawal")) {
                assertCode(404, "unknown-exception-request", asOwner("PUT " + address + "/" + what, ""));
            }
        }
    }

    @Test
    void theOwnerSaysYesAndTakesItBack() throws Exception {
        var setup = setup();
        var id = asked(setup, "One.");
        var askedAt = stored(id).at();
        waitUntilAfter(askedAt);

        var approved = succeeded(asOwner("PUT " + address(id) + "/approval", "{}"));

        assertEquals("approved", approved.get("state").asString());
        assertTrue(approved.at("/answer/approved").asBoolean());
        assertEquals(OWNER, approved.at("/answer/by").asString());
        var answeredAt = stored(id).answer().orElseThrow().at();
        assertEquals(answeredAt, Instant.parse(approved.at("/answer/at").asString()));
        assertEquals(askedAt, Instant.parse(approved.get("askedAt").asString()));
        waitUntilAfter(answeredAt);
        assertTrue(approved.get("withdrawn").isNull());

        var withdrawn = succeeded(asOwner("PUT " + address(id) + "/withdrawal", ""));

        assertEquals("withdrawn", withdrawn.get("state").asString());
        assertEquals(OWNER, withdrawn.at("/withdrawn/by").asString());
        assertEquals(stored(id).withdrawn().orElseThrow().at(),
                Instant.parse(withdrawn.at("/withdrawn/at").asString()));
        assertEquals(answeredAt, Instant.parse(withdrawn.at("/answer/at").asString()));
        assertEquals(askedAt, Instant.parse(withdrawn.get("askedAt").asString()));
        assertTrue(withdrawn.at("/answer/approved").asBoolean());
    }

    @Test
    void contentThatIsNotAnEmptyObjectStoresNothing() throws Exception {
        var setup = setup();
        var waiting = asked(setup, "One.");
        var approved = asked(setup, "Two.");
        answerAs(approved, "approval");
        var before = get(listOf(setup));

        for (var content : List.of("{\"shownPublic\":true}", "[]", "true", "nothing")) {
            assertCode(400, "bad-request", asOwner("PUT " + address(waiting) + "/approval", content));
            assertCode(400, "bad-request", asOwner("PUT " + address(waiting) + "/rejection", content));
            assertCode(400, "bad-request", asOwner("PUT " + address(approved) + "/withdrawal", content));
        }
        assertEquals(before, get(listOf(setup)));
    }

    @Test
    void aRequestThatEndedKeepsItsAnswerAndCanNotBeAnswered() throws Exception {
        var setup = setup();
        var waiting = asked(setup, "One.");
        var approved = asked(setup, "Two.");
        answerAs(approved, "approval");
        var next = agent(setup.project(), "Example agent").proposeVersion(setup.rule().rule(),
                content(setup.project(), "Use the clock of the shop, always."));
        desk().yes(next.version());

        var ended = get(address(approved));

        assertEquals("ended", ended.get("state").asString());
        assertTrue(ended.at("/answer/approved").asBoolean());
        assertEquals("ended", get(address(waiting)).get("state").asString());
        // It has no answer, and does not wait for one.
        assertEquals(List.of(), items(get(listOf(setup) + "&state=waiting")));
        assertCode(409, "exception-ended", asOwner("PUT " + address(waiting) + "/approval", ""));
        assertCode(409, "exception-ended", asOwner("PUT " + address(waiting) + "/rejection", ""));
        assertCode(409, "exception-ended", asOwner("PUT " + address(approved) + "/withdrawal", ""));
    }

    /** issue 9, criterion 9: no agent key reaches any of the six addresses. */
    @Test
    void anAgentKeyIsRefusedAtAllSix() throws Exception {
        var setup = setup();
        var waiting = asked(setup, "One.");
        var approved = asked(setup, "Two.");
        answerAs(approved, "approval");
        var before = get(listOf(setup));
        var refusal = send("GET /unknown");
        var key = bearer(key(setup.project().value()));

        for (var request : List.of("GET /owner/exceptions", "GET " + address(waiting),
                "PUT " + address(waiting) + "/approval", "PUT " + address(waiting) + "/rejection",
                "PUT " + address(approved) + "/withdrawal", "GET /owner/drift")) {
            assertEquals(refusal, send(request, key), request);
            assertEquals(refusal, send(request, bearer(Secrets.newSignIn())), request);
        }
        assertEquals(before, get(listOf(setup)));
    }
}
