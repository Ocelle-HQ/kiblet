// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import static dev.ocelle.kiblet.core.State.IN_FORCE;
import static dev.ocelle.kiblet.core.State.OUTDATED;
import static dev.ocelle.kiblet.core.State.REJECTED;
import static dev.ocelle.kiblet.core.State.REPLACED;
import static dev.ocelle.kiblet.core.State.WAITING;
import static dev.ocelle.kiblet.core.State.WITHDRAWN;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.Clash;
import dev.ocelle.kiblet.core.map.MapView.Group;
import dev.ocelle.kiblet.core.map.MapView.Hanging;
import dev.ocelle.kiblet.core.map.MapView.JoinedBy;
import dev.ocelle.kiblet.core.map.MapView.Pair;
import dev.ocelle.kiblet.core.map.MapView.PairKey;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.map.MapView.SaidBy;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.LongStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** {@link Tally} against a plain count that goes through everything for each number. */
class TallyTest {

    private static final int RUNS = 150;
    private static final int ITEMS = 6;
    private static final List<Integer> PARTS = List.of(1, 2, 100);

    private static final Reach EVERYWHERE = new Reach.AllProjects();
    private static final List<Reach> REACHES = List.of(EVERYWHERE, project("apple"), project("banana"),
            project("cherry"));
    private static final List<WorkKind> KINDS = Stream.of("docs", "java", "tests").map(WorkKind::new).toList();
    private static final List<GroupKey.OfKind> KIND_KEYS = Stream.concat(Stream.of(Optional.<WorkKind>empty()),
            Stream.concat(KINDS.stream(), Stream.of(new WorkKind("kiln"))).map(Optional::of))
            .map(GroupKey.OfKind::new).toList();

    private static Reach project(String name) {
        return new Reach.OneProject(new ProjectId(name));
    }

    private static RuleId id(long number) {
        return new RuleId(new UUID(1, number));
    }

    private static Tally.Line line(State state, Reach reach, Set<WorkKind> kinds, Long... items) {
        return new Tally.Line(state, reach, kinds, List.of(items));
    }

    /** {@code said}: the rules that its current versions contradict, {@code partsOf}: those that they replace in part. */
    private record Made(long place, List<Tally.Line> newestFirst, Set<Long> said, Set<Long> partsOf) {

        boolean isCurrent() {
            return newestFirst.stream().anyMatch(line -> isCurrent(line.state()));
        }

        static boolean isCurrent(State state) {
            return state == IN_FORCE || state == WAITING;
        }

        boolean isIn(Choice choice) {
            return newestFirst.stream().anyMatch(line -> isCurrent(line.state())
                    && choice.has(line.reach(), line.kinds()));
        }

        int count(State state, Choice choice) {
            return (int) newestFirst.stream().filter(line -> line.state() == state
                    && choice.has(line.reach(), line.kinds())).count();
        }

        boolean comesFrom(long item) {
            return isCurrent() && IntStream.range(0, newestFirst.size())
                    .anyMatch(index -> newestFirst.get(index).items().contains(item) && counts(index));
        }

        private boolean counts(int index) {
            return switch (newestFirst.get(index).state()) {
                case REJECTED -> false;
                case OUTDATED -> index > 0 && counts(index - 1);
                default -> true;
            };
        }
    }

    /** {@code heldBy} and {@code isRead}: of each item, by its number. */
    private record World(List<Made> rules, List<Reach> heldBy, List<Boolean> isRead, Set<Reach> known) {

        static World random(SplittableRandom random) {
            var rules = IntStream.range(0, 1 + random.nextInt(6)).mapToObj(place -> new Made(place,
                    versions(random), others(random), others(random))).toList();
            return new World(rules,
                    IntStream.range(0, ITEMS).mapToObj(_ -> REACHES.get(random.nextInt(4))).toList(),
                    IntStream.range(0, ITEMS).mapToObj(_ -> random.nextBoolean()).toList(),
                    Set.of(REACHES.get(1), REACHES.get(2)));
        }

