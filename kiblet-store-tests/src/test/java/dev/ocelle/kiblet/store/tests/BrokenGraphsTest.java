// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** The contract notices each broken graph, and says what is wrong with it. Issue 33, criterion 2. */
class BrokenGraphsTest {

    /** The broken graph that the contract runs against. */
    private static Function<List<SourceKey>, Graph> mistake;

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenGraph extends GraphContract {

        @Override
        protected Graph newGraph(List<SourceKey> configured) {
            return mistake.apply(configured);
        }
    }

    @Test
    void noticesAGraphThatLeavesOutAnItem() {
        assertFailures(BrokenGraphs::leavesOutAnItem, Map.ofEntries(
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[]>"),
                Map.entry("aRuleHasItsItemsNewestFirstAndItsClashesInBothDirections",
                        "but was: <2: 1 1>")));
    }

    @Test
    void noticesAGraphThatLeavesOutAClash() {
        assertFailures(BrokenGraphs::leavesOutAClash, Map.ofEntries(
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[2: 2 REPLACES_PART 1, 1: 1 COMES_FROM]>"),
                Map.entry("twoRulesThatContradictEachOtherAreOneClash",
                        "but was: <total: 2 1 0 0")));
    }

    @Test
    void noticesAGraphThatLeavesOutARuleThatIsReplacedInPart() {
        assertFailures(BrokenGraphs::leavesOutARuleThatIsReplacedInPart, Map.ofEntries(
                Map.entry("withoutClashesARuleComesWithTheLongerWay",
                        "but was: <[3: 2 CLASH 1, 1: 1 COMES_FROM]>"),
                Map.entry("aRuleCanComeBeforeTheRulesAndTheItemsThatItNames",
                        "but was: <[2 COMES_FROM, 1 CLASH]>")));
    }

    @Test
    void noticesAGraphThatDropsALinkToALaterRule() {
        assertFailures(BrokenGraphs::dropsALinkToALaterRule, Map.ofEntries(
                Map.entry("aRuleCanComeBeforeTheRulesAndTheItemsThatItNames",
                        "but was: <[2 COMES_FROM]>")));
    }

    @Test
    void noticesAGraphThatLeavesOutWhatAReplacedVersionCameFrom() {
        assertFailures(BrokenGraphs::leavesOutWhatAReplacedVersionCameFrom, Map.ofEntries(
                Map.entry("theTenthVersionIsNewerThanTheNinth",
                        "but was: <[]>"),
                Map.entry("whatLeftTheListsOfARuleAndOfAnItemKeepsItsPlaceInThem",
                        "but was: <[]>")));
    }

    @Test
    void noticesAGraphThatKeepsAVersionThatWasReplaced() {
        assertFailures(BrokenGraphs::keepsAVersionThatWasReplaced, Map.ofEntries(
                Map.entry("aRuleThatEndedClashesWithNothing",
                        "but was: <total: 1 1 1 0"),
                Map.entry("aRecordLeavesTheListWithAProposalAndComesBackWithANo",
                        "but was: <[1: 0 0]>")));
    }

    @Test
    void noticesAGraphThatLeavesOutAStep() {
        assertFailures(BrokenGraphs::leavesOutAStep, Map.ofEntries(
                Map.entry("rulesHangOnARecordByTheirOriginByAPartAndByAClash",
                        "but was: <[1: 1 COMES_FROM]>")));
    }

    @Test
    void noticesAGraphThatLosesTheLinksOfAnItemThatComesAgain() {
        assertFailures(BrokenGraphs::losesTheLinksOfAnItemThatComesAgain, Map.ofEntries(
                Map.entry("whatComesAgainTakesThePlaceOfWhatWasThereAndLinksToItStay",
                        "the item came again")));
    }

    /** Most of them fail many stories. {@code expected} has one or two that are about the mistake. */
    private static void assertFailures(Function<List<SourceKey>, Graph> graph, Map<String, String> expected) {
        mistake = graph;
        try {
            BrokenStoresTest.assertReasons(expected, BrokenStoresTest.failures(AgainstABrokenGraph.class));
        } finally {
            mistake = null;
        }
    }
}
