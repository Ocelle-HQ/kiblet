// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.Failure;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** The records that wait for an answer, the answer to exactly the text that was shown, and the sources. */
@ServerWithProjects
class QuestionAddressesTest extends WithRecords {

    private static final String ACCEPTED = "/accepted";
    private static final String LEFT_OUT = "/left-out";
    private static final String QUESTIONS = "questions";

    /** The question about a record as address 13 shows it. */
    private JsonNode question(int number) throws IOException {
        return get("/owner/questions/" + id(number));
    }

    private String id(int number) throws IOException {
        return listed(QUESTIONS, number).getFirst().get("id").asString();
    }

    /** A new record with a question about it. */
    private int asked() {
        var number = number();
        putUnclear(TEAM, number, "We do.");
        read(TEAM);
        return number;
    }

    private Received answer(JsonNode question, String what, JsonNode seenOf) throws IOException {
        return answer(question.get("id").asString(), what,
                "{\"seen\":\"" + seenOf.get("seen").asString() + "\"}");
    }

    private Received answer(String question, String what, String content) throws IOException {
        return asOwner("PUT /owner/questions/" + question + what, content);
    }

    /** What the agents of a new project are offered of a record. */
    private List<WaitingReport.Shown> offered(int number) {
        ProjectId project = project();
        return agent(project, "Example agent").reports().stream().map(WaitingReport::record)
                .filter(record -> record.number() == number).toList();
    }

    @Test
    void aQuestionIsShownWithTheTextOfItsRecord() throws Exception {
        var number = number();
        putUnclear(TEAM, number, "1. One.\n2. Two.");
        var revision = read(TEAM);
        var stored = storedQuestion(number);
        laterThan(stored.since());

        var listed = listed(QUESTIONS, number);
        var shown = question(number);

        assertEquals(1, listed.size());
        assertEquals("team", shown.get("source").asString());
        assertEquals("ADR-" + number + ": Logs", shown.get("title").asString());
        assertEquals(path(number), shown.get("file").asString());
        assertEquals(revision, shown.get("revision").asString());
        assertEquals(stored.record().link(), shown.get("link").asString());
        assertEquals("[]", shown.get("decisions").toString());
        assertEquals("[{\"decision\":null,\"words\":\"The page status and the text of \\\"Status\\\" do not agree.\","
                + "\"sentence\":null}]", shown.get("reasons").toString());
        assertEquals(stored.since(), Instant.parse(shown.get("since").asString()));
        assertEquals(text(number, "draft", "Accepted.", "1. One.\n2. Two."), shown.get("text").asString());
        assertTrue(shown.get("earlierText").isNull());
        assertEquals("[]", shown.get("hiddenCharacters").toString());
        // The list has the same, without the texts and what belongs to an answer.
        for (var field : listed.getFirst().propertyNames()) {
            assertEquals(shown.get(field), listed.getFirst().get(field), field);
        }
        // What names the text is not the identifier of the question.
        assertCode(404, "unknown-question",
                ask("GET /owner/questions/" + shown.get("seen").asString(), "", bearer(signIn())));
    }

    @Test
    void aQuestionAboutOneDecisionNamesItAndTheSentence() throws Exception {
        var older = number();
        put(TEAM, older, "1. One.\n2. Two.");
        read(TEAM);
        var sentence = "Reverses decision 2 of ADR-" + older + " for now.";
        var newer = number();
        put(TEAM, path(newer), text(newer, "active", "Accepted. " + sentence, "We don't."));
        read(TEAM);

        var shown = question(older);

        assertEquals("[2]", shown.get("decisions").toString());
        var reason = shown.get("reasons").get(0);
        assertEquals(2, reason.get("decision").asInt());
        assertEquals(sentence, reason.get("sentence").asString());
    }

    @Test
    void charactersThatAScreenDoesNotShowAreNamed() throws Exception {
        var number = number();
        put(TEAM, path(number), text(number, "draft", "Accepted.", "We do.").replace("Logs", "Lo\u200Bgs"));
        read(TEAM);

        assertEquals("[\"title\",\"text\"]", question(number).get("hiddenCharacters").toString());

        var other = number();
        putUnclear(TEAM, other, "We\u200B do.");
        read(TEAM);
        assertEquals("[\"text\"]", question(other).get("hiddenCharacters").toString());
    }

    /** Without a file a yes can only give agents what they had, so that must be on the screen. */
    @Test
    void theTextThatAYesGivesAgainIsShownIfItIsAnotherOne() throws Exception {
        var number = number();
        var reported = text(number, "active", "Accepted.", "We\u200B do.");
        put(TEAM, path(number), reported);
        read(TEAM);
        putUnclear(TEAM, number, "We don't.");
        read(TEAM);
        remove(TEAM, number);
        read(TEAM);

        var shown = question(number);
        assertEquals(text(number, "draft", "Accepted.", "We don't."), shown.get("text").asString());
        assertEquals(reported, shown.get("earlierText").asString());
        assertEquals("[\"earlierText\"]", shown.get("hiddenCharacters").toString());

        assertEquals(204, answer(shown, ACCEPTED, shown).status());

        assertEquals(List.of(reported), offered(number).stream().map(record -> record.text().orElseThrow()).toList());
    }

