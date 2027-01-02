// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static dev.ocelle.kiblet.store.tests.Samples.ALICE;
import static dev.ocelle.kiblet.store.tests.Samples.APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.EVERYWHERE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_APPLE;
import static dev.ocelle.kiblet.store.tests.Samples.IN_BANANA;
import static dev.ocelle.kiblet.store.tests.Samples.at;
import static dev.ocelle.kiblet.store.tests.Samples.kinds;
import static dev.ocelle.kiblet.store.tests.Samples.project;
import static dev.ocelle.kiblet.store.tests.Samples.rule;
import static dev.ocelle.kiblet.store.tests.Samples.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Numbers;
import dev.ocelle.kiblet.core.source.QuestionId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.Past;
import dev.ocelle.kiblet.core.store.Store;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Random histories of rules and records, on the store of an adapter: each answer of the overview must be that of a
 * plain count, {@link PlainCount}. To test an adapter, extend this class and say how to open a store.
 *
 * <p>A failure prints the seed of its history. {@code -Pseed=<number>} (the system property {@code seed}) repeats that
 * one history.
 */
public abstract class MapHistories {

    private static final int HISTORIES = 6;
    private static final int STEPS = 60;
    private static final int STEPS_BETWEEN_QUESTIONS = 15;
    private static final int EVERYTHING = 1_000_000;

    private static final ProjectId NOWHERE = new ProjectId("nowhere");
    private static final Owner OWNER = new Owner(ALICE);

    /** The second and the third one read one place, and so do the last two, for a project that nobody made. */
    static final List<SourceKey> SOURCES = List.of(
            new SourceKey("shared", "/repos/shared", "main", "adr", Optional.empty()),
            new SourceKey("apple", "/repos/apple", "main", "adr", Optional.of(APPLE)),
            new SourceKey("apple-again", "/repos/apple", "main", "adr", Optional.of(APPLE)),
            new SourceKey("apple", "/repos/apple", "main", "docs", Optional.of(APPLE)),
            new SourceKey("apple", "/repos/apple", "next", "adr", Optional.of(APPLE)),
            new SourceKey("banana", "/repos/apple", "main", "adr", Optional.of(BANANA)),
            new SourceKey("nowhere", "/repos/nowhere", "main", "adr", Optional.of(NOWHERE)),
            new SourceKey("nowhere-again", "/repos/nowhere", "main", "adr", Optional.of(NOWHERE)));

    private static final List<Reach> REACHES = List.of(EVERYWHERE, IN_APPLE, IN_BANANA);
    private static final List<Set<WorkKind>> KINDS = List.of(kinds(), kinds("a"), kinds("b"), kinds("a", "b", "c"),
            kinds("a-c", "ab"));

    /** As in {@link StoreContract#newPlace()}. */
    protected abstract Supplier<Store> newPlace();

    @Test
    void historiesWithFreshSeedsAgreeWithAPlainCount() {
        var given = System.getProperty("seed");
        var seeds = given != null ? List.of(Long.valueOf(given))
                : ThreadLocalRandom.current().longs(HISTORIES).boxed().toList();
        seeds.forEach(this::run);
    }

    @Test
    void historiesWithAFixedSeedReachEverything() {
        var seen = new HashSet<Object>();
        for (var seed = 0L; seed < HISTORIES; seed++) {
            seen.addAll(run(seed));
        }

        var expected = Stream.of(State.values(), MapView.SaidBy.values(), MapView.JoinedBy.values(), Seen.values())
                .flatMap(Stream::of).collect(Collectors.toSet());
        expected.removeAll(seen);
        assertEquals(Set.of(), expected, "never happened");
    }

    private enum Seen {
        CONNECTED_BY_ITEMS, CONNECTED_BY_CLASHES, NOT_IN_SETTINGS, WITHOUT_RULE, ANSWERED,
        /** Three steps or more from an item. */
        FAR,
        WHOLE_REPLACEMENT_WAITS, REPLACED_AS_A_WHOLE,
        /** A rule ended and got a new version, while another one replaces a part of it. */
        PART_OF_A_RULE_THAT_CAME_BACK
    }

    /** Issue 32, criterion 5: the sums that the numbers promise, on each form of the made-up data. */
    @Test
    void theNumbersOfMadeUpDataAddUp() {
        for (var form : MadeUp.Form.values()) {
            assertSums(form);
        }
    }

