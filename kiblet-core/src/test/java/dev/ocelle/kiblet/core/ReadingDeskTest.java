// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.THREE;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ReadingDesk.Outcome;
import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileFault;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Report.Differs;
import dev.ocelle.kiblet.core.source.Standing;
import dev.ocelle.kiblet.core.source.Standings;
import dev.ocelle.kiblet.core.store.Noticed;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The tables of the data model: "One entry per change", "While no file gives the number", the questions, "Which
 * report" and "State of a source". Every reading here is done twice.
 */
class ReadingDeskTest {

    private static final Differs NOTHING = new Differs(false, false, List.of(), List.of(), List.of());
    private static final String TWO_GOES = "Accepted. Supersedes decision 2 of ADR-0001.";
    private static final String IN_PART = "Supersedes ADR-0001 in part.";
    private static final String UNCLEAR = "Accepted. " + IN_PART;

    private static final String GONE = "whole: Its file is gone or broken, or two files have its number.";
    private static final String AGAIN = " A yes gives agents again what was last reported.";
    private static final String GIVES_NOTHING = " A yes gives agents nothing.";
    private static final String NEWER = " The text shown here is newer: it is not that text.";

    private final SourceFixture source = new SourceFixture();

    private Differs differs() {
        return source.apple.reports().getFirst().report().differs();
    }

    private Noticed newest(int number) {
        return source.store.ask(new Owner(DeskFixture.ALICE), view -> view.sources().getFirst().records().stream()
                .map(record -> record.newest()).filter(entry -> entry.number() == number).findFirst().orElseThrow());
    }

    // "Which report"

    @Test
    void whatCountsAndWasNeverGivenIsNew() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted.", "We do.");

        assertEquals(new Outcome(true, 2, 0, List.of(), false, false), source.read());

