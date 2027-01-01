// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** What someone reads whose store makes a mistake. */
class RandomHistoriesFailureTest {

    private static final Pattern SEED = Pattern.compile("repeat it with -Pseed=(-?\\d+)\n");

    private final String given = System.getProperty("seed");

    @AfterEach
    void giveTheSeedBack() {
        useSeed(given);
    }

    @Test
    void aFailureNamesTheSeedThatRepeatsIt() {
        useSeed(null);
        var first = failure();
        var seed = SEED.matcher(first);
        assertTrue(seed.find(), first);

        useSeed(seed.group(1));
        // The sets of a content are printed in another order in another process, but not within one.
        assertEquals(first, failure());
        assertTrue(Pattern.compile("\nstep \\d+ of \\d+: \\w+\\[by=").matcher(first).find(), first);
        assertTrue(first.contains(" ==> expected: <"), first);
        assertTrue(first.contains("> but was: <"), first);
    }

    @Test
    void aSeedThatIsGivenRunsOnlyItsOneHistory() {
        useSeed("1");
        var places = new int[1];
        var histories = new RandomHistories() {
            @Override
            protected Supplier<Store> newPlace() {
                places[0]++;
                return MemoryStore::new;
            }
        };
        histories.historiesWithFreshSeedsAgreeWithTheModel();
        assertEquals(2, places[0], "one place with the steps of others, one without");
    }

    @Test
    void theFixedHistoriesFindAMistakeAboutWhoseAProposalIs() {
        for (var broken : List.<Supplier<Supplier<Store>>>of(BrokenStores::forgetsThatAPublicProjectStartsAfresh,
                BrokenStores::startsAfreshAtEveryChange)) {
            var message = assertThrows(AssertionError.class,
                    historiesOn(broken)::historiesWithAFixedSeedReachEverything).getMessage();
            assertTrue(message.contains(" ==> expected: <"), message);
            assertTrue(SEED.matcher(message).find(), message);
        }
    }

    /** issue 28, criteria 4 and 5: what is hidden shows only in the list of what may look alike. */
    @Test
    void theFixedHistoriesFindAListThatDependsOnWhatIsHidden() {
        for (var broken : List.<Supplier<Supplier<Store>>>of(BrokenStores::findsAHiddenRule,
                () -> BrokenStores.stillFindsWhatWas(State.WITHDRAWN), BrokenStores::stillFindsWhatWasAllowedInPublic,
                BrokenStores::findsWhatWasProposedBeforePublic)) {
            assertTrue(failureOfFixed(broken).contains("\nalike() of "));
        }
        for (var broken : List.<Supplier<Supplier<Store>>>of(BrokenStores::findsBySearchWordsOfOthers,
                BrokenStores::movesARuleAfterAHiddenYes, BrokenStores::ordersEqualsByTheirRealState,
                BrokenStores::countsOverAllRules,
                BrokenStores::weighsAWordByHiddenRules, BrokenStores::measuresByTheBestHiddenRule,
                BrokenStores::cutsBeforeItLeavesOutWhatIsHidden)) {
            var message = failureOfFixed(() -> BrokenStores.alsoInChanges(broken.get()));
            assertTrue(message.contains(" learns"), message);
        }
    }

    @Test
    void theFixedHistoriesAllowASearchThatRanksInItsOwnWay() {
        var histories = historiesOn(() -> BrokenStores.alsoInChanges(BrokenStores.ranksInItsOwnWay()));
        assertDoesNotThrow(histories::historiesWithAFixedSeedReachEverything);
    }

    private static String failureOfFixed(Supplier<Supplier<Store>> places) {
        return assertThrows(AssertionError.class,
                historiesOn(places)::historiesWithAFixedSeedReachEverything).getMessage();
    }

    private static String failure() {
        return assertThrows(AssertionError.class,
                historiesOn(BrokenStores::losesAnEffect)::historiesWithFreshSeedsAgreeWithTheModel).getMessage();
    }

    private static RandomHistories historiesOn(Supplier<Supplier<Store>> places) {
        return new RandomHistories() {
            @Override
            protected Supplier<Store> newPlace() {
                return places.get();
            }
        };
    }

    private static void useSeed(String seed) {
        if (seed == null) {
            System.clearProperty("seed");
        } else {
            System.setProperty("seed", seed);
        }
    }
}