    private void assertSums(MadeUp.Form form) {
        var made = new MadeUp(form, 10, 260, 1);
        var acts = new ArrayList<Act>();
        var entries = new ArrayList<Past>();
        try (var store = newPlace().get()) {
            made.each(batch -> {
                batch.storeIn(store);
                switch (batch) {
                    case MadeUp.Acts some -> acts.addAll(some.acts());
                    case MadeUp.Entries some -> some.entries()
                            .forEach(entry -> entries.add(new Past(some.source(), entry, Optional.empty())));
                }
            });
            var plain = new PlainCount(acts, entries, made.configured());
            store.ask(OWNER, view -> {
                assertSums(plain, view.map(made.configured()));
                return null;
            });
        }
    }

    private static void assertSums(PlainCount plain, MapView map) {
        var byReach = map.groups(Choice.EVERYTHING, MapView.By.REACH, Optional.empty(), EVERYTHING);
        assertEquals(plain.groups(Choice.EVERYTHING, MapView.By.REACH, Optional.empty(), EVERYTHING), byReach);
        var total = byReach.total();
        assertEquals(total.inForce(), sum(byReach, Numbers::inForce), "in force");
        assertEquals(total.waiting(), sum(byReach, Numbers::waiting), "waiting");
        assertEquals(total.held().orElseThrow().items(), sum(byReach, one -> one.held().orElseThrow().items()), "held");
        assertEquals(total.held().orElseThrow().withoutRule(),
                sum(byReach, one -> one.held().orElseThrow().withoutRule()), "without a rule");
        assertNotEquals(0, total.itemsUsed());

        var byKind = map.groups(Choice.EVERYTHING, MapView.By.KIND, Optional.empty(), EVERYTHING);
        assertEquals(total, byKind.total());
        var rules = map.rules(Choice.EVERYTHING, Optional.empty(), EVERYTHING);
        assertEquals(plain.rules(Choice.EVERYTHING, Optional.empty(), EVERYTHING), rules);
        assertEquals(2 * total.clashes(), rules.stream().mapToInt(MapView.RuleCounts::clashes).sum(), "clashes");
    }

    private static int sum(MapView.Groups groups, ToIntFunction<Numbers> number) {
        return groups.part().stream().map(MapView.Group::numbers).mapToInt(number).sum();
    }

    /** Runs one history and gives what happened in it. A failure names the seed. */
    private Set<Object> run(long seed) {
        try (var store = newPlace().get()) {
            return new History(new Random(seed), store).run();
        } catch (RuntimeException | AssertionError failure) {
            throw new AssertionError("a random history failed; repeat it with -Pseed=" + seed + "\n"
                    + failure.getMessage(), failure);
        }
    }

    /** One history with the states of its versions, so that each act is one that the core could make. */
    private static final class History {

        private final Random random;
        private final Store store;
        private final List<Act> acts = new ArrayList<>();
        private final List<Past> entries = new ArrayList<>();
        /** Each rule has its versions, the newest last. */
        private final Map<RuleId, List<Act.Proposed>> rules = new HashMap<>();
        private final Map<VersionId, State> states = new HashMap<>();
        /** What a rule can be for: a version is only for a project that exists. */
        private final List<Reach> reaches = new ArrayList<>(List.of(EVERYWHERE, IN_APPLE));
        private final Set<Object> seen = new HashSet<>();

        History(Random random, Store store) {
            this.random = random;
            this.store = store;
        }

        Set<Object> run() {
            act(new Act.ProjectMade(project(APPLE, "Apple", false)));
            for (var step = 1; step <= STEPS; step++) {
                if (step == STEPS / 2) {
                    act(new Act.ProjectMade(project(BANANA, "Banana", true)));
                    reaches.add(IN_BANANA);
                }
                step(random.nextInt(12));
                if (step % STEPS_BETWEEN_QUESTIONS == 0) {
                    // One list stays the same, so that what follows the history for it is asked again and again.
                    compare(SOURCES);
                    // The same data with other settings.
                    compare(configured());
                    compare(configured());
                }
            }
            seen.addAll(states.values());
            return seen;
        }

        private void step(int what) {
            switch (what) {
                case 0, 1, 2 -> read();
                case 3, 4 -> propose(rule(rules.size() + 1));
                case 5, 6 -> one(rules.keySet()).ifPresent(this::propose);
                case 7, 8 -> one(in(State.WAITING)).ifPresent(this::approve);
                case 9 -> one(in(State.WAITING)).ifPresent(waiting -> act(new Act.Rejected(waiting.version())));
                case 10 -> one(in(State.IN_FORCE)).ifPresent(inForce -> act(new Act.Withdrawn(inForce.version(),
                        of(inForce.rule(), State.WAITING).stream().findFirst())));
                default -> answer();
            }
        }