        /** Also the rule itself, and one that there is not. */
        private static Set<Long> others(SplittableRandom random) {
            return LongStream.range(0, 7).filter(_ -> random.nextInt(4) == 0).boxed().collect(Collectors.toSet());
        }

        /** At most one is in force and at most one waits. */
        private static List<Tally.Line> versions(SplittableRandom random) {
            var left = new ArrayList<>(List.of(IN_FORCE, WAITING, OUTDATED, OUTDATED, REJECTED, REPLACED, WITHDRAWN));
            return IntStream.range(0, 1 + random.nextInt(5)).mapToObj(_ -> new Tally.Line(
                    left.remove(random.nextInt(left.size())), REACHES.get(random.nextInt(3)),
                    KINDS.stream().filter(_ -> random.nextInt(3) == 0).collect(Collectors.toSet()),
                    LongStream.range(0, ITEMS).filter(_ -> random.nextInt(4) == 0).boxed().toList())).toList();
        }

        Tally tally() {
            var tally = new Tally();
            rules.forEach(rule -> tally.rule(id(rule.place()), rule.place(), rule.newestFirst()));
            rules.stream().filter(Made::isCurrent)
                    .forEach(rule -> {
                        rule.said().forEach(other -> tally.contradicts(id(rule.place()), id(other)));
                        rule.partsOf().forEach(other -> tally.replacesPart(id(rule.place()), id(other)));
                    });
            known.forEach(reach -> tally.holds(reach, 0));
            items().filter(item -> isRead.get((int) item)).forEach(item -> tally.holds(heldBy.get((int) item), 1));
            items().forEach(item -> tally.linked(item, heldBy.get((int) item), isRead.get((int) item)));
            return tally;
        }

        static LongStream items() {
            return LongStream.range(0, ITEMS);
        }

        Numbers numbers(Choice choice) {
            return new Numbers(rules.stream().mapToInt(rule -> rule.count(IN_FORCE, choice)).sum(),
                    rules.stream().mapToInt(rule -> rule.count(WAITING, choice)).sum(),
                    (int) pairsOfRules(true).filter(two -> two.stream().anyMatch(rule -> rule.isIn(choice))).count(),
                    (int) items().filter(item -> isUsed(item, choice)).count(),
                    choice.kind().isPresent() ? Optional.empty() : Optional.of(held(choice)));
        }

        private boolean isUsed(long item, Choice choice) {
            return rules.stream().anyMatch(rule -> rule.isIn(choice) && rule.comesFrom(item));
        }

        private Numbers.Held held(Choice choice) {
            var held = items().filter(item -> choice.has(heldBy.get((int) item), Set.of())
                    && (isRead.get((int) item) || isUsed(item, Choice.EVERYTHING))).boxed().toList();
            return new Numbers.Held(held.size(),
                    (int) held.stream().filter(item -> !isUsed(item, Choice.EVERYTHING)).count());
        }

        /** Two rules that clash, in both orders, or in one. */
        private Stream<List<Made>> pairsOfRules(boolean once) {
            return rules.stream().flatMap(one -> rules.stream()
                    .filter(two -> once ? one.place() < two.place() : one.place() != two.place())
                    .filter(two -> one.isCurrent() && two.isCurrent()
                            && (one.said().contains(two.place()) || two.said().contains(one.place())))
                    .map(two -> List.of(one, two)));
        }

        RuleCounts counts(Made rule) {
            return new RuleCounts(id(rule.place()), (int) items().filter(rule::comesFrom).count(),
                    (int) pairsOfRules(false).filter(two -> two.getFirst().equals(rule)).count());
        }

        List<Group> groups(Choice choice, By by) {
            var held = items().filter(item -> isRead.get((int) item) || isUsed(item, Choice.EVERYTHING))
                    .mapToObj(item -> heldBy.get((int) item)).collect(Collectors.toSet());
            var keys = by == By.KIND ? KIND_KEYS.stream() : REACHES.stream().filter(reach -> known.contains(reach)
                    || reach.equals(EVERYWHERE) || held.contains(reach)).map(GroupKey.OfReach::new);
            return keys.map(key -> new Group(key, numbers(choice.in(key)))).filter(group -> by == By.REACH
                    || group.numbers().inForce() + group.numbers().waiting() > 0).toList();
        }

