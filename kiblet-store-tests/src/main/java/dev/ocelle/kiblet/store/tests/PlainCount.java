// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Link;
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
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.Noticed;
import dev.ocelle.kiblet.core.store.Past;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The questions of the overview answered slowly, from the list of all acts and entries, by the words of "How things are
 * counted". It shares no code with {@code core.map} but the values, so that it finds a mistake there.
 */
public final class PlainCount implements MapView {

    /** In the order of storing. */
    private final List<Act.Proposed> versions = new ArrayList<>();
    private final Map<VersionId, State> states = new HashMap<>();
    private final Set<VersionId> everYes = new HashSet<>();
    private final Set<ProjectId> projects = new HashSet<>();
    private final Set<RuleId> rules = new LinkedHashSet<>();
    /** Two rules in each, whoever of them says it. */
    private final Set<Set<RuleId>> clashes = new HashSet<>();
    /** The current rules of which a current version of each rule replaces a part. */
    private final Map<RuleId, Set<RuleId>> partsOf = new HashMap<>();

    private final int changes;
    private final List<Past> entries;
    /** Each item with its entries, in the order of the first ones. */
    private final Map<ItemId, List<Past>> entriesOf = new LinkedHashMap<>();
    private final Set<ItemId> items = entriesOf.keySet();
    private final List<SourceKey> configured;
    /** The current rules that come from each item. */
    private final Map<ItemId, Set<RuleId>> comeFrom = new HashMap<>();

    /** @param entries those about records, in the order added. Of each only the source and the entry count. */
    public PlainCount(List<Act> history, List<Past> entries, List<SourceKey> configured) {
        this.changes = history.size() + entries.size();
        this.entries = List.copyOf(entries);
        this.configured = List.copyOf(configured);
        history.forEach(this::follow);
        entries.forEach(entry -> entriesOf.computeIfAbsent(
                ItemId.ofRecord(entry.source(), entry.entry().number()), _ -> new ArrayList<>()).add(entry));
        for (var one : currentVersions()) {
            said(one).filter(other -> !other.equals(one.rule()) && isCurrent(other))
                    .forEach(other -> clashes.add(Set.of(one.rule(), other)));
            partsOf.computeIfAbsent(one.rule(), _ -> new HashSet<>())
                    .addAll(replacedInPart(one).filter(this::isCurrent).toList());
        }
        items.forEach(item -> comeFrom.put(item, versions.stream()
                .filter(version -> version.madeFrom().stream().anyMatch(from -> from.id().equals(item)))
                .filter(version -> isCurrent(version.rule()) && linkCounts(version))
                .map(Act.Proposed::rule).collect(Collectors.toSet())));
    }

    private void follow(Act act) {
        act.effects().forEach(effect -> states.put(effect.version(), effect.state()));
        switch (act) {
            case Act.ProjectMade(var project) -> projects.add(project.id());
            case Act.Approved approved -> everYes.add(approved.version());
            case Act.Proposed proposed -> {
                versions.add(proposed);
                rules.add(proposed.rule());
            }
            default -> {
                // Its effects are all that matters.
            }
        }
    }

    // The words

    private boolean isCurrent(Act.Proposed version) {
        return Set.of(State.IN_FORCE, State.WAITING).contains(states.get(version.version()));
    }

    private boolean isCurrent(RuleId rule) {
        return versions.stream().anyMatch(version -> version.rule().equals(rule) && isCurrent(version));
    }

    private Stream<Act.Proposed> currentVersions(RuleId rule) {
        return versions.stream().filter(version -> version.rule().equals(rule) && isCurrent(version));
    }

    private List<Act.Proposed> currentVersions() {
        return versions.stream().filter(this::isCurrent).toList();
    }

    private static Stream<RuleId> said(Act.Proposed version) {
        return version.content().links().stream().filter(Link.Contradicts.class::isInstance)
                .map(link -> ((Link.Contradicts) link).rule());
    }

    private Stream<RuleId> replacedInPart(Act.Proposed version) {
        return version.content().links().stream().filter(Link.Replaces.class::isInstance).map(Link.Replaces.class::cast)
                .filter(link -> link.part().isPresent()).flatMap(link -> versions.stream()
                        .filter(named -> named.version().equals(link.version())).map(Act.Proposed::rule));
    }