        private void act(Act act) {
            store.change(OWNER, changes -> {
                changes.add(at(acts.size()), act);
                return null;
            });
            acts.add(act);
            act.effects().forEach(effect -> states.put(effect.version(), effect.state()));
        }

        private <T> Optional<T> one(Collection<T> some) {
            return some.stream().skip(some.isEmpty() ? 0 : random.nextInt(some.size())).findFirst();
        }

        private List<Act.Proposed> in(State state) {
            return rules.values().stream().flatMap(List::stream)
                    .filter(version -> states.get(version.version()) == state)
                    .sorted((one, other) -> one.version().value().compareTo(other.version().value())).toList();
        }

        private List<VersionId> of(RuleId rule, State state) {
            return rules.get(rule).stream().map(Act.Proposed::version)
                    .filter(version -> states.get(version) == state).toList();
        }

        private void propose(RuleId rule) {
            var others = List.copyOf(rules.keySet());
            var links = IntStream.range(0, random.nextInt(3)).mapToObj(_ -> one(others)).flatMap(Optional::stream)
                    .filter(other -> !other.equals(rule)).distinct().<Link>map(Link.Contradicts::new)
                    .collect(Collectors.toCollection(ArrayList::new));
            links.addAll(replacements(rule));
            var items = IntStream.range(0, random.nextInt(3)).mapToObj(_ -> one(entries)).flatMap(Optional::stream)
                    .map(entry -> Samples.record(entry.source(), entry.entry().number())).toList();
            var versions = rules.computeIfAbsent(rule, _ -> new ArrayList<>());
            var content = new Content("text", "because", Priority.P0, one(reaches).orElseThrow(),
                    one(KINDS).orElseThrow(), Set.of(), links);
            var proposed = new Act.Proposed(rule, version(states.size() + 1), versions.size() + 1, content,
                    of(rule, State.WAITING).stream().findFirst(), List.of(), items);
            if (!versions.isEmpty() && versions.stream().noneMatch(this::isCurrent) && isReplacedInPart(versions)) {
                seen.add(Seen.PART_OF_A_RULE_THAT_CAME_BACK);
            }
            act(proposed);
            versions.add(proposed);
        }

        /** Of other rules: sometimes a part of any version, and sometimes one that is in force as a whole. */
        private List<Link> replacements(RuleId rule) {
            var any = rules.values().stream().flatMap(List::stream)
                    .sorted((one, other) -> one.version().value().compareTo(other.version().value())).toList();
            var ofPart = one(any).filter(_ -> random.nextInt(2) == 0)
                    .map(other -> Map.entry(other, Optional.of("a sentence")));
            var asWhole = one(in(State.IN_FORCE)).filter(_ -> random.nextInt(3) == 0)
                    .map(other -> Map.entry(other, Optional.<String>empty()));
            return Stream.of(ofPart, asWhole).flatMap(Optional::stream)
                    .filter(named -> !named.getKey().rule().equals(rule))
                    .<Link>map(named -> new Link.Replaces(named.getKey().version(), named.getValue())).toList();
        }

        private boolean isCurrent(Act.Proposed version) {
            return Set.of(State.IN_FORCE, State.WAITING).contains(states.get(version.version()));
        }

        private boolean isReplacedInPart(List<Act.Proposed> versions) {
            return rules.values().stream().flatMap(List::stream).filter(this::isCurrent)
                    .flatMap(version -> replaced(version, true))
                    .anyMatch(named -> versions.stream().anyMatch(version -> version.version().equals(named)));
        }

        private static Stream<VersionId> replaced(Act.Proposed version, boolean inPart) {
            return version.content().links().stream().filter(Link.Replaces.class::isInstance)
                    .map(Link.Replaces.class::cast).filter(link -> link.part().isPresent() == inPart)
                    .map(Link.Replaces::version);
        }

        /**
         * In the place of the version in force of its rule, and of what it replaces as a whole. If that is not in
         * force any more, the core refuses the yes.
         */
        private void approve(Act.Proposed waiting) {
            var asWhole = in(State.IN_FORCE).stream().filter(other -> replaced(waiting, false)
                    .anyMatch(other.version()::equals)).toList();
            if (asWhole.size() < replaced(waiting, false).count()) {
                return;
            }
            var replaced = new HashSet<>(of(waiting.rule(), State.IN_FORCE));
            var outdated = new HashSet<VersionId>();
            asWhole.forEach(other -> {
                seen.add(Seen.REPLACED_AS_A_WHOLE);
                replaced.add(other.version());
                outdated.addAll(of(other.rule(), State.WAITING));
            });
            act(new Act.Approved(waiting.version(), replaced, outdated));
        }

