// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core;

import static dev.ocelle.kiblet.core.DeskFixture.ALICE;
import static dev.ocelle.kiblet.core.DeskFixture.APPLE;
import static dev.ocelle.kiblet.core.DeskFixture.BANANA;
import static dev.ocelle.kiblet.core.DeskFixture.NOW;
import static dev.ocelle.kiblet.core.DeskFixture.NOWHERE;
import static dev.ocelle.kiblet.core.DeskFixture.ROBOT;
import static dev.ocelle.kiblet.core.SourceFixture.TEAM;
import static dev.ocelle.kiblet.core.SourceFixture.THREE;
import static dev.ocelle.kiblet.core.SourceFixture.key;
import static dev.ocelle.kiblet.core.SourceFixture.path;
import static dev.ocelle.kiblet.core.SourceFixture.text;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.EntryId;
import dev.ocelle.kiblet.core.source.LinkForm;
import dev.ocelle.kiblet.core.source.Point;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.source.Standing.How;
import dev.ocelle.kiblet.core.store.KnownRecord;
import dev.ocelle.kiblet.core.store.KnownSource;
import dev.ocelle.kiblet.core.store.Mark;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.ReportKind;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** What the desks show of records, "dealt with", answers, and every refusal. */
class RecordsTest {

    private static final EntryId NO_REPORT = new EntryId(new UUID(9, 3));
    private static final QuestionId NO_QUESTION = new QuestionId(new UUID(9, 4));
    private static final String UNCLEAR = "Accepted. Supersedes ADR-0001 in part.";
    private static final SourceKey OF_APPLE = key("apples", Optional.of(APPLE));
    private static final SourceKey OF_BANANA = key("bananas", Optional.of(BANANA));

    private final SourceFixture source = new SourceFixture();

    private static Source source(SourceKey key) {
        return new Source(key, false, Optional.empty());
    }

    private static List<String> names(List<WaitingReport> reports) {
        return reports.stream().map(report -> report.record().source() + " " + report.record().number()).toList();
    }

    private List<KnownSource> stored() {
        return source.store.ask(new Owner(ALICE), view -> view.sources());
    }

    private KnownRecord stored(int number) {
        return stored().stream().flatMap(known -> known.records().stream())
                .filter(record -> record.newest().number() == number).findFirst().orElseThrow();
    }

    private void assertRefused(Reason expected, Runnable call) {
        var before = stored();
        assertEquals(expected, assertThrows(Refused.class, call::run).reason());
        assertEquals(before, stored());
    }

    /** A report that this desk cannot list is refused as a made-up one is; only the id that was sent differs. */
    private void assertUnknown(ProjectDesk desk, EntryId report) {
        assertRefused(new Reason.UnknownReport(NO_REPORT), () -> desk.dealtWith(NO_REPORT));
        assertRefused(new Reason.UnknownReport(report), () -> desk.dealtWith(report));
    }

    // Who sees what

    @Test
    void aProjectGetsItsOwnSourcesAndThoseForAllInTheOrderOfTheSettings() {
        source.configure(source(OF_BANANA), source(TEAM), source(OF_APPLE));
        source.put(10, "Accepted.", "We do.").put(2, "Accepted.", "We do.");
        source.files.put("adr/10.md", source.files.remove(path(10)));
        for (var key : List.of(OF_APPLE, TEAM, OF_BANANA)) {
            source.readOnce(key);
        }

        assertEquals(List.of("team 2", "team 10", "apples 2", "apples 10"), names(source.apple.reports()));
        assertEquals(List.of("bananas 2", "bananas 10", "team 2", "team 10"), names(source.banana.reports()));
        assertEquals(List.of("bananas", "team", "apples"),
                source.owner.sources().stream().map(SourceView::name).toList());
        assertUnknown(source.apple, source.banana.reports().getFirst().id());
    }

    /** The store gives a project only what is for it. Should one not do so, the core still shows nothing of another. */
    @Test
    void aReportOfAnotherProjectThatAStoreGivesIsNotListed() {
        source.configure(source(OF_BANANA));
        source.put(1, "Accepted.", "We do.").readOnce(OF_BANANA);
        var ofBanana = source.store.ask(BANANA, ProjectView::reports);
        var records = new Records(List.of(source(OF_BANANA)));

        assertEquals(1, records.reports(source.banana.project(), ofBanana).size());
        assertEquals(List.of(), records.reports(source.apple.project(), ofBanana));
    }

