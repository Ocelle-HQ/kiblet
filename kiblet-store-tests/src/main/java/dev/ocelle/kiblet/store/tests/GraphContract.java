// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.record;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.Graph;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.graph.VersionLine;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.JoinedBy;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Graph} must answer: the stories of {@link MapContract}, with a graph that follows the store, and some
 * about the parts that it gets. To test an adapter, extend this class and say how to make a graph. {@link GraphHistories}
 * does the same with random histories.
 *
 * <p>Everything runs on one thread, as one thread uses a graph.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SAME_THREAD)
public abstract class GraphContract extends MapContract {

    private static final int ALL = 100;
    private static final SourceKey SOURCE = CONFIGURED.get(1);
    private static final ItemId ITEM = record(SOURCE, 1).id();

    /** A new, empty graph that shares nothing with any other. It is closed after its test. */
    protected abstract Graph newGraph(List<SourceKey> configured);

    /** What the graph follows, as {@link MapContract#newPlace}: the store in memory, unless a test wants another one. */
    protected Supplier<Store> newStorePlace() {
        var place = new MemoryStore.Place();
        return () -> new MemoryStore(place);
    }

    @Override
    protected final Supplier<Store> newPlace() {
        var place = newStorePlace();
        return () -> new StoreWithGraph(place.get(), this::newGraph, CONFIGURED);
    }

    // The parts

    private static RuleLine line(int number, Set<ItemId> comesFrom, Set<RuleId> contradicts, Set<RuleId> partOf) {
        return new RuleLine(rule(number), number, List.of(new VersionLine(State.IN_FORCE, IN_APPLE, kinds("java"))),
                comesFrom, contradicts, partOf);
    }

    private static ItemLine item(boolean isRead) {
        return new ItemLine(record(SOURCE, 1), 1, 1, IN_APPLE, isRead, SOURCE);
    }

    private static Part part(int upTo, List<ItemLine> items, RuleLine... rules) {
        return new Part(Set.of(APPLE), items, List.of(rules), new FeedPosition(upTo, 1), true);
    }

    /** All that the map says about the rules 1 to 3 and the item. */
    private static List<Object> everything(MapView map) {
        return List.of(map.groups(Choice.EVERYTHING, By.REACH, Optional.empty(), ALL),
                map.groups(Choice.EVERYTHING, By.KIND, Optional.empty(), ALL),
                map.rules(Choice.EVERYTHING, Optional.empty(), ALL), map.item(ITEM),
                map.hanging(ITEM, true, Optional.empty(), ALL),
                List.of(1, 2, 3).stream().map(number -> map.clashesOf(rule(number), Optional.empty(), ALL)).toList());
    }

    private static List<String> hanging(Graph graph) {
        return graph.map().hanging(ITEM, true, Optional.empty(), ALL).stream().map(hanging ->
                hanging.rule().rule().value().getLeastSignificantBits() + " " + hanging.by()).toList();
    }

    /** An older rule that changed again comes after those that name it. */
    @Test
    void aRuleCanComeBeforeTheRulesAndTheItemsThatItNames() {
        try (var graph = newGraph(CONFIGURED)) {
            graph.put(part(2, List.of(), line(2, Set.of(ITEM), Set.of(rule(1)), Set.of()),
                    line(3, Set.of(), Set.of(), Set.of(rule(1)))));

            var before = graph.map();
            assertEquals(List.of(new RuleCounts(rule(3), 0, 0), new RuleCounts(rule(2), 0, 0)),
                    before.rules(Choice.EVERYTHING, Optional.empty(), ALL));
            assertEquals(Optional.empty(), before.rule(rule(1)));
            assertEquals(Optional.empty(), before.item(ITEM));
            assertEquals(List.of(), before.rulesOf(ITEM, Optional.empty(), ALL));
            assertEquals(List.of(), hanging(graph));
            assertEquals(List.of(), before.rules(Choice.EVERYTHING, Optional.of(rule(1)), ALL),
                    "after what is not there");
            assertEquals(List.of(), before.itemsOf(rule(2), Optional.empty(), ALL));
            assertEquals(List.of(), before.clashesOf(rule(2), Optional.empty(), ALL));

            graph.put(part(3, List.of(item(true)), line(1, Set.of(), Set.of(), Set.of())));

            assertEquals(List.of("3 REPLACES_PART", "2 COMES_FROM", "1 CLASH"), hanging(graph));
        }
    }

    @Test
    void whatComesAgainTakesThePlaceOfWhatWasThereAndLinksToItStay() {
        try (var graph = newGraph(CONFIGURED)) {
            graph.put(part(3, List.of(item(false)), line(1, Set.of(ITEM), Set.of(), Set.of()),
                    line(2, Set.of(), Set.of(rule(1)), Set.of()),
                    line(3, Set.of(ITEM), Set.of(rule(1)), Set.of(rule(1)))));
            graph.put(part(4, List.of(item(true)), line(3, Set.of(), Set.of(), Set.of())));
            assertEquals(List.of("2 " + JoinedBy.CLASH, "1 " + JoinedBy.COMES_FROM), hanging(graph),
                    "the item came again");

            graph.put(part(5, List.of(), line(1, Set.of(ITEM), Set.of(), Set.of())));
            var map = graph.map();
            assertEquals(Optional.of(new MapView.ItemRow(record(SOURCE, 1), 1, SOURCE, true, 1)), map.item(ITEM));
            assertEquals(List.of(new RuleCounts(rule(3), 0, 0), new RuleCounts(rule(2), 0, 1),
                    new RuleCounts(rule(1), 1, 1)), map.rules(Choice.EVERYTHING, Optional.empty(), ALL));
            assertEquals(List.of("2 " + JoinedBy.CLASH, "1 " + JoinedBy.COMES_FROM), hanging(graph));
        }
    }

    @Test
    void aPartThatIsPutAgainChangesNothingAndThePositionIsThatOfTheLastOne() {
        try (var graph = newGraph(CONFIGURED)) {
            var first = part(3, List.of(item(true)), line(1, Set.of(ITEM), Set.of(), Set.of()),
                    line(2, Set.of(ITEM), Set.of(rule(1)), Set.of()), line(3, Set.of(), Set.of(), Set.of(rule(2))));
            graph.put(first);
            var before = everything(graph.map());
            graph.put(first);

            assertEquals(before, everything(graph.map()));
            assertEquals(new MapView.Position(4, true), graph.map().position());

            graph.put(new Part(Set.of(APPLE), List.of(), List.of(), new FeedPosition(3, 7), false));
            assertEquals(new MapView.Position(10, false), graph.map().position());
            assertEquals(before, everything(graph.map()));
        }
    }
}