        private void read() {
            var source = one(SOURCES).orElseThrow();
            store.change(source, changes -> {
                for (var count = random.nextInt(3); count >= 0; count--) {
                    var entry = entry(1 + random.nextInt(4), random.nextBoolean()
                            ? Optional.of(new QuestionId(new UUID(4, entries.size()))) : Optional.empty());
                    changes.noticed(at(entries.size()), entry);
                    entries.add(new Past(source, entry, Optional.empty()));
                }
                return null;
            });
        }

        private Noticed entry(int number, Optional<QuestionId> question) {
            var entry = Samples.entry(entries.size(), number);
            return new Noticed(entry.id(), number, entry.file(), entry.revision(), entry.text(), entry.standings(),
                    entry.report(), question);
        }

        /** Answers the question that the last entry of a record has. */
        private void answer() {
            var last = new HashMap<List<Object>, Past>();
            entries.forEach(entry -> last.put(List.of(entry.source(), entry.entry().number()), entry));
            one(entries.stream().filter(last.values()::contains).filter(entry -> entry.answer().isEmpty())
                    .filter(entry -> entry.entry().question().isPresent()).toList()).ifPresent(asked -> {
                        var entry = entry(asked.entry().number(), asked.entry().question());
                        var yes = random.nextBoolean();
                        store.change(OWNER, changes -> {
                            changes.answer(at(entries.size()), asked.source(), entry, yes);
                            return null;
                        });
                        entries.add(new Past(asked.source(), entry, Optional.of(yes)));
                        seen.add(Seen.ANSWERED);
                    });
        }

        /** Some sources in any order. No two have one name, as the settings demand. */
        private List<SourceKey> configured() {
            var sources = new ArrayList<>(SOURCES);
            Collections.shuffle(sources, random);
            var names = new HashSet<String>();
            return sources.stream().filter(source -> random.nextInt(3) > 0 && names.add(source.name())).toList();
        }

        // The questions

        private void compare(List<SourceKey> configured) {
            var plain = new PlainCount(acts, entries, configured);
            if (in(State.WAITING).stream().anyMatch(waiting -> replaced(waiting, false).findAny().isPresent())) {
                seen.add(Seen.WHOLE_REPLACEMENT_WAITS);
            }
            store.ask(OWNER, view -> {
                var map = view.map(configured);
                assertEquals(plain.position(), map.position());
                compareNewest(plain, view);
                compareChoice(plain, map, Choice.EVERYTHING);
                for (var count = 0; count < 3; count++) {
                    compareChoice(plain, map, choice());
                }
                var some = new ArrayList<>(rules.keySet());
                some.add(rule(1_000));
                some.forEach(rule -> compareRule(plain, map, rule));
                compareItems(plain, map);
                return null;
            });
        }

        private void compareNewest(PlainCount plain, OwnerView view) {
            var source = one(SOURCES).orElseThrow();
            for (var number = 1; number <= 5; number++) {
                assertEquals(plain.newest(source, number), view.newest(source, number), "newest of " + source);
            }
        }

        private Choice choice() {
            var reaches = Stream.concat(REACHES.stream(), Stream.of(NOWHERE).map(Reach.OneProject::new)).toList();
            var kinds = Stream.of("a", "b", "c", "a-c", "no-such-kind").map(WorkKind::new).map(Optional::of).toList();
            return new Choice(one(reaches).filter(_ -> random.nextBoolean()), random.nextBoolean() ? Optional.empty()
                    : Optional.of(new GroupKey.OfKind(random.nextInt(4) == 0 ? Optional.empty()
                            : one(kinds).orElseThrow())));
        }

        private void compareChoice(PlainCount plain, MapView map, Choice choice) {
            compareList("rules of " + choice, (after, most) -> plain.rules(choice, after, most),
                    (after, most) -> map.rules(choice, after, most), MapView.RuleCounts::rule);
            for (var by : MapView.By.values()) {
                if ((by == MapView.By.REACH ? choice.reach() : choice.kind()).isEmpty()) {
                    compareGroups(plain, map, choice, by);
                }
            }
        }