    @Test
    void withoutAFileAndWithoutOtherWordsThereIsNoEarlierText() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        read(TEAM);
        remove(TEAM, number);
        read(TEAM);

        var shown = question(number);
        assertTrue(shown.get("earlierText").isNull(), shown.toString());
        assertEquals(204, answer(shown, ACCEPTED, shown).status());

        assertEquals(List.of(shown.get("text").asString()),
                offered(number).stream().map(record -> record.text().orElseThrow()).toList());
    }

    @Test
    void afterAYesAgentsGetTheTextThatWasShown() throws Exception {
        var number = asked();
        var shown = question(number);
        assertEquals(List.of(), offered(number));

        assertEquals(204, answer(shown, ACCEPTED, shown).status());

        assertEquals(List.of(shown.get("text").asString()),
                offered(number).stream().map(record -> record.text().orElseThrow()).toList());
        assertEquals(List.of(), listed(QUESTIONS, number));
        assertCode(404, "unknown-question", ask("GET /owner/questions/" + shown.get("id").asString(), "",
                bearer(signIn())));
    }

    @Test
    void aRecordThatIsLeftOutIsNotOffered() throws Exception {
        var number = asked();
        var shown = question(number);

        // A no takes nothing that needs a proof.
        assertEquals(204, ask("PUT /owner/questions/" + shown.get("id").asString() + LEFT_OUT,
                "{\"seen\":\"" + shown.get("seen").asString() + "\"}", JSON, bearer(signIn())).status());

        assertEquals(List.of(), offered(number));
        assertEquals(List.of(), listed(QUESTIONS, number));
    }

    /** issue 37, criterion 1. */
    @Test
    void aTextThatWasLeftOutIsAskedAboutAgainWhenItsRecordIsClear() throws Exception {
        var number = asked();
        var first = question(number);
        assertEquals(204, answer(first, LEFT_OUT, first).status());
        put(TEAM, number, "We do.");
        read(TEAM);

        var again = question(number);

        assertNotEquals(first.get("id"), again.get("id"));
        assertEquals("[{\"decision\":null,\"words\":\"You left out this text, or a sentence in it, before, here or "
                + "in a source whose answers also count here. So Kiblet asks before it counts again. A yes "
                + "lets it count, a no leaves it out again.\",\"sentence\":null}]",
                again.get("reasons").toString());
        assertEquals(List.of(), offered(number));

        assertEquals(204, answer(again, ACCEPTED, again).status());

        assertEquals(List.of(again.get("text").asString()),
                offered(number).stream().map(record -> record.text().orElseThrow()).toList());
        assertEquals("[]", listed("reports", number).getFirst().get("decisions").get(0).get("unclear").toString());
        read(TEAM);
        assertEquals(List.of(), listed(QUESTIONS, number));
    }

    /** The answer that is stored is a success again, also when the record has changed since. */
    @Test
    void theSameAnswerAgainIsASuccessAndTheOtherOneIsRefused() throws Exception {
        for (var yes : List.of(true, false)) {
            var number = asked();
            var shown = question(number);
            var same = yes ? ACCEPTED : LEFT_OUT;
            var other = yes ? LEFT_OUT : ACCEPTED;
            assertEquals(204, answer(shown, same, shown).status());

            for (var changed : List.of(false, true)) {
                if (changed) {
                    putUnclear(TEAM, number, "We still do.");
                    read(TEAM);
                }
                assertEquals(204, answer(shown, same, shown).status());

                var refused = answer(shown, other, shown);
                assertCode(409, "question-answered", refused);
                assertEquals(yes, contentOf(refused).get("yes").asBoolean());
                assertEquals(OWNER, contentOf(refused).get("by").asString());
                assertFalse(contentOf(refused).get("at").asString().isEmpty());
            }
        }
    }

    @Test
    void anAnswerCountsOnlyForTheTextThatWasShown() throws Exception {
        var number = asked();
        var seen = question(number);
        var ofAnother = question(asked());
        putUnclear(TEAM, number, "We don't.");
        read(TEAM);
        var now = question(number);
        assertNotEquals(seen.get("seen"), now.get("seen"));

        for (var what : List.of(ACCEPTED, LEFT_OUT)) {
            assertCode(409, "record-changed", answer(now, what, seen));
            assertCode(409, "record-changed", answer(now, what, ofAnother));
        }
        assertEquals(now, question(number));
        assertEquals(List.of(), offered(number));

        assertEquals(204, answer(now, ACCEPTED, now).status());
    }

    @Test
    void anAnswerNeedsTheSeenOfTheQuestion() throws Exception {
        var number = asked();
        var id = id(number);

        for (var what : List.of(ACCEPTED, LEFT_OUT)) {
            for (var content : List.of("", "{}", "{\"seen\":null}", "[]", "{\"seen\":")) {
                assertCode(400, "bad-request", answer(id, what, content));
            }
            var refused = answer(id, what, "{\"seen\":\"1-2-3-4-5\"}");
            assertCode(422, "bad-identifier", refused);
            assertEquals("seen", contentOf(refused).get("field").asString());
        }
        assertEquals(1, listed(QUESTIONS, number).size());
    }

    @Test
    void aQuestionThatThereIsNotIsUnknown() throws Exception {
        for (var id : List.of(UUID.randomUUID().toString(), "1-2-3-4-5")) {
            assertCode(404, "unknown-question", ask("GET /owner/questions/" + id, "", bearer(signIn())));
            for (var what : List.of(ACCEPTED, LEFT_OUT)) {
                assertCode(404, "unknown-question",
                        answer(id, what, "{\"seen\":\"" + UUID.randomUUID() + "\"}"));
            }
        }
    }

    /** The server makes the identifiers, so records are asked about until one has a part that begins with a zero. */
    @Test
    void anIdentifierThatOnlyALenientReaderTakesForAQuestionIsUnknown() throws Exception {
        var number = asked();
        while (shortened(id(number)).equals(id(number))) {
            number = asked();
        }
        var shown = question(number);
        var id = shortened(shown.get("id").asString());
        assertEquals(shown.get("id").asString(), UUID.fromString(id).toString());

        assertCode(404, "unknown-question", ask("GET /owner/questions/" + id, "", bearer(signIn())));
        for (var what : List.of(ACCEPTED, LEFT_OUT)) {
            assertCode(404, "unknown-question",
                    answer(id, what, "{\"seen\":\"" + shown.get("seen").asString() + "\"}"));
        }
        assertEquals(1, listed(QUESTIONS, number).size());
    }

    /** With the title, the words or the sentences alone left out, the page would not end here. */
    @Test
    void aPageEndsAtOneMillionCharacters() throws Exception {
        var before = asked();
        var title = "Logs " + "a".repeat(20_300);
        var sentences = IntStream.range(10, 29)
                .mapToObj(part -> "Withdrawn in part " + part + " " + "b".repeat(968) + ".")
                .collect(Collectors.joining(" "));
        var numbers = IntStream.range(0, 25).map(_ -> number()).boxed().toList();
        for (var number : numbers) {
            put(TEAM, path(number), text(number, "active", "Accepted. " + sentences, "We do.").replace("Logs", title));
        }
        read(TEAM);

        var first = pageAfter(QUESTIONS, before);

        assertEquals(24, items(first).size());
        var second = get("/owner/questions?limit=100&after=" + first.get("next").asString());
        assertEquals(1, items(second).size());
        assertTrue(second.get("next").isNull());
        makeShort(numbers);
    }

    @Test
    void theListIsByNumberThenSourceInPages() throws Exception {
        var number = number();
        putUnclear(TEAM, number, "We do.");
        putUnclear(OWN, number, "We do.");
        read(TEAM);
        read(OWN);

        var all = allPages("/owner/questions?limit=1");

        var sources = all.stream().filter(item -> item.get("number").asInt() == number)
                .map(item -> item.get("source").asString()).toList();
        assertEquals(List.of("own", "team"), sources);
        var numbers = all.stream().map(item -> item.get("number").asInt()).toList();
        assertEquals(numbers.stream().sorted().toList(), numbers);

        var mark = encoded(get("/owner/questions?limit=1").get("next").asString());
        assertCode(400, "bad-request", ask("GET /owner/reports?after=" + mark, "", bearer(signIn())));
    }

    private JsonNode source(String name) throws IOException {
        return items(get("/owner/sources")).stream().filter(item -> name.equals(item.get("name").asString()))
                .findFirst().orElseThrow();
    }

    @Test
    void aSourceShowsWhatWasReadAndWhatIsWrong() throws Exception {
        var file = "adr/notes-" + number() + ".md";
        put(TEAM, file, "No fields here.\n");
        var revision = read(TEAM);

        var read = source("team");
        assertEquals(revision, read.get("revision").asString());
        assertFalse(read.get("readSince").isNull());
        assertTrue(read.get("failure").isNull(), read.toString());
        assertTrue(read.get("failingSince").isNull());
        assertTrue(items(read.get("messages"), file).contains("no-fields"), read.toString());

        var readSince = Instant.parse(read.get("readSince").asString());
        laterThan(readSince);
        kiblet.forSource(TEAM).failed(Failure.NO_BRANCH);

        var failing = source("team");
        assertEquals("no-branch", failing.get("failure").asString());
        assertTrue(Instant.parse(failing.get("failingSince").asString()).isAfter(readSince), failing.toString());
        assertEquals(revision, failing.get("revision").asString());
        assertEquals(read.get("readSince"), failing.get("readSince"));
        read(TEAM);
        assertTrue(source("team").get("failure").isNull());
    }

    private static List<String> items(JsonNode messages, String file) {
        return messages.valueStream().filter(message -> file.equals(message.get("file").asString()))
                .map(message -> message.get("reason").asString()).toList();
    }
}