        List<Pair> connections(Choice choice, By by) {
            var keys = groups(choice, by).stream().map(Group::key).toList();
            return IntStream.range(0, keys.size()).boxed().flatMap(first -> keys.stream().skip(first + 1L)
                    .map(second -> pair(choice, keys.get(first), second)))
                    .filter(pair -> pair.itemsUsed() + pair.clashes() > 0).toList();
        }

        private Pair pair(Choice choice, GroupKey first, GroupKey second) {
            var one = choice.in(first);
            var two = choice.in(second);
            return new Pair(new PairKey(first, second),
                    (int) items().filter(item -> isUsed(item, one) && isUsed(item, two)).count(),
                    (int) pairsOfRules(true).filter(clash -> clash.getFirst().isIn(one) && clash.getLast().isIn(two)
                            || clash.getFirst().isIn(two) && clash.getLast().isIn(one)).count());
        }

        /** Step by step, each time through all rules that were not reached before. */
        List<Hanging> hanging(long item, boolean withClashes) {
            var reached = new HashMap<Made, Hanging>();
            for (var steps = 1; steps <= rules.size(); steps++) {
                var nearer = steps - 1;
                var before = newestFirst().stream().filter(rule -> reached.containsKey(rule)
                        && reached.get(rule).steps() == nearer).toList();
                for (var rule : newestFirst().stream().filter(rule -> !reached.containsKey(rule)).toList()) {
                    if (steps == 1 && rule.comesFrom(item)) {
                        reached.put(rule, new Hanging(counts(rule), 1, Optional.empty(), JoinedBy.COMES_FROM));
                    }
                    before.stream().flatMap(from -> connection(from, rule, withClashes).stream()
                                    .map(by -> new Hanging(counts(rule), nearer + 1, Optional.of(id(from.place())), by)))
                            .findFirst().ifPresent(hanging -> reached.put(rule, hanging));
                }
            }
            return newestFirst().stream().filter(reached::containsKey).map(reached::get).toList();
        }

        private Optional<JoinedBy> connection(Made from, Made rule, boolean withClashes) {
            if (rule.partsOf().contains(from.place())) {
                return Optional.of(JoinedBy.REPLACES_PART);
            }
            return pairsOfRules(false).anyMatch(two -> withClashes && two.equals(List.of(from, rule)))
                    ? Optional.of(JoinedBy.CLASH) : Optional.empty();
        }

        List<Made> newestFirst() {
            return rules.stream().filter(Made::isCurrent).toList().reversed();
        }
    }

    private static void eachWorld(Consumer<World> check) {
        var random = new SplittableRandom(32);
        for (var run = 0; run < RUNS; run++) {
            var world = World.random(random);
            try {
                check.accept(world);
            } catch (RuntimeException | Error failure) {
                throw new AssertionError("run " + run + ": " + world, failure);
            }
        }
    }

    private static Stream<Choice> choices() {
        return Stream.concat(Stream.of(Optional.<Reach>empty()), REACHES.stream().map(Optional::of))
                .flatMap(reach -> Stream.concat(Stream.of(Optional.<GroupKey.OfKind>empty()),
                        KIND_KEYS.stream().map(Optional::of)).map(kind -> new Choice(reach, kind)));
    }

    private static boolean goTogether(Choice choice, By by) {
        return by == By.REACH ? choice.reach().isEmpty() : choice.kind().isEmpty();
    }

    /** Each part equals what the whole list has after the key, for every key whether it is in the list or not. */
    private static <K, T> void assertParts(List<T> whole, List<K> places, Function<T, K> keyOf,
            Comparator<K> order, BiFunction<Optional<K>, Integer, List<T>> part) {
        for (var most : PARTS) {
            assertEquals(whole.stream().limit(most).toList(), part.apply(Optional.empty(), most), "the first part");
            for (var after : places) {
                assertEquals(whole.stream().filter(entry -> order.compare(keyOf.apply(entry), after) > 0).limit(most)
                        .toList(), part.apply(Optional.of(after), most), "at most " + most + " after " + after);
            }
        }
    }

