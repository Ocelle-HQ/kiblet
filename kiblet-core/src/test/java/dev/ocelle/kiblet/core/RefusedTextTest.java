// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.RecordsTest.unclear;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.key;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.says;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.WaitingReport.Decision;
import dev.ocelle.kiblet.core.WaitingReport.Shown;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Page;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Report;
import dev.ocelle.kiblet.core.source.Report.Differs;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Agents never get words that stand only in a text that the owner refused. W1 to W7 are the ways of the
 * specification; W7 is tested where agents read. A text can also be refused in a source whose answers count here too:
 * {@link AskAgainTest} has those stories. A refused text has the word "zebra" wherever it can: no report of a
 * project may have it, and the owner still sees it.
 */
class RefusedTextTest {

    private static final Differs NOTHING = new Differs(false, false, List.of(), List.of(), List.of());
    private static final String REVERSES_2 = "Accepted. Reverses decision 2 of ADR-0001 for now.";
    private static final String TWO = "1. One.\n2. Two.";

    private final SourceFixture source = new SourceFixture();

    /** Record 1. {@code more} follows the section "Decision". */
    private static String text(String title, String docStatus, String decision, String more) {
        return SourceFixture.text(1, docStatus, "Accepted.", decision).replace("Rule 1", title) + more;
    }

    private static String text(String decision) {
        return text("Rule 1", "active", decision, "");
    }

    /** Every part of it has the word. */
    private static String refused(String decision) {
        return text("Zebra rule", "draft", decision, "\n## Zebra heading\n\nThe zebra.\n");
    }

    private void read(String text) {
        source.put(path(1), text).read();
    }

    /** issue 20, criterion 4: with each question the owner gets title and whole text, also after an earlier no. */
    private void answer(int number, boolean yes) {
        var stored = source.store.ask(new Owner(ALICE), OwnerView::sources).getFirst().records().stream()
                .map(KnownRecord::newest).filter(entry -> entry.number() == number).findFirst().orElseThrow();
        assertWhole(stored.text(), source.question(number).record());
        source.answer(number, yes);
    }

    private static WaitingReport of(int number, List<WaitingReport> reports) {
        return reports.stream().filter(report -> report.record().number() == number).findFirst().orElseThrow();
    }

    /** What the project apple gets. Banana, which sees the same source, gets the same. */
    private WaitingReport told(int number) {
        assertEquals(source.apple.reports(), source.banana.reports());
        return of(number, source.apple.reports());
    }

    private WaitingReport ofTheOwner(int number) {
        return of(number, source.team().reports());
    }

    private void assertNoZebra() {
        for (var desk : List.of(source.apple, source.banana)) {
            var reports = desk.reports().toString();
            assertFalse(reports.toLowerCase().contains("zebra"), reports);
        }
    }

    /** The agents have nothing of the refused text, and the owner's list has the report with this whole text. */
    private void assertOnlyTheOwnerSees(String text) {
        assertNoZebra();
        assertWhole(text, ofTheOwner(1).record());
    }

    private static void assertWhole(String text, Shown shown) {
        assertEquals(Optional.of(text), shown.text());
        assertEquals(Optional.of(text.substring(text.indexOf("ADR-"), text.indexOf("\"\n"))), shown.title());
        assertTrue(shown.decisions().stream().allMatch(decision -> decision.words().isEmpty()), shown.toString());
    }

    /** The words of each decision that has some, such as "1: One.". */
    private static List<String> words(WaitingReport report) {
        return report.record().decisions().stream().flatMap(decision -> decision.words().stream()
                .map(words -> SourceFixture.name(decision.point()) + ": " + words)).toList();
    }

    private static void assertNarrow(WaitingReport report, String... words) {
        assertEquals(Optional.empty(), report.record().title());
        assertEquals(Optional.empty(), report.record().text());
        assertEquals(List.of(words), words(report));
    }

    private static Decision decision(Point point, How how) {
        return new Decision(point, how, List.of(), List.of(), Optional.empty());
    }

