// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.ocelle.kiblet.core.store.Store;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Event;

/** The contract notices each broken store, and says what is wrong with it. */
class BrokenStoresTest {

    /** The broken store that the contract runs against. */
    private static Supplier<Supplier<Store>> mistake;

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenStore extends StoreContract {

        @Override
        protected Supplier<Store> newPlace() {
            return mistake.get();
        }
    }

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenSourceStore extends SourceRecordsContract {

        @Override
        protected Supplier<Store> newPlace() {
            return mistake.get();
        }
    }

    @Test
    void noticesAStoreThatForgetsTheHistory() {
        assertFailures(BrokenStores::forgetsTheHistory, Map.ofEntries(
                Map.entry("aChangeReadsWhatItHasAddedAndEachActBecomesOneEntry",
                        "a change does not see the act it added"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "history() has the wrong number"),
                Map.entry("textThatTheCoreRefusesTodayComesBackAsGiven",
                        "history() has the wrong number"),
                Map.entry("aStoredChangeIsSeenByEveryLaterCallAlsoAfterOpeningAgain",
                        "history() has the wrong number"),
                Map.entry("anOwnerChangeThatThrowsAfterSeveralActsStoresNothing",
                        "history() has the wrong number"),
                Map.entry("aProjectChangeThatThrowsStoresNothing",
                        "history() has the wrong number"),
                Map.entry("twoChangesOfTheOwnerRunOneAfterTheOther",
                        "both changes must be stored"),
                Map.entry("aChangeOfAProjectAndOneOfTheOwnerRunOneAfterTheOther",
                        "both changes must be stored")));
    }

    @Test
    void noticesAStoreThatKeepsHalfAChange() {
        assertFailures(BrokenStores::keepsHalfAChange, Map.ofEntries(
                Map.entry("anOwnerChangeThatThrowsAfterSeveralActsStoresNothing",
                        "history() has the wrong number"),
                Map.entry("aProjectChangeThatThrowsStoresNothing",
                        "history() has the wrong number")));
    }