    private static List<GroupKey> keys(By by) {
        return by == By.KIND ? List.copyOf(KIND_KEYS)
                : REACHES.stream().<GroupKey>map(GroupKey.OfReach::new).toList();
    }

    @Test
    void theNumbersOfEachGroupAreThoseOfAPlainCount() {
        eachWorld(world -> {
            var tally = world.tally();
            choices().forEach(choice -> Stream.of(By.values()).filter(by -> goTogether(choice, by)).forEach(by -> {
                assertEquals(world.numbers(choice), tally.groups(choice, by, Optional.empty(), 1).total(),
                        () -> "the total of " + choice);
                assertParts(world.groups(choice, by), keys(by), Group::key, GroupKey.ORDER,
                        (after, most) -> tally.groups(choice, by, after, most).part());
            }));
        });
    }

    /** Also begun after any pair, and cut at each length. */
    @Test
    void theConnectionsAreThoseOfAPlainCount() {
        var order = Comparator.comparing(PairKey::first, GroupKey.ORDER)
                .thenComparing(PairKey::second, GroupKey.ORDER);
        eachWorld(world -> {
            var tally = world.tally();
            choices().forEach(choice -> Stream.of(By.values()).filter(by -> goTogether(choice, by)).forEach(by -> {
                var pairs = keys(by).stream().flatMap(first -> keys(by).stream()
                        .map(second -> new PairKey(first, second))).toList();
                assertParts(world.connections(choice, by), pairs, Pair::key, order,
                        (after, most) -> tally.connections(choice, by, after, most));
            }));
        });
    }

    @Test
    void theListsOfRulesAndItemsAreThoseOfAPlainCount() {
        var newestFirst = Comparator.<Long>reverseOrder();
        var places = LongStream.range(0, 8).boxed().toList();
        eachWorld(world -> {
            var tally = world.tally();
            choices().forEach(choice -> assertParts(world.newestFirst().stream().filter(rule -> rule.isIn(choice))
                    .map(world::counts).toList(), places, TallyTest::place, newestFirst,
                    (after, most) -> tally.rules(choice, after, most)));
            World.items().forEach(item -> {
                var rules = world.newestFirst().stream().filter(rule -> rule.comesFrom(item)).map(world::counts)
                        .toList();
                assertEquals(rules.size(), tally.countRulesOf(item));
                assertParts(rules, places, TallyTest::place, newestFirst,
                        (after, most) -> tally.rulesOf(item, after, most));
            });
            world.rules().forEach(rule -> {
                var id = id(rule.place());
                assertEquals(rule.isCurrent() ? Optional.of(world.counts(rule)) : Optional.empty(), tally.rule(id));
                assertParts(new TreeSet<>(World.items().filter(rule::comesFrom).boxed().toList()).descendingSet()
                        .stream().toList(), places, item -> item, newestFirst,
                        (after, most) -> tally.itemsOf(id, after, most));
                assertParts(world.newestFirst().stream().filter(other -> world.pairsOfRules(false)
                        .anyMatch(two -> two.equals(List.of(rule, other))))
                        .map(other -> new Clash(world.counts(other), saidBy(rule, other))).toList(), places,
                        clash -> place(clash.other()), newestFirst,
                        (after, most) -> tally.clashesOf(id, after, most));
            });
        });
    }

    /** Also begun after any rule, and cut at each length: neither changes the steps or the rule that one hangs on. */
    @Test
    void whatHangsOnAnItemIsThatOfAPlainWalk() {
        var places = LongStream.range(0, 8).boxed().toList();
        var steps = new TreeSet<Integer>();
        eachWorld(world -> World.items().forEach(item -> Stream.of(true, false).forEach(withClashes -> {
            var whole = world.hanging(item, withClashes);
            whole.forEach(hanging -> steps.add(hanging.steps()));
            assertParts(whole, places, hanging -> place(hanging.rule()), Comparator.<Long>reverseOrder(),
                    (after, most) -> world.tally().hanging(item, withClashes, after, most));
        })));
        assertEquals(Set.of(1, 2, 3, 4), steps.headSet(5), "how far the walks went");
    }

