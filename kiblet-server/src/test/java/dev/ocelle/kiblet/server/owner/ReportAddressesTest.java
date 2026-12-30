// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.owner;

import static java.util.stream.Collectors.joining;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.WaitingReport;
import dev.ocelle.kiblet.core.source.EntryId;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** The reports that wait for an agent, and the owner's mark. */
@ServerWithProjects
class ReportAddressesTest extends WithRecords {

    private static final String REPORTS = "reports";

    private int reported() {
        var number = number();
        put(TEAM, number, "We do.");
        read(TEAM);
        return number;
    }

    private JsonNode report(int number) throws IOException {
        return listed(REPORTS, number).getFirst();
    }

    private WaitingReport storedReport(int number) {
        return desk().sources().stream().flatMap(source -> source.reports().stream())
                .filter(report -> report.record().number() == number).findFirst().orElseThrow();
    }

    private static String id(JsonNode report) {
        return report.get("id").asString();
    }

    private Received dealtWith(String report) throws IOException {
        // A mark takes nothing that needs a proof.
        return ask("PUT /owner/reports/" + report + "/dealt-with", "", bearer(signIn()));
    }

    private static List<EntryId> waiting(ProjectDesk desk, int number) {
        return desk.reports().stream().filter(report -> report.record().number() == number).map(WaitingReport::id)
                .toList();
    }

    @Test
    void aReportIsShownWithTheTextOfItsRecord() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        var revision = read(TEAM);
        var stored = storedReport(number);
        laterThan(stored.since().orElseThrow());

        var report = report(number);

