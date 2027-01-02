// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.content;
import static dev.ocelle.kiblet.store.tests.Samples.entry;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Samples.proposed;
import static dev.ocelle.kiblet.store.tests.Samples.record;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.graph.VersionLine;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Store;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Store} must give a graph, {@link OwnerView#since}: that nothing is missed, however the parts are cut.
 * To test an adapter, extend this class and say how to open a store, as for {@link StoreContract}. {@link GraphContract}
 * and {@link GraphHistories} with that store test what the parts say.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class FeedContract {

    private static final Owner OWNER = new Owner(ALICE);
    private static final SourceKey OLD = source("old-name");
    private static final SourceKey NEW = source("new-name");
    private static final SourceKey OTHER = new SourceKey("shared", "/repos/shared", "main", "adr", Optional.empty());
    private static final List<SourceKey> CONFIGURED = List.of(NEW, OLD);
    private static final int ALL = 100;

    private Store store;
    private int entries;

    /** What a graph has after some parts. */
    private record Copy(Map<ItemId, ItemLine> items, Map<RuleId, RuleLine> rules, Set<ProjectId> projects, long upTo) {

        static Copy of(List<Part> parts) {
            var items = new HashMap<ItemId, ItemLine>();
            var rules = new HashMap<RuleId, RuleLine>();
            for (var part : parts) {
                part.items().forEach(item -> items.put(item.item().id(), item));
                part.rules().forEach(rule -> rules.put(rule.rule(), rule));
            }
            return new Copy(items, rules, parts.getLast().projects(), parts.getLast().upTo().upTo());
        }
    }

    /** As in {@link StoreContract#newPlace()}. */
    protected abstract Supplier<Store> newPlace();

    @BeforeEach
    void openAStoreWithAProject() {
        store = newPlace().get();
        act(new Act.ProjectMade(project(APPLE, "Apple", false)));
    }

    @AfterEach
    void closeTheStore() {
        store.close();
    }

    /** The same place for both names. */
    private static SourceKey source(String name) {
        return new SourceKey(name, "/repos/apple", "main", "adr", Optional.of(APPLE));
    }

    private void act(Act act) {
        store.change(OWNER, changes -> {
            changes.add(at(1), act);
            return null;
        });
    }

    private void read(SourceKey source, int number) {
        store.change(source, changes -> {
            changes.noticed(at(1), entry(++entries, number));
            return null;
        });
    }

    private Part part(List<SourceKey> configured, FeedPosition after, int most) {
        return store.ask(OWNER, view -> view.since(configured, after, most));
    }

    /** All parts from the beginning on. {@code inBetween} happens one after the other, each after a part. */
    private List<Part> parts(int most, Runnable... inBetween) {
        var waiting = new ArrayList<>(List.of(inBetween));
        var parts = new ArrayList<Part>();
        var after = FeedPosition.START;
        var isNewest = false;
        while (!isNewest) {
            var part = part(CONFIGURED, after, most);
            assertTrue(part.items().size() <= most, () -> "more items than " + most);
            assertTrue(part.isNewest() || part.upTo().upTo() > after.upTo(), "a part that leads no further");
            parts.add(part);
            after = part.upTo();
            isNewest = part.isNewest() && waiting.isEmpty();
            if (!waiting.isEmpty()) {
                waiting.removeFirst().run();
            }
        }
        return parts;
    }

    private static Set<RuleId> rules(Part part) {
        return part.rules().stream().map(RuleLine::rule).collect(Collectors.toSet());
    }

    private static Act.Approved yes(int version, Integer... replaced) {
        return new Act.Approved(version(version), versions(replaced), Set.of());
    }

    private static Set<VersionId> versions(Integer... numbers) {
        return Stream.of(numbers).map(Samples::version).collect(Collectors.toSet());
    }

    /** Each step changes something that an earlier one made. */
    private Runnable[] story() {
        return new Runnable[] {
            () -> read(OLD, 1),
            () -> read(OLD, 2),
            () -> act(proposed(1, 11, 1, content("a", IN_APPLE), record(OLD, 2))),
            () -> act(proposed(2, 21, 1, content("b", IN_APPLE, new Link.Contradicts(rule(1))))),
            () -> act(yes(11)),
            () -> read(NEW, 1),
            () -> act(proposed(3, 31, 1, content("c", IN_APPLE, new Link.Replaces(version(11), Optional.of("a"))))),
            () -> act(new Act.ProjectMade(project(BANANA, "Banana", true))),
            () -> act(yes(21)),
            () -> read(OTHER, 1),
            () -> act(proposed(1, 12, 2, content("d", IN_APPLE), record(OLD, 1))),
            () -> act(yes(12, 11)),
            () -> act(new Act.Rejected(version(31))),
            () -> read(OLD, 2)};
    }

    @Test
    void anEmptyStoreHasOnePartWithoutAnything() {
        try (var empty = newPlace().get()) {
            assertEquals(new Part(Set.of(), List.of(), List.of(), FeedPosition.START, true),
                    empty.ask(OWNER, view -> view.since(CONFIGURED, FeedPosition.START, 1)));
        }
    }

    @Test
    void partsOfAnySizeGiveTheSame() {
        Stream.of(story()).forEach(Runnable::run);
        var whole = Copy.of(parts(ALL));

        assertEquals(Set.of(rule(1), rule(2), rule(3)), whole.rules().keySet());
        assertEquals(Set.of(record(OLD, 1).id(), record(OLD, 2).id(), record(OTHER, 1).id()), whole.items().keySet());
        assertEquals(Set.of(APPLE, BANANA), whole.projects());
        assertEquals(whole.upTo(), store.<Long>ask(OWNER, view -> view.map(CONFIGURED).position().upTo()));
        for (var most : List.of(1, 2, 3)) {
            assertEquals(whole, Copy.of(parts(most)), () -> "in parts of " + most);
        }
    }

    @Test
    void whatHappensBetweenTwoPartsIsNotMissed() {
        for (var most : List.of(1, 2, ALL)) {
            store.close();
            entries = 0;
            openAStoreWithAProject();

            var copy = Copy.of(parts(most, story()));

            assertEquals(Copy.of(parts(ALL)), copy, () -> "in parts of " + most);
        }
    }

    @Test
    void aPartHasOnlyWhatChangedAfterItsBeginning() {
        Stream.of(story()).forEach(Runnable::run);
        var before = parts(ALL).getLast().upTo();

        var nothing = part(CONFIGURED, before, ALL);
        assertEquals(new Part(Set.of(APPLE, BANANA), List.of(), List.of(), before, true), nothing);

        act(new Act.Withdrawn(version(12), Optional.empty()));
        read(OLD, 2);
        var next = part(CONFIGURED, before, ALL);
        assertEquals(Set.of(rule(1)), rules(next));
        assertEquals(List.of(record(OLD, 2)), next.items().stream().map(ItemLine::item).toList());
    }

    @Test
    void aRuleNamesAnItemThatOnlyALaterPartHas() {
        for (var number : List.of(1, 2, 3)) {
            read(OLD, number);
        }
        act(proposed(1, 11, 1, content("a", IN_APPLE), record(OLD, 3)));

        var parts = parts(1);

        var item = record(OLD, 3).id();
        var withRule = parts.stream().filter(part -> !part.rules().isEmpty()).findFirst().orElseThrow();
        assertEquals(Set.of(item), withRule.rules().getFirst().comesFrom());
        assertTrue(Copy.of(parts).items().containsKey(item));
    }

    @Test
    void aRuleThatOthersContradictEndsAndComesBackWithItsPlace() {
        act(proposed(1, 11, 1, content("a", IN_APPLE)));
        act(proposed(2, 21, 1, content("b", IN_APPLE, new Link.Contradicts(rule(1)))));
        var first = parts(ALL);
        var place = Copy.of(first).rules().get(rule(1)).place();
        assertTrue(place < Copy.of(first).rules().get(rule(2)).place(), "the later rule has the greater place");
        assertEquals(Set.of(rule(1)), Copy.of(first).rules().get(rule(2)).contradicts());

        act(new Act.Withdrawn(version(11), Optional.empty()));
        var ended = part(CONFIGURED, first.getLast().upTo(), ALL);
        assertEquals(List.of(new RuleLine(rule(1), place, List.of(), Set.of(), Set.of(), Set.of())), ended.rules());

        act(proposed(1, 12, 2, content("c", IN_APPLE)));
        assertEquals(List.of(new RuleLine(rule(1), place, List.of(new VersionLine(State.WAITING, IN_APPLE, kinds())),
                Set.of(), Set.of(), Set.of())), part(CONFIGURED, ended.upTo(), ALL).rules());
    }

    @Test
    void whatOneActChangedIsNeverCut() {
        for (var number : List.of(1, 2, 3)) {
            act(proposed(number, number, 1, content("a", IN_APPLE)));
            act(yes(number));
        }
        act(proposed(4, 4, 1, content("b", IN_APPLE, new Link.Replaces(version(1), Optional.empty()),
                new Link.Replaces(version(2), Optional.empty()), new Link.Replaces(version(3), Optional.empty()))));
        act(yes(4, 1, 2, 3));

        var withRules = parts(2).stream().filter(part -> !part.rules().isEmpty()).map(FeedContract::rules).toList();

        assertEquals(List.of(Set.of(rule(1), rule(2), rule(3), rule(4))), withRules);
    }

    /** In any other order, a rule that changed before the end of a part could be left out of it, and never come. */
    @Test
    void rulesComeInTheOrderOfTheirLastChanges() {
        for (var number : List.of(1, 2, 3)) {
            act(proposed(number, number, 1, content("a", IN_APPLE)));
        }
        act(proposed(1, 11, 2, content("b", IN_APPLE)));
        act(proposed(2, 21, 2, content("b", IN_APPLE)));

        var rules = parts(1).stream().flatMap(part -> part.rules().stream()).map(RuleLine::rule).toList();

        assertEquals(List.of(rule(3), rule(1), rule(2)), rules);
    }

    /** A store that looks at a limited number of entries gives a part without anything first, which is not the newest. */
    @Test
    void anItemComesAfterAnyNumberOfItsEntries() {
        store.change(OLD, changes -> {
            for (var time = 0; time < 2_500; time++) {
                changes.noticed(at(1), entry(++entries, 1));
            }
            return null;
        });

        var items = parts(1).stream().flatMap(part -> part.items().stream()).map(ItemLine::number).toList();

        assertEquals(List.of(1), items);
    }

    @Test
    void manyEntriesOfOneRecordHideNoOther() {
        for (var time = 0; time < 30; time++) {
            read(OLD, 1);
        }
        read(OLD, 2);

        var items = parts(1).stream().flatMap(part -> part.items().stream()).map(ItemLine::number).toList();

        assertEquals(List.of(1, 2), items);
    }

    @Test
    void aChangeOfAProjectAloneLeadsFurther() {
        var before = parts(ALL).getLast();

        act(new Act.ProjectMade(project(BANANA, "Banana", true)));

        var part = part(CONFIGURED, before.upTo(), 1);
        assertEquals(Set.of(APPLE, BANANA), part.projects());
        assertEquals(List.of(), part.rules());
        assertTrue(part.isNewest());
        assertTrue(part.upTo().upTo() > before.upTo().upTo());
    }

    @Test
    void anItemIsShownAsInTheOverview() {
        read(OLD, 1);
        read(NEW, 1);
        read(OLD, 2);
        read(OTHER, 1);

        for (var configured : List.of(CONFIGURED, List.of(OLD), List.of(OTHER), List.<SourceKey>of())) {
            var lines = part(configured, FeedPosition.START, ALL).items();
            assertEquals(3, lines.size());
            for (var line : lines) {
                var row = store.ask(OWNER, view -> view.map(configured).item(line.item().id())).orElseThrow();
                assertEquals(new ItemLine(row.item(), line.place(), row.number(), MemoryFeed.reach(row.shownFrom()),
                        row.inSettings(), row.shownFrom()), line, () -> "with " + configured);
            }
        }
    }

    @Test
    void noTextIsInAPart() {
        act(new Act.ProjectMade(project(BANANA, "secret title", true)));
        read(OLD, 1);
        act(proposed(2, 21, 1, content("b", IN_APPLE)));
        act(proposed(1, 11, 1, content("secret rule", IN_APPLE, new Link.Contradicts(rule(2)),
                new Link.Replaces(version(21), Optional.of("secret sentence"))), List.of("secret word")));

        var part = part(CONFIGURED, FeedPosition.START, ALL).toString();

        for (var text : List.of("secret", "because", "docs/adr-1.md", ALICE.name())) {
            assertFalse(part.contains(text), () -> "has " + text + ": " + part);
        }
    }
}
