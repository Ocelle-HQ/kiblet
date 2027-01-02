// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.map;

import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.MapView.By;
import dev.ocelle.kiblet.core.map.MapView.Clash;
import dev.ocelle.kiblet.core.map.MapView.Group;
import dev.ocelle.kiblet.core.map.MapView.Groups;
import dev.ocelle.kiblet.core.map.MapView.Hanging;
import dev.ocelle.kiblet.core.map.MapView.JoinedBy;
import dev.ocelle.kiblet.core.map.MapView.Pair;
import dev.ocelle.kiblet.core.map.MapView.PairKey;
import dev.ocelle.kiblet.core.map.MapView.RuleCounts;
import dev.ocelle.kiblet.core.map.MapView.SaidBy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Counts for a {@link MapView}, so that every store that uses it counts the same. Here alone stand the rule for a link
 * that counts, the one for a clash and the one for what hangs on an item.
 *
 * <p>A store gives it every rule, each with all its versions. Then, as far as the question needs them,
 * {@link #contradicts}, {@link #replacesPart}, {@link #holds} and {@link #linked}. Then it asks. An item, and
 * the first version of a rule, has a number that is greater the later it was stored. The store finds the identifiers and
 * the rest of a row by it.
 *
 * <p>It keeps nothing of a rule that is not current, and is never given an item that no version is linked to. Of the
 * pairs of groups it holds no more than one part.
 */
public final class Tally {

    private static final Numbers.Held NOTHING = new Numbers.Held(0, 0);

    /**
     * One version.
     *
     * @param kinds looked at only if the version {@link #isCurrent}
     * @param items what it was proposed from
     */
    public record Line(State state, Reach reach, Set<WorkKind> kinds, List<Long> items) {}

    private static final class Current {

        private static final Comparator<Current> NEWEST_FIRST =
                Comparator.comparingLong((Current rule) -> rule.first).reversed();

        private final RuleId id;
        private final long first;
        private final List<Line> versions;
        private final Set<Long> items;
        private final Map<Current, SaidBy> clashes = new HashMap<>();
        private final Set<Current> replacedInPartBy = new HashSet<>();

        private Current(RuleId id, long first, List<Line> versions, Set<Long> items) {
            this.id = id;
            this.first = first;
            this.versions = versions;
            this.items = items;
        }

        private boolean isIn(Choice choice) {
            return versions.stream().anyMatch(version -> choice.has(version.reach(), version.kinds()));
        }

        private RuleCounts counts() {
            return new RuleCounts(id, items.size(), clashes.size());
        }
    }

    private final Map<RuleId, Current> rules = new HashMap<>();
    private final Map<Long, List<Current>> users = new HashMap<>();
    private final Map<Reach, Numbers.Held> held = new HashMap<>();

    /** Whether a version counts for the numbers, and can make a clash. */
    public static boolean isCurrent(State state) {
        return state == State.IN_FORCE || state == State.WAITING;
    }

    /** {@code first}: the number of its first version. All versions come, the newest first. */
    public void rule(RuleId id, long first, List<Line> newestFirst) {
        var current = newestFirst.stream().filter(line -> isCurrent(line.state())).toList();
        if (!current.isEmpty()) {
            var items = withCountingLinks(newestFirst, Line::state).stream().flatMap(line -> line.items().stream())
                    .collect(Collectors.toSet());
            var rule = new Current(id, first, current, items);
            rules.put(id, rule);
            rule.items.forEach(item -> users.computeIfAbsent(item, _ -> new ArrayList<>(1)).add(rule));
        }
    }

    /**
     * Of all versions of a rule, the newest first, those with links to items that count; none if the rule is not current.
     * One that is outdated goes as the next newer version that is not.
     */
    public static <V> List<V> withCountingLinks(List<V> newestFirst, Function<V, State> stateOf) {
        var counting = new ArrayList<V>();
        var isCurrent = false;
        var counts = false;
        for (var version : newestFirst) {
            var state = stateOf.apply(version);
            isCurrent |= isCurrent(state);
            if (state != State.OUTDATED) {
                counts = state != State.REJECTED;
            }
            if (counts) {
                counting.add(version);
            }
        }
        return isCurrent ? counting : List.of();
    }

    /** A current version of {@code rule} says so. It is a clash only if both are different and current. */
    public void contradicts(RuleId rule, RuleId other) {
        var one = rules.get(rule);
        var two = rules.get(other);
        if (one != null && two != null && one != two) {
            one.clashes.merge(two, SaidBy.THIS, Tally::both);
            two.clashes.merge(one, SaidBy.OTHER, Tally::both);
        }
    }

    /** A current version of {@code rule} replaces a part of any version of {@code other}. */
    public void replacesPart(RuleId rule, RuleId other) {
        var one = rules.get(rule);
        var two = rules.get(other);
        if (one != null && two != null && one != two) {
            two.replacedInPartBy.add(one);
        }
    }

    private static SaidBy both(SaidBy before, SaidBy now) {
        return before == now ? now : SaidBy.BOTH;
    }

    /**
     * How many items lie in places that configured sources read and that are for {@code reach}. What comes for one
     * reach adds up. It comes for each project that exists and for that of each configured source, also with 0.
     */
    public void holds(Reach reach, int items) {
        held.merge(reach, new Numbers.Held(items, items), Tally::sum);
    }

    /** An item that a version is linked to, each once. {@code isRead}: a configured source reads its place. */
    public void linked(long item, Reach heldBy, boolean isRead) {
        if (users.containsKey(item)) {
            held.merge(heldBy, isRead ? new Numbers.Held(0, -1) : new Numbers.Held(1, 0), Tally::sum);
        }
    }

    private static Numbers.Held sum(Numbers.Held one, Numbers.Held two) {
        return new Numbers.Held(one.items() + two.items(), one.withoutRule() + two.withoutRule());
    }

    private Optional<Numbers.Held> held(Choice choice) {
        return choice.kind().isPresent() ? Optional.empty()
                : Optional.of(choice.reach().map(reach -> held.getOrDefault(reach, NOTHING))
                        .orElseGet(() -> held.values().stream().reduce(NOTHING, Tally::sum)));
    }

    /** As {@link MapView#groups}. */
    public Groups groups(Choice choice, By by, Optional<GroupKey> after, int most) {
        check(choice, by, after.stream());
        var grouped = new Grouped(choice, by);
        if (by == By.REACH) {
            grouped.of(new GroupKey.OfReach(new Reach.AllProjects()));
            held.keySet().forEach(reach -> grouped.of(new GroupKey.OfReach(reach)));
        }
        grouped.countItemsAndClashes();
        var part = grouped.groups.values().stream()
                .filter(count -> after.map(key -> GroupKey.ORDER.compare(count.key, key) > 0).orElse(true))
                .sorted(Comparator.comparing(count -> count.key, GroupKey.ORDER)).limit(most)
                .map(count -> new Group(count.key, count.numbers(held(choice.in(count.key))))).toList();
        return new Groups(grouped.total.numbers(held(choice)), part);
    }

    private static void check(Choice choice, By by, Stream<GroupKey> keys) {
        var isNamed = by == By.REACH ? choice.reach().isPresent() : choice.kind().isPresent();
        if (isNamed || keys.anyMatch(key -> key instanceof GroupKey.OfReach != (by == By.REACH))) {
            throw new IllegalArgumentException("these groups do not go with this choice or with this key");
        }
    }

    /** The numbers of one group while they are counted. */
    private static final class Count {

        private final GroupKey key;
        private int inForce;
        private int waiting;
        private int clashes;
        private int itemsUsed;
        private int round;
        private int place;

        private Count(GroupKey key) {
            this.key = key;
        }

        private void add(State state) {
            if (state == State.IN_FORCE) {
                inForce++;
            } else {
                waiting++;
            }
        }

        private Numbers numbers(Optional<Numbers.Held> held) {
            return new Numbers(inForce, waiting, clashes, itemsUsed, held);
        }
    }

    /** The groups of one choice, and in which of them each rule is. A rule that is not in the choice is in none. */
    private final class Grouped {

        private final Count total = new Count(null);
        private final Map<GroupKey, Count> groups = new HashMap<>();
        private final Map<Current, Set<Count>> ofRule = new HashMap<>();
        private final Map<Current, int[]> placesOf = new HashMap<>();
        private int round;

        private Grouped(Choice choice, By by) {
            for (var rule : rules.values()) {
                for (var version : rule.versions) {
                    if (choice.has(version.reach(), version.kinds())) {
                        add(rule, version, by);
                    }
                }
            }
        }

        private void add(Current rule, Line version, By by) {
            total.add(version.state());
            var own = ofRule.computeIfAbsent(rule, _ -> new HashSet<>());
            keys(version, by).map(this::of).forEach(count -> {
                count.add(version.state());
                own.add(count);
            });
        }

        private static Stream<GroupKey> keys(Line version, By by) {
            if (by == By.REACH) {
                return Stream.of(new GroupKey.OfReach(version.reach()));
            }
            return version.kinds().isEmpty() ? Stream.of(new GroupKey.OfKind(Optional.empty()))
                    : version.kinds().stream().map(kind -> new GroupKey.OfKind(Optional.of(kind)));
        }

        private Count of(GroupKey key) {
            return groups.computeIfAbsent(key, Count::new);
        }

        private void countItemsAndClashes() {
            users.values().forEach(of -> each(of, count -> count.itemsUsed++));
            eachClash((one, two) -> each(List.of(one, two), count -> count.clashes++));
        }

        /** Each group that one of these rules is in, once, and the total if there is one. */
        private void each(Collection<Current> some, Consumer<Count> action) {
            round++;
            for (var rule : some) {
                for (var count : ofRule.getOrDefault(rule, Set.of())) {
                    once(count, action);
                    once(total, action);
                }
            }
        }

        private void once(Count count, Consumer<Count> action) {
            if (count.round != round) {
                count.round = round;
                action.accept(count);
            }
        }

        /** Gives each group its place in the order. */
        private List<GroupKey> inOrder() {
            var counts = new ArrayList<>(groups.values());
            counts.sort(Comparator.comparing(count -> count.key, GroupKey.ORDER));
            for (var place = 0; place < counts.size(); place++) {
                counts.get(place).place = place;
            }
            return counts.stream().map(count -> count.key).toList();
        }

        /** As the other one, and kept: a rule can have many clashes. */
        private int[] places(Current rule) {
            return placesOf.computeIfAbsent(rule, one -> places(List.of(one)));
        }

        /** The places of the groups of these rules, in order, each once. */
        private int[] places(Collection<Current> some) {
            return some.stream().flatMap(rule -> ofRule.getOrDefault(rule, Set.of()).stream())
                    .mapToInt(count -> count.place).sorted().distinct().toArray();
        }
    }

    private interface OfTwo {
        void with(Current one, Current two);
    }

    /** Each clash once, whoever says it. */
    private void eachClash(OfTwo action) {
        for (var rule : rules.values()) {
            for (var other : rule.clashes.keySet()) {
                if (rule.first < other.first) {
                    action.with(rule, other);
                }
            }
        }
    }

    /** As {@link MapView#connections}. */
    public List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most) {
        check(choice, by, after.stream().flatMap(pair -> Stream.of(pair.first(), pair.second())));
        var grouped = new Grouped(choice, by);
        var order = grouped.inOrder();
        var pairs = new Pairs(after.map(pair -> firstAfter(pair, order)).orElse(0L), most);
        for (var of : users.values()) {
            var places = grouped.places(of);
            pairs.add(places, places, places, Pairs.ITEM);
        }
        eachClash((one, two) -> {
            var ofOne = grouped.places(one);
            var ofTwo = grouped.places(two);
            pairs.add(IntStream.concat(IntStream.of(ofOne), IntStream.of(ofTwo)).sorted().distinct().toArray(), ofOne,
                    ofTwo, Pairs.CLASH);
        });
        return pairs.counts.entrySet().stream().map(pair -> new Pair(
                new PairKey(order.get(Pairs.first(pair.getKey())), order.get(Pairs.second(pair.getKey()))),
                pair.getValue()[Pairs.ITEM], pair.getValue()[Pairs.CLASH])).toList();
    }

    /** The smallest pair of places that comes after this key. Neither of its groups must exist. */
    private static long firstAfter(PairKey after, List<GroupKey> order) {
        var first = Collections.binarySearch(order, after.first(), GroupKey.ORDER);
        if (first < 0) {
            return Pairs.pair(-first - 1, 0);
        }
        var second = Collections.binarySearch(order, after.second(), GroupKey.ORDER);
        return Pairs.pair(first, second < 0 ? -second - 1 : second + 1);
    }

    /**
     * One part of the pairs of groups, each as the places of both in one number. A pair that is greater than the last
     * one of a full part is dropped for good. So the work does not grow with the pairs that are not asked for.
     */
    private static final class Pairs {

        private static final int ITEM = 0;
        private static final int CLASH = 1;

        private final TreeMap<Long, int[]> counts = new TreeMap<>();
        private final long from;
        private final int most;

        private Pairs(long from, int most) {
            this.from = from;
            this.most = most;
        }

        private static long pair(int first, int second) {
            return (long) first << Integer.SIZE | second;
        }

        private static int first(long pair) {
            return (int) (pair >> Integer.SIZE);
        }

        private static int second(long pair) {
            return (int) pair;
        }

        /** Once each pair with one group among {@code some} and the other among {@code others}. */
        private void add(int[] all, int[] some, int[] others, int what) {
            for (var i = atLeast(all, first(from)); i < all.length && isWanted(pair(all[i], 0)); i++) {
                var start = all[i] == first(from) ? atLeast(all, second(from)) : 0;
                addFrom(all, i, Math.max(start, i + 1), some, others, what);
            }
        }

        private void addFrom(int[] all, int i, int start, int[] some, int[] others, int what) {
            var inSome = has(some, all[i]);
            var inOthers = has(others, all[i]);
            for (var j = start; j < all.length && isWanted(pair(all[i], all[j])); j++) {
                if (inSome && has(others, all[j]) || inOthers && has(some, all[j])) {
                    add(pair(all[i], all[j]), what);
                }
            }
        }

        private boolean isWanted(long pair) {
            return counts.size() < most || pair <= counts.lastKey();
        }

        private void add(long pair, int what) {
            counts.computeIfAbsent(pair, _ -> new int[2])[what]++;
            if (counts.size() > most) {
                counts.pollLastEntry();
            }
        }

        private static int atLeast(int[] places, int place) {
            var found = Arrays.binarySearch(places, place);
            return found < 0 ? -found - 1 : found;
        }

        private static boolean has(int[] places, int place) {
            return Arrays.binarySearch(places, place) >= 0;
        }
    }

    /** As {@link MapView#rules}. Here and below {@code after} is the number of the rule or the item. */
    public List<RuleCounts> rules(Choice choice, Optional<Long> after, int most) {
        return part(rules.values().stream().filter(rule -> rule.isIn(choice)), after, most).map(Current::counts)
                .toList();
    }

    private static Stream<Current> part(Stream<Current> rules, Optional<Long> after, int most) {
        return rules.filter(rule -> after.map(number -> rule.first < number).orElse(true))
                .sorted(Current.NEWEST_FIRST).limit(most);
    }

    /** Empty for a rule that is not current. */
    public Optional<RuleCounts> rule(RuleId id) {
        return Optional.ofNullable(rules.get(id)).map(Current::counts);
    }

    /** As {@link MapView#rulesOf}. */
    public List<RuleCounts> rulesOf(long item, Optional<Long> after, int most) {
        return part(users.getOrDefault(item, List.of()).stream(), after, most).map(Current::counts).toList();
    }

    /** As {@link MapView#hanging}. */
    public List<Hanging> hanging(long item, boolean withClashes, Optional<Long> after, int most) {
        var found = new HashMap<Current, Hanging>();
        var nearest = users.getOrDefault(item, List.of()).stream().sorted(Current.NEWEST_FIRST).toList();
        nearest.forEach(rule -> found.put(rule, new Hanging(rule.counts(), 1, Optional.empty(), JoinedBy.COMES_FROM)));
        while (!nearest.isEmpty()) {
            nearest = oneStepOn(nearest, withClashes, found);
        }
        return part(found.keySet().stream(), after, most).map(found::get).toList();
    }

    /**
     * The rules that are joined to these and were not found before. These come the newest first, so that the first one
     * to find a rule is the one that it hangs on.
     */
    private static List<Current> oneStepOn(List<Current> nearest, boolean withClashes, Map<Current, Hanging> found) {
        var next = new ArrayList<Current>();
        for (var from : nearest) {
            hang(from.replacedInPartBy, from, JoinedBy.REPLACES_PART, found, next);
            if (withClashes) {
                hang(from.clashes.keySet(), from, JoinedBy.CLASH, found, next);
            }
        }
        next.sort(Current.NEWEST_FIRST);
        return next;
    }

    private static void hang(Set<Current> some, Current from, JoinedBy by, Map<Current, Hanging> found,
            List<Current> next) {
        var steps = found.get(from).steps() + 1;
        for (var rule : some) {
            if (!found.containsKey(rule)) {
                found.put(rule, new Hanging(rule.counts(), steps, Optional.of(from.id), by));
                next.add(rule);
            }
        }
    }

    public int countRulesOf(long item) {
        return users.getOrDefault(item, List.of()).size();
    }

    /** As {@link MapView#itemsOf}. */
    public List<Long> itemsOf(RuleId rule, Optional<Long> after, int most) {
        return Optional.ofNullable(rules.get(rule)).stream().flatMap(current -> current.items.stream())
                .filter(item -> after.map(number -> item < number).orElse(true))
                .sorted(Comparator.reverseOrder()).limit(most).toList();
    }

    /** As {@link MapView#clashesOf}. */
    public List<Clash> clashesOf(RuleId rule, Optional<Long> after, int most) {
        var clashes = Optional.ofNullable(rules.get(rule)).map(current -> current.clashes).orElse(Map.of());
        return part(clashes.keySet().stream(), after, most)
                .map(other -> new Clash(other.counts(), clashes.get(other))).toList();
    }
}