    /** The report of the owner with only this. */
    private static WaitingReport narrowed(WaitingReport owner, Differs differs, Decision... decisions) {
        var record = owner.record();
        return new WaitingReport(owner.id(), new Report(owner.report().kind(), differs), new Shown(record.source(),
                record.number(), Optional.empty(), List.of(decisions), record.revision(), record.file(),
                Optional.empty(), record.link()), Optional.empty());
    }

    /** As every project gets a record that was never refused. */
    private static WaitingReport toAProject(WaitingReport owner) {
        return new WaitingReport(owner.id(), owner.report(), owner.record(), Optional.empty());
    }

    // W1 and W2: a record that counted, changed and was refused

    /** issue 20, criteria 1 and 2; W1 and W2. The whole report in the form "none". */
    @Test
    void afterANoEachProjectHearsThatTheRecordNoLongerCountsAndNothingOfItsText() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);

        var owner = ofTheOwner(1);
        assertEquals(new Differs(true, true, List.of("Decision", "Zebra heading"), List.of(), List.of()),
                owner.report().differs());
        assertEquals(narrowed(owner, NOTHING, decision(Point.WHOLE, How.LEFT_OUT)), told(1));
        assertEquals("1 NO_LONGER_COUNTS: whole LEFT_OUT", says(told(1)));
        assertOnlyTheOwnerSees(refused("The zebra may."));
    }

    /** The same for a source of one project. A record of the same number in another source stays as it is. */
    @Test
    void aNoCountsOnlyForTheRecordOfItsOwnSource() {
        var ofApple = key("apples", Optional.of(APPLE));
        source.configure(new Source(ofApple, false, Optional.empty()), new Source(TEAM, false, Optional.empty()));
        source.put(path(1), text("We do.")).readOnce(TEAM);
        source.readOnce(ofApple);
        source.put(path(1), refused("The zebra may.")).readOnce(ofApple);
        var question = source.owner.sources().getFirst().questions().getFirst();
        source.owner.answer(question.id(), question.entry(), false);

        assertNoZebra();
        assertEquals(List.of("1 NO_LONGER_COUNTS: whole LEFT_OUT", "1 NEW: whole COUNTS"), source.reports());
        assertNarrow(source.apple.reports().getFirst());
        assertWhole(text("We do."), source.apple.reports().getLast().record());
        assertWhole(refused("The zebra may."), source.owner.sources().getFirst().reports().getFirst().record());
    }

    /** A record in part: only there does a no for the wrong source take words away. */
    @Test
    void aNoToOneDecisionLeavesTheSameRecordOfAnotherSourceWhole() {
        var ofApple = key("apples", Optional.of(APPLE));
        source.configure(new Source(ofApple, false, Optional.empty()), new Source(TEAM, false, Optional.empty()));
        source.put(path(1), text(TWO)).put(2, REVERSES_2, "We do.").readOnce(TEAM);
        source.readOnce(ofApple);
        var question = source.owner.sources().getFirst().questions().getFirst();
        source.owner.answer(question.id(), question.entry(), false);

        var apples = of(1, source.apple.reports());
        assertEquals("1 NEW: 1 COUNTS, 2 LEFT_OUT", says(apples));
        assertNarrow(apples, "1: One.");
        var ofTeam = of(1, source.banana.reports());
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS", says(ofTeam));
        assertWhole(text(TWO), ofTeam.record());
        assertTrue(source.apple.reports().contains(ofTeam));
    }

    // W3: a report from before the no

    /** issue 20, criterion 3; W3. There is no new report, because agents never had decision 2. */
    @Test
    void aReportOnAListThatWasListedAllTheTimeIsNarrowedByTheNo() {
        var text = text("1. One.\n2. The zebra may.");
        source.put(2, REVERSES_2, "We do.");
        read(text);
        var before = told(1);
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS", says(before));
        assertEquals(toAProject(ofTheOwner(1)), before);

        answer(1, false);

        assertEquals(before.id(), told(1).id());
        assertEquals("1 NEW: 1 COUNTS, 2 LEFT_OUT", says(told(1)));
        assertNarrow(told(1), "1: One.");
        assertOnlyTheOwnerSees(text);

        // The same report is held while the file is gone, and comes back after a yes to that.
        source.remove(1).read();
        assertEquals(List.of(), source.reports());
        answer(1, true);

        assertEquals(before.id(), told(1).id());
        assertNarrow(told(1), "1: One.");
        assertOnlyTheOwnerSees(text);
    }

    /** W3: while a newer text waits, the last report still has the text that was refused. */
    @Test
    void theReportOfTheNoStaysNarrowWhileALaterTextWaits() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);

        read(text("Other", "draft", "The other zebra may.", ""));

        assertEquals(List.of("1: whole"), source.questions());
        assertNarrow(told(1));
        assertOnlyTheOwnerSees(refused("The zebra may."));
    }

    /** W3, FR-002: the newest entry then no longer shows that there was a no. */
    @Test
    void aRefusedRecordThatIsReplacedLaterStaysHidden() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);

        source.put(2, "Accepted. Supersedes ADR-0001.", "We do more.").read();

        assertEquals("1 NO_LONGER_COUNTS: whole NO_LONGER_COUNTS by 2", says(told(1)));
        assertNarrow(told(1));
        assertOnlyTheOwnerSees(refused("The zebra may."));
    }

    // W4: some decisions count

    /** W4, FR-003: the whole report in the form "part". Decision 2 has other words now, so it waits again. */
    @Test
    void ofAListOnlyTheDecisionsThatCountHaveTheirWords() {
        read(text("1. **One** of\n   them.\n2. The zebra may.\n3. Three."));
        source.put(2, REVERSES_2, "We do.").read();
        answer(1, false);
        var text = text("Zebra rule", "active", "Zebra before.\n\n1. **One** of\n   us.\n2. The zebra must.\n3. Three."
                + "\n\nZebra after.", "\n## Zebra heading\n\nThe zebra.\n");
        read(text);

        var owner = ofTheOwner(1);
        assertEquals("1 CHANGED: 1 COUNTS, 2 WAITS, 3 COUNTS", says(owner));
        assertEquals(new Differs(true, false, List.of("Decision", "Zebra heading"), List.of(1, 2), List.of(2)),
                owner.report().differs());
        assertEquals(narrowed(owner, new Differs(false, false, List.of(), List.of(1), List.of(2)),
                new Decision(Point.of(1), How.COUNTS, List.of(), List.of(), Optional.of("One of us.")),
                decision(Point.of(2), How.WAITS),
                new Decision(Point.of(3), How.COUNTS, List.of(), List.of(), Optional.of("Three."))), told(1));
        assertOnlyTheOwnerSees(text);
        answer(1, false);
        assertNarrow(told(1), "1: One of us.", "3: Three.");
        assertOnlyTheOwnerSees(text);
    }

    @Test
    void aRefusedDecisionStaysHiddenInALaterReport() {
        source.put(2, REVERSES_2, "We do.");
        read(text("1. One.\n2. The zebra may."));
        answer(1, false);

        read(text("1. Eins.\n2. The zebra may."));

        assertEquals("1 CHANGED: 1 COUNTS, 2 LEFT_OUT", says(told(1)));
        assertNarrow(told(1), "1: Eins.");
        assertEquals(new Differs(false, false, List.of(), List.of(1), List.of(2)), told(1).report().differs());
        assertOnlyTheOwnerSees(text("1. Eins.\n2. The zebra may."));
    }

    @Test
    void aRefusedDecisionThatIsReplacedLaterStaysHidden() {
        source.put(2, REVERSES_2, "We do.");
        read(text("1. One.\n2. The zebra may."));
        answer(1, false);

        source.put(3, "Accepted. Supersedes decision 2 of ADR-0001.", "We do more.").read();

        assertEquals("1 NEW: 1 COUNTS, 2 NO_LONGER_COUNTS by 3", says(told(1)));
        assertNarrow(told(1), "1: One.");
        assertOnlyTheOwnerSees(text("1. One.\n2. The zebra may."));
    }

    /**
     * Agents get the report again that they had before the no to decision 2, with its text and with how it stood.
     * The newest text has no decision 2 and 3.
     */
    @Test
    void aYesToAMissingFileGivesNoRefusedDecisionOfTheOlderText() {
        source.put(2, REVERSES_2, "We do.");
        var text = text("1. One.\n2. The zebra may.\n3. Three.");
        read(text);
        answer(1, false);
        read(text("Rule 1", "draft", "1. Eins, says a zebra.", ""));
        source.remove(1).read();

        answer(1, true);

        assertEquals("1 NEW: 1 COUNTS, 2 WAITS, 3 COUNTS", says(told(1)));
        assertNarrow(told(1), "1: One.", "3: Three.");
        assertOnlyTheOwnerSees(text);
    }

    /** The text of the answer is an old one that counted, but the owner said that it counts no longer. */
    @Test
    void aNoToAMissingFileHidesItsText() {
        read(text("The zebra may."));
        source.remove(1).read();

        answer(1, false);

        assertEquals("1 NO_LONGER_COUNTS: whole LEFT_OUT", says(told(1)));
        assertNarrow(told(1));
        assertOnlyTheOwnerSees(text("The zebra may."));
    }

    /** The line of the whole record counts here, and decides nothing. */
    @Test
    void ifEachDecisionOfAListIsLeftOutThereAreNoWords() {
        read(text("1. One."));
        source.put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.").read();
        answer(1, false);

        assertEquals(narrowed(ofTheOwner(1), NOTHING, decision(Point.of(1), How.LEFT_OUT)), told(1));
        assertWhole(text("1. One."), ofTheOwner(1).record());
    }

    /**
     * A record as a time with other rules stored it: decision 2 was refused, 1 counts. The last report is from
     * before the no.
     */
    private void store(String text, String standings) {
        var question = Optional.of(new QuestionId(new UUID(7, 1)));
        source.store.change(TEAM, changes -> {
            changes.noticed(NOW, new Noticed(new EntryId(new UUID(7, 2)), 1, "a.md", "r0", text,
                    "standings 1\nwhole COUNTS\ndecision 1 COUNTS given\ndecision 2 WAITS\n  ASKED 2 Zebra.\n",
                    Optional.of(ReportKind.NEW), question));
            return null;
        });
        source.store.change(new Owner(ALICE), changes -> {
            changes.answer(NOW, TEAM, new Noticed(new EntryId(new UUID(7, 3)), 1, "a.md", "r0", text, standings,
                    Optional.empty(), question), false);
            return null;
        });
    }

    /** The numbers of today could name other words than those that the owner answered about. */
    @ParameterizedTest
    @ValueSource(strings = {"The zebra may.", "1. The zebra may.", "1. One zebra.\n2. Two.\n3. Three.",
            "2. The zebra may.\n3. Three.", ""})
    void aTextWhoseDecisionsAreReadOtherwiseTodayGivesNoWords(String decision) {
        var text = decision.isEmpty() ? "old zebra" : text(decision);

        store(text, "standings 1\nwhole COUNTS\ndecision 1 COUNTS\ndecision 2 LEFT_OUT\n  ASKED 2 Zebra.\n");

        assertEquals("1 NEW: 1 COUNTS, 2 LEFT_OUT", says(told(1)));
        assertNarrow(told(1));
        assertNoZebra();
        assertEquals(Optional.of(text), ofTheOwner(1).record().text());
    }

    /** The form comes from how the decisions stand, not from what can be read. */
    @Test
    void aTextThatCannotBeReadTodayIsGivenIfAllOfItCounts() {
        store("old", "standings 1\nwhole COUNTS\ndecision 1 COUNTS\n");

        assertEquals(toAProject(ofTheOwner(1)), told(1));
        assertEquals(Optional.of("old"), told(1).record().text());
    }

    // W5: what comes from another text than the one that is shown

    /** W5, FR-011; issue 20, criterion 5: the whole report in the form "whole". */
    @Test
    void whenAllCountsAgainTheReportNamesOnlyWhatItsOwnTextHas() {
        read(text(TWO));
        source.put(2, REVERSES_2, "We do.");
        read(text("Zebra rule", "active", "1. One.\n2. The zebra may.\n3. Zebra.",
                "\n## Zebra heading\n\nThe zebra.\n"));
        answer(1, false);
        assertNarrow(told(1), "1: One.", "3: Zebra.");

        source.put(2, "Accepted.", "We do.");
        read(text(TWO));

        var owner = ofTheOwner(1);
        assertEquals("1 CHANGED: 1 COUNTS, 2 COUNTS", says(owner));
        assertEquals(new Differs(true, false, List.of("Decision", "Zebra heading"), List.of(2, 3), List.of(2)),
                owner.report().differs());
        assertEquals(new WaitingReport(owner.id(), new Report(ReportKind.CHANGED,
                new Differs(true, false, List.of("Decision"), List.of(2), List.of(2))), owner.record(),
                Optional.empty()), told(1));
        assertOnlyTheOwnerSees(text(TWO));
    }

    /** W5; issue 20, criterion 5. The text outside all sections has no name, and is named too if it is there. */
    @Test
    void afterALaterYesTheReportHasTheTextThatCountsNow() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);

        var accepted = text("Rule 1 again", "draft", "We may.", "");
        read(accepted);
        answer(1, true);

        assertEquals("1 NEW: whole COUNTS", says(told(1)));
        assertEquals(NOTHING, told(1).report().differs());
        assertWhole(accepted, told(1).record());
        assertEquals(List.of("whole: STATUSES"), unclear(told(1)));
        assertEquals(List.of("Decision", "Zebra heading"), ofTheOwner(1).report().differs().sections());

        // A text that counts by itself comes back.
        read(text("We do."));
        assertEquals("1 CHANGED: whole COUNTS", says(told(1)));
        assertEquals(toAProject(ofTheOwner(1)), told(1));
        assertOnlyTheOwnerSees(text("We do."));
    }

    /**
     * W5: the yes to the missing file gives the first text again, but its reasons are those of the refused one.
     * Without a list, and with a sentence above one.
     */
    @ParameterizedTest
    @CsvSource({"We do.,whole", "'1. One.\n2. Two.','1,2'"})
    void theSentenceOfARefusedTextIsNotGivenWithAnotherText(String decision, String points) {
        var first = text(decision);
        var second = text("This decision is superseded by ADR-0009, the zebra.\n\n" + decision);
        read(first);
        read(second);
        answer(1, false);
        assertNarrow(told(1));
        read(first);
        read(second);
        source.remove(1).read();

        answer(1, true);

        assertWhole(first, told(1).record());
        assertEquals(List.of(points.split(",")).stream().flatMap(point -> List.of(point + ": ITSELF",
                point + ": NO_FILE").stream()).toList(), unclear(told(1)));
        assertNoZebra();
        assertTrue(unclear(ofTheOwner(1)).getFirst()
                .endsWith(": ITSELF 1 This decision is superseded by ADR-0009, the zebra."),
                unclear(ofTheOwner(1)).toString());
    }

    /** FR-011: then the sentence stands in the shown text anyway. */
    @Test
    void theSentenceOfTheShownTextIsGiven() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);
        var accepted = text("We do. This decision is superseded.");
        read(accepted);
        answer(1, true);

        assertEquals(List.of("whole: ITSELF 1 This decision is superseded."), unclear(told(1)));
        assertWhole(accepted, told(1).record());
        assertEquals(accepted, ofTheOwner(1).record().text().orElseThrow());
        assertNoZebra();
    }

    /** W5: the last report was about a refused text, so what differs from it could tell of that text. */
    @Test
    void aNewReportOfAPartNamesNoDifferences() {
        read(text(TWO));
        read(text("This decision is superseded by ADR-0009, the zebra.\n\n" + TWO));
        answer(1, false);
        assertEquals("1 NO_LONGER_COUNTS: 1 LEFT_OUT, 2 LEFT_OUT", says(told(1)));

        var text = text("1. Eins.\n2. Two. This decision is superseded by ADR-0009, the zebra.");
        read(text);

        assertEquals(List.of(1, 2), ofTheOwner(1).report().differs().decisions());
        assertEquals(narrowed(ofTheOwner(1), NOTHING,
                new Decision(Point.of(1), How.COUNTS, List.of(), List.of(), Optional.of("Eins.")),
                decision(Point.of(2), How.WAITS)), told(1));
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS", says(told(1)));
        assertOnlyTheOwnerSees(text);
    }

    // W6: the sentence of a refused record in the report of another one

    /** W6, FR-005: record 2 never had a report. Record 3 was not refused, so its sentence stays. */
    @Test
    void theSentenceOfARefusedRecordIsLeftOutOfTheReportOfAnother() {
        read(text("We do."));
        source.put(2, "draft", "Accepted. Supersedes ADR-0001 for some zebras.", "We do more.")
                .put(3, "Accepted. Reverses ADR-0001 for now.", "We do less.").read();
        answer(2, false);

        answer(1, true);

        var owner = ofTheOwner(1);
        assertEquals(List.of("whole: ASKED 2 Supersedes ADR-0001 for some zebras.",
                "whole: ASKED 3 Reverses ADR-0001 for now."), unclear(owner));
        assertEquals(List.of("whole: ASKED 2", "whole: ASKED 3 Reverses ADR-0001 for now."), unclear(told(1)));
        assertEquals(owner.report(), told(1).report());
        assertWhole(text("We do."), told(1).record());
        assertOnlyTheOwnerSees(text("We do."));
    }

    /** W6 in the form "part": the reasons stay, with the sentences of records that were not refused. */
    @Test
    void aPartKeepsOnlySentencesOfRecordsThatWereNotRefused() {
        source.put(2, REVERSES_2, "We do.");
        read(text("1. One.\n2. The zebra may."));
        answer(1, false);
        source.put(3, "draft", "Accepted. Reverses decision 1 of ADR-0001 for zebras.", "We do.")
                .put(4, "Accepted. Reverses decision 1 of ADR-0001 for some.", "We do.");
        read(text("1. One. This decision is superseded.\n2. The zebra may."));
        answer(3, false);
        answer(1, true);
        // Decision 2 is refused by a no to a question of its own.
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for some.", "We do.").read();
        assertEquals(List.of("1: 1, 2"), source.questions().stream().filter(q -> q.startsWith("1")).toList());
        source.put(5, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.").read();
        answer(1, true);

        assertEquals("1 CHANGED: 1 COUNTS, 2 NO_LONGER_COUNTS by 5", says(told(1)));
        assertEquals(List.of("1: ASKED 3", "1: ASKED 4 Reverses decision 1 of ADR-0001 for some.", "1: ITSELF"),
                unclear(told(1)));
        assertNarrow(told(1), "1: One. This decision is superseded.");
        assertOnlyTheOwnerSees(text("1. One. This decision is superseded.\n2. The zebra may."));
    }

    // FR-007 and FR-011: nothing is hidden without need

    @Test
    void aRecordThatWasNeverRefusedIsGivenAsItIsAlsoWhileAQuestionWaits() {
        source.put(2, REVERSES_2, "We do.");
        read(text(TWO));
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS", says(told(1)));
        assertEquals(toAProject(ofTheOwner(1)), told(1));
        assertWhole(text(TWO), told(1).record());

        answer(1, true);
        assertEquals(List.of("2: ASKED 2 Reverses decision 2 of ADR-0001 for now."), unclear(told(1)));
        assertEquals(source.team().reports().stream().map(RefusedTextTest::toAProject).toList(),
                source.apple.reports());

        // A yes to a missing file leaves out what still waited. That is not a no.
        source.put(3, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.").read();
        source.remove(1).read();
        answer(1, true);
        assertEquals(source.team().reports().stream().map(RefusedTextTest::toAProject).toList(),
                source.apple.reports());
        assertWhole(text(TWO), told(1).record());
    }

    // A refused text that would count again waits for a new answer; AskAgainTest has the other stories

    private void assertAskedAgain() {
        assertEquals(List.of("1: whole"), source.questions());
        assertEquals(List.of("whole: You left out this text, or a sentence in it, before, here or in a source "
                        + "whose answers also count here. So Kiblet asks before it counts again. A yes lets it "
                        + "count, a no leaves it out again."),
                source.reasons(1));
        for (var desk : List.of(source.apple, source.banana)) {
            assertFalse(desk.reports().toString().contains("We may."), desk.reports().toString());
        }
    }

    @Test
    void aRefusedTextThatIsRepairedIsGivenOnlyAfterAYes() {
        read(text("We do."));
        read(text("Rule 1", "draft", "We may.", ""));
        answer(1, false);

        read(text("We may."));
        assertAskedAgain();
        answer(1, true);

        assertEquals("1 NEW: whole COUNTS", says(told(1)));
        assertEquals(List.of(), source.questions());
        assertWhole(text("We may."), told(1).record());
        assertEquals(NOTHING, told(1).report().differs());
        assertWhole(text("We may."), ofTheOwner(1).record());
    }

    /** The record that made it unclear no longer says so. */
    @Test
    void aRefusedTextThatNoOtherRecordMakesUnclearIsGivenOnlyAfterAYes() {
        source.put(2, "Accepted. Reverses ADR-0001 for now.", "We do.");
        read(text("We may."));
        answer(1, false);
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());

        source.put(2, "Accepted.", "We do.").read();
        assertAskedAgain();
        answer(1, true);

        assertEquals(List.of(), source.questions());
        assertWhole(text("We may."), told(1).record());
    }

    /** The no was to the missing file, also after a yes to it before. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void aTextThatWasRefusedWhileItsFileWasMissingIsGivenOnlyAfterAYes(boolean yesBefore) {
        read(text("We may."));
        if (yesBefore) {
            source.remove(1).read();
            answer(1, true);
            read(text("We may."));
        }
        source.remove(1).read();
        answer(1, false);
        assertNarrow(told(1));

        read(text("We may."));
        assertAskedAgain();
        answer(1, true);

        assertEquals(List.of(), source.questions());
        assertWhole(text("We may."), told(1).record());
    }

    /** What the guide says makes a no last in every case: then a changed source gives no text and asks nothing. */
    @Test
    void aRecordThatSaysItIsWithdrawnStaysWithoutTextAlsoInAChangedSource() {
        read(text("We do."));
        read(refused("The zebra may."));
        answer(1, false);
        read(refused("The zebra may.").replace("doc_status: draft", "doc_status: deprecated")
                .replace("Accepted.", "Withdrawn."));

        assertEquals(List.of(), source.questions());
        assertNarrow(told(1));
        assertNoZebra();

        var changed = key("moved", Optional.empty());
        source.configure(new Source(changed, false, Optional.empty()));
        source.readOnce(changed);
        assertEquals(List.of(), source.questions());
        assertEquals(List.of(), source.reports());
    }

    /**
     * The desk holds a report back while the newest entry has less that counts. Should it once not do so, the form
     * still follows both entries. A decision that the newest entry does not have stands there as the whole record.
     */
    @Test
    void aDecisionCountsOnlyIfItDoesSoInTheNewestEntryToo() {
        read(text("1. One.\n2. The zebra may."));
        var report = told(1);
        var record = report.record();
        var text = new Page(record.file(), record.revision(), record.text().orElseThrow()).adr();
        var whole = new Standing(Point.WHOLE, How.COUNTS, List.of(), false);
        var left = new Standing(Point.of(2), How.LEFT_OUT, List.of(), false);
        var withheld = new Withheld(Set.of(1));

        assertNarrow(withheld.from(report, text, List.of(whole, left), false), "1: One.");
        var none = new Standing(Point.WHOLE, How.LEFT_OUT, List.of(), false);
        assertNarrow(withheld.from(report, text, List.of(none), false));
        assertEquals(report, withheld.from(report, text, List.of(whole), false));
    }

    @Test
    void titleAndTextBelongTogether() {
        var title = Optional.of("title");
        var decisions = List.<Decision>of();
        var text = Optional.<String>empty();
        assertThrows(IllegalArgumentException.class,
                () -> new Shown("team", 1, title, decisions, "r", "f", text, "l"));
    }
}