        private void compareGroups(PlainCount plain, MapView map, Choice choice, MapView.By by) {
            assertEquals(plain.groups(choice, by, Optional.empty(), 1).total(),
                    map.groups(choice, by, Optional.empty(), 1).total(), "total of " + choice);
            compareList("groups of " + choice, (after, most) -> plain.groups(choice, by, after, most).part(),
                    (after, most) -> map.groups(choice, by, after, most).part(), MapView.Group::key);
            compareList("connections of " + choice, (after, most) -> plain.connections(choice, by, after, most),
                    (after, most) -> map.connections(choice, by, after, most), MapView.Pair::key)
                    .forEach(pair -> {
                        if (pair.itemsUsed() > 0) {
                            seen.add(Seen.CONNECTED_BY_ITEMS);
                        }
                        if (pair.clashes() > 0) {
                            seen.add(Seen.CONNECTED_BY_CLASHES);
                        }
                    });
        }

        private void compareRule(PlainCount plain, MapView map, RuleId rule) {
            assertEquals(plain.rule(rule), map.rule(rule), "one rule");
            compareList("items of a rule", (after, most) -> plain.itemsOf(rule, after, most),
                    (after, most) -> map.itemsOf(rule, after, most), (MapView.ItemRow row) -> row.item().id());
            compareList("clashes of a rule", (after, most) -> plain.clashesOf(rule, after, most),
                    (after, most) -> map.clashesOf(rule, after, most), (MapView.Clash clash) -> clash.other().rule())
                    .forEach(clash -> seen.add(clash.saidBy()));
        }

        private void compareHanging(PlainCount plain, MapView map, ItemId item, boolean withClashes) {
            compareList("what hangs on an item, clashes " + withClashes,
                    (after, most) -> plain.hanging(item, withClashes, after, most),
                    (after, most) -> map.hanging(item, withClashes, after, most),
                    (MapView.Hanging hanging) -> hanging.rule().rule()).forEach(hanging -> {
                        seen.add(hanging.by());
                        if (hanging.steps() > 2) {
                            seen.add(Seen.FAR);
                        }
                    });
        }

        private void compareItems(PlainCount plain, MapView map) {
            var items = Stream.concat(entries.stream().map(entry -> Samples.record(entry.source(),
                    entry.entry().number())).map(Item::id), Stream.of(new ItemId(new UUID(5, 5)))).distinct().toList();
            for (var item : items) {
                assertEquals(plain.item(item), map.item(item), "one item");
                map.item(item).filter(row -> !row.inSettings()).ifPresent(_ -> seen.add(Seen.NOT_IN_SETTINGS));
                compareList("rules of an item", (after, most) -> plain.rulesOf(item, after, most),
                        (after, most) -> map.rulesOf(item, after, most), MapView.RuleCounts::rule);
                compareHanging(plain, map, item, true);
                compareHanging(plain, map, item, false);
            }
            for (var reach : Stream.concat(Stream.of(Optional.<Reach>empty()), REACHES.stream().map(Optional::of))
                    .toList()) {
                var kind = Optional.of(ItemKind.RECORD).filter(_ -> random.nextBoolean());
                if (!compareList("items without a rule",
                        (after, most) -> plain.itemsWithoutRule(reach, kind, after, most),
                        (after, most) -> map.itemsWithoutRule(reach, kind, after, most),
                        (MapView.ItemRow row) -> row.item().id())
                        .isEmpty()) {
                    seen.add(Seen.WITHOUT_RULE);
                }
            }
        }
    }

    /** Compares the list as a whole and, if it has more than one entry, in parts of 1, 2 and 100; gives the list. */
    private static <K, T> List<T> compareList(String name, BiFunction<Optional<K>, Integer, List<T>> plain,
            BiFunction<Optional<K>, Integer, List<T>> asked, Function<T, K> key) {
        var whole = plain.apply(Optional.empty(), EVERYTHING);
        assertEquals(whole, asked.apply(Optional.empty(), EVERYTHING), name);
        if (whole.size() > 1) {
            for (var most : List.of(1, 2, 100)) {
                assertEquals(whole, inParts(most, asked, key), name + " in parts of " + most);
            }
        }
        return whole;
    }

    /** The parts of a list, put together. */
    static <K, T> List<T> inParts(int most, BiFunction<Optional<K>, Integer, List<T>> asked, Function<T, K> key) {
        var all = new ArrayList<T>();
        List<T> part;
        do {
            part = asked.apply(all.isEmpty() ? Optional.empty() : Optional.of(key.apply(all.getLast())), most);
            assertTrue(part.size() <= most, "a part of " + part.size() + " entries where at most " + most
                    + " were asked");
            all.addAll(part);
        } while (part.size() == most && all.size() < EVERYTHING);
        return all;
    }
}