    @Test
    void noticesAStoreThatForgetsLinks() {
        assertFailures(BrokenStores::forgetsLinks, Map.ofEntries(
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "history() differs at entry 4")));
    }

    @Test
    void noticesAStoreThatMixesProjects() {
        assertFailures(BrokenStores::mixesProjects, Map.ofEntries(
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "the view of project banana in a question has the wrong rules")));
    }

    @Test
    void noticesAStoreThatLosesAnEffect() {
        assertFailures(BrokenStores::losesAnEffect, Map.ofEntries(
                Map.entry("aChangeOfTheOwnerSeesStatesAndAnswersAlsoOfItsOwnApproval",
                        "rules() differs for rule"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "history() differs at entry 14"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "differs for rule")));
    }

    @Test
    void noticesAStoreThatAnswersOneQuestionFromTwoMoments() {
        assertFailures(BrokenStores::answersFromTwoMoments, Map.ofEntries(
                Map.entry("everythingOneQuestionOfTheOwnerReadsIsFromOneMoment",
                        "one question of the owner read from two moments"),
                Map.entry("everythingOneQuestionOfAProjectReadsIsFromOneMoment",
                        "one question of a project read from two moments")));
    }

    @Test
    void noticesAStoreThatRunsTwoChangesAtOnce() {
        assertFailures(BrokenStores::runsTwoChangesAtOnce, Map.ofEntries(
                Map.entry("twoChangesOfTheOwnerRunOneAfterTheOther",
                        "the second change ran its function before the first change was stored"),
                Map.entry("aChangeOfAProjectAndOneOfTheOwnerRunOneAfterTheOther",
                        "the second change ran its function before the first change was stored")));
    }

    @Test
    void noticesAStoreThatForgetsThatAPublicProjectStartsAfresh() {
        assertFailures(BrokenStores::forgetsThatAPublicProjectStartsAfresh, Map.ofEntries(
                Map.entry("aProposalFromBeforeTheProjectBecamePublicIsNotItsOwn",
                        "the view of project apple in a question differs for rule"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "the view of project apple in a question differs for rule"),
                Map.entry("onlyTheNewestTimeInPublicCounts",
                        "the view of project apple in a question differs for rule"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "the view of project apple in a question differs for rule")));
    }

    @Test
    void noticesAStoreThatStartsAfreshAtEveryChange() {
        assertFailures(BrokenStores::startsAfreshAtEveryChange, Map.ofEntries(
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "the view of project apple in a question differs for rule")));
    }

    @Test
    void noticesAStoreThatMixesTwoSources() {
        assertSourceFailures(BrokenStores::mixesTwoSources, Map.ofEntries(
                Map.entry("sourcesThatDifferInOnePartOfTheKeyShareNothing",
                        "a reader does not see exactly its own source")));
    }

    @Test
    void noticesAStoreThatForgetsAMark() {
        assertSourceFailures(BrokenStores::forgetsAMark, Map.ofEntries(
                Map.entry("everyAskerHasAMarkOfItsOwn",
                        "reports() of project apple differs"),
                Map.entry("aRuleEntryAndAMarkAreStoredTogetherOrNotAtAll",
                        "the number of marks"),
                Map.entry("dealtWithIsTrueForAMarkOfTheAskerOrOfTheOwner",
                        "a change of a project does not see its mark"),
                Map.entry("theMarksAreThoseOfTheLastReport",
                        "reports() of project apple differs"),
                Map.entry("aSecondMarkOfTheSameAskerChangesNothing",
                        "a second mark of an asker must change nothing")));
    }

    @Test
    void noticesAStoreThatKeepsAnAnswerWithoutTheAnswer() {
        assertSourceFailures(BrokenStores::keepsAnAnswerWithoutTheAnswer, Map.ofEntries(
                Map.entry("anAnswerIsOnlyAtItsOwnRecordAndSource",
                        "an answer is not only at its own record and source"),
                Map.entry("anAnswerStoresTheEntryAndWithItTheAnswer",
                        "an answer must store its entry and the answer")));
    }

    @Test
    void noticesAStoreThatShowsAnotherProjectsReport() {
        assertSourceFailures(BrokenStores::showsAnotherProjectsReport, Map.ofEntries(
                Map.entry("aProjectSeesTheReportsOfItsSourcesAndOfThoseForAll",
                        "reports() of project banana differs"),
                Map.entry("dealtWithIsTrueForAMarkOfTheAskerOrOfTheOwner",
                        "reports() of project banana differs"),
                Map.entry("sourcesThatDifferInOnePartOfTheKeyShareNothing",
                        "reports() of project banana differs"),
                Map.entry("theMarksAreThoseOfTheLastReport",
                        "reports() of project apple differs")));
    }

    @Test
    void noticesAStoreThatPassesOverTheProjectOfASource() {
        assertSourceFailures(BrokenStores::passesOverTheProjectOfASource, Map.ofEntries(
                Map.entry("sourcesThatDifferInOnePartOfTheKeyShareNothing",
                        "reports() of project apple differs")));
    }

    @Test
    void noticesAStoreThatEndsATextAtACharacterZero() {
        assertSourceFailures(() -> BrokenStores.cutsTexts(text -> text.split("\0", 2)[0]), Map.ofEntries(
                Map.entry("everyEntryComesBackAsStoredAlsoAfterOpeningAgain",
                        "known() differs from what was stored")));
    }

    @Test
    void noticesAStoreThatCutsLongTexts() {
        assertSourceFailures(() -> BrokenStores.cutsTexts(text -> text.substring(0, Math.min(text.length(), 65_535))),
                Map.ofEntries(
                        Map.entry("everyEntryComesBackAsStoredAlsoAfterOpeningAgain",
                                "known() differs from what was stored"),
                        Map.entry("theStateIsTheLastOneStored",
                                "the state differs from the last one stored")));
    }

    @Test
    void noticesAStoreThatGivesTheTimeOfTheNewestEntry() {
        assertSourceFailures(BrokenStores::givesTheTimeOfTheNewestEntry, Map.ofEntries(
                Map.entry("aReportHasTheTimeOfItsEntryAndAQuestionTheTimeItWasFirstAsked",
                        "the time of the report")));
    }

    private static void assertFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenStore.class, store, expected);
    }

    private static void assertSourceFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenSourceStore.class, store, expected);
    }

    /**
     * Runs the contract against the store. Exactly the expected tests must fail, each with a message that holds
     * the expected words.
     */
    private static void assertFailures(Class<?> contract, Supplier<Supplier<Store>> store,
            Map<String, String> expected) {
        mistake = store;
        try {
            var failures = EngineTestKit.engine("junit-jupiter")
                    .selectors(selectClass(contract))
                    .execute()
                    .testEvents()
                    .failed()
                    .stream()
                    .collect(Collectors.toMap(BrokenStoresTest::test, BrokenStoresTest::message));

            assertEquals(expected.keySet(), failures.keySet(), () -> "other tests failed: " + failures);
            expected.forEach((test, words) -> assertTrue(failures.get(test).contains(words),
                    () -> test + " failed for another reason: " + failures.get(test)));
        } finally {
            mistake = null;
        }
    }

    private static String test(Event event) {
        var source = event.getTestDescriptor().getSource().orElseThrow();
        return ((MethodSource) source).getMethodName();
    }

    private static String message(Event event) {
        return event.getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow().getMessage();
    }
}