    private boolean linkCounts(Act.Proposed version) {
        var state = states.get(version.version());
        if (state != State.OUTDATED) {
            return state == State.WAITING || everYes.contains(version.version());
        }
        return versions.stream().filter(newer -> newer.rule().equals(version.rule())
                        && newer.number() > version.number() && states.get(newer.version()) != State.OUTDATED)
                .min(Comparator.comparing(Act.Proposed::number)).filter(this::linkCounts).isPresent();
    }

    private static boolean isIn(Act.Proposed version, Choice choice) {
        var kinds = version.content().kinds();
        var isReach = choice.reach().isEmpty() || choice.reach().get().equals(version.content().reach());
        var isKind = choice.kind().isEmpty() || choice.kind().get().kind().isEmpty() && kinds.isEmpty()
                || choice.kind().get().kind().filter(kinds::contains).isPresent();
        return isReach && isKind;
    }

    /** The choice, and of it only what is also in the group. */
    private static Choice both(Choice choice, GroupKey key) {
        return switch (key) {
            case GroupKey.OfReach(var reach) -> new Choice(Optional.of(reach), choice.kind());
            case GroupKey.OfKind kind -> new Choice(choice.reach(), Optional.of(kind));
        };
    }

    private Set<RuleId> rulesIn(Choice choice) {
        return versions.stream().filter(version -> isCurrent(version) && isIn(version, choice))
                .map(Act.Proposed::rule).collect(Collectors.toSet());
    }

    private Set<ItemId> itemsUsedBy(Set<RuleId> some) {
        return items.stream().filter(item -> comeFrom.get(item).stream().anyMatch(some::contains))
                .collect(Collectors.toSet());
    }

    private Numbers numbers(Choice choice) {
        var versionsIn = versions.stream().filter(version -> isIn(version, choice)).toList();
        var rulesIn = rulesIn(choice);
        return new Numbers(count(versionsIn, State.IN_FORCE), count(versionsIn, State.WAITING),
                (int) clashes.stream().filter(two -> two.stream().anyMatch(rulesIn::contains)).count(),
                itemsUsedBy(rulesIn).size(), choice.kind().isPresent() ? Optional.empty() : Optional.of(held(choice)));
    }

    private int count(List<Act.Proposed> some, State state) {
        return (int) some.stream().filter(version -> states.get(version.version()) == state).count();
    }

    private Numbers.Held held(Choice choice) {
        var held = items.stream().filter(this::isHeld)
                .filter(item -> choice.reach().isEmpty() || choice.reach().get().equals(holder(item))).toList();
        return new Numbers.Held(held.size(), (int) held.stream().filter(item -> comeFrom.get(item).isEmpty()).count());
    }

    private boolean isHeld(ItemId item) {
        return isRead(item) || !comeFrom.get(item).isEmpty();
    }

    // Items

    private Reach holder(ItemId item) {
        return reach(entriesOf.get(item).getFirst().source());
    }

    private static Reach reach(SourceKey source) {
        return source.project().isPresent() ? new Reach.OneProject(source.project().get()) : new Reach.AllProjects();
    }

    private boolean isRead(ItemId item) {
        var source = entriesOf.get(item).getFirst().source();
        return configured.stream().anyMatch(other -> other.project().equals(source.project())
                && other.address().equals(source.address()) && other.branch().equals(source.branch())
                && other.folder().equals(source.folder()));
    }

    private ItemRow row(ItemId item) {
        var sources = entriesOf.get(item).stream().map(Past::source).toList();
        return new ItemRow(new Item(ItemKind.RECORD, item), entriesOf.get(item).getFirst().entry().number(),
                configured.stream().filter(sources::contains).findFirst().orElse(sources.getLast()), isRead(item),
                comeFrom.get(item).size());
    }

    /** As {@link dev.ocelle.kiblet.core.store.OwnerView#newest}. */
    public Optional<Noticed> newest(SourceKey source, int number) {
        return entries.reversed().stream().filter(entry -> entry.source().equals(source)
                && entry.entry().number() == number).map(Past::entry).findFirst();
    }

    // Parts

