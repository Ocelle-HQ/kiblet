// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.EVERYWHERE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.entry;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Samples.record;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.Numbers;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Store;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link Store} must answer about the overview of the owner, {@link MapView}, as short stories. To test an
 * adapter, extend this class and say how to open a store, as for {@link StoreContract}. {@link MapHistories} compares
 * the same questions with a plain count.
 *
 * <p>The numbers of a group are written as "apple: 1 0 2 3, held 5 4": in force, waiting, clashes, items used, items
 * held and those of them without a rule. A rule is written as "2: 1 0", its number, its items and its clashes; an item
 * as the number of its record.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class MapContract {

    private static final Owner OWNER = new Owner(ALICE);
    private static final ProjectId CHERRY = new ProjectId("cherry");

    private static final SourceKey FOR_ALL = new SourceKey("shared", "/repos/shared", "main", "adr", Optional.empty());
    private static final SourceKey OF_APPLE =
            new SourceKey("apple-records", "/repos/apple", "main", "adr", Optional.of(APPLE));
    private static final SourceKey OF_BANANA =
            new SourceKey("banana-records", "/repos/banana", "main", "adr", Optional.of(BANANA));
    /** The same place as that of apple. */
    private static final SourceKey RENAMED =
            new SourceKey("new-name", "/repos/apple", "main", "adr", Optional.of(APPLE));
    private static final SourceKey OF_CHERRY =
            new SourceKey("cherry-records", "/repos/cherry", "main", "adr", Optional.of(CHERRY));

    private static final int ALL = 100;

    private Store store;
    private List<SourceKey> configured = List.of(FOR_ALL, OF_APPLE, OF_BANANA);
    private int acts;
    private int entries;

    /** As in {@link StoreContract#newPlace()}. */
    protected abstract Supplier<Store> newPlace();

    @BeforeEach
    void openAStoreWithTwoProjects() {
        store = newPlace().get();
        act(new Act.ProjectMade(project(APPLE, "Apple", false)), new Act.ProjectMade(project(BANANA, "Banana", true)));
    }

    @AfterEach
    void closeTheStore() {
        store.close();
    }

    // What happens

    private void act(Act... some) {
        store.change(OWNER, changes -> {
            for (var act : some) {
                changes.add(at(acts++), act);
            }
            return null;
        });
    }

    private void read(SourceKey source, int... numbers) {
        store.change(source, changes -> {
            for (var number : numbers) {
                changes.noticed(at(entries), entry(++entries, number));
            }
            return null;
        });
    }

    private static VersionId id(int rule, int number) {
        return version(rule * 100 + number);
    }

    private static Act.Proposed proposed(int rule, int number, Reach reach, Set<WorkKind> kinds, Item... madeFrom) {
        return proposed(rule, number, reach, kinds, List.of(), madeFrom);
    }

    /** {@code others}: the rules that it contradicts. */
    private static Act.Proposed proposed(int rule, int number, Reach reach, Set<WorkKind> kinds, List<Integer> others,
            Item... madeFrom) {
        var links = others.stream().<Link>map(other -> new Link.Contradicts(rule(other))).toList();
        return new Act.Proposed(rule(rule), id(rule, number), number, new Content("text", "because", Priority.P0, reach,
                kinds, Set.of(), links), Optional.empty(), List.of(), List.of(madeFrom));
    }

    /** With the version before it, which waits. */
    private static Act.Proposed insteadOfTheWaiting(Act.Proposed next) {
        return new Act.Proposed(next.rule(), next.version(), next.number(), next.content(),
                Optional.of(version((int) next.version().value().getLeastSignificantBits() - 1)), List.of(),
                next.madeFrom());
    }

    private static Act.Approved yes(int rule, int number, VersionId... replaced) {
        return new Act.Approved(id(rule, number), Set.of(replaced), Set.of());
    }

    private static Act.Rejected no(int rule, int number) {
        return new Act.Rejected(id(rule, number));
    }

    private static Act.Withdrawn withdrawn(int rule, int number) {
        return new Act.Withdrawn(id(rule, number), Optional.empty());
    }

    // What the owner gets

    private <T> T ask(Function<MapView, T> question) {
        return store.ask(OWNER, view -> question.apply(view.map(configured)));
    }

    private static Choice of(Reach reach) {
        return new Choice(Optional.of(reach), Optional.empty());
    }

    private static GroupKey.OfKind kind(String kind) {
        return new GroupKey.OfKind(Optional.of(new WorkKind(kind)));
    }

    private static Choice ofKind(String kind) {
        return new Choice(Optional.empty(), Optional.of(kind(kind)));
    }

    private static String name(GroupKey key) {
        return switch (key) {
            case GroupKey.OfReach(Reach.OneProject(var project)) -> project.value();
            case GroupKey.OfReach _ -> "all";
            case GroupKey.OfKind(var kind) -> kind.map(WorkKind::value).orElse("none");
        };
    }

    private static String says(Numbers numbers) {
        return numbers.inForce() + " " + numbers.waiting() + " " + numbers.clashes() + " " + numbers.itemsUsed()
                + numbers.held().map(held -> ", held " + held.items() + " " + held.withoutRule()).orElse("");
    }

    private static String says(MapView.RuleCounts rule) {
        return rule.rule().value().getLeastSignificantBits() + ": " + rule.itemsUsed() + " " + rule.clashes();
    }

    /** The total and then each group. */
    private List<String> groups(Choice choice, By by) {
        var groups = ask(map -> map.groups(choice, by, Optional.empty(), ALL));
        return Stream.concat(Stream.of("total: " + says(groups.total())), groups.part().stream()
                .map(group -> name(group.key()) + ": " + says(group.numbers()))).toList();
    }

    /** "apple-banana: 1 0" for two groups with one shared item and no clash. */
    private List<String> connections(Choice choice, By by) {
        return ask(map -> map.connections(choice, by, Optional.empty(), ALL)).stream().map(MapContract::says).toList();
    }

    private static String says(MapView.Pair pair) {
        return name(pair.key().first()) + "-" + name(pair.key().second()) + ": " + pair.itemsUsed() + " "
                + pair.clashes();
    }

    private List<String> rules(Choice choice) {
        return ask(map -> map.rules(choice, Optional.empty(), ALL)).stream().map(MapContract::says).toList();
    }

    private String oneRule(int rule) {
        return says(ask(map -> map.rule(rule(rule))).orElseThrow());
    }

    private List<Integer> itemsOf(int rule) {
        return numbers(ask(map -> map.itemsOf(rule(rule), Optional.empty(), ALL)));
    }

    private List<Integer> withoutRule() {
        return withoutRule(Optional.empty());
    }

    private List<Integer> withoutRule(Optional<Reach> reach) {
        return numbers(ask(map -> map.itemsWithoutRule(reach, Optional.empty(), Optional.empty(), ALL)));
    }

    private static List<Integer> numbers(List<MapView.ItemRow> rows) {
        return rows.stream().map(MapView.ItemRow::number).toList();
    }

    private List<String> clashesOf(int rule) {
        return ask(map -> map.clashesOf(rule(rule), Optional.empty(), ALL)).stream()
                .map(clash -> says(clash.other()) + " " + clash.saidBy()).toList();
    }

    private MapView.ItemRow item(SourceKey source, int number) {
        return ask(map -> map.item(record(source, number).id())).orElseThrow();
    }

    // The levels

    /** Rule 1 is for all, 2 and 3 for apple, 4 for banana. Records 1 to 3 are of apple and 4 is for all. */
    private void fourRules() {
        read(OF_APPLE, 1, 2, 3);
        read(FOR_ALL, 4);
        act(proposed(1, 1, EVERYWHERE, kinds(), record(FOR_ALL, 4)), yes(1, 1),
                proposed(2, 1, IN_APPLE, kinds("java", "tests"), List.of(1), record(OF_APPLE, 1)), yes(2, 1),
                proposed(2, 2, IN_APPLE, kinds("java"), record(OF_APPLE, 2)),
                proposed(3, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)),
                proposed(4, 1, IN_BANANA, kinds("java"), List.of(3), record(OF_APPLE, 1)), yes(4, 1));
    }

    /** Issue 32, criteria 4 and 5: everything, by project and by kind of work. */
    @Test
    void everythingHasItsNumbersByProjectAndByKind() {
        assertEquals(List.of("total: 0 0 0 0, held 0 0", "all: 0 0 0 0, held 0 0", "apple: 0 0 0 0, held 0 0",
                "banana: 0 0 0 0, held 0 0"), groups(Choice.EVERYTHING, By.REACH));
        assertEquals(List.of("total: 0 0 0 0, held 0 0"), groups(Choice.EVERYTHING, By.KIND));

        fourRules();

        assertEquals(List.of("total: 3 2 2 3, held 4 1", "all: 1 0 1 1, held 1 0", "apple: 1 2 2 2, held 3 1",
                "banana: 1 0 1 1, held 0 0"), groups(Choice.EVERYTHING, By.REACH));
        assertEquals(List.of("total: 3 2 2 3, held 4 1", "none: 1 1 2 2", "java: 2 1 2 2", "tests: 1 0 1 2"),
                groups(Choice.EVERYTHING, By.KIND));
    }

    /** Issue 32, criterion 4: from one project to its kinds of work. */
    @Test
    void oneProjectHasItsKindsAndTheItemsThatItHolds() {
        fourRules();

        assertEquals(List.of("total: 1 2 2 2, held 3 1", "none: 0 1 1 1", "java: 1 1 1 2", "tests: 1 0 1 2"),
                groups(of(IN_APPLE), By.KIND));
        assertEquals(List.of("total: 1 0 1 1, held 1 0", "none: 1 0 1 1"), groups(of(EVERYWHERE), By.KIND));
        assertEquals(List.of("total: 2 1 2 2", "all: 0 0 0 0", "apple: 1 1 1 2", "banana: 1 0 1 1"),
                groups(ofKind("java"), By.REACH));
        assertEquals(List.of("total: 0 0 0 0, held 0 0"),
                groups(of(new Reach.OneProject(CHERRY)), By.KIND), "a project that nothing names");
        assertEquals("total: 0 0 0 0", groups(ofKind("no-such-kind"), By.REACH).getFirst());
    }

    /** Issue 32, criterion 4: from a kind of work to its rules, in parts. */
    @Test
    void theRulesOfAChoiceComeNewestFirstAndInParts() {
        fourRules();

        assertEquals(List.of("4: 1 1", "3: 1 1", "2: 2 1", "1: 1 1"), rules(Choice.EVERYTHING));
        assertEquals(List.of("4: 1 1", "2: 2 1"), rules(ofKind("java")));
        assertEquals(List.of("3: 1 1", "2: 2 1"), rules(of(IN_APPLE)));
        assertEquals(List.of("3: 1 1"), rules(new Choice(Optional.of(IN_APPLE),
                Optional.of(new GroupKey.OfKind(Optional.empty())))));
        for (var most = 1; most <= 4; most++) {
            var size = most;
            assertEquals(rules(Choice.EVERYTHING), ask(map -> MapHistories.inParts(size,
                    (after, count) -> map.rules(Choice.EVERYTHING, after, count), MapView.RuleCounts::rule)).stream()
                    .map(MapContract::says).toList(), "in parts of " + most);
        }
    }

    /** Issue 32, criteria 1 and 4: one rule, its items and its clashes in both directions. */
    @Test
    void aRuleHasItsItemsNewestFirstAndItsClashesInBothDirections() {
        fourRules();

        assertEquals("2: 2 1", oneRule(2));
        assertEquals(List.of(2, 1), itemsOf(2));
        assertEquals(List.of("1: 1 1 THIS"), clashesOf(2));
        assertEquals(List.of("2: 2 1 OTHER"), clashesOf(1));
        assertEquals(new MapView.ItemRow(record(OF_APPLE, 1), 1, OF_APPLE, true, 3), item(OF_APPLE, 1));
        assertEquals(List.of("4: 1 1", "3: 1 1", "2: 2 1"), ask(map -> map.rulesOf(record(OF_APPLE, 1).id(),
                Optional.empty(), ALL)).stream().map(MapContract::says).toList());
    }

    // The order

    /** By the characters, where a hyphen comes before each letter. */
    @Test
    void groupsComeByNameAlsoWithAHyphen() {
        act(new Act.ProjectMade(project(new ProjectId("apple-pie"), "Pie", false)),
                new Act.ProjectMade(project(new ProjectId("applesauce"), "Sauce", false)),
                proposed(1, 1, IN_APPLE, kinds("ab", "a-c", "b")));

        assertEquals(List.of("all", "apple", "apple-pie", "applesauce", "banana"), names(By.REACH));
        assertEquals(List.of("a-c", "ab", "b"), names(By.KIND));
    }

    private List<String> names(By by) {
        return ask(map -> map.groups(Choice.EVERYTHING, by, Optional.empty(), ALL)).part().stream()
                .map(group -> name(group.key())).toList();
    }

    /** Neither the times nor the identifiers say what was stored last. */
    @Test
    void theLastOneStoredComesFirstWhateverItsTime() {
        store.change(OF_APPLE, changes -> {
            changes.noticed(at(9), entry(1, 2));
            changes.noticed(at(5), entry(2, 1));
            changes.noticed(at(1), entry(3, 2));
            return null;
        });
        store.change(OWNER, changes -> {
            changes.add(at(9), proposed(3, 1, IN_APPLE, kinds(), record(OF_APPLE, 1), record(OF_APPLE, 2)));
            changes.add(at(5), proposed(2, 1, IN_APPLE, kinds(), List.of(3), record(OF_APPLE, 1)));
            changes.add(at(1), proposed(1, 1, IN_APPLE, kinds(), List.of(3), record(OF_APPLE, 1)));
            return null;
        });

        assertEquals(List.of("1: 1 1", "2: 1 1", "3: 2 2"), rules(Choice.EVERYTHING));
        assertEquals(List.of("1: 1 1 OTHER", "2: 1 1 OTHER"), clashesOf(3));
        assertEquals(List.of(1, 2), itemsOf(3));
        assertEquals(Optional.of(entry(3, 2)), newest(OF_APPLE, 2));
    }

    // Clashes

    @Test
    void twoRulesThatContradictEachOtherAreOneClash() {
        act(proposed(1, 1, IN_APPLE, kinds()), yes(1, 1),
                proposed(2, 1, IN_APPLE, kinds(), List.of(1)), yes(2, 1),
                proposed(1, 2, IN_APPLE, kinds(), List.of(2)));

        assertEquals("total: 2 1 1 0, held 0 0", groups(Choice.EVERYTHING, By.REACH).getFirst());
        assertEquals(List.of("2: 0 1", "1: 0 1"), rules(Choice.EVERYTHING));
        assertEquals(List.of("2: 0 1 BOTH"), clashesOf(1));
        assertEquals(List.of("1: 0 1 BOTH"), clashesOf(2));
    }

    @Test
    void aRuleThatEndedClashesWithNothing() {
        act(proposed(1, 1, IN_APPLE, kinds()), yes(1, 1), proposed(2, 1, IN_BANANA, kinds(), List.of(1)));
        assertEquals(List.of("2: 0 1 OTHER"), clashesOf(1));

        act(withdrawn(1, 1));

        assertEquals("total: 0 1 0 0, held 0 0", groups(Choice.EVERYTHING, By.REACH).getFirst());
        assertEquals(List.of(), connections(Choice.EVERYTHING, By.REACH));
        assertEquals("1: 0 0", oneRule(1));
        assertEquals(List.of(), clashesOf(1));
        assertEquals(List.of(), clashesOf(2));
    }

    @Test
    void onlyWhatACurrentVersionSaysIsAClash() {
        act(proposed(1, 1, IN_APPLE, kinds()), proposed(2, 1, IN_APPLE, kinds(), List.of(1)), yes(2, 1));
        assertEquals("2: 0 1", oneRule(2));

        act(proposed(2, 2, IN_APPLE, kinds()), yes(2, 2, id(2, 1)));
        assertEquals("2: 0 0", oneRule(2));
    }

    // Connections

    /** Issue 32, criterion 5: what connects two groups. */
    @Test
    void groupsAreConnectedByASharedItemOrAClashAndByNothingElse() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds("a"), record(OF_APPLE, 1)), proposed(2, 1, IN_BANANA, kinds("b")));
        assertEquals(List.of(), connections(Choice.EVERYTHING, By.REACH));

        act(proposed(3, 1, IN_BANANA, kinds("b"), record(OF_APPLE, 1)));
        assertEquals(List.of("apple-banana: 1 0"), connections(Choice.EVERYTHING, By.REACH));
        assertEquals(List.of("a-b: 1 0"), connections(Choice.EVERYTHING, By.KIND));

        act(proposed(4, 1, EVERYWHERE, kinds("c"), List.of(2, 1)));
        assertEquals(List.of("all-apple: 0 1", "all-banana: 0 1", "apple-banana: 1 0"),
                connections(Choice.EVERYTHING, By.REACH));
        assertEquals(List.of(), connections(of(IN_APPLE), By.KIND), "within one group");
    }

    @Test
    void aRuleInTwoGroupsConnectsThemByItsItemsButNotByAClashWithAThird() {
        read(OF_APPLE, 1);
        act(proposed(1, 1, IN_APPLE, kinds("a", "b"), record(OF_APPLE, 1)),
                proposed(2, 1, IN_APPLE, kinds("c"), List.of(1)));

        assertEquals(List.of("a-b: 1 0", "a-c: 0 1", "b-c: 0 1"), connections(Choice.EVERYTHING, By.KIND));
    }

    @Test
    void connectionsComeInPartsAndNoneIsLostAtTheCut() {
        act(proposed(1, 1, IN_APPLE, kinds("a")), proposed(2, 1, IN_APPLE, kinds("b"), List.of(1)),
                proposed(3, 1, IN_APPLE, kinds("c"), List.of(1, 2)),
                proposed(4, 1, IN_APPLE, kinds("d"), List.of(1, 2, 3)));
        var whole = List.of("a-b: 0 1", "a-c: 0 1", "a-d: 0 1", "b-c: 0 1", "b-d: 0 1", "c-d: 0 1");

        assertEquals(whole, connections(Choice.EVERYTHING, By.KIND));
        for (var most = 1; most <= 6; most++) {
            var size = most;
            assertEquals(whole, ask(map -> MapHistories.inParts(size,
                    (after, count) -> map.connections(Choice.EVERYTHING, By.KIND, after, count), MapView.Pair::key))
                    .stream().map(MapContract::says).toList(), "in parts of " + most);
        }
        var between = new MapView.PairKey(kind("aa"), kind("zz"));
        assertEquals("b-c: 0 1", says(ask(map -> map.connections(Choice.EVERYTHING, By.KIND, Optional.of(between), 1))
                .getFirst()), "after a pair that does not exist");
    }

    @Test
    void aRuleWithFiftyKindsCountsOnceInEachAndOnceInTheTotal() {
        read(OF_APPLE, 1);
        var names = IntStream.range(10, 60).mapToObj(number -> "kind-" + number).toArray(String[]::new);
        act(proposed(1, 1, IN_APPLE, kinds(names), record(OF_APPLE, 1)));

        assertEquals(Stream.concat(Stream.of("total: 0 1 0 1, held 1 0"),
                Stream.of(names).map(name -> name + ": 0 1 0 1")).toList(), groups(Choice.EVERYTHING, By.KIND));
        var pairs = ask(map -> map.connections(Choice.EVERYTHING, By.KIND, Optional.empty(), 10_000));
        assertEquals(50 * 49 / 2, pairs.size());
        assertEquals(Set.of(1), Set.copyOf(pairs.stream().map(MapView.Pair::itemsUsed).toList()));
    }

    // Which link counts

    /** Issue 32, criterion 1: a record is without a rule until one comes from it. */
    @Test
    void aRecordLeavesTheListWithAProposalAndComesBackWithANo() {
        read(OF_APPLE, 1, 2);
        assertEquals(List.of(2, 1), withoutRule());

        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)));
        assertEquals(List.of(2), withoutRule());
        assertEquals(List.of(1), itemsOf(1));

        act(no(1, 1));
        assertEquals(List.of(2, 1), withoutRule());
        assertEquals(List.of(), itemsOf(1));
        assertEquals("1: 0 0", oneRule(1));
        assertEquals(List.of(), rules(Choice.EVERYTHING));
    }

    @Test
    void aVersionThatWasRejectedLeadsToNoItemAlsoIfItsRuleIsInForce() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)), yes(1, 1),
                proposed(1, 2, IN_APPLE, kinds(), record(OF_APPLE, 2)));
        assertEquals(List.of(2, 1), itemsOf(1));

        act(no(1, 2));
        assertEquals(List.of(1), itemsOf(1));
        assertEquals(List.of(2), withoutRule());
    }

    @Test
    void whatAReplacedVersionCameFromStaysWithTheRule() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)), yes(1, 1),
                proposed(1, 2, IN_APPLE, kinds(), record(OF_APPLE, 2)), yes(1, 2, id(1, 1)));

        assertEquals(List.of(2, 1), itemsOf(1));
        assertEquals(List.of(), withoutRule());
    }

    @Test
    void anOutdatedVersionGoesAsTheNextOneThatIsNot() {
        read(OF_APPLE, 1, 2, 3);
        act(proposed(1, 1, IN_APPLE, kinds()), yes(1, 1),
                proposed(1, 2, IN_APPLE, kinds(), record(OF_APPLE, 1)),
                insteadOfTheWaiting(proposed(1, 3, IN_APPLE, kinds(), record(OF_APPLE, 2))),
                insteadOfTheWaiting(proposed(1, 4, IN_APPLE, kinds(), record(OF_APPLE, 3))));
        assertEquals(List.of(3, 2, 1), itemsOf(1), "the last one waits");

        act(no(1, 4));
        assertEquals(List.of(), itemsOf(1), "after a no");
        assertEquals(List.of(3, 2, 1), withoutRule());

        act(proposed(1, 5, IN_APPLE, kinds(), record(OF_APPLE, 3)),
                insteadOfTheWaiting(proposed(1, 6, IN_APPLE, kinds())), yes(1, 6, id(1, 1)));
        assertEquals(List.of(3), itemsOf(1), "after a yes, which is not for what was rejected");
    }

    @Test
    void theTenthVersionIsNewerThanTheNinth() {
        read(OF_APPLE, 1);
        act(proposed(1, 1, IN_APPLE, kinds()));
        for (var number = 2; number <= 10; number++) {
            act(insteadOfTheWaiting(number == 9 ? proposed(1, 9, IN_APPLE, kinds(), record(OF_APPLE, 1))
                    : proposed(1, number, IN_APPLE, kinds())));
        }

        assertEquals(List.of(1), itemsOf(1), "version 9 goes as version 10, which waits");
    }

    @Test
    void anOutdatedVersionWithNothingAfterItLeadsToNoItem() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)), yes(1, 1),
                proposed(2, 1, IN_APPLE, kinds()), yes(2, 1),
                proposed(2, 2, IN_APPLE, kinds(), record(OF_APPLE, 2)),
                new Act.Withdrawn(id(2, 1), Optional.of(id(2, 2))), proposed(2, 3, IN_APPLE, kinds()));
        assertEquals(List.of(2), itemsOf(2), "the next version waits");

        act(no(2, 3));
        assertEquals(List.of(2), withoutRule());
    }

    @Test
    void aRuleThatIsWithdrawnGivesItsItemsBackUntilItGetsANewVersion() {
        read(OF_APPLE, 1);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)), yes(1, 1), withdrawn(1, 1));
        assertEquals(List.of(1), withoutRule());

        act(proposed(1, 2, IN_APPLE, kinds()));
        assertEquals(List.of(1), itemsOf(1));

        act(no(1, 2));
        assertEquals(List.of(1), withoutRule());
    }

    @Test
    void aRuleThatIsReplacedAsAWholeGivesItsItemsBackButForThoseOfOthers() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1), record(OF_APPLE, 2)), yes(1, 1),
                proposed(2, 1, IN_APPLE, kinds(), record(OF_APPLE, 2)), yes(2, 1, id(1, 1)));

        assertEquals(List.of(1), withoutRule());
        assertEquals(List.of(2), itemsOf(2));
        assertEquals("1: 0 0", oneRule(1));
    }

    // One rule in two groups

    @Test
    void eachVersionCountsWhereItIsForAndForItsOwnKinds() {
        read(OF_APPLE, 1);
        act(proposed(1, 1, IN_APPLE, kinds("a"), record(OF_APPLE, 1)), yes(1, 1), proposed(1, 2, IN_BANANA, kinds()),
                proposed(2, 1, EVERYWHERE, kinds("b"), List.of(1)));

        assertEquals(List.of("total: 1 2 1 1, held 1 0", "all: 0 1 1 0, held 0 0", "apple: 1 0 1 1, held 1 0",
                "banana: 0 1 1 1, held 0 0"), groups(Choice.EVERYTHING, By.REACH));
        assertEquals(List.of("total: 1 2 1 1, held 1 0", "none: 0 1 1 1", "a: 1 0 1 1", "b: 0 1 1 0"),
                groups(Choice.EVERYTHING, By.KIND));
        assertEquals(List.of("all-apple: 0 1", "all-banana: 0 1", "apple-banana: 1 0"),
                connections(Choice.EVERYTHING, By.REACH));
        assertEquals(rules(of(IN_APPLE)), rules(of(IN_BANANA)));
    }

    // Where items are

    @Test
    void aRecordIsTheSameUnderTheNewNameOfItsSource() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)));
        configured = List.of(RENAMED);

        assertEquals(List.of("total: 0 1 0 1, held 2 1", "all: 0 0 0 0, held 0 0", "apple: 0 1 0 1, held 2 1",
                "banana: 0 0 0 0, held 0 0"), groups(Choice.EVERYTHING, By.REACH));
        assertEquals(new MapView.ItemRow(record(OF_APPLE, 1), 1, OF_APPLE, true, 1), item(RENAMED, 1),
                "the source of the last entry, as the new one has none");

        read(RENAMED, 2, 1, 3);

        assertEquals(List.of(3, 2), withoutRule(), "each once, in the order of their first entries");
        assertEquals(new MapView.ItemRow(record(OF_APPLE, 1), 1, RENAMED, true, 1), item(OF_APPLE, 1));
    }

    @Test
    void ofTwoSourcesOverOnePlaceTheFirstOneWithAnEntryIsShown() {
        configured = List.of(RENAMED, OF_APPLE);
        read(OF_APPLE, 1, 2);
        read(RENAMED, 1);
        read(OF_APPLE, 1);

        assertEquals("total: 0 0 0 0, held 2 2", groups(Choice.EVERYTHING, By.REACH).getFirst());
        assertEquals(RENAMED, item(OF_APPLE, 1).shownFrom());
        assertEquals(OF_APPLE, item(OF_APPLE, 2).shownFrom());

        configured = List.of(OF_APPLE, RENAMED);
        assertEquals(OF_APPLE, item(OF_APPLE, 1).shownFrom());

        configured = List.of();
        read(RENAMED, 2);
        assertEquals(new MapView.ItemRow(record(OF_APPLE, 2), 2, RENAMED, false, 0), item(OF_APPLE, 2));
    }

    @Test
    void anItemOutsideTheSettingsIsHeldOnlyWhileARuleComesFromIt() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_BANANA, kinds(), record(OF_APPLE, 1)));
        configured = List.of(OF_BANANA);

        assertEquals("apple: 0 0 0 0, held 1 0", groups(Choice.EVERYTHING, By.REACH).get(2));
        assertEquals(List.of(), withoutRule());
        assertEquals(List.of(new MapView.ItemRow(record(OF_APPLE, 1), 1, OF_APPLE, false, 1)),
                ask(map -> map.itemsOf(rule(1), Optional.empty(), ALL)));

        act(no(1, 1));
        assertEquals("apple: 0 0 0 0, held 0 0", groups(Choice.EVERYTHING, By.REACH).get(2));
        assertEquals(new MapView.ItemRow(record(OF_APPLE, 2), 2, OF_APPLE, false, 0), item(OF_APPLE, 2));
    }

    @Test
    void anotherPlaceHasOtherRecords() {
        read(OF_APPLE, 1);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)));
        for (var moved : List.of(new SourceKey("apple-records", "/repos/moved", "main", "adr", Optional.of(APPLE)),
                new SourceKey("apple-records", "/repos/apple", "next", "adr", Optional.of(APPLE)),
                new SourceKey("apple-records", "/repos/apple", "main", "docs", Optional.of(APPLE)),
                new SourceKey("apple-records", "/repos/apple", "main", "adr", Optional.of(BANANA)))) {
            configured = List.of(moved);
            read(moved, 1);

            assertEquals(List.of(1), withoutRule(), "only the new one of " + moved);
            assertEquals(new MapView.ItemRow(record(moved, 1), 1, moved, true, 0), item(moved, 1));
            assertEquals(new MapView.ItemRow(record(OF_APPLE, 1), 1, OF_APPLE, false, 1), item(OF_APPLE, 1));
        }
    }

    @Test
    void aProjectThatOnlyASourceOrAnItemNamesHasAGroup() {
        configured = List.of(OF_CHERRY);
        assertEquals("cherry: 0 0 0 0, held 0 0", groups(Choice.EVERYTHING, By.REACH).getLast());

        read(OF_CHERRY, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_CHERRY, 1)));
        assertEquals("cherry: 0 0 0 0, held 2 1", groups(Choice.EVERYTHING, By.REACH).getLast());

        configured = List.of();
        assertEquals("cherry: 0 0 0 0, held 1 0", groups(Choice.EVERYTHING, By.REACH).getLast());
        act(no(1, 1));
        assertEquals("banana: 0 0 0 0, held 0 0", groups(Choice.EVERYTHING, By.REACH).getLast());
    }

    @Test
    void itemsWithoutARuleAreThoseOfTheProjectThatWasAskedFor() {
        read(OF_APPLE, 1);
        read(FOR_ALL, 2);
        read(OF_BANANA, 3);

        assertEquals(List.of(1), withoutRule(Optional.of(IN_APPLE)));
        assertEquals(List.of(2), withoutRule(Optional.of(EVERYWHERE)));
        assertEquals(List.of(3), withoutRule(Optional.of(IN_BANANA)));
        assertEquals(List.of(3, 2, 1), withoutRule());
    }

    // Parts

    @Test
    void aPartGoesOnWhereTheLastOneEndedWhateverHappenedBetween() {
        read(OF_APPLE, 1, 2, 3, 4);
        act(proposed(1, 1, IN_APPLE, kinds()), proposed(2, 1, IN_APPLE, kinds()), proposed(3, 1, IN_APPLE, kinds()),
                proposed(4, 1, IN_APPLE, kinds()));

        // The last entry of the part before leaves the list, and a new one comes.
        act(no(3, 1), proposed(5, 1, IN_APPLE, kinds(), record(OF_APPLE, 3)));
        read(OF_APPLE, 5);

        assertEquals(List.of("2: 0 0", "1: 0 0"), ask(map -> map.rules(Choice.EVERYTHING, Optional.of(rule(3)), ALL))
                .stream().map(MapContract::says).toList());
        assertEquals(List.of(2, 1), numbers(ask(map -> map.itemsWithoutRule(Optional.empty(), Optional.empty(),
                Optional.of(record(OF_APPLE, 3).id()), ALL))));
        assertEquals(List.of("banana"), ask(map -> map.groups(Choice.EVERYTHING, By.REACH,
                Optional.of(new GroupKey.OfReach(new Reach.OneProject(new ProjectId("apricot")))), ALL)).part().stream()
                .map(group -> name(group.key())).toList(), "after a group that does not exist");
    }

    @Test
    void whatLeftTheListsOfARuleAndOfAnItemKeepsItsPlaceInThem() {
        read(OF_APPLE, 1, 2, 3);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1), record(OF_APPLE, 3)), yes(1, 1),
                proposed(1, 2, IN_APPLE, kinds(), record(OF_APPLE, 2)),
                proposed(2, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)),
                proposed(3, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)),
                proposed(4, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)));

        act(no(1, 2), no(3, 1));

        assertEquals(List.of(1), numbers(ask(map -> map.itemsOf(rule(1), Optional.of(record(OF_APPLE, 2).id()), ALL))));
        assertEquals(List.of(rule(2)), ask(map -> map.clashesOf(rule(1), Optional.of(rule(3)), ALL)).stream()
                .map(clash -> clash.other().rule()).toList());
        assertEquals(List.of(rule(2), rule(1)), ask(map -> map.rulesOf(record(OF_APPLE, 1).id(),
                Optional.of(rule(3)), ALL)).stream().map(MapView.RuleCounts::rule).toList());
    }

    @Test
    void itemsAndClashesOfARuleComeInParts() {
        read(OF_APPLE, 1, 2, 3);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 2), record(OF_APPLE, 1), record(OF_APPLE, 3)),
                proposed(2, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)),
                proposed(3, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)));

        assertEquals(List.of(3, 2, 1), numbers(ask(map -> MapHistories.inParts(1,
                (after, most) -> map.itemsOf(rule(1), after, most), (MapView.ItemRow row) -> row.item().id()))));
        assertEquals(List.of("3: 1 1", "2: 1 1"), ask(map -> MapHistories.inParts(1,
                (after, most) -> map.clashesOf(rule(1), after, most),
                (MapView.Clash clash) -> clash.other().rule())).stream()
                .map(clash -> says(clash.other())).toList());
        assertEquals(List.of("3: 1 1", "2: 1 1", "1: 3 2"), ask(map -> MapHistories.inParts(1,
                (after, most) -> map.rulesOf(record(OF_APPLE, 1).id(), after, most), MapView.RuleCounts::rule)).stream()
                .map(MapContract::says).toList());
    }

    @Test
    void whatNeverExistedIsEmptyAndNothingComesAfterIt() {
        read(OF_APPLE, 1, 2);
        act(proposed(1, 1, IN_APPLE, kinds(), record(OF_APPLE, 1)),
                proposed(2, 1, IN_APPLE, kinds(), List.of(1), record(OF_APPLE, 1)));
        var noRule = Parts.NO_RULE;
        var noItem = new ItemId(new UUID(9, 9));

        assertEquals(Optional.empty(), ask(map -> map.rule(noRule)));
        assertEquals(Optional.empty(), ask(map -> map.item(noItem)));
        assertEquals(List.of(), ask(map -> map.itemsOf(noRule, Optional.empty(), ALL)));
        assertEquals(List.of(), ask(map -> map.clashesOf(noRule, Optional.empty(), ALL)));
        assertEquals(List.of(), ask(map -> map.rulesOf(noItem, Optional.empty(), ALL)));
        assertEquals(List.of(), ask(map -> map.rules(Choice.EVERYTHING, Optional.of(noRule), ALL)));
        assertEquals(List.of(), ask(map -> map.itemsOf(rule(1), Optional.of(noItem), ALL)));
        assertEquals(List.of(), ask(map -> map.clashesOf(rule(1), Optional.of(noRule), ALL)));
        assertEquals(List.of(), ask(map -> map.rulesOf(record(OF_APPLE, 1).id(), Optional.of(noRule), ALL)));
        assertEquals(List.of(), ask(map -> map.itemsWithoutRule(Optional.empty(), Optional.empty(),
                Optional.of(noItem), ALL)));
    }

    @Test
    void groupsOfWhatTheChoiceNamesAlreadyAreRefused() {
        var inApple = of(IN_APPLE);
        var java = ofKind("java");
        var afterAKind = Optional.<GroupKey>of(kind("java"));

        assertRefused(map -> map.groups(inApple, By.REACH, Optional.empty(), 1));
        assertRefused(map -> map.connections(inApple, By.REACH, Optional.empty(), 1));
        assertRefused(map -> map.groups(java, By.KIND, Optional.empty(), 1));
        assertRefused(map -> map.connections(java, By.KIND, Optional.empty(), 1));
        assertRefused(map -> map.groups(Choice.EVERYTHING, By.REACH, afterAKind, 1));
        assertRefused(map -> map.connections(Choice.EVERYTHING, By.REACH,
                Optional.of(new MapView.PairKey(kind("java"), kind("tests"))), 1));
    }

    private void assertRefused(Function<MapView, Object> question) {
        assertThrows(IllegalArgumentException.class, () -> ask(question));
    }

    // One moment, and the newest entry

    @Test
    void thePositionGrowsWithEachChangeAndDoesNotMoveWithTheSettings() {
        var before = ask(MapView::position);
        assertTrue(before.isNewest());

        act(proposed(1, 1, IN_APPLE, kinds()));
        var afterAnAct = ask(MapView::position);
        read(OF_APPLE, 1);
        var afterAnEntry = ask(MapView::position);

        assertEquals(List.of(before.upTo() + 1, before.upTo() + 2), List.of(afterAnAct.upTo(), afterAnEntry.upTo()));
        configured = List.of();
        assertEquals(afterAnEntry, ask(MapView::position));
    }

    @Test
    void theNewestEntryIsTheLastOneOfThisSourceAndRecord() {
        read(OF_APPLE, 1, 1, 2);
        read(RENAMED, 1);

        assertEquals(Optional.of(entry(2, 1)), newest(OF_APPLE, 1));
        assertEquals(Optional.of(entry(4, 1)), newest(RENAMED, 1));
        assertEquals(Optional.empty(), newest(OF_APPLE, 3));
        assertEquals(Optional.empty(), newest(OF_BANANA, 1));
    }

    private Optional<Noticed> newest(SourceKey source, int number) {
        return store.ask(OWNER, view -> view.newest(source, number));
    }
}
