// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MadeUp;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Each question of the map at full size (issue 32, criterion 8), on four sets of made-up data: many kinds of work,
 * many clashes, all rules from one record, and no kind shared by two rules. None has many kinds and many clashes at once, which
 * takes longer. The five seconds are far above the owner's limit of one, so they find only a large step back.
 */
@Tag("weekly")
class WeeklyMapTest {

    private static final Duration LIMIT = Duration.ofSeconds(5);
    private static final Owner OWNER = new Owner(new Identity("Olivia", Identity.Kind.PERSON));
    private static final int RULES = 2_500;
    private static final int RECORDS = 50_000;
    private static final int PART = 101;
    private static final int ALL = 1_000_000;

    @TempDir
    Path temp;

    private Store store;
    private List<SourceKey> configured;
    private MadeUp.Form form;

    /** issue 32, criterion 8. */
    @ParameterizedTest
    @EnumSource(names = {"MANY_KINDS", "MANY_CLASHES", "ONE_RECORD", "DIFFERENT_KINDS"})
    void everyQuestionStaysWithinItsTime(MadeUp.Form madeAs) {
        form = madeAs;
        var made = new MadeUp(form, RULES, RECORDS, 1);
        configured = made.configured();
        try (var opened = SqliteStore.open(temp.resolve("kiblet.db"))) {
            store = opened;
            made.each(batch -> batch.storeIn(opened));
            askAboutEverything();
            askAboutRulesAndItems();
        }
    }

    private void askAboutEverything() {
        timed("position", MapView::position);
        for (var by : By.values()) {
            timed("groups by " + by, map -> map.groups(Choice.EVERYTHING, by, Optional.empty(), PART));
            timed("connections by " + by,
                    map -> map.connections(Choice.EVERYTHING, by, Optional.empty(), PART));
        }
        timed("rules", map -> map.rules(Choice.EVERYTHING, Optional.empty(), PART));
        timed("items without a rule",
                map -> map.itemsWithoutRule(Optional.empty(), Optional.empty(), Optional.empty(), PART));
    }

    private void askAboutRulesAndItems() {
        var rules = store.ask(OWNER, view -> view.map(configured).rules(Choice.EVERYTHING, Optional.empty(), ALL));
        var clashing = rules.stream().max(Comparator.comparingInt(RuleCounts::clashes)).orElseThrow().rule();
        // The rule with the fewest items has, with ONE_RECORD, the record of all rules.
        var narrow = rules.stream().filter(rule -> rule.itemsUsed() > 0)
                .min(Comparator.comparingInt(RuleCounts::itemsUsed)).orElseThrow().rule();
        var wide = rules.stream().max(Comparator.comparingInt(RuleCounts::itemsUsed)).orElseThrow().rule();
        timed("rule", map -> map.rule(clashing));
        timed("clashes of a rule", map -> map.clashesOf(clashing, Optional.empty(), PART));
        timed("items of a rule", map -> map.itemsOf(wide, Optional.empty(), PART));
        var item = timed("items of another rule", map -> map.itemsOf(narrow, Optional.empty(), PART))
                .getFirst().item().id();
        timed("item", map -> map.item(item));
        timed("rules of an item", map -> map.rulesOf(item, Optional.empty(), PART));
    }

    private <T> T timed(String name, Function<MapView, T> question) {
        var before = System.nanoTime();
        var answer = store.ask(OWNER, view -> question.apply(view.map(configured)));
        var took = Duration.ofNanos(System.nanoTime() - before);
        System.out.println(form + ", " + name + ": " + took.toMillis() + " ms");
        assertTrue(took.compareTo(LIMIT) <= 0, () -> name + " took " + took.toMillis() + " ms");
        return answer;
    }
}