    /** Rule 1 comes from item 7. All are in force. */
    private static Tally rulesInForce(int rules) {
        var tally = new Tally();
        for (var number = 1; number <= rules; number++) {
            tally.rule(id(number), number, List.of(number == 1 ? line(IN_FORCE, EVERYWHERE, Set.of(), 7L)
                    : line(IN_FORCE, EVERYWHERE, Set.of())));
        }
        return tally;
    }

    /** "3: 2 CLASH 1" for rule 3 in two steps, by a clash with rule 1. */
    private static List<String> hanging(Tally tally, boolean withClashes) {
        return tally.hanging(7, withClashes, Optional.empty(), 10_000).stream().map(one -> place(one.rule()) + ": "
                + one.steps() + " " + one.by() + one.from()
                        .map(from -> " " + from.value().getLeastSignificantBits()).orElse("")).toList();
    }

    /** issue 33, criterion 1: the graph and the store walk with this. */
    @Test
    void aCircleEndsAndEachRuleHasTheShorterWay() {
        var clashes = rulesInForce(5);
        var parts = rulesInForce(5);
        for (var number = 1; number <= 5; number++) {
            clashes.contradicts(id(number), id(number % 5 + 1));
            parts.replacesPart(id(number % 5 + 1), id(number));
        }

        assertEquals(List.of("5: 2 CLASH 1", "4: 3 CLASH 5", "3: 3 CLASH 2", "2: 2 CLASH 1", "1: 1 COMES_FROM"),
                hanging(clashes, true));
        assertEquals(List.of("1: 1 COMES_FROM"), hanging(clashes, false));
        assertEquals(List.of("5: 5 REPLACES_PART 4", "4: 4 REPLACES_PART 3", "3: 3 REPLACES_PART 2",
                "2: 2 REPLACES_PART 1", "1: 1 COMES_FROM"), hanging(parts, false));
    }

    @Test
    void aLongChainIsFollowedToItsEnd() {
        var tally = rulesInForce(2_500);
        for (var number = 2; number <= 2_500; number++) {
            tally.replacesPart(id(number), id(number - 1L));
        }

        var hanging = hanging(tally, true);

        assertEquals(2_500, hanging.size());
        assertEquals("2500: 2500 REPLACES_PART 2499", hanging.getFirst());
    }

    /** Rule 3 clashes with 1 and replaces a part of 2. */
    @Test
    void withoutClashesARuleHasTheLongerWay() {
        var tally = rulesInForce(3);
        tally.contradicts(id(3), id(1));
        tally.replacesPart(id(2), id(1));
        tally.replacesPart(id(3), id(2));

        assertEquals("3: 2 CLASH 1", hanging(tally, true).getFirst());
        assertEquals("3: 3 REPLACES_PART 2", hanging(tally, false).getFirst());
    }

    /** Rule 4 is joined to 2 and 3, which are as near, and to 3 in both ways. */
    @Test
    void theNewestOfThoseOneStepNearerIsNamedAndAPartGoesBeforeAClash() {
        var tally = rulesInForce(4);
        tally.replacesPart(id(2), id(1));
        tally.replacesPart(id(3), id(1));
        tally.replacesPart(id(4), id(2));
        tally.contradicts(id(3), id(4));
        assertEquals("4: 3 CLASH 3", hanging(tally, true).getFirst(), "the newest, also by a clash");

        tally.replacesPart(id(4), id(3));
        assertEquals("4: 3 REPLACES_PART 3", hanging(tally, true).getFirst());
    }

    @Test
    void onlyTheRuleThatReplacesAPartHangsOnTheOtherAndNoneOnItself() {
        var tally = rulesInForce(2);
        tally.replacesPart(id(1), id(2));
        tally.replacesPart(id(1), id(1));
        tally.contradicts(id(1), id(1));
        tally.replacesPart(id(1), id(9));

        assertEquals(List.of("1: 1 COMES_FROM"), hanging(tally, true));
    }

    private static long place(RuleCounts rule) {
        return rule.rule().value().getLeastSignificantBits();
    }

