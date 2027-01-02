// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.store.Store;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.Filter;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.launcher.TagFilter;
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

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenExceptionStore extends ExceptionsContract {

        @Override
        protected Supplier<Store> newPlace() {
            return mistake.get();
        }
    }

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenMapStore extends MapContract {

        @Override
        protected Supplier<Store> newPlace() {
            return mistake.get();
        }
    }

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenFeed extends FeedContract {

        @Override
        protected Supplier<Store> newPlace() {
            return mistake.get();
        }
    }

    @Test
    void noticesAStoreThatForgetsTheHistory() {
        assertFailures(BrokenStores::forgetsTheHistory, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "has the wrong number"),
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "waiting() of apple"),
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
                Map.entry("aChangeReadsWhatItHasAddedAndEachActBecomesOneEntry",
                        "a change does not see the act it added"),
                Map.entry("twoChangesOfTheOwnerRunOneAfterTheOther",
                        "both changes must be stored"),
                Map.entry("aChangeOfAProjectAndOneOfTheOwnerRunOneAfterTheOther",
                        "both changes must be stored"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "approved() of apple"),
                Map.entry("aProposalOfAPrivateProjectIsItsOwn",
                        "waiting() of apple"),
                Map.entry("aProposalOfAPublicProjectIsItsOwn",
                        "waiting() of apple"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "waiting() of apple"),
                Map.entry("aProjectThatIsPrivateAgainHasAllItsProposals",
                        "waiting() of apple"),
                Map.entry("onlyTheNewestTimeInPublicCounts",
                        "waiting() of apple"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "waiting() of apple"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "approved() of apple"),
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "waiting() of apple"),
                Map.entry("whatAnotherProjectProposedForAllIsNotGivenWithoutAYes",
                        "approved() of banana"),
                Map.entry("aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind",
                        "waiting() of apple"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "waiting() of apple"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "waiting() of apple"),
                Map.entry("searchWordsComeBackAsGivenWithEveryVersion",
                        "history() has the wrong number"),
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "waiting() of banana"),
                Map.entry("whatOnlyASourceOrALinkSaysFindsNothing",
                        "approved() of apple")));
    }

    @Test
    void noticesAStoreThatKeepsHalfAChange() {
        assertFailures(BrokenStores::keepsHalfAChange, Map.ofEntries(
                Map.entry("anOwnerChangeThatThrowsAfterSeveralActsStoresNothing",
                        "history() has the wrong number"),
                Map.entry("aProjectChangeThatThrowsStoresNothing",
                        "history() has the wrong number"),
                Map.entry("aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind",
                        "what apple finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatForgetsLinks() {
        assertFailures(BrokenStores::forgetsLinks, Map.ofEntries(
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "history() differs at entry 4")));
    }

    @Test
    void noticesAStoreThatForgetsWhatAVersionWasMadeFrom() {
        assertFailures(BrokenStores::forgetsWhatAVersionWasMadeFrom, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "history() differs at entry 2"),
                Map.entry("aVersionMadeFromSeveralRecordsNamesEach",
                        "what the version was made from")));
    }

    @Test
    void noticesAStoreThatMixesProjects() {
        assertFailures(BrokenStores::mixesProjects, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "rule() of banana"),
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "rule() of banana"),
                Map.entry("anOwnProposalForAnotherProjectIsNotFoundByIt",
                        "rule() of cherry"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "rule() of banana"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "rule() of banana"),
                Map.entry("aProposalOfAPrivateProjectIsItsOwn",
                        "rule() of banana"),
                Map.entry("aProposalFromBeforeTheProjectBecamePublicIsNotItsOwn",
                        "rule() of banana"),
                Map.entry("aProposalOfAPublicProjectIsItsOwn",
                        "rule() of banana"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "rule() of banana"),
                Map.entry("aProjectThatIsPrivateAgainHasAllItsProposals",
                        "rule() of banana"),
                Map.entry("onlyTheNewestTimeInPublicCounts",
                        "rule() of banana"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "rule() of banana"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "rule() of banana"),
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "rule() of banana"),
                Map.entry("whatAnotherProjectProposedForAllIsNotGivenWithoutAYes",
                        "rule() of cherry"),
                Map.entry("aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind",
                        "rule() of banana"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "rule() of banana"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "rule() of banana"),
                Map.entry("searchWordsComeBackAsGivenWithEveryVersion",
                        "rule() of banana"),
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "rule() of cherry")));
    }

    @Test
    void noticesAStoreThatLosesAnEffect() {
        assertFailures(BrokenStores::losesAnEffect, Map.ofEntries(
                Map.entry("aChangeOfTheOwnerSeesStatesAndAnswersAlsoOfItsOwnApproval",
                        "rules() differs for rule"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "history() differs at entry 14"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "differs for rule"),
                Map.entry("whatIsFoundFollowsEachAct",
                        "what apple finds by: Sort the kurkuma lists first.")));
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
                        "the view of project apple in a question differs for rule"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "rule() of apple"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "rule() of apple")));
    }

    @Test
    void noticesAStoreThatStartsAfreshAtEveryChange() {
        assertFailures(BrokenStores::startsAfreshAtEveryChange, Map.ofEntries(
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "the view of project apple in a question differs for rule")));
    }

    @Test
    void noticesAStoreThatGivesAVersionOfAnotherProject() {
        assertFailures(BrokenStores::givesAVersionOfAnotherProject, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "version() of"),
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "version() of banana"),
                Map.entry("anOwnProposalForAnotherProjectIsNotFoundByIt",
                        "version() of apple"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "version() of apple"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "version() of apple"),
                Map.entry("aProposalOfAPrivateProjectIsItsOwn",
                        "version() of banana"),
                Map.entry("aProposalFromBeforeTheProjectBecamePublicIsNotItsOwn",
                        "version() of banana"),
                Map.entry("aProposalOfAPublicProjectIsItsOwn",
                        "version() of banana"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "version() of banana"),
                Map.entry("aProjectThatIsPrivateAgainHasAllItsProposals",
                        "version() of banana"),
                Map.entry("onlyTheNewestTimeInPublicCounts",
                        "version() of banana"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "version() of apple"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "version() of banana"),
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "version() of apple"),
                Map.entry("whatAnotherProjectProposedForAllIsNotGivenWithoutAYes",
                        "version 12 is not for apple"),
                Map.entry("aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind",
                        "version() of banana"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "version() of apple"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "version() of banana"),
                Map.entry("searchWordsComeBackAsGivenWithEveryVersion",
                        "version() of banana"),
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "version() of apple"),
                Map.entry("whatIsFoundFollowsEachAct",
                        "version() of apple")));
    }

    @Test
    void noticesAStoreThatGivesTheOldestSettledFirst() {
        assertFailures(BrokenStores::givesTheOldestSettledFirst, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "settled("),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "the last one stored is first"),
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "settled(2) of apple")));
    }

    @Test
    void noticesAStoreThatGivesAnEndedProposalBeforeARejectedOne() {
        assertFailures(BrokenStores::givesAnEndedProposalBeforeARejectedOne, Map.ofEntries(
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "rejected, then the rule, then the number")));
    }

    @Test
    void noticesAStoreThatStillWaitsForWhatWasBeforePublic() {
        assertFailures(BrokenStores::stillWaitsForWhatWasBeforePublic, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "waiting() of apple"),
                Map.entry("aProposalFromBeforeTheProjectBecamePublicIsNotItsOwn",
                        "waiting() of apple"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "waiting() of apple"),
                Map.entry("onlyTheNewestTimeInPublicCounts",
                        "waiting() of apple"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "waiting() of apple"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "waiting() of apple")));
    }

    @Test
    void noticesAStoreThatKnowsOnlyTheGivenVersions() {
        assertFailures(BrokenStores::knowsOnlyTheGivenVersions, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "waiting() of apple"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "waiting() of apple"),
                Map.entry("whoseARuleIsDependsOnItsFirstVersionAndOnNoOtherProject",
                        "waiting() of apple"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "waiting() of apple"),
                Map.entry("whatAnotherProjectProposedForAllIsNotGivenWithoutAYes",
                        "waiting() of banana"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "waiting() of banana")));
    }

    @Test
    void noticesAStoreThatGivesTheOwnerEveryVersionOfAnApprovedRule() {
        assertFailures(BrokenStores::givesTheOwnerEveryVersionOfAnApprovedRule, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "approved() of the owner"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "approved() of the owner"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "approved() of the owner"),
                Map.entry("whatAnotherProjectProposedForAllIsNotGivenWithoutAYes",
                        "approved() of the owner"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "approved() of the owner"),
                Map.entry("whatIsFoundFollowsEachAct",
                        "approved() of the owner")));
    }

    @Test
    void noticesAStoreThatGivesTheOwnerNothingOfAClosedRule() {
        assertFailures(BrokenStores::givesTheOwnerNothingOfAClosedRule, Map.ofEntries(
                Map.entry("whatAVersionWasMadeFromComesBackWithItInEveryState",
                        "now() of the owner"),
                Map.entry("everyKindOfActComesBackWithEveryFieldAfterOpeningAgain",
                        "now() of the owner"),
                Map.entry("aProjectSeesOnlyVersionsForItAndTheFactsAreAboutTheWholeRule",
                        "now() of the owner"),
                Map.entry("theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring",
                        "now() of the owner"),
                Map.entry("ofClosedProposalsWithOneDigestARejectedOneComesFirst",
                        "now() of the owner"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "now() of the owner"),
                Map.entry("whatIsFoundFollowsEachAct",
                        "now() of the owner")));
    }

    @Test
    void findsNothingWrongWithTheSearchThatTheBrokenOnesChange() {
        assertSearchFailures(BrokenStores::searchesAsItShould, Map.of());
    }

    /** The port promises neither the order nor what is left out, so the contract must not ask for Kiblet's own. */
    @Test
    void findsNothingWrongWithASearchThatRanksInItsOwnWay() {
        assertSearchFailures(BrokenStores::ranksInItsOwnWay, Map.of());
    }

    /** So no story about the list is content with an empty one. */
    @Test
    void noticesAStoreThatFindsNothingForAProject() {
        assertSearchFailures(BrokenStores::findsNothingForAProject, Map.ofEntries(
                Map.entry("aYesForAnotherProjectChangesNothingInTheList",
                        "its own proposals: nothing"),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "kurkuma recipe at time 0"),
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what apple finds by: Sort the kurkuma lists first."),
                Map.entry("whatOnlyASourceOrALinkSaysFindsNothing",
                        "what apple finds by: two"),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "the rule that has the whole question"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "what apple finds by: Sort the kurkuma lists first."),
                Map.entry("aChangeFindsWhatItHasAddedAndAChangeThatThrowsLeavesNothingToFind",
                        "what apple finds by: Sort the kurkuma lists first."),
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "its own proposals: nothing"),
                Map.entry("anOwnProposalForAnotherProjectIsNotFoundByIt",
                        "what banana finds by: Sort the kurkuma lists first."),
                Map.entry("whatIsFoundFollowsEachAct",
                        "what apple finds by: Sort the kurkuma lists first."),
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "what banana finds by: Keep every paprika table short."),
                Map.entry("theRuleThatIsLeftOutCountsForNothing",
                        "it is there"),
                Map.entry("theRightRuleIsAmongTheFirstTenAlsoForALongProposal",
                        "two words of the text")));
    }

    @Test
    void noticesAStoreThatNeverSearchesTheReason() {
        assertSearchFailures(BrokenStores::neverSearchesTheReason, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what apple finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatNeverSearchesTheReasonForTheOwner() {
        assertSearchFailures(BrokenStores::neverSearchesTheReasonForTheOwner, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what the owner finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatKeepsOnlyTheNewestSearchWords() {
        assertSearchFailures(BrokenStores::keepsOnlyTheNewestSearchWords, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what apple finds by: geel")));
    }

    @Test
    void noticesAStoreThatKeepsOnlyTheNewestSearchWordsForTheOwner() {
        assertSearchFailures(BrokenStores::keepsOnlyTheNewestSearchWordsForTheOwner, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what the owner finds by: geel")));
    }

    @Test
    void noticesAStoreThatFindsAHiddenRule() {
        assertSearchFailures(BrokenStores::findsAHiddenRule, Map.ofEntries(
                Map.entry("theReasonAndTheSearchWordsOfAnOlderVersionFindTheRule",
                        "what banana finds by: Sort the kurkuma lists first."),
                Map.entry("anOwnProposalForAnotherProjectIsNotFoundByIt",
                        "what banana finds by: Sort the kurkuma lists first."),
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "after a second one"),
                Map.entry("anOwnProposalIsFoundInEveryStateByItsProjectAlone",
                        "what banana finds by: Sort the kurkuma lists first."),
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "kurkuma recipe at time 1"),
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "alike() of apple"),
                Map.entry("whatIsFoundFollowsEachAct",
                        "what apple finds by: Sort the kurkuma lists first."),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside proposals of others for all, public: false"),
                Map.entry("whatOnlyASourceOrALinkSaysFindsNothing",
                        "alike() of banana")));
    }

    @Test
    void noticesAStoreThatFindsAnOwnProposalForAnotherProject() {
        assertSearchFailures(BrokenStores::findsAnOwnProposalForAnotherProject, Map.ofEntries(
                Map.entry("anOwnProposalForAnotherProjectIsNotFoundByIt",
                        "what apple finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatFindsBySearchWordsOfOthers() {
        assertSearchFailures(BrokenStores::findsBySearchWordsOfOthers, Map.ofEntries(
                Map.entry("searchWordsFindARuleOnlyForTheOwnerAndTheProjectThatSentThem",
                        "what apple finds by: Keep every paprika table short.")));
    }

    @Test
    void noticesAStoreThatFindsByTheSource() {
        assertSearchFailures(BrokenStores::findsByTheSource, Map.ofEntries(
                Map.entry("whatOnlyASourceOrALinkSaysFindsNothing",
                        "what apple finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatStillFindsWhatWasAllowedInPublic() {
        assertSearchFailures(BrokenStores::stillFindsWhatWasAllowedInPublic, Map.ofEntries(
                Map.entry("whatIsFoundFollowsEachAct",
                        "what banana finds by: Sort the kurkuma lists first."),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside rules that are no longer in force, public: true")));
    }

    @Test
    void noticesAStoreThatFindsWhatWasProposedBeforePublic() {
        assertSearchFailures(BrokenStores::findsWhatWasProposedBeforePublic, Map.ofEntries(
                Map.entry("eachTimeInPublicStartsAfreshAlsoForTheSearch",
                        "kurkuma recipe at time 1"),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside its own from before it was public")));
    }

    @Test
    void noticesAStoreThatMovesARuleAfterAHiddenYes() {
        assertSearchFailures(BrokenStores::movesARuleAfterAHiddenYes, Map.ofEntries(
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "after a hidden yes")));
    }

    @Test
    void noticesAStoreThatOrdersEqualsByTheirRealState() {
        assertSearchFailures(BrokenStores::ordersEqualsByTheirRealState, Map.ofEntries(
                Map.entry("aYesForAnotherProjectChangesNothingInTheList",
                        "after a public yes for another project"),
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "after a hidden yes")));
    }

    @Test
    void noticesAStoreThatOrdersEqualsByAYesForAnotherProject() {
        assertSearchFailures(BrokenStores::ordersEqualsByAYesForAnotherProject, Map.ofEntries(
                Map.entry("aYesForAnotherProjectChangesNothingInTheList",
                        "after a public yes for another project")));
    }

    @Test
    void noticesAStoreThatCountsOverAllRules() {
        assertSearchFailures(BrokenStores::countsOverAllRules, Map.ofEntries(
                Map.entry("aYesForAnotherProjectChangesNothingInTheList",
                        "after a public yes for another project"),
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "after a second one"),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside proposals of others for all, public: false")));
    }

    @Test
    void noticesAStoreThatWeighsAWordByHiddenRules() {
        assertSearchFailures(BrokenStores::weighsAWordByHiddenRules, Map.ofEntries(
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside proposals of others for all, public: false")));
    }

    @Test
    void noticesAStoreThatMeasuresByTheBestHiddenRule() {
        assertSearchFailures(BrokenStores::measuresByTheBestHiddenRule, Map.ofEntries(
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside proposals of others for all, public: false")));
    }

    @Test
    void noticesAStoreThatCutsBeforeItLeavesOutWhatIsHidden() {
        assertSearchFailures(BrokenStores::cutsBeforeItLeavesOutWhatIsHidden, Map.ofEntries(
                Map.entry("aYesForAnotherProjectChangesNothingInTheList",
                        "after a public yes for another project"),
                Map.entry("aHiddenYesChangesNothingInTheList",
                        "after a second one"),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside proposals of others for all, public: false")));
    }

    @Test
    void noticesAStoreThatStillFindsWhatWasReplaced() {
        assertSearchFailures(() -> BrokenStores.stillFindsWhatWas(State.REPLACED), Map.ofEntries(
                Map.entry("whatIsFoundFollowsEachAct",
                        "what apple finds by: Sort the kurkuma lists first.")));
    }

    @Test
    void noticesAStoreThatStillFindsWhatWasWithdrawn() {
        assertSearchFailures(() -> BrokenStores.stillFindsWhatWas(State.WITHDRAWN), Map.ofEntries(
                Map.entry("whatIsFoundFollowsEachAct",
                        "alike() of apple"),
                Map.entry("whatIsHiddenChangesNothingInTheList",
                        "beside rules that are no longer in force, public: false")));
    }

    @Test
    void noticesAStoreThatMixesTwoSources() {
        assertSourceFailures(BrokenStores::mixesTwoSources, Map.ofEntries(
                Map.entry("sourcesThatDifferInOnePartOfTheKeyShareNothing",
                        "a reader does not see exactly its own source"),
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "known() is only about the reader's own source")));
    }

    @Test
    void noticesAStoreThatForgetsAMark() {
        assertSourceFailures(BrokenStores::forgetsAMark, Map.ofEntries(
                Map.entry("aProjectGetsOnlyReportsThatMayBeNamed",
                        "reports() of project apple differs"),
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
                Map.entry("aProjectGetsOnlyReportsThatMayBeNamed",
                        "reports() of project banana differs"),
                Map.entry("whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList",
                        "reports() of project apple differs"),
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
    void noticesAStoreThatFindsAReportOfASourceThatWasNotNamed() {
        assertSourceFailures(BrokenStores::findsAReportOfASourceThatWasNotNamed, Map.ofEntries(
                Map.entry("aReportIsGivenIfItIsTheLastOneOfARecordOfTheNamedSources",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000006"),
                Map.entry("aReportOfAPlaceWithTwoNamesIsGivenUnderItsOwnName",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001")));
    }

    @Test
    void noticesAStoreThatFindsAnOlderReport() {
        assertSourceFailures(BrokenStores::findsAnOlderReport, Map.ofEntries(
                Map.entry("whatComesInPlaceOfAReportIsTheSameWhateverWasAsked",
                        "what comes in place depends on what was asked"),
                Map.entry("aReportIsGivenIfItIsTheLastOneOfARecordOfTheNamedSources",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001")));
    }

    /** Nothing else would notice it: its answers are right, and only their time tells. */
    @Test
    void noticesAStoreThatGivesNoOtherReportInPlaceOfOneThatIsNotThere() {
        assertSourceFailures(BrokenStores::givesNoOtherReportInPlaceOfOneThatIsNotThere, Map.ofEntries(
                Map.entry("aReportIsGivenIfItIsTheLastOneOfARecordOfTheNamedSources",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001"),
                Map.entry("whatComesInPlaceOfAReportIsTheSameWhateverWasAsked",
                        "nothing comes in place"),
                Map.entry("aReportOfAPlaceWithTwoNamesIsGivenUnderItsOwnName",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001")));
    }

    @Test
    void noticesAStoreThatGivesTheNextReportInPlaceOfOneThatIsNotThere() {
        assertSourceFailures(BrokenStores::givesTheNextReportInPlaceOfOneThatIsNotThere, Map.ofEntries(
                Map.entry("whatComesInPlaceOfAReportIsTheSameWhateverWasAsked",
                        "what comes in place depends on what was asked")));
    }

    @Test
    void noticesAStoreThatSaysOfEveryReportThatItMayBeNamed() {
        assertSourceFailures(BrokenStores::saysOfEveryReportThatItMayBeNamed, Map.ofEntries(
                Map.entry("whetherAReportMayBeNamedFollowsEveryEntryOfItsRecord",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001"),
                Map.entry("whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList",
                        "report() of project apple differs")));
    }

    @Test
    void noticesAStoreThatKeepsWhatWasSaidOfTheEntryWithTheReport() {
        assertSourceFailures(BrokenStores::keepsWhatWasSaidOfTheEntryWithTheReport, Map.ofEntries(
                Map.entry("whetherAReportMayBeNamedFollowsEveryEntryOfItsRecord",
                        "report() of project apple differs for entry 00000000-0000-0003-0000-000000000001"),
                Map.entry("whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList",
                        "report() of project apple differs")));
    }

    @Test
    void noticesAStoreThatGivesReportsThatMayNotBeNamed() {
        assertSourceFailures(BrokenStores::givesReportsThatMayNotBeNamed, Map.ofEntries(
                Map.entry("aProjectGetsOnlyReportsThatMayBeNamed",
                        "reports() of project apple differs"),
                Map.entry("whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList",
                        "reports() of project apple differs")));
    }

    @Test
    void noticesAStoreThatPassesOverTheProjectOfASource() {
        assertSourceFailures(BrokenStores::passesOverTheProjectOfASource, Map.ofEntries(
                Map.entry("whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList",
                        "reports() of project apple differs"),
                Map.entry("sourcesThatDifferInOnePartOfTheKeyShareNothing",
                        "reports() of project apple differs")));
    }

    @Test
    void noticesAStoreThatGivesTheRefusedRecordsOfAllProjects() {
        assertSourceFailures(BrokenStores::givesTheRefusedRecordsOfAllProjects, Map.ofEntries(
                Map.entry("aProjectGetsTheRefusedRecordsOfItsSourcesAndOfThoseForAll",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatGivesASourceWithoutARefusedRecord() {
        assertSourceFailures(BrokenStores::givesASourceWithoutARefusedRecord, Map.ofEntries(
                Map.entry("aYesOrAnOpenQuestionRefusesNoRecord",
                        "refusedRecords() of project apple differs"),
                Map.entry("theRefusedRecordsAreFromTheMomentOfTheReports",
                        "refusedRecords() is from a later moment than reports()")));
    }

    @Test
    void noticesAStoreThatMixesTheRefusedRecordsOfTwoSources() {
        assertSourceFailures(BrokenStores::mixesTheRefusedRecordsOfTwoSources, Map.ofEntries(
                Map.entry("aProjectGetsTheRefusedRecordsOfItsSourcesAndOfThoseForAll",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatForgetsARefusedRecordWithoutAReport() {
        assertSourceFailures(BrokenStores::forgetsARefusedRecordWithoutAReport, Map.ofEntries(
                Map.entry("aRecordIsRefusedAfterANoAlsoWithoutAReport",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatForgetsANoAfterALaterEntry() {
        assertSourceFailures(BrokenStores::forgetsANoAfterALaterEntry, Map.ofEntries(
                Map.entry("aRefusedRecordStaysOneAfterEveryLaterEntry",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatForgetsANoAfterAYes() {
        assertSourceFailures(BrokenStores::forgetsANoAfterAYes, Map.ofEntries(
                Map.entry("aRefusedRecordStaysOneAfterEveryLaterEntry",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatTakesAYesForANo() {
        assertSourceFailures(BrokenStores::takesAYesForANo, Map.ofEntries(
                Map.entry("aYesOrAnOpenQuestionRefusesNoRecord",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatTakesAnOpenQuestionForANo() {
        assertSourceFailures(BrokenStores::takesAnOpenQuestionForANo, Map.ofEntries(
                Map.entry("aYesOrAnOpenQuestionRefusesNoRecord",
                        "refusedRecords() of project apple differs"),
                Map.entry("theRefusedRecordsAreFromTheMomentOfTheReports",
                        "refusedRecords() is from a later moment than reports()")));
    }

    @Test
    void noticesAStoreThatGivesAChangeNoRefusedRecords() {
        assertSourceFailures(BrokenStores::givesAChangeNoRefusedRecords, Map.ofEntries(
                Map.entry("aProjectGetsTheRefusedRecordsOfItsSourcesAndOfThoseForAll",
                        "refusedRecords() of project apple differs"),
                Map.entry("aRecordIsRefusedAfterANoAlsoWithoutAReport",
                        "refusedRecords() of project apple differs"),
                Map.entry("aRefusedRecordStaysOneAfterEveryLaterEntry",
                        "refusedRecords() of project apple differs"),
                Map.entry("theRefusedRecordsAreFromTheMomentOfTheReports",
                        "refusedRecords() of project apple differs")));
    }

    @Test
    void noticesAStoreThatAnswersAQuestionAboutSourcesFromTwoMoments() {
        assertSourceFailures(BrokenStores::answersFromTwoMoments, Map.ofEntries(
                Map.entry("everythingOneQuestionReadsAboutSourcesIsFromOneMoment",
                        "one question of the owner read from two moments"),
                Map.entry("theRefusedRecordsAreFromTheMomentOfTheReports",
                        "refusedRecords() is from a later moment than reports()")));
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

    @Test
    void noticesAStoreThatGivesOnlyTheOwnPast() {
        assertSourceFailures(BrokenStores::givesOnlyTheOwnPast, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "a later entry of a sibling"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatForgetsALeftOutRecordAfterAYes() {
        assertSourceFailures(BrokenStores::forgetsALeftOutRecordAfterAYes, Map.ofEntries(
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "a later yes of a sibling"),
                Map.entry("aLeftOutRecordIsOneThatEverGotANo",
                        "the left out records are those that ever got a no, also after a later yes")));
    }

    @Test
    void noticesAStoreThatLeavesARecordOutAfterAYes() {
        assertSourceFailures(BrokenStores::leavesARecordOutAfterAYes, Map.ofEntries(
                Map.entry("aLeftOutRecordIsOneThatEverGotANo",
                        "the left out records are those that ever got a no, also after a later yes")));
    }

    @Test
    void noticesAStoreThatLeavesARecordOutForAQuestion() {
        assertSourceFailures(BrokenStores::leavesARecordOutForAQuestion, Map.ofEntries(
                Map.entry("aLeftOutRecordIsOneThatEverGotANo",
                        "an open question leaves no record out")));
    }

    @Test
    void noticesAStoreThatGivesTheFirstEntryAsTheValue() {
        assertSourceFailures(BrokenStores::givesTheFirstEntryAsTheValue, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "the value is from another project setting"),
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "the no"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in leftOutRecords()"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesTheNoAsTheValue() {
        assertSourceFailures(BrokenStores::givesTheNoAsTheValue, Map.ofEntries(
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "a later entry of a sibling"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in leftOutRecords()"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesTheLastOfItsOwnSourceAsTheValue() {
        assertSourceFailures(BrokenStores::givesTheLastOfItsOwnSourceAsTheValue, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "a later entry of a sibling")));
    }

    @Test
    void noticesAStoreThatGivesANewValueAtEveryCall() {
        assertSourceFailures(BrokenStores::givesANewValueAtEveryCall, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "the value is from another project setting"),
                Map.entry("theValueOfALeftOutRecordIsItsLastEntryInAllSiblings",
                        "the no"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in leftOutRecords()"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesOnlyTheLastOfEachSource() {
        assertSourceFailures(BrokenStores::givesOnlyTheLastOfEachSource, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the whole past"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "past() of another project setting"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in past()"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesThePastSourceBySource() {
        assertSourceFailures(BrokenStores::givesThePastSourceBySource, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the whole past"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added")));
    }

    @Test
    void noticesAStoreThatOrdersThePastByIdentifier() {
        assertSourceFailures(BrokenStores::ordersThePastByIdentifier, Map.ofEntries(
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added")));
    }

    @Test
    void noticesAStoreThatGivesThePastWithoutTheAnswers() {
        assertSourceFailures(BrokenStores::givesThePastWithoutTheAnswers, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the whole past"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "past() of another project setting"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in past()"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesThePastAsThatOfTheReader() {
        assertSourceFailures(BrokenStores::givesThePastAsThatOfTheReader, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the whole past"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesThePastOfAllNumbers() {
        assertSourceFailures(BrokenStores::givesThePastOfAllNumbers, Map.ofEntries(
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "past() of another project setting"),
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in past()"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "past() of the record differs from what was added"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatHidesFromAReadingWhatItAddedToThePast() {
        assertSourceFailures(BrokenStores::hidesFromAReadingWhatItAddedToThePast, Map.ofEntries(
                Map.entry("aReadingSeesInThePastWhatItHasAdded",
                        "a reading does not see its entry in leftOutRecords()")));
    }

    @Test
    void noticesAStoreThatWrapsWhatTheConsumerOfThePastThrows() {
        assertSourceFailures(BrokenStores::wrapsWhatTheConsumerOfThePastThrows, Map.ofEntries(
                Map.entry("whatIsThrownWhileGoingThroughThePastReachesTheCaller",
                        "what the consumer of past() threw must reach the caller unchanged")));
    }

    @Test
    void noticesAStoreThatGivesTheLeftOutRecordsOfSourcesThatAreNotAccepted() {
        assertSourceFailures(BrokenStores::givesTheLeftOutRecordsOfSourcesThatAreNotAccepted, Map.ofEntries(
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesTheLastEntryOfASourceThatIsNotAcceptedAsTheValue() {
        assertSourceFailures(BrokenStores::givesTheLastEntryOfASourceThatIsNotAcceptedAsTheValue, Map.ofEntries(
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "leftOutRecords() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatGivesThePastOfSourcesThatAreNotAccepted() {
        assertSourceFailures(BrokenStores::givesThePastOfSourcesThatAreNotAccepted, Map.ofEntries(
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatAsksAboutTheSourcesOfOtherProjects() {
        assertSourceFailures(BrokenStores::asksAboutTheSourcesOfOtherProjects, Map.ofEntries(
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "asked about a source of another project setting")));
    }

    @Test
    void noticesAStoreThatGivesTheLeftOutRecordsOfAllProjects() {
        assertSourceFailures(BrokenStores::givesTheLeftOutRecordsOfAllProjects, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "leftOutRecords() of another project setting")));
    }

    @Test
    void noticesAStoreThatGivesThePastOfAllProjects() {
        assertSourceFailures(BrokenStores::givesThePastOfAllProjects, Map.ofEntries(
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "past() of another project setting"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatTakesASourceForAllForASiblingOfEveryProject() {
        assertSourceFailures(BrokenStores::takesASourceForAllForASiblingOfEveryProject, Map.ofEntries(
                Map.entry("sourcesOfOneProjectSettingAreSiblings",
                        "a sibling does not see the no"),
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "leftOutRecords() of another project setting")));
    }

    @Test
    void noticesAStoreThatGivesAPastToANumberWithoutOne() {
        assertSourceFailures(BrokenStores::givesAPastToANumberWithoutOne, Map.ofEntries(
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "past() of another project setting"),
                Map.entry("thePastOfARecordIsEveryEntryOfItsSiblingsInTheOrderAdded",
                        "a number without entries has no past"),
                Map.entry("aReadingSeesOnlyWhatTheSourcesThatItAcceptsHave",
                        "past() uses other sources than those that were accepted")));
    }

    @Test
    void noticesAStoreThatTakesTheValueFromASourceForAll() {
        assertSourceFailures(BrokenStores::takesTheValueFromASourceForAll, Map.ofEntries(
                Map.entry("aReadingSeesNothingOfAnotherProjectSetting",
                        "the value is from another project setting")));
    }

    @Test
    void noticesAStoreThatKeepsHalfAChangeAboutExceptions() {
        assertExceptionFailures(BrokenStores::keepsHalfAChange, Map.ofEntries(
                Map.entry("aChangeThatThrowsStoresNothing",
                        "a change that threw has stored something")));
    }

    @Test
    void noticesAStoreThatKeepsWhatWasBeforePublic() {
        assertExceptionFailures(BrokenStores::keepsWhatWasBeforePublic, Map.ofEntries(
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "since the project last became public"),
                Map.entry("privateAgainBringsNothingBack",
                        "since the project last became public"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "since the project last became public"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatBringsBackWhatWasBeforeWhenPrivateAgain() {
        assertExceptionFailures(BrokenStores::bringsBackWhatWasBeforeWhenPrivateAgain, Map.ofEntries(
                Map.entry("privateAgainBringsNothingBack",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatCountsFromTheFirstTimeInPublic() {
        assertExceptionFailures(BrokenStores::countsFromTheFirstTimeInPublic, Map.ofEntries(
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatCountsFromEveryChangeOfAPublicProject() {
        assertExceptionFailures(BrokenStores::countsFromEveryChangeOfAPublicProject, Map.ofEntries(
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatCountsFromTheLastTimeInPrivate() {
        assertExceptionFailures(BrokenStores::countsFromTheLastTimeInPrivate, Map.ofEntries(
                Map.entry("publicFromTheStartHasNoBefore",
                        "since the project last became public"),
                Map.entry("privateAgainBringsNothingBack",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatSaysThatNothingIsFromBefore() {
        assertExceptionFailures(BrokenStores::saysThatNothingIsFromBefore, Map.ofEntries(
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "fromBefore() is not right"),
                Map.entry("privateAgainBringsNothingBack",
                        "fromBefore() is not right"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "fromBefore() is not right"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "fromBefore() is not right")));
    }

    @Test
    void noticesAStoreThatGivesTheRequestsOfAllProjects() {
        assertExceptionFailures(BrokenStores::givesTheRequestsOfAllProjects, Map.ofEntries(
                Map.entry("aProjectGetsOnlyItsOwnAlsoForARuleOfAllProjects",
                        "a project gets another one's request"),
                Map.entry("anAnswerAndAWithdrawalAreGivenWithWhoAndWhen",
                        "an answer or a withdrawal is lost or at the wrong request"),
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "since the project last became public"),
                Map.entry("privateAgainBringsNothingBack",
                        "since the project last became public"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "since the project last became public"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "since the project last became public")));
    }

    @Test
    void noticesAStoreThatGivesTheTextsOfAnyRequest() {
        assertExceptionFailures(BrokenStores::givesTheTextsOfAnyRequest, Map.ofEntries(
                Map.entry("aProjectGetsOnlyItsOwnAlsoForARuleOfAllProjects",
                        "texts() of a request that the project does not get"),
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "texts() of a request that the project does not get"),
                Map.entry("privateAgainBringsNothingBack",
                        "texts() of a request that the project does not get"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "texts() of a request that the project does not get"),
                Map.entry("aChangeThatLeavesTheProjectPublicIsNoNewBeginning",
                        "texts() of a request that the project does not get")));
    }

    @Test
    void noticesAStoreThatFindsTheDriftOfAnyProject() {
        assertExceptionFailures(() -> BrokenStores.findsDrift((asker, digest) -> digest), Map.ofEntries(
                Map.entry("aProjectGetsOnlyItsOwnAlsoForARuleOfAllProjects",
                        "hasDrift(b) of project apple"),
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "hasDrift(a) of project apple"),
                Map.entry("privateAgainBringsNothingBack",
                        "hasDrift(a) of project apple"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "hasDrift(b) of project apple"),
                Map.entry("aChangeThatThrowsStoresNothing",
                        "hasDrift(a) of project apple")));
    }

    @Test
    void noticesAStoreThatFindsTheDriftFromBeforePublic() {
        assertExceptionFailures(() -> BrokenStores.findsDrift((asker, digest) -> asker.value() + " " + digest), Map.ofEntries(
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "hasDrift(a) of project apple"),
                Map.entry("privateAgainBringsNothingBack",
                        "hasDrift(a) of project apple"),
                Map.entry("publicTwiceCountsFromTheSecondTime",
                        "hasDrift(b) of project apple"),
                Map.entry("aChangeThatThrowsStoresNothing",
                        "hasDrift(a) of project apple")));
    }

    @Test
    void noticesAStoreThatOrdersByTime() {
        assertExceptionFailures(BrokenStores::ordersByTime, Map.ofEntries(
                Map.entry("theNewestIsTheOneStoredLastWhateverItsTimeAndId",
                        "the order of storing decides"),
                Map.entry("whatWasStoredBeforeTheProjectBecamePublicIsNotThere",
                        "the owner still gets both")));
    }

    @Test
    void noticesAStoreThatLosesAnAnswer() {
        assertExceptionFailures(BrokenStores::losesAnAnswer, Map.ofEntries(
                Map.entry("anAnswerAndAWithdrawalAreGivenWithWhoAndWhen",
                        "a change does not see its own answer")));
    }

    @Test
    void noticesAStoreThatLosesAWithdrawal() {
        assertExceptionFailures(BrokenStores::losesAWithdrawal, Map.ofEntries(
                Map.entry("anAnswerAndAWithdrawalAreGivenWithWhoAndWhen",
                        "a change does not see its own withdrawal")));
    }

    @Test
    void noticesAStoreThatHidesFromAChangeWhatItAdded() {
        assertExceptionFailures(BrokenStores::hidesFromAChangeWhatItAdded, Map.ofEntries(
                Map.entry("aChangeSeesWhatItHasAdded",
                        "a change does not see its own request")));
    }

    @Test
    void noticesAStoreThatStoresTheSameRequestOnce() {
        assertExceptionFailures(BrokenStores::storesTheSameRequestOnce, Map.ofEntries(
                Map.entry("everythingComesBackAsGivenAlsoAfterOpeningAgain",
                        "exceptions() of the owner differs from what was stored")));
    }

    @Test
    void noticesAStoreThatCutsLongTextsOfARequest() {
        assertExceptionFailures(BrokenStores::cutsLongTextsOfARequest, Map.ofEntries(
                Map.entry("everythingComesBackAsGivenAlsoAfterOpeningAgain",
                        "texts() of the owner differs from what was stored")));
    }

    @Test
    void noticesAStoreThatTakesABlankRefutationForNone() {
        assertExceptionFailures(BrokenStores::takesABlankRefutationForNone, Map.ofEntries(
                Map.entry("everythingComesBackAsGivenAlsoAfterOpeningAgain",
                        "texts() of the owner differs from what was stored")));
    }

    @Test
    void noticesAStoreThatGivesTheDriftOfAllProjects() {
        assertExceptionFailures(BrokenStores::givesTheDriftOfAllProjects, Map.ofEntries(
                Map.entry("theOwnerReadsDriftInPages",
                        "the reports of one project")));
    }

    @Test
    void noticesAStoreThatGivesTheFirstPageAgain() {
        assertExceptionFailures(BrokenStores::givesTheFirstPageAgain, Map.ofEntries(
                Map.entry("theOwnerReadsDriftInPages",
                        "only those before the number")));
    }

    @Test
    void noticesAStoreThatGivesAPageThatIsTooLong() {
        assertExceptionFailures(BrokenStores::givesAPageThatIsTooLong, Map.ofEntries(
                Map.entry("theOwnerReadsDriftInPages",
                        "at most so many, the newest")));
    }

    @Test
    void noticesAStoreThatAddsAnAnswerToTheHistory() {
        assertExceptionFailures(BrokenStores::addsAnAnswerToTheHistory, Map.ofEntries(
                Map.entry("nothingHereAddsToTheHistoryOrChangesARule",
                        "history() has changed")));
    }

    @Test
    void noticesAStoreThatAnswersAQuestionAboutExceptionsFromTwoMoments() {
        assertExceptionFailures(BrokenStores::answersFromTwoMoments, Map.ofEntries(
                Map.entry("everythingOneQuestionOfTheOwnerReadsIsFromOneMoment",
                        "one question of the owner read exceptions() from two moments"),
                Map.entry("everythingOneQuestionOfAProjectReadsIsFromOneMoment",
                        "one question of a project read exceptions() from two moments")));
    }

    @Test
    void noticesAStoreThatAsksAnewForTheExceptionsOfTheOwner() {
        assertExceptionFailures(BrokenStores::asksAnewForTheExceptionsOfTheOwner, Map.ofEntries(
                Map.entry("everythingOneQuestionOfTheOwnerReadsIsFromOneMoment",
                        "one question of the owner read exceptions() from two moments")));
    }

    @Test
    void noticesAStoreThatCountsRejectedLinks() {
        assertMapFailures(BrokenStores::countsRejectedLinks, Map.ofEntries(
                Map.entry("aVersionThatWasRejectedLeadsToNoItemAlsoIfItsRuleIsInForce",
                        "expected: <[1]> but was: <[2, 1]>"),
                Map.entry("anOutdatedVersionGoesAsTheNextOneThatIsNot",
                        "after a no")));
    }

    @Test
    void noticesAStoreThatForgetsTheLinksOfReplacedVersions() {
        assertMapFailures(BrokenStores::forgetsTheLinksOfReplacedVersions, Map.ofEntries(
                Map.entry("whatAReplacedVersionCameFromStaysWithTheRule",
                        "expected: <[2, 1]> but was: <[2]>")));
    }

    @Test
    void noticesAStoreThatKeepsTheLinkOfAnOutdatedVersion() {
        assertMapFailures(BrokenStores::keepsTheLinkOfAnOutdatedVersion, Map.ofEntries(
                Map.entry("anOutdatedVersionGoesAsTheNextOneThatIsNot",
                        "after a no")));
    }

    @Test
    void noticesAStoreThatCountsAClashTwice() {
        assertMapFailures(BrokenStores::countsAClashTwice, Map.ofEntries(
                Map.entry("twoRulesThatContradictEachOtherAreOneClash",
                        "but was: <total: 2 1 2 0")));
    }

    @Test
    void noticesAStoreThatCountsAClashWithARuleThatEnded() {
        assertMapFailures(BrokenStores::countsAClashWithARuleThatEnded, Map.ofEntries(
                Map.entry("aRuleThatEndedClashesWithNothing",
                        "but was: <[1: 0 0 THIS]>")));
    }

    @Test
    void noticesAStoreThatLosesARecordUnderItsNewName() {
        assertMapFailures(BrokenStores::losesARecordUnderItsNewName, Map.ofEntries(
                Map.entry("aRecordIsTheSameUnderTheNewNameOfItsSource",
                        "but was: <[total: 0 1 0 1, held 0 0")));
    }

    @Test
    void noticesAStoreThatDropsAConnectionAtTheCut() {
        assertMapFailures(BrokenStores::dropsAConnectionAtTheCut, Map.ofEntries(
                Map.entry("connectionsComeInPartsAndNoneIsLostAtTheCut",
                        "in parts of 1")));
    }

    @Test
    void noticesAStoreThatBeginsALaterPartOneTooLate() {
        assertMapFailures(BrokenStores::beginsALaterPartOneTooLate, Map.ofEntries(
                Map.entry("aPartGoesOnWhereTheLastOneEndedWhateverHappenedBetween",
                        "but was: <[1: 0 0]>"),
                Map.entry("theRulesOfAChoiceComeNewestFirstAndInParts",
                        "in parts of 1")));
    }

    @Test
    void noticesAStoreThatGivesMoreRulesThanWereAsked() {
        assertMapFailures(BrokenStores::givesMoreRulesThanWereAsked, Map.ofEntries(
                Map.entry("theRulesOfAChoiceComeNewestFirstAndInParts",
                        "a part of 4 entries where at most 1 were asked")));
    }

    @Test
    void noticesAStoreThatCountsAStepTooMany() {
        assertMapFailures(BrokenStores::countsAStepTooMany, Map.ofEntries(
                Map.entry("whatHangsOnARecordInACircleComesInPartsThatSayTheSame",
                        "but was: <[4: 3 CLASH 1, 3: 4 CLASH 4"),
                Map.entry("withoutClashesARuleComesWithTheLongerWay",
                        "but was: <[3: 3 CLASH 1"),
                Map.entry("theNewestOfThoseOneStepNearerIsNamedAndAPartGoesBeforeAClash",
                        "but was: <[5: 4 REPLACES_PART 3"),
                Map.entry("onlyWhatACurrentVersionReplacesInPartConnects",
                        "but was: <[2: 3 REPLACES_PART 1"),
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[3: 4 CLASH 2"),
                Map.entry("theVersionOfWhichAPartIsReplacedCanBeAnOldOneOfItsRule",
                        "but was: <[2: 3 REPLACES_PART 1")));
    }

    @Test
    void noticesAStoreThatFollowsAClashThatIsNotWanted() {
        assertMapFailures(BrokenStores::followsAClashThatIsNotWanted, Map.ofEntries(
                Map.entry("withoutClashesARuleComesWithTheLongerWay",
                        "but was: <[3: 2 CLASH 1"),
                Map.entry("theNewestOfThoseOneStepNearerIsNamedAndAPartGoesBeforeAClash",
                        "but was: <4: 3 CLASH 3>"),
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[3: 3 CLASH 2")));
    }

    @Test
    void noticesAStoreThatConnectsByAReplacementAsAWhole() {
        assertMapFailures(BrokenStores::connectsByAReplacementAsAWhole, Map.ofEntries(
                Map.entry("aReplacementAsAWholeConnectsNothing",
                        "while it waits")));
    }

    @Test
    void noticesAStoreThatTurnsAPartialReplacementRound() {
        assertMapFailures(BrokenStores::turnsAPartialReplacementRound, Map.ofEntries(
                Map.entry("aRuleDoesNotHangOnTheOneThatReplacesAPartOfIt",
                        "but was: <[1: 1 COMES_FROM, 2: 2 REPLACES_PART 1]>"),
                Map.entry("withoutClashesARuleComesWithTheLongerWay",
                        "2: 3 REPLACES_PART 3"),
                Map.entry("theNewestOfThoseOneStepNearerIsNamedAndAPartGoesBeforeAClash",
                        "but was: <[1: 1 COMES_FROM]>"),
                Map.entry("onlyWhatACurrentVersionReplacesInPartConnects",
                        "but was: <[1: 1 COMES_FROM]>"),
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[1: 1 COMES_FROM]>"),
                Map.entry("theVersionOfWhichAPartIsReplacedCanBeAnOldOneOfItsRule",
                        "but was: <[1: 1 COMES_FROM]>")));
    }

    @Test
    void noticesAFeedThatMissesWhatIsBeyondTheCut() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::missesWhatIsBeyondTheCut, Map.ofEntries(
                Map.entry("rulesComeInTheOrderOfTheirLastChanges",
                        "but was: <[RuleId[value=00000000-0000-0001-0000-000000000003]]>"),
                Map.entry("manyEntriesOfOneRecordHideNoOther",
                        "but was: <[1]>"),
                Map.entry("aRuleNamesAnItemThatOnlyALaterPartHas",
                        "expected: <true>"),
                Map.entry("partsOfAnySizeGiveTheSame",
                        "in parts of 1")));
    }

    @Test
    void noticesAFeedThatCutsInsideAnAct() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::cutsInsideAnAct, Map.ofEntries(
                Map.entry("whatOneActChangedIsNeverCut",
                        "expected: <[[RuleId")));
    }

    @Test
    void noticesAFeedThatStandsStillWithoutARule() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::standsStillWithoutARule, Map.ofEntries(
                Map.entry("aChangeOfAProjectAloneLeadsFurther",
                        "expected: <true>")));
    }

    @Test
    void noticesAFeedThatGivesEverythingEachTime() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::givesEverythingEachTime, Map.ofEntries(
                Map.entry("rulesComeInTheOrderOfTheirLastChanges",
                        "but was: <[RuleId"),
                Map.entry("manyEntriesOfOneRecordHideNoOther",
                        "more items than 1"),
                Map.entry("aRuleNamesAnItemThatOnlyALaterPartHas",
                        "more items than 1"),
                Map.entry("partsOfAnySizeGiveTheSame",
                        "more items than 1"),
                Map.entry("whatHappensBetweenTwoPartsIsNotMissed",
                        "more items than 1"),
                Map.entry("aPartHasOnlyWhatChangedAfterItsBeginning",
                        "items=[], rules=[]"),
                Map.entry("aRuleThatOthersContradictEndsAndComesBackWithItsPlace",
                        "but was: <[RuleLine")));
    }

    @Test
    void noticesAFeedThatLeavesOutItemsOfLaterParts() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::leavesOutItemsOfLaterParts, Map.ofEntries(
                Map.entry("aRuleNamesAnItemThatOnlyALaterPartHas",
                        "but was: <[]>"),
                Map.entry("partsOfAnySizeGiveTheSame",
                        "in parts of 1"),
                Map.entry("whatHappensBetweenTwoPartsIsNotMissed",
                        "in parts of 1")));
    }

    @Test
    void noticesAFeedThatPlacesARuleByItsLastChange() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::placesARuleByItsLastChange, Map.ofEntries(
                Map.entry("aRuleThatOthersContradictEndsAndComesBackWithItsPlace",
                        "place=4"),
                Map.entry("partsOfAnySizeGiveTheSame",
                        "in parts of 1"),
                Map.entry("whatHappensBetweenTwoPartsIsNotMissed",
                        "in parts of 1")));
    }

    @Test
    void noticesAFeedThatForgetsTheProjectsWithoutARule() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::forgetsTheProjectsWithoutARule, Map.ofEntries(
                Map.entry("aChangeOfAProjectAloneLeadsFurther",
                        "but was: <[]>"),
                Map.entry("aPartHasOnlyWhatChangedAfterItsBeginning",
                        "but was: <Part[projects=[]"),
                Map.entry("whatHappensBetweenTwoPartsIsNotMissed",
                        "projects=[], upTo=15")));
    }

    @Test
    void noticesAFeedThatPutsATextInAnItem() {
        assertFailures(AgainstABrokenFeed.class, BrokenStores::putsATextInAnItem, Map.ofEntries(
                Map.entry("noTextIsInAPart",
                        "has docs/adr-1.md"),
                Map.entry("anItemIsShownAsInTheOverview",
                        "shownFrom=SourceKey[name=docs/adr-1.md")));
    }

    /** For a store that is wrong only in the overview of the owner. */
    private static void assertMapFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenMapStore.class, store, expected);
    }

    private static void assertExceptionFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenExceptionStore.class, store, expected);
    }

    private static void assertFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenStore.class, store, expected);
    }

    /** For a store that is wrong only in its search. The other stories would find nothing new, and take long. */
    private static void assertSearchFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenStore.class, store, expected, TagFilter.includeTags("search"));
    }

    private static void assertSourceFailures(Supplier<Supplier<Store>> store, Map<String, String> expected) {
        assertFailures(AgainstABrokenSourceStore.class, store, expected);
    }

    /**
     * Runs the contract against the store. Exactly the expected tests must fail, each with a message that holds
     * the expected words.
     */
    private static void assertFailures(Class<?> contract, Supplier<Supplier<Store>> store,
            Map<String, String> expected, Filter<?>... filters) {
        mistake = store;
        try {
            assertFailures(contract, expected, filters);
        } finally {
            mistake = null;
        }
    }

    private static void assertFailures(Class<?> contract, Map<String, String> expected, Filter<?>... filters) {
        var failures = failures(contract, filters);
        assertEquals(expected.keySet(), failures.keySet(), () -> "other tests failed: " + failures);
        assertReasons(expected, failures);
    }

    /** What failed, each with its message. */
    static Map<String, String> failures(Class<?> contract, Filter<?>... filters) {
        return EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(contract))
                .filters(filters)
                .execute()
                .testEvents()
                .failed()
                .stream()
                .collect(Collectors.toMap(BrokenStoresTest::test, BrokenStoresTest::message));
    }

    static void assertReasons(Map<String, String> expected, Map<String, String> failures) {
        expected.forEach((test, words) -> assertTrue(failures.getOrDefault(test, "nothing").contains(words),
                () -> test + " did not fail for this reason: " + failures.get(test)));
    }

    private static String test(Event event) {
        var source = event.getTestDescriptor().getSource().orElseThrow();
        return ((MethodSource) source).getMethodName();
    }

    private static String message(Event event) {
        return event.getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow().getMessage();
    }
}