        assertEquals(List.of("1 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS", "2 NEW: whole COUNTS"), source.reports());
        assertEquals(NOTHING, differs());
    }

    @ParameterizedTest
    @CsvSource({"active, Proposed.", "superseded, Superseded by ADR-0002.", "deprecated, Deprecated."})
    void whatDoesNotCountAndWasNeverGivenIsNotReported(String docStatus, String status) {
        source.put(1, docStatus, status, THREE).put(2, "Accepted.", THREE);

        assertEquals(1, source.read().reports());
        assertEquals(List.of("2 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS"), source.reports());
        assertEquals(List.of(), source.questions());
    }

    @Test
    void otherWordsAreAChange() {
        source.put(1, "Accepted.", THREE).read();
        source.put(path(1), text(1, "durable", "Accepted.", "1. One.\n2. Zwei.\n3. Three.").replace("Rule 1", "R")
                + "\n## Context\n\nNew.\n");

        assertEquals(1, source.read().reports());
        assertEquals(List.of("1 CHANGED: 1 COUNTS, 2 COUNTS, 3 COUNTS"), source.reports());
        assertEquals(new Differs(true, true, List.of("Decision", "Context"), List.of(2), List.of()), differs());
    }

    @Test
    void otherDecisionsThatCountAreAChange() {
        source.put(1, "Accepted.", THREE).read();

        source.put(2, TWO_GOES, "We do.");
        assertEquals(2, source.read().reports());
        assertEquals("1 CHANGED: 1 COUNTS, 2 NO_LONGER_COUNTS by 2, 3 COUNTS", source.reports().getFirst());
        assertEquals(new Differs(false, false, List.of(), List.of(), List.of(2)), differs());
    }

    @Test
    void aDecisionThatWaitsIsTakenBackAndComesBack() {
        source.put(1, "Accepted.", THREE).read();
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.").read();
        assertEquals("1 CHANGED: 1 COUNTS, 2 WAITS, 3 COUNTS", source.reports().getFirst());
        assertEquals(List.of("1: 2"), source.questions());

        source.put(2, "Accepted.", "We do.").read();
        assertEquals("1 CHANGED: 1 COUNTS, 2 COUNTS, 3 COUNTS", source.reports().getFirst());
        assertEquals(List.of(), source.questions());
    }

    /** What counts is the same as in the last report, but agents had been told that decision 2 only waits. */
    @Test
    void aGivenPointThatWaitedAndHasEndedIsAChange() {
        source.put(1, "Accepted.", THREE).read();
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.").read();

        var before = source.report(1);

        source.answer(1, false);

        assertNotEquals(before, source.report(1));
        assertEquals("1 CHANGED: 1 COUNTS, 2 LEFT_OUT, 3 COUNTS", source.reports().getFirst());
        assertEquals(List.of(2), differs().standings());
    }

    @Test
    void aPointThatWasNeverGivenIsNotReportedWhenItIsLeftOut() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.");
        source.read();
        var report = source.report(1);
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS, 3 COUNTS", source.reports().getFirst());

        source.answer(1, false);

        assertEquals(report, source.report(1));
        assertEquals("1 NEW: 1 COUNTS, 2 LEFT_OUT, 3 COUNTS", source.reports().getFirst());
    }

    @ParameterizedTest
    @CsvSource({"active, Proposed.", "draft, Draft.", "deprecated, Withdrawn.", "superseded, Superseded by ADR-0002."})
    void whatWasGivenAndHasEndedNoLongerCounts(String docStatus, String status) {
        source.put(1, "Accepted.", THREE).read();

        source.put(1, docStatus, status, THREE);
        assertEquals(1, source.read().reports());
        assertTrue(source.reports().getFirst().startsWith("1 NO_LONGER_COUNTS: 1 N"), source.reports().toString());

        source.put(1, docStatus, status, "1. Other.");
        assertEquals(0, source.read().reports());

        source.put(1, "Accepted.", THREE);
        assertEquals(1, source.read().reports());
        assertEquals(List.of("1 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS"), source.reports());
    }

    @Test
    void ifSomeHaveEndedAndOthersWaitItIsAChange() {
        source.put(1, "Accepted.", "1. One.\n2. Two.").read();

        source.put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.")
                .put(3, TWO_GOES, "We do.").read();
        assertEquals("1 CHANGED: 1 WAITS, 2 NO_LONGER_COUNTS by 3", source.reports().getFirst());

        source.answer(1, false);
        assertEquals("1 NO_LONGER_COUNTS: 1 LEFT_OUT, 2 NO_LONGER_COUNTS by 3", source.reports().getFirst());
    }

    @Test
    void whatOnlyWaitsIsHeldAndNotReported() {
        source.put(1, "Accepted.", THREE).read();
        var report = source.report(1);

        source.put(2, UNCLEAR, "We do.");
        assertEquals(new Outcome(true, 1, 1, List.of(), false, false), source.read());
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());
        assertEquals(List.of("1: whole, 1, 2, 3"), source.questions());

        source.answer(1, true);
        assertEquals(report, source.report(1));
    }

    @Test
    void aGivenDecisionThatLeftTheTextHasEndedIfTheRecordCountsWithoutIt() {
        source.put(1, "Accepted.", "1. One.\n2. Two.").read();

        source.put(1, "Accepted.", "1. One.").put(2, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.");
        assertEquals(2, source.read().reports());

        assertEquals("1 NO_LONGER_COUNTS: 1 NO_LONGER_COUNTS by 2", source.reports().getFirst());
        assertEquals(new Differs(false, false, List.of("Decision"), List.of(2), List.of(1)), differs());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aGivenDecisionThatLeftTheTextWaitsWithTheRecordAndIsNotForgotten(boolean yes) {
        source.put(1, "Accepted.", "1. One.\n2. Two.").read();

        source.put(1, "Accepted.", "1. One.").put(2, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.")
                .put(3, UNCLEAR, "We do.").read();
        assertEquals("1 CHANGED: 1 NO_LONGER_COUNTS by 2", source.reports().getFirst());
        assertTrue(newest(1).standings().contains("\nwhole WAITS given\n"), newest(1).standings());

        source.answer(1, yes);
        assertEquals("1 NO_LONGER_COUNTS: 1 NO_LONGER_COUNTS by 2", source.reports().getFirst());
    }

    @Test
    void ifTheListIsNewEachDecisionWasGiven() {
        source.put(1, "Accepted.", "We do.").read();

        source.put(1, "Accepted.", THREE).put(2, UNCLEAR, "We do.").put(3, TWO_GOES, "We do.").read();
        assertEquals("1 CHANGED: 1 WAITS, 2 NO_LONGER_COUNTS by 3, 3 WAITS", source.reports().getFirst());
        assertEquals(List.of(1, 2, 3), differs().standings());
    }

    @Test
    void ifTheListIsGoneItsDecisionsStandAsTheRecord() {
        source.put(1, "Accepted.", THREE).read();

        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());

        source.answer(1, false);
        assertEquals("1 NO_LONGER_COUNTS: whole LEFT_OUT", source.reports().getFirst());
    }

    // "One entry per change of a record"

    @Test
    void anotherFormOrPlaceMakesAnEntryWithoutAReport() {
        source.put(1, "Accepted.", THREE).read();
        var report = source.report(1);
        var before = newest(1);

        source.remove(1).put("adr/moved.md", text(1, "active", "**Accepted.**", THREE));
        assertEquals(new Outcome(true, 0, 0, List.of(), false, false), source.read());

        assertNotEquals(before.id(), newest(1).id());
        var waits = source.apple.reports().getFirst();
        assertEquals(report, waits.id());
        assertEquals("adr/moved.md", waits.record().file());
        assertEquals(newest(1).revision(), waits.record().revision());
        assertEquals("/repos/team " + newest(1).revision() + " adr/moved.md", waits.record().link());
        assertTrue(waits.record().text().orElseThrow().contains("**Accepted.**"));
    }

    @Test
    void aRecordThatIsReplacedWhenFirstSeenIsRemembered() {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted. Supersedes ADR-0001.", "We do.").read();
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());

        source.remove(2).read();

        assertEquals(List.of("1: whole", "2: whole"), source.questions());
        assertEquals(List.of(), source.reports());
    }

    // Questions

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "other text   | active  | Accepted. More. | 1. One./2. Zwei. | true",
        "the decision | active  | Accepted.       | 1. Eins./2. Two. | false",
        "a status     | durable | Accepted.       | 1. One./2. Two.  | false",
    })
    void aQuestionAndItsAnswerHoldUntilWhatTheyAreAboutChanges(String what, String docStatus, String status,
            String decision, boolean same) {
        source.put(1, "Accepted.", "1. One.\n2. Two.")
                .put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.").read();
        var id = source.question(1).id();

        source.put(1, docStatus, status, decision.replace('/', '\n')).read();
        assertEquals(same, id.equals(source.question(1).id()));

        source.answer(1, true);
        assertEquals("1 CHANGED: 1 COUNTS, 2 COUNTS", source.reports().getFirst());

        source.put(1, "Accepted.", "1. One.\n2. Two.").read();
        assertEquals(same ? List.of() : List.of("1: 1"), source.questions());
    }

    @Test
    void anotherReasonIsAnotherQuestion() {
        source.put(1, "Accepted.", THREE).put(2, UNCLEAR, "We do.").read();
        source.answer(1, true);
        assertEquals("1 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS", source.reports().getFirst());

        source.put(2, "Accepted. Supersedes ADR-0001 for some.", "We do.");
        assertEquals(1, source.read().questions());
        assertEquals(List.of("1: whole, 1, 2, 3"), source.questions());
        assertEquals(1, source.reports().size());
    }

    /** Only the marks of the list go: the words are the same, but the question was about decision 1 too. */
    @Test
    void anotherListIsAnotherQuestionAlsoWithTheSameWords() {
        source.put(1, "draft", "Accepted.", "1. We do.").read();
        source.answer(1, true);

        source.put(1, "draft", "Accepted.", "We do.");

        assertEquals(1, source.read().questions());
        assertEquals(List.of("1: whole"), source.questions());
    }

    @Test
    void aQuestionAboutTheWholeRecordIsAboutItsDecisionSection() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        source.answer(1, true);

        source.put(1, "Accepted.", "We don't.").read();

        assertEquals(List.of("1: whole"), source.questions());
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());
    }

    @Test
    void whatIsReplacedElsewhereInTheRecordAsksNothingAgain() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.")
                .read();
        source.answer(1, true);

        source.put(3, TWO_GOES, "We do.");
        assertEquals(0, source.read().questions());
        assertEquals("1 CHANGED: 1 COUNTS, 2 NO_LONGER_COUNTS by 3, 3 COUNTS", source.reports().getFirst());
    }

    /** The sequences of contract 3.8, for a record that is replaced as a whole. */
    @ParameterizedTest
    @ValueSource(strings = {"gone", "broken", "Proposed.", "Accepted."})
    void whatWasReplacedNeverCountsAgainByItself(String newer) {
        source.put(1, "Accepted.", "We do.").put(2, "Accepted. Supersedes ADR-0001.", "We do.").read();
        change(newer);
        source.read();
        assertTrue(source.questions().contains("1: whole"), source.questions().toString());
        source.answer(1, true);
        assertEquals("1 NEW: whole COUNTS", source.reports().getFirst());

        // Replaced again, and again not: the answer was about the first time.
        source.put(2, "Accepted. Supersedes ADR-0001.", "We do.").read();
        assertEquals("1 NO_LONGER_COUNTS: whole NO_LONGER_COUNTS by 2", source.reports().getFirst());
        change(newer);
        source.read();
        assertTrue(source.questions().contains("1: whole"), source.questions().toString());
        assertTrue(source.reports().stream().noneMatch(report -> report.startsWith("1 NEW")));
    }

    private void change(String newer) {
        switch (newer) {
            case "gone" -> source.remove(2);
            case "broken" -> source.put(path(2), "broken");
            default -> source.put(2, newer, "We do.");
        }
    }

    // "While no file gives the number"

    @Test
    void aFileThatIsGoneIsAskedAboutOnce() {
        source.put(1, "Accepted.", THREE).put(2, TWO_GOES, "We do.").read();
        var page = newest(1);

        source.remove(1);
        assertEquals(new Outcome(true, 0, 2, List.of(), false, false), source.read());

        // Record 2 now names a record that is not there.
        assertEquals(List.of("1: whole, 1, 3", "2: whole"), source.questions());
        assertEquals(List.of(), source.reports());
        assertEquals(List.of(GONE + AGAIN), source.reasons(1));
        assertEquals(Optional.empty(), source.question(1).yesGives());
        assertEquals(page.text(), source.question(1).record().text().orElseThrow());
        assertEquals(page.revision(), source.question(1).record().revision());
    }

    @Test
    void whatWasStillOpenIsAskedWithTheMissingFile() {
        source.put(1, "Accepted.", THREE).read();
        source.put(1, "draft", "Accepted.", THREE)
                .put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.").read();
        var open = source.reasons(1);
        assertEquals(2, open.size());
        assertEquals(Optional.empty(), source.question(1).yesGives());

        source.remove(1).read();

        assertEquals(List.of(open.getFirst(), GONE + AGAIN + NEWER, open.getLast()), source.reasons(1));
        var yesGives = source.question(1).yesGives().orElseThrow();
        assertEquals(text(1, "active", "Accepted.", THREE), yesGives.text().orElseThrow());
        source.answer(1, true);
        var report = source.apple.reports().getFirst();
        assertEquals(yesGives, withoutReasons(report).record());
        assertEquals(List.of("1: STATUSES", "1: NO_FILE", "2: STATUSES", "2: NO_FILE",
                "2: ASKED 2 Reverses decision 2 of ADR-0001 for now.", "3: STATUSES", "3: NO_FILE"),
                RecordsTest.unclear(report));
        assertEquals("1 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS", source.reports().getFirst());
    }

    /** Then agents get the newest text, which is the one shown. */
    @Test
    void aYesGivesNoOtherTextIfOnlyTheFormChanged() {
        source.put(1, "Accepted.", "We do.").read();
        source.put(1, "Accepted.", "**We do.**").read();
        source.remove(1).read();

        var question = source.question(1);
        assertEquals(List.of(GONE + AGAIN), source.reasons(1));
        assertEquals(Optional.empty(), question.yesGives());
        source.answer(1, true);
        assertEquals(question.record().text(), source.apple.reports().getFirst().record().text());
    }

    @ParameterizedTest
    @CsvSource({"true", "false"})
    void whatWasAnsweredIsNotAskedAgainWithTheMissingFile(boolean yes) {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.")
                .read();
        source.answer(1, yes);

        source.remove(1).read();

        assertEquals(List.of(GONE + AGAIN), source.reasons(1));
    }

    @Test
    void aMissingFileThatAgentsNeverHadIsAskedAboutWithoutAWordOfReports() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        var open = source.reasons(1);

        source.remove(1).read();

        assertEquals(List.of(open.getFirst(), GONE + GIVES_NOTHING), source.reasons(1));
        assertEquals(Optional.empty(), source.question(1).yesGives());
    }

    /** A yes would give nothing, so the question does not say that it does. */
    @Test
    void soIsOneOfWhichNothingCountedInTheLastReport() {
        source.put(1, "Accepted.", "1. One.").read();
        source.put(2, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.").read();
        source.put(1, "Accepted.", "We do.").read();
        var open = source.reasons(1);
        assertEquals(2, open.size());

        source.remove(1).read();

        assertEquals(List.of(open.getFirst(), open.getLast(), GONE + GIVES_NOTHING), source.reasons(1));
        assertEquals(Optional.empty(), source.question(1).yesGives());
    }

    @ParameterizedTest
    @CsvSource({"broken", "twice", "other kind"})
    void soIsOneThatCannotBeRead(String how) {
        source.put(1, "Accepted.", THREE).read();
        switch (how) {
            case "broken" -> source.put(path(1), "text");
            case "twice" -> source.put("adr/other.md", text(1, "active", "Accepted.", THREE));
            default -> source.put(path(1), "---\nkind: Guide\n---\n");
        }

        source.read();

        assertEquals(List.of("1: whole, 1, 2, 3"), source.questions());
        assertEquals(List.of(), source.reports());
    }

    @ParameterizedTest
    @CsvSource({"active, Proposed.", "superseded, Superseded by ADR-0002."})
    void nothingIsAskedAboutAFileThatIsGoneIfNothingCountedOrWaited(String docStatus, String status) {
        source.put(1, docStatus, status, THREE).read();
        assertEquals(new Outcome(true, 0, 0, List.of(), false, false), source.remove(1).read());
    }

    @Test
    void anAnswerHoldsWhenTheFileComesBack() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.")
                .read();
        var question = source.answer(1, true);
        var report = source.report(1);

        source.remove(1).read();
        assertTrue(newest(1).standings().contains("earlier-question " + question.value()));
        assertNotEquals(question, source.question(1).id());
        source.answer(1, true);
        assertEquals(report, source.report(1));

        source.put(1, "Accepted.", THREE);
        assertEquals(new Outcome(true, 0, 0, List.of(), false, false), source.read());
        assertEquals(List.of(), source.questions());
        assertEquals(report, source.report(1));
        assertEquals(Optional.of(question), newest(1).question());
    }

    @Test
    void anOpenQuestionIsTheSameWhenTheFileComesBack() {
        source.put(1, "Accepted.", THREE).put(2, UNCLEAR, "We do.").read();
        var question = source.question(1).id();
        source.remove(1).read();

        source.put(1, "Accepted.", THREE);
        assertEquals(0, source.read().questions());

        assertEquals(question, source.question(1).id());
    }

    @Test
    void whatWasReplacedWhileTheFileWasGoneIsNotForgotten() {
        source.put(1, "Accepted.", THREE).put(2, TWO_GOES, "We do.").read();
        source.remove(1).read();
        source.put(2, "Accepted.", "We do.").read();
        source.answer(1, true);

        source.put(1, "Accepted.", THREE).read();

        assertEquals(List.of("1: 2"), source.questions());
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS, 3 COUNTS", source.reports().getFirst());
    }

    @Test
    void aNoToAMissingFileEndsWhatWasGivenUntilTheFileIsBack() {
        source.put(1, "Accepted.", THREE).read();
        source.remove(1).read();
        source.answer(1, false);
        assertEquals(List.of("1 NO_LONGER_COUNTS: 1 LEFT_OUT, 2 LEFT_OUT, 3 LEFT_OUT"), source.reports());

        // The owner said no to this text, so it does not come back by itself.
        source.put(1, "Accepted.", THREE).read();
        assertEquals(List.of("1: 1, 2, 3"), source.questions());
        assertEquals(List.of("1 NO_LONGER_COUNTS: 1 WAITS, 2 WAITS, 3 WAITS"), source.reports());
        source.answer(1, true);
        assertEquals(List.of("1 NEW: 1 COUNTS, 2 COUNTS, 3 COUNTS"), source.reports());
    }

    @Test
    void aYesToAMissingFileGivesBackOnlyWhatAgentsHad() {
        source.put(1, "Accepted.", THREE).read();
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.").read();
        source.remove(1).read();
        assertEquals(List.of(), source.reports());

        source.answer(1, true);

        assertEquals("1 CHANGED: 1 COUNTS, 2 LEFT_OUT, 3 COUNTS", source.reports().getFirst());
    }

    @Test
    void aYesToAMissingFileThatAgentsNeverHadGivesNothing() {
        source.put(1, "draft", "Accepted.", THREE).read();
        source.remove(1).read();

        source.answer(1, true);

        assertEquals(List.of(), source.reports());
        assertEquals(List.of(), source.questions());
    }

    @ParameterizedTest
    @CsvSource(nullValues = "-", value = {"One., Two.", "We do., 1. We do not.", "1. One., Two."})
    void aYesToAMissingFileDoesNotOfferWordsThatWereInQuestion(String before, String after) {
        source.put(1, "Accepted.", before).read();
        var report = source.apple.reports().getFirst();
        source.put(1, "Accepted.", after).put(2, UNCLEAR, "We do.").read();
        source.remove(1).read();

        source.answer(1, true);
        assertSameButUnclear(report, "ASKED 2 " + IN_PART, "NO_FILE");

        // Back again: the words are compared again, and the question about them is still open.
        source.put(1, "Accepted.", after).read();
        assertEquals(List.of("2 NEW: whole COUNTS"), source.reports());
        assertTrue(source.question(1).reasons().getFirst().sentence().isPresent());
        source.answer(1, true);
        assertTrue(source.reports().getFirst().startsWith("1 CHANGED"), source.reports().toString());
    }

    @Test
    void aYesToAMissingFileGivesBackAlsoADecisionThatHadLeftTheText() {
        source.put(1, "Accepted.", "1. One.\n2. Two.").read();
        var report = source.apple.reports().getFirst();
        source.put(1, "Accepted.", "1. One.").put(2, UNCLEAR, "We do.").read();
        source.remove(1).read();

        source.answer(1, true);

        assertSameButUnclear(report, "ASKED 2 " + IN_PART, "NO_FILE");
    }

    /** In the last report the record itself still counted, but no decision of it. */
    @Test
    void aYesToAMissingFileGivesNothingBackThatHadEnded() {
        source.put(1, "Accepted.", "1. One.").read();
        source.put(2, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.").read();
        source.put(1, "Accepted.", "We do.").read();
        source.remove(1).read();

        source.answer(1, true);

        assertEquals(List.of("1 NO_LONGER_COUNTS: 1 NO_LONGER_COUNTS by 2"), source.reports());
    }

    /** Decision 2 waited since the last report, so a yes leaves it out; the new words of decision 1 stay out too. */
    @ParameterizedTest
    @ValueSource(strings = {"1. Eins.\n2. Two.\n3. Three.", "1. One.\n2. Two.", "2. Two."})
    void aYesToAMissingFileOffersNoOtherWordsAlsoIfADecisionIsLeftOut(String after) {
        source.put(1, "Accepted.", THREE).read();
        source.put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.").read();
        var report = source.apple.reports().getFirst();
        source.put(1, "Accepted.", after).put(3, UNCLEAR, "We do.").read();
        source.remove(1).read();

        source.answer(1, true);

        assertSameButUnclear(report, "ASKED 3 " + IN_PART, "NO_FILE");
    }

    /** No other words are offered, and each decision that counts has these reasons. One that waits has none. */
    private void assertSameButUnclear(WaitingReport last, String... reasons) {
        var now = source.apple.reports().getFirst();
        assertEquals(last, withoutReasons(now));
        assertEquals(last.record().decisions().stream().filter(decision -> decision.how() == Standing.How.COUNTS)
                .flatMap(decision -> Stream.of(reasons)
                        .map(reason -> SourceFixture.name(decision.point()) + ": " + reason)).toList(),
                RecordsTest.unclear(now));
    }

    private static WaitingReport withoutReasons(WaitingReport report) {
        var shown = report.record();
        var decisions = shown.decisions().stream().map(decision -> new WaitingReport.Decision(decision.point(),
                decision.how(), decision.replacedBy(), List.of(), decision.words())).toList();
        return new WaitingReport(report.id(), report.report(), new WaitingReport.Shown(shown.source(),
                shown.number(), shown.title(), decisions, shown.revision(), shown.file(), shown.text(),
                shown.link()), report.since());
    }

    // "State of a source"

    @Test
    void theStateKeepsTheTimesOfItsBeginnings() {
        var other = NOW.plusSeconds(60);
        source.readOnce();
        source.revision--;
        source.time = other;
        assertEquals(false, source.readOnce().stored());
        assertEquals(state("r1", NOW, null, null), state());

        assertEquals(new Outcome(true, 0, 0, List.of(), true, false), failed(Failure.NOT_REACHED));
        assertEquals(state("r1", NOW, Failure.NOT_REACHED, other), state());

        source.time = other.plusSeconds(60);
        assertEquals(new Outcome(false, 0, 0, List.of(), false, false), failed(Failure.NOT_REACHED));
        assertEquals(new Outcome(true, 0, 0, List.of(), false, false), failed(Failure.NO_BRANCH));
        assertEquals(state("r1", NOW, Failure.NO_BRANCH, other), state());

        source.revision--;
        assertEquals(new Outcome(true, 0, 0, List.of(), false, true), source.readOnce());
        assertEquals(state("r1", NOW, null, null), state());

        source.readOnce();
        assertEquals(state("r2", source.time, null, null), state());
    }

    @Test
    void aSourceCanFailBeforeItsFirstReading() {
        assertEquals(new Outcome(true, 0, 0, List.of(), true, false), failed(Failure.REFUSED));
        assertEquals(state(null, null, Failure.REFUSED, NOW), state());
    }

    private Outcome failed(Failure failure) {
        return source.kiblet.forSource(TEAM).failed(failure);
    }

    private List<Optional<?>> state() {
        var team = source.team();
        return List.of(team.revision(), team.readSince(), team.failure(), team.failingSince());
    }

    private static List<Optional<?>> state(Object... parts) {
        return Arrays.stream(parts).<Optional<?>>map(Optional::ofNullable).toList();
    }

    @Test
    void messagesAreToldOnceAndStayWhileTheSourceFails() {
        var one = new Standings.Message("adr/a.md", FileFault.NO_FIELDS);
        var other = new Standings.Message("adr/b.md", FileFault.NO_FIELDS);
        source.put("adr/a.md", "text");
        assertEquals(List.of(one), source.read().newMessages());
        source.put("adr/b.md", "text");
        assertEquals(List.of(other), source.read().newMessages());

        failed(Failure.OTHER);
        assertEquals(List.of(one, other), source.team().messages());

        source.files.remove("adr/a.md");
        assertEquals(List.of(), source.read().newMessages());
        assertEquals(List.of(other), source.team().messages());
    }

    // Identifiers and refusals

    @Test
    void onlyAnEntryThatIsStoredTakesIdentifiers() {
        source.put(1, "Accepted.", THREE).put(2, UNCLEAR, "We do.").readOnce();

        assertEquals(3, source.ids);
        assertEquals(new QuestionId(new UUID(1, 1)), source.question(1).id());
        assertEquals(new EntryId(new UUID(1, 3)), source.report(2));
    }

    @Test
    void aSourceThatIsNotConfiguredIsRefused() {
        var other = SourceFixture.key("other", Optional.empty());

        assertEquals(new Reason.UnknownSource(other),
                assertThrows(Refused.class, () -> source.kiblet.forSource(other)).reason());
    }

    /** Files of the size that is allowed must not hold up the store. */
    @Test
    void aRecordWithManyDecisionsIsNotSlow() {
        var many = IntStream.rangeClosed(1, 20_000).mapToObj(n -> n + ". a").collect(Collectors.joining("\n"));
        source.put(1, "Accepted.", many).put(2, UNCLEAR, "We do.");
        assertTimeout(source::read);
        assertTimeout(() -> source.answer(1, true));
        assertTimeout(source.put(1, "Accepted. More.", many)::read);
    }

    private static void assertTimeout(Executable call) {
        assertTimeoutPreemptively(Duration.ofSeconds(10), call);
    }
}