    @Test
    void aPublicProjectGetsOnlyWhatIsOpenToPublicProjectsNow() {
        source.put(1, "Accepted.", "We do.").read();
        var report = source.report(1);
        source.desks.setPublic(APPLE, true);

        assertEquals(List.of(), source.apple.reports());
        assertUnknown(source.apple, report);
        assertEquals(1, source.banana.reports().size());

        source.configure(new Source(TEAM, true, Optional.empty()));
        assertEquals(report, source.report(1));
        source.apple.dealtWith(report);
        assertEquals(List.of(), source.apple.reports());
    }

    @Test
    void aSourceThatIsNoLongerConfiguredIsNotShownAndComesBack() {
        source.put(1, "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.").read();
        var report = source.report(1);
        var question = source.question(2).id();

        source.configure();
        assertEquals(List.of(), source.apple.reports());
        assertEquals(List.of(), source.owner.sources());
        assertUnknown(source.apple, report);
        assertRefused(new Reason.UnknownReport(report), () -> source.owner.dealtWith(report));
        assertRefused(new Reason.UnknownQuestion(question), () -> source.owner.answer(question, NO_REPORT, true));

        source.configure(source(TEAM));
        assertEquals(report, source.report(1));
        assertEquals(question, source.question(2).id());
    }

    @Test
    void aSourceThatWasNeverReadIsShownEmpty() {
        assertEquals(List.of(new SourceView("team", Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), List.of(), List.of(), List.of())), source.owner.sources());
    }

    @Test
    void twoSourcesWithOneKeyAreAMistake() {
        assertThrows(IllegalArgumentException.class, () -> source.configure(source(TEAM), source(TEAM)));
    }

    @Test
    void anUnknownProjectIsRefusedFirst() {
        var nowhere = source.kiblet.forProject(NOWHERE, ROBOT);

        assertRefused(new Reason.UnknownProject(NOWHERE), nowhere::reports);
        assertRefused(new Reason.UnknownProject(NOWHERE), () -> nowhere.dealtWith(NO_REPORT));
    }

    // What is in a report and in a question

    @Test
    void aReportHasTheRecordAndALinkOfTheFormInTheSettings() {
        source.configure(new Source(TEAM, false, Optional.of(new LinkForm("https://x.test/{revision}/{file}"))));
        source.put(1, "Accepted.", "We do.").readOnce();

        assertEquals(new WaitingReport.Shown("team", 1, "ADR-0001: Rule 1",
                        List.of(new WaitingReport.Decision(Point.WHOLE, How.COUNTS,
                                List.of())),
                        "r1", path(1), text(1, "active", "Accepted.", "We do."),
                        "https://x.test/r1/adr/0001-r.md"),
                source.apple.reports().getFirst().record());
        assertEquals(source.apple.reports(), source.team().reports().stream()
                .map(report -> new WaitingReport(report.id(), report.report(), report.record(), Optional.empty()))
                .toList());
    }

    @Test
    void theOwnerSeesSinceWhenAReportOrAQuestionWaitsAndAProjectDoesNot() {
        var asked = source.time;
        source.put(1, "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.").readOnce();

        source.time = asked.plusSeconds(60);
        source.put(1, "Accepted.", "We still do.").remove(2).readOnce();
        source.time = asked.plusSeconds(120);
        // The old question comes back with its file, and newer words of record 1 that change nothing.
        source.put(1, "Accepted.", "We still  do.").put(2, "draft", "Accepted.", "We do.").readOnce();

        assertEquals(Optional.of(asked.plusSeconds(60)), source.team().reports().getFirst().since());
        assertEquals(Optional.empty(), source.apple.reports().getFirst().since());
        assertEquals(asked, source.question(2).since());
    }

    @Test
    void everyRecordThatReplacedIsNamed() {
        source.put(1, "Accepted.", THREE).read();
        source.put(2, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.")
                .put(3, "Accepted. Supersedes ADR-0001.", "We do.").read();

        assertEquals("1 NO_LONGER_COUNTS: 1 NO_LONGER_COUNTS by 2 and 3, 2 NO_LONGER_COUNTS by 3, "
                + "3 NO_LONGER_COUNTS by 3", source.reports().getFirst());
    }

    @Test
    void aProjectSeesThatADecisionWaitsButNotWhy() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.")
                .read();

        var report = source.apple.reports().getFirst();
        assertEquals("1 NEW: 1 COUNTS, 2 WAITS, 3 COUNTS", SourceFixture.says(report));
        assertFalse(report.toString().contains("Reverses"), report.toString());
        assertFalse(report.toString().contains(source.question(1).id().value().toString()), report.toString());
    }

    @Test
    void aQuestionHasEveryReasonInPlainWordsWithItsSentence() {
        source.put(1, "Accepted. Withdrawn in part.", THREE)
                .put(2, "Accepted. Reverses decision 2 of ADR-0001 for now.", "We do.")
                .put(3, "Accepted. Supersedes decision 1 of ADR-0001.", "We do.").read();

        assertEquals(List.of(
                "whole: The page status and the text of \"Status\" do not agree.",
                "whole: Its sentence is not clear, or the record that it names is missing or cannot be read."
                        + " / Withdrawn in part.",
                "2: ADR-2 says something about it that is not clear. / Reverses decision 2 of ADR-0001 for now."),
                source.reasons(1));
        assertEquals(List.of(Point.WHOLE, Point.of(2), Point.of(3)), source.question(1).about());
        assertEquals("1 NO_LONGER_COUNTS by 3, 2 WAITS, 3 WAITS",
                SourceFixture.decisions(source.question(1).record()));

        source.put(1, "Accepted.", THREE).put(3, "Accepted.", "We do.").read();
        assertEquals("1: ADR-3 replaced it before, but does not any more. / Supersedes decision 1 of ADR-0001.",
                source.reasons(1).getFirst());

        source.put(2, "Accepted. " + IntStream.range(0, 21).mapToObj(n -> "Reverses ADR-0001 in part " + n + ".")
                .collect(Collectors.joining(" ")), "We do.").read();
        assertEquals("whole: There are too many reasons to show each.",
                source.reasons(1).getFirst().split(" / ")[0]);
    }

    @Test
    void aQuestionSaysWhatDiffersFromTheLastReport() {
        source.put(1, "Accepted.", THREE).read();
        source.put(1, "Accepted.", "1. One.\n2. Zwei.\n3. Three.").put(2, UNCLEAR, "We do.").read();

        assertEquals(List.of(2), source.question(1).differs().decisions());
        assertEquals(List.of(1, 2, 3), source.question(1).differs().standings());
    }

    // Dealt with

    @Test
    void theMarkOfAProjectEndsTheWaitForThisProjectOnly() {
        source.put(1, "Accepted.", "We do.").read();
        var report = source.report(1);

        source.apple.dealtWith(report);
        source.time = NOW.plusSeconds(5);
        source.apple.dealtWith(report);

        assertEquals(List.of(), source.apple.reports());
        assertEquals(1, source.banana.reports().size());
        assertEquals(1, source.team().reports().size());
        assertEquals(List.of(new Mark(Optional.of(APPLE), ROBOT, NOW)), stored(1).marks());
        source.readAgain();
    }

    @Test
    void theMarkOfTheOwnerEndsTheWaitForAllAlsoForALaterProject() {
        source.put(1, "Accepted.", "We do.").read();
        var report = source.report(1);

        source.owner.dealtWith(report);
        source.time = NOW.plusSeconds(5);
        source.owner.dealtWith(report);

        assertEquals(List.of(new Mark(Optional.empty(), ALICE, NOW)), stored(1).marks());
        var cherry = new ProjectId("cherry");
        source.owner.makeProject(cherry, "Cherry", Set.of());
        assertEquals(List.of(), source.kiblet.forProject(cherry, ROBOT).reports());
        assertEquals(List.of(), source.banana.reports());
        assertEquals(List.of(), source.team().reports());
        source.apple.dealtWith(report);
    }

    @Test
    void theMarkOfTheOnlyProjectOfASourceEndsItsWaitForTheOwnerToo() {
        source.configure(source(OF_APPLE));
        source.put(1, "Accepted.", "We do.").readOnce(OF_APPLE);

        source.apple.dealtWith(source.report(1));

        assertEquals(List.of(), source.owner.sources().getFirst().reports());
    }

    @Test
    void aHeldOrReplacedReportIsUnknown() {
        source.put(1, "Accepted.", "We do.").read();
        var first = source.report(1);
        source.put(1, "Accepted.", "We don't.").read();
        assertUnknown(source.apple, first);
        assertRefused(new Reason.UnknownReport(first), () -> source.owner.dealtWith(first));

        var second = source.report(1);
        source.put(2, UNCLEAR, "We do.").read();
        assertUnknown(source.apple, second);
        assertRefused(new Reason.UnknownReport(second), () -> source.owner.dealtWith(second));
        assertRefused(new Reason.UnknownReport(NO_REPORT), () -> source.owner.dealtWith(NO_REPORT));
    }

    @Test
    void anEntryWithoutAReportIsUnknown() {
        source.put(1, "Accepted.", "We do.").read();
        source.put(1, "**Accepted.**", "We do.").read();

        assertUnknown(source.apple, stored(1).newest().id());
    }

    @Test
    void aReportThatWaitsAgainWaitsOnlyForThoseWhoHadNotDealtWithIt() {
        source.put(1, "Accepted.", "We do.").read();
        var report = source.report(1);
        source.apple.dealtWith(report);

        source.put(1, "superseded", "Accepted.", "We do.").read();
        assertEquals(List.of(), source.banana.reports());
        source.put(1, "Accepted.", "We do.").read();

        assertEquals(List.of(), source.apple.reports());
        assertEquals(List.of(report), source.banana.reports().stream().map(WaitingReport::id).toList());
    }

    // Answers

    @Test
    void anAnswerIsKeptWithPersonAndTime() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        source.time = NOW.plusNanos(456_789);
        var question = source.answer(1, true);

        var answer = new Answer(true, ALICE, NOW);
        assertEquals(answer, stored(1).answers().get(question));
        assertRefused(new Reason.QuestionAnswered(answer), () -> source.owner.answer(question, NO_REPORT, false));
    }

    @Test
    void onlyTheQuestionThatARecordHasNowCanBeAnswered() {
        assertRefused(new Reason.UnknownQuestion(NO_QUESTION), () -> source.owner.answer(NO_QUESTION, NO_REPORT, true));

        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        var old = source.question(1).id();
        source.put(2, "Accepted. Supersedes ADR-0001 for some.", "We do.").read();
        assertRefused(new Reason.UnknownQuestion(old), () -> source.owner.answer(old, NO_REPORT, true));

        var closed = source.answer(1, false);
        source.put(2, "Accepted.", "We do.").read();
        assertRefused(new Reason.QuestionAnswered(new Answer(false, ALICE, NOW)),
                () -> source.owner.answer(closed, NO_REPORT, true));

        source.put(2, UNCLEAR, "We do.").read();
        var before = source.question(1).id();
        source.remove(1).read();
        assertRefused(new Reason.UnknownQuestion(before), () -> source.owner.answer(before, NO_REPORT, true));
    }

    // A yes counts only for what the person saw

    private void assertChanged(SourceView.Question seen) {
        assertRefused(new Reason.RecordChanged(), () -> source.owner.answer(seen.id(), seen.entry(), true));
        assertRefused(new Reason.RecordChanged(), () -> source.owner.answer(seen.id(), seen.entry(), false));
        var now = source.question(1);
        assertEquals(seen.id(), now.id());
        source.owner.answer(now.id(), now.entry(), true);
    }

    @Test
    void anAnswerToAnEntryWithOtherTextIsRefused() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        var seen = source.question(1);

        source.put(1, "Accepted. More.", "We do.").read();

        assertChanged(seen);
    }

    /** The question is still about decision 1 alone, but decision 2 has another reason now. */
    @Test
    void anAnswerToAnEntryWithOtherReasonsIsRefused() {
        source.put(1, "Accepted.", THREE).put(2, "Accepted. Reverses decision 1 of ADR-0001 for now.", "We do.")
                .read();
        var seen = source.question(1);

        source.put(3, "Accepted. Supersedes decision 2 of ADR-0001.", "We do.").read();

        assertChanged(seen);
    }

    /** Another reason of the decision in question makes another question; the store does not give the old one. */
    @Test
    void anAnswerToAQuestionWithAnotherReasonIsRefused() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        var seen = source.question(1);

        source.put(2, "Accepted. Supersedes ADR-0001 for some.", "We do.").read();

        assertRefused(new Reason.UnknownQuestion(seen.id()),
                () -> source.owner.answer(seen.id(), seen.entry(), true));
    }

    @Test
    void anAnswerWithAMadeUpEntryOrThatOfAnotherRecordIsRefused() {
        source.put(1, "draft", "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.").read();
        var question = source.question(1).id();

        for (var wrong : List.of(NO_REPORT, source.question(2).entry())) {
            assertRefused(new Reason.RecordChanged(), () -> source.owner.answer(question, wrong, true));
        }
    }

    @Test
    void anAnsweredQuestionGivesItsAnswerWhateverWasSeen() {
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").read();
        var seen = source.question(1);
        source.answer(1, true);
        var answered = new Reason.QuestionAnswered(new Answer(true, ALICE, NOW));

        assertRefused(answered, () -> source.owner.answer(seen.id(), seen.entry(), true));
        assertRefused(answered, () -> source.owner.answer(seen.id(), stored(1).newest().id(), true));

        source.remove(1).read();
        assertRefused(answered, () -> source.owner.answer(seen.id(), seen.entry(), true));

        source.put(1, "Accepted.", "We do.").put(2, "Accepted.", "We do.").read();
        assertEquals(List.of(), source.questions());
        assertRefused(answered, () -> source.owner.answer(seen.id(), seen.entry(), true));

        source.configure();
        assertRefused(new Reason.UnknownQuestion(seen.id()),
                () -> source.owner.answer(seen.id(), seen.entry(), true));
    }

    @Test
    void aMissingFileIsAnsweredAsItWasSeen() {
        source.put(1, "Accepted.", "We do.").read();
        source.remove(1).read();
        var seen = source.question(1);
        assertRefused(new Reason.RecordChanged(), () -> source.owner.answer(seen.id(), NO_REPORT, true));

        source.owner.answer(seen.id(), seen.entry(), true);

        assertEquals(List.of("1 NEW: whole COUNTS"), source.reports());
    }

    @Test
    void anAnswerInOneSourceChangesNothingInAnother() {
        source.configure(source(TEAM), source(OF_APPLE));
        source.put(1, "Accepted.", "We do.").put(2, UNCLEAR, "We do.").readOnce(OF_APPLE);
        source.readOnce(TEAM);

        var question = source.owner.sources().getFirst().questions().getFirst();
        source.owner.answer(question.id(), question.entry(), true);

        assertEquals(List.of("team 1", "team 2", "apples 2"), names(source.apple.reports()));
        assertEquals(1, source.owner.sources().getLast().questions().size());
    }

    // A text from a time with other rules

    @Test
    void aStoredTextThatCannotBeReadTodayHasItsNumberAsTitleAndDiffers() {
        var question = new QuestionId(new UUID(7, 1));
        source.store.change(TEAM, changes -> {
            changes.noticed(NOW, new Noticed(new EntryId(new UUID(7, 2)), 1, "a.md", "r0", "old", "standings 1\n"
                    + "whole COUNTS given\n", Optional.of(ReportKind.NEW), Optional.empty()));
            changes.noticed(NOW, new Noticed(new EntryId(new UUID(7, 3)), 2, "b.md", "r0", "old", "standings 1\n"
                    + "whole WAITS\n  STATUSES -\n", Optional.empty(), Optional.of(question)));
            return null;
        });
        assertEquals("1", source.apple.reports().getFirst().record().title());

        source.put(1, "Accepted.", "We do.").put(2, "draft", "Accepted.", "We do.").read();

        assertEquals(List.of("1 CHANGED: whole COUNTS"), source.reports());
        assertTrue(source.apple.reports().getFirst().report().differs().title());
        assertFalse(question.equals(source.question(2).id()));
    }
}