    /** What comes after the one with the key {@code after} in {@code everything}, which has all in their order. */
    private static <K, T> List<T> part(List<K> everything, Optional<K> after, int most,
            Function<K, Optional<T>> entry) {
        if (after.isPresent() && !everything.contains(after.get())) {
            return List.of();
        }
        var from = after.isPresent() ? everything.indexOf(after.get()) + 1 : 0;
        return everything.stream().skip(from).map(entry).flatMap(Optional::stream).limit(most).toList();
    }

    private static <T> List<T> newestFirst(Set<T> inOrder) {
        return List.copyOf(inOrder).reversed();
    }

    private static String name(GroupKey key) {
        return switch (key) {
            case GroupKey.OfReach(Reach.OneProject(var project)) -> project.value();
            case GroupKey.OfKind(var kind) when kind.isPresent() -> kind.get().value();
            default -> "";
        };
    }

    private static boolean isSame(By by, GroupKey key) {
        return (by == By.REACH) == (key instanceof GroupKey.OfReach);
    }

    /** All groups of the choice, in their order. */
    private List<GroupKey> keys(Choice choice, By by, Stream<GroupKey> after) {
        if ((by == By.REACH ? choice.reach() : choice.kind()).isPresent() || !after.allMatch(key -> isSame(by, key))) {
            throw new IllegalArgumentException("not for this choice");
        }
        var keys = new HashSet<GroupKey>();
        if (by == By.REACH) {
            keys.add(new GroupKey.OfReach(new Reach.AllProjects()));
            projects.forEach(project -> keys.add(new GroupKey.OfReach(new Reach.OneProject(project))));
            configured.forEach(source -> keys.add(new GroupKey.OfReach(reach(source))));
            items.stream().filter(this::isHeld).forEach(item -> keys.add(new GroupKey.OfReach(holder(item))));
        } else {
            currentVersions().stream().filter(version -> isIn(version, choice))
                    .map(version -> version.content().kinds())
                    .forEach(kinds -> keys.addAll(kinds.isEmpty() ? Set.of(new GroupKey.OfKind(Optional.empty()))
                            : kinds.stream().map(PlainCount::ofKind).collect(Collectors.toSet())));
        }
        return keys.stream().sorted(Comparator.comparing(PlainCount::name)).toList();
    }

    private static GroupKey ofKind(WorkKind kind) {
        return new GroupKey.OfKind(Optional.of(kind));
    }

    // The questions

    @Override
    public Position position() {
        return new Position(changes, true);
    }

    @Override
    public Groups groups(Choice choice, By by, Optional<GroupKey> after, int most) {
        return new Groups(numbers(choice), keys(choice, by, after.stream()).stream()
                .filter(key -> after.isEmpty() || name(key).compareTo(name(after.get())) > 0).limit(most)
                .map(key -> new Group(key, numbers(both(choice, key)))).toList());
    }