    private static SaidBy saidBy(Made rule, Made other) {
        if (!other.said().contains(rule.place())) {
            return SaidBy.THIS;
        }
        return rule.said().contains(other.place()) ? SaidBy.BOTH : SaidBy.OTHER;
    }

    /** issue 32, criterion 6: a record stays linked if a better text is written over the proposal, until the no. */
    @Test
    void theLinkOfAnOutdatedVersionGoesAsTheNextNewerVersion() {
        assertEquals(List.of(7L), itemsOfOneRule(WAITING, OUTDATED));
        assertEquals(List.of(7L), itemsOfOneRule(IN_FORCE, OUTDATED, OUTDATED));
        assertEquals(List.of(7L), itemsOfOneRule(WAITING, WITHDRAWN));
        assertEquals(List.of(), itemsOfOneRule(WAITING, REJECTED, OUTDATED));
        assertEquals(List.of(), itemsOfOneRule(OUTDATED, IN_FORCE, REJECTED));
        assertEquals(List.of(), itemsOfOneRule(WITHDRAWN, REPLACED), "a rule that has ended comes from nothing");
    }

    /** Only the last one, which is the oldest, has a link. */
    private static List<Long> itemsOfOneRule(State... newestFirst) {
        var tally = new Tally();
        tally.rule(id(1), 1, IntStream.range(0, newestFirst.length).mapToObj(index -> index == newestFirst.length - 1
                ? line(newestFirst[index], EVERYWHERE, Set.of(), 7L) : line(newestFirst[index], EVERYWHERE, Set.of()))
                .toList());
        return tally.itemsOf(id(1), Optional.empty(), 10);
    }

    /** The third rule is in neither group, so its clash connects nothing. */
    @Test
    void aRuleInBothGroupsConnectsThemByItsItemsAndNotByAClashWithAThirdOne() {
        var tally = new Tally();
        tally.rule(id(1), 1, List.of(line(IN_FORCE, EVERYWHERE, Set.of(KINDS.get(0), KINDS.get(1)))));
        tally.rule(id(2), 2, List.of(line(IN_FORCE, EVERYWHERE, Set.of())));
        tally.contradicts(id(1), id(2));
        var docsAndJava = new PairKey(KIND_KEYS.get(1), KIND_KEYS.get(2));
        assertEquals(List.of(new PairKey(KIND_KEYS.get(0), KIND_KEYS.get(1)),
                new PairKey(KIND_KEYS.get(0), KIND_KEYS.get(2))),
                tally.connections(Choice.EVERYTHING, By.KIND, Optional.empty(), 10).stream().map(Pair::key).toList());

        tally.rule(id(3), 3, List.of(line(WAITING, EVERYWHERE, Set.of(KINDS.get(0), KINDS.get(1)), 7L)));
        assertEquals(List.of(new Pair(docsAndJava, 1, 0)), tally.connections(Choice.EVERYTHING, By.KIND,
                Optional.of(new PairKey(KIND_KEYS.get(0), KIND_KEYS.get(3))), 10));
    }

    @Test
    void groupsOfWhatTheChoiceNamesAlreadyAreRefused() {
        var tally = new Tally();
        var ofAll = new Choice(Optional.of(EVERYWHERE), Optional.empty());
        var ofNoKind = new Choice(Optional.empty(), Optional.of(KIND_KEYS.getFirst()));
        for (var wrong : List.<Runnable>of(
                () -> tally.groups(ofAll, By.REACH, Optional.empty(), 1),
                () -> tally.groups(ofNoKind, By.KIND, Optional.empty(), 1),
                () -> tally.connections(ofAll, By.REACH, Optional.empty(), 1),
                () -> tally.connections(ofNoKind, By.KIND, Optional.empty(), 1),
                () -> tally.groups(Choice.EVERYTHING, By.REACH, Optional.of(KIND_KEYS.getFirst()), 1),
                () -> tally.connections(Choice.EVERYTHING, By.KIND, Optional.of(new PairKey(KIND_KEYS.getFirst(),
                        new GroupKey.OfReach(EVERYWHERE))), 1))) {
            assertThrows(IllegalArgumentException.class, wrong::run);
        }
    }
}