        assertEquals("new", report.get("kind").asString());
        assertEquals("team", report.get("source").asString());
        assertEquals("ADR-" + number + ": Logs", report.get("title").asString());
        assertEquals(path(number), report.get("file").asString());
        assertEquals(revision, report.get("revision").asString());
        assertEquals(stored.record().link(), report.get("link").asString());
        assertEquals(stored.since().orElseThrow(), Instant.parse(report.get("since").asString()));
        assertEquals(text(number, "active", "Accepted.", "We do."), report.get("text").asString());
        assertEquals("[{\"number\":null,\"stands\":\"counts\",\"replacedBy\":[],\"unclear\":[]}]",
                report.get("decisions").toString());
    }

    @Test
    void aReportSaysHowEachDecisionStands() throws Exception {
        var older = number();
        put(TEAM, older, "1. One.\n2. Two.");
        read(TEAM);
        var newer = number();
        put(TEAM, path(newer),
                text(newer, "active", "Accepted.\n\nSupersedes decision 2 of ADR-" + older + ".", "We don't."));
        read(TEAM);

        var report = report(older);

        assertEquals("changed", report.get("kind").asString());
        assertEquals("[{\"number\":1,\"stands\":\"counts\",\"replacedBy\":[],\"unclear\":[]},"
                + "{\"number\":2,\"stands\":\"no-longer-counts\",\"replacedBy\":[" + newer + "],\"unclear\":[]}]",
                report.get("decisions").toString());
    }

    /** The owner says yes to the question about this record. Gives the reasons of the question. */
    private List<JsonNode> yesTo(int number) throws IOException {
        var address = "/owner/questions/" + listed("questions", number).getFirst().get("id").asString();
        var question = get(address);
        assertEquals(204, asOwner("PUT " + address + "/accepted",
                "{\"seen\":\"" + question.get("seen").asString() + "\"}").status());
        return question.get("reasons").valueStream().toList();
    }

    @Test
    void whatCountsOnlyByAYesSaysWhyItWasUnclear() throws Exception {
        var older = number();
        put(TEAM, older, "1. One.\n2. Two.");
        var newer = number();
        var sentence = "Supersedes decision 2 of ADR-" + older + " in part.";
        put(TEAM, path(newer), text(newer, "active", "Accepted.\n\n" + sentence, "We don't."));
        read(TEAM);

        yesTo(older);

        assertEquals("[{\"number\":1,\"stands\":\"counts\",\"replacedBy\":[],\"unclear\":[]},"
                + "{\"number\":2,\"stands\":\"counts\",\"replacedBy\":[],\"unclear\":[{\"record\":" + newer
                + ",\"words\":\"ADR-" + newer + " says something about it that is not clear.\",\"sentence\":\""
                + sentence + "\"}]}]", report(older).get("decisions").toString());
    }

    /** An app shows a question first and its report later. */
    @Test
    void theReasonsAreThoseOfTheQuestion() throws Exception {
        var replaced = number();
        put(TEAM, replaced, "We do.");
        var newer = number();
        put(TEAM, path(newer), text(newer, "active", "Accepted.\n\nSupersedes ADR-" + replaced + ".", "We don't."));
        var gone = number();
        put(TEAM, gone, "We do.");
        read(TEAM);
        put(TEAM, newer, "We don't.");
        remove(TEAM, gone);
        var statuses = number();
        putUnclear(TEAM, statuses, "We do.");
        var itself = number();
        put(TEAM, itself, "This decision was withdrawn in part.");
        var many = number();
        put(TEAM, path(many), text(many, "active", "Accepted.\n\n" + IntStream.range(0, 21)
                .mapToObj(number -> "Part " + number + " was withdrawn.").collect(joining("\n\n")), "We do."));
        read(TEAM);

        var words = new ArrayList<String>();
        for (var number : List.of(replaced, gone, statuses, itself, many)) {
            var asked = yesTo(number).getFirst();
            var why = report(number).at("/decisions/0/unclear/0");
            words.add(why.get("words").asString());
            // The question about a missing file also says what a yes does.
            assertTrue(asked.get("words").asString().startsWith(words.getLast()), () -> asked + " " + why);
            assertEquals(number == many ? "null" : asked.get("sentence").toString(), why.get("sentence").toString());
            assertEquals(number == replaced ? newer : number == itself ? itself : 0, why.get("record").asInt(0));
        }
        assertEquals(5, Set.copyOf(words).size(), words::toString);
    }

    @Test
    void aMarkedReportWaitsForNoProjectAnyMore() throws Exception {
        var number = reported();
        var report = id(report(number));
        var agent = agent(project(), "Example agent");
        assertEquals(1, waiting(agent, number).size());

        assertEquals(204, dealtWith(report).status());
        assertEquals(204, dealtWith(report).status());

        assertEquals(List.of(), listed(REPORTS, number));
        assertEquals(List.of(), waiting(agent, number));
        assertEquals(List.of(), waiting(agent(project(), "Example agent"), number));
    }

    @Test
    void anOlderReportIsUnknownAndTheNewerOneWaitsOn() throws Exception {
        var number = reported();
        var older = id(report(number));
        put(TEAM, number, "We don't.");
        read(TEAM);
        var newer = id(report(number));

        assertCode(404, "unknown-report", dealtWith(older));

        assertEquals(newer, id(report(number)));
        assertEquals(List.of(new EntryId(UUID.fromString(newer))),
                waiting(agent(project(), "Example agent"), number));
    }

    @Test
    void aReportThatAQuestionHoldsBackIsNotListedAndUnknown() throws Exception {
        var number = reported();
        var report = id(report(number));
        putUnclear(TEAM, number, "We don't.");
        read(TEAM);

        assertEquals(List.of(), listed(REPORTS, number));
        assertCode(404, "unknown-report", dealtWith(report));
    }

    @Test
    void whatOneProjectHasDealtWithStaysIfTheSourceIsForAll() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        put(OWN, number, "We do.");
        read(TEAM);
        read(OWN);
        var desk = agent(PROJECT, "Example agent");
        var both = waiting(desk, number);
        assertEquals(2, both.size());

        both.forEach(desk::dealtWith);

        assertEquals(List.of("team"), listed(REPORTS, number).stream()
                .map(report -> report.get("source").asString()).toList());
    }

    @Test
    void aReportThatThereIsNotIsUnknown() throws Exception {
        for (var id : List.of(UUID.randomUUID().toString(), "1-2-3-4-5")) {
            assertCode(404, "unknown-report", dealtWith(id));
        }
    }

    /** Each change of the record gives a new report, until one has an identifier with a part that begins with 0. */
    @Test
    void anIdentifierThatOnlyALenientReaderTakesForAReportIsUnknown() throws Exception {
        var number = reported();
        for (var change = 1; shortened(id(report(number))).equals(id(report(number))); change++) {
            put(TEAM, number, "We do. " + change);
            read(TEAM);
        }
        var report = id(report(number));
        var id = shortened(report);
        assertEquals(report, UUID.fromString(id).toString());

        assertCode(404, "unknown-report", dealtWith(id));

        assertEquals(report, id(report(number)));
    }

    /** With the title or the text alone left out, the page would not end here. */
    @Test
    void aPageEndsAtOneMillionCharacters() throws Exception {
        var before = reported();
        var title = "Logs " + "a".repeat(20_000);
        var numbers = IntStream.range(0, 17).map(_ -> number()).boxed().toList();
        for (var number : numbers) {
            put(TEAM, path(number),
                    text(number, "active", "Accepted.", "b".repeat(20_000)).replace("Logs", title));
        }
        read(TEAM);

        var first = pageAfter(REPORTS, before);

        assertEquals(16, items(first).size());
        var second = get("/owner/reports?limit=100&after=" + first.get("next").asString());
        assertEquals(1, items(second).size());
        assertTrue(second.get("next").isNull());
        makeShort(numbers);
    }

    /** One long sentence can be the reason of 500 decisions. */
    @Test
    void theReasonsCountForTheEndOfAPage() throws Exception {
        var before = reported();
        var list = IntStream.rangeClosed(1, 500).mapToObj(point -> point + ". a\n").collect(joining());
        var numbers = IntStream.range(0, 3).map(_ -> number()).boxed().toList();
        for (var number : numbers) {
            put(TEAM, number, list);
        }
        var newer = number();
        put(TEAM, path(newer), text(newer, "active", "Accepted.\n\nSupersedes in part, " + "b".repeat(800)
                + ", " + numbers.stream().map(number -> "ADR-" + number).collect(joining(" and ")) + ".", "We don't."));
        read(TEAM);
        for (var number : numbers) {
            yesTo(number);
        }

        assertEquals(numbers.subList(0, 2), items(pageAfter(REPORTS, before)).stream()
                .map(report -> report.get("number").asInt()).toList());
        put(TEAM, newer, "We don't.");
        makeShort(numbers);
    }

    @Test
    void theListIsByNumberThenSourceInPages() throws Exception {
        var number = number();
        put(TEAM, number, "We do.");
        put(OWN, number, "We do.");
        read(TEAM);
        read(OWN);
        var later = reported();

        var all = allPages("/owner/reports?limit=1");

        var mine = all.stream().filter(item -> item.get("number").asInt() >= number).toList();
        assertEquals(List.of(number + " own", number + " team", later + " team"), mine.stream()
                .map(item -> item.get("number").asInt() + " " + item.get("source").asString()).toList());
        var mark = encoded(get("/owner/reports?limit=1").get("next").asString());
        assertCode(400, "bad-request", ask("GET /owner/questions?after=" + mark, "", bearer(signIn())));
    }
}