    @Override
    public List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most) {
        var keys = keys(choice, by, after.stream().flatMap(pair -> Stream.of(pair.first(), pair.second())));
        var rulesOf = keys.stream().collect(Collectors.toMap(key -> key, key -> rulesIn(both(choice, key))));
        var itemsOf = keys.stream().collect(Collectors.toMap(key -> key, key -> itemsUsedBy(rulesOf.get(key))));
        var pairs = new ArrayList<Pair>();
        for (var first : keys) {
            for (var second : keys.subList(keys.indexOf(first) + 1, keys.size())) {
                var shared = (int) itemsOf.get(first).stream().filter(itemsOf.get(second)::contains).count();
                var between = (int) clashes.stream()
                        .filter(two -> isBetween(two, rulesOf.get(first), rulesOf.get(second))).count();
                if (shared + between > 0 && (after.isEmpty() || isAfter(first, second, after.get()))) {
                    pairs.add(new Pair(new PairKey(first, second), shared, between));
                }
            }
        }
        return pairs.stream().limit(most).toList();
    }

    private static boolean isBetween(Set<RuleId> two, Set<RuleId> ofFirst, Set<RuleId> ofSecond) {
        return two.stream().anyMatch(one -> ofFirst.contains(one)
                && two.stream().anyMatch(other -> !other.equals(one) && ofSecond.contains(other)));
    }

    private static boolean isAfter(GroupKey first, GroupKey second, PairKey after) {
        var byFirst = name(first).compareTo(name(after.first()));
        return byFirst > 0 || byFirst == 0 && name(second).compareTo(name(after.second())) > 0;
    }

    @Override
    public List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most) {
        var rulesIn = rulesIn(choice);
        return part(newestFirst(rules), after, most, rule -> rule(rule).filter(_ -> rulesIn.contains(rule)));
    }

    @Override
    public Optional<RuleCounts> rule(RuleId rule) {
        return Optional.of(rule).filter(rules::contains).map(_ -> new RuleCounts(rule,
                itemsUsedBy(Set.of(rule)).size(), (int) clashes.stream().filter(two -> two.contains(rule)).count()));
    }

    @Override
    public List<ItemRow> itemsOf(RuleId rule, Optional<ItemId> after, int most) {
        return part(newestFirst(items), after, most,
                item -> Optional.of(item).filter(one -> comeFrom.get(one).contains(rule)).map(this::row));
    }

    @Override
    public List<Clash> clashesOf(RuleId rule, Optional<RuleId> after, int most) {
        return part(newestFirst(rules), after, most, other -> other.equals(rule)
                || !clashes.contains(Set.of(rule, other)) ? Optional.empty()
                : rule(other).map(counts -> new Clash(counts, saidBy(rule, other))));
    }

    private SaidBy saidBy(RuleId rule, RuleId other) {
        if (currentVersions(rule).noneMatch(version -> said(version).anyMatch(other::equals))) {
            return SaidBy.OTHER;
        }
        return currentVersions(other).anyMatch(version -> said(version).anyMatch(rule::equals))
                ? SaidBy.BOTH : SaidBy.THIS;
    }

    @Override
    public List<ItemRow> itemsWithoutRule(Optional<Reach> reach, Optional<ItemKind> kind, Optional<ItemId> after,
            int most) {
        return part(newestFirst(items), after, most, item -> Optional.of(item)
                .filter(one -> isHeld(one) && comeFrom.get(one).isEmpty())
                .filter(one -> reach.isEmpty() || reach.get().equals(holder(one)))
                .map(this::row).filter(row -> kind.isEmpty() || kind.get() == row.item().kind()));
    }

    @Override
    public Optional<ItemRow> item(ItemId item) {
        return Optional.of(item).filter(items::contains).map(this::row);
    }

    @Override
    public List<RuleCounts> rulesOf(ItemId item, Optional<RuleId> after, int most) {
        return part(newestFirst(rules), after, most, rule -> rule(rule)
                .filter(_ -> comeFrom.getOrDefault(item, Set.of()).contains(rule)));
    }

    /** One step after the other, each time through all rules that have none yet. */
    @Override
    public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
        var steps = new HashMap<RuleId, Integer>();
        comeFrom.getOrDefault(item, Set.of()).forEach(rule -> steps.put(rule, 1));
        for (var last = 1; last < rules.size(); last++) {
            var nearer = last;
            rules.stream().filter(rule -> !steps.containsKey(rule))
                    .filter(rule -> nearest(rule, nearer, steps, withClashes).isPresent()).toList()
                    .forEach(rule -> steps.put(rule, nearer + 1));
        }
        return part(newestFirst(rules), after, most, rule -> rule(rule).filter(_ -> steps.containsKey(rule))
                .map(counts -> {
                    var from = nearest(rule, steps.get(rule) - 1, steps, withClashes);
                    return new Hanging(counts, steps.get(rule), from, from.map(near -> isPart(rule, near)
                            ? JoinedBy.REPLACES_PART : JoinedBy.CLASH).orElse(JoinedBy.COMES_FROM));
                }));
    }

    /** The newest rule with these steps that this one is joined to. */
    private Optional<RuleId> nearest(RuleId rule, int nearer, Map<RuleId, Integer> steps, boolean withClashes) {
        return newestFirst(rules).stream().filter(near -> steps.getOrDefault(near, 0) == nearer && nearer > 0)
                .filter(near -> isPart(rule, near) || withClashes && clashes.contains(Set.of(rule, near))).findFirst();
    }

    private boolean isPart(RuleId rule, RuleId other) {
        return partsOf.getOrDefault(rule, Set.of()).contains(other);
    }
}
