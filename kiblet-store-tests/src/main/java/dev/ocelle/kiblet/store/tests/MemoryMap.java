// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Tally;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Past;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.LongStream;

/** The overview of {@link MemoryStore}, built anew from all that it keeps. {@link Tally} does the counting. */
class MemoryMap implements MapView {

    private final Position position;
    private final Tally tally = new Tally();
    private final Map<RuleId, Long> rules = new HashMap<>();
    /** In the order of their first entries; the place of one in this list is its number for the tally. */
    private final List<ItemLine> items;
    private final Map<ItemId, Long> numbers = new HashMap<>();

    /** {@code newestFirst}: the rules, and the versions of each. {@code acts}: how many entries the history has. */
    MemoryMap(List<Project> projects, List<Rule> newestFirst, int acts, List<Past> past, List<SourceKey> configured) {
        this(new Position((long) acts + past.size(), true), projects.stream().map(Project::id).toList(),
                MemoryFeed.items(past, configured), MemoryFeed.rules(newestFirst), configured);
    }

    /** Also what {@link MemoryGraph} answers with. */
    MemoryMap(Position position, Collection<ProjectId> projects, Collection<ItemLine> items,
            Collection<RuleLine> rules, List<SourceKey> configured) {
        this.position = position;
        this.items = items.stream().sorted(Comparator.comparingLong(ItemLine::place)).toList();
        this.items.forEach(item -> numbers.put(item.item().id(), (long) numbers.size()));
        rules.forEach(rule -> {
            this.rules.put(rule.rule(), rule.place());
            tally.rule(rule.rule(), rule.place(), lines(rule));
        });
        rules.forEach(rule -> {
            rule.contradicts().forEach(other -> tally.contradicts(rule.rule(), other));
            rule.replacesPartOf().forEach(other -> tally.replacesPart(rule.rule(), other));
        });
        projects.forEach(project -> tally.holds(new Reach.OneProject(project), 0));
        configured.forEach(source -> tally.holds(MemoryFeed.reach(source), 0));
        this.items.forEach(item -> {
            if (item.isRead()) {
                tally.holds(item.reach(), 1);
            }
            tally.linked(numberOf(item.item().id()), item.reach(), item.isRead());
        });
    }

    /** All items with each version, as the links that do not count are left out already. */
    private List<Tally.Line> lines(RuleLine rule) {
        var from = rule.comesFrom().stream().map(this::numberOf).toList();
        return rule.current().stream()
                .map(version -> new Tally.Line(version.state(), version.reach(), version.kinds(), from)).toList();
    }

    /** -1 for one that is not there. */
    private long numberOf(ItemId item) {
        return numbers.getOrDefault(item, -1L);
    }

    @Override
    public Position position() {
        return position;
    }

    @Override
    public Groups groups(Choice choice, By by, Optional<GroupKey> after, int most) {
        return tally.groups(choice, by, after, most);
    }

    @Override
    public List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most) {
        return tally.connections(choice, by, after, most);
    }

    @Override
    public List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.rules(choice, number, most));
    }

    /** Nothing comes after a rule that never existed. */
    private <T> List<T> partOfRules(Optional<RuleId> after, Function<Optional<Long>, List<T>> part) {
        return after.isPresent() && !rules.containsKey(after.get()) ? List.of() : part.apply(after.map(rules::get));
    }

    private <T> List<T> partOfItems(Optional<ItemId> after, Function<Optional<Long>, List<T>> part) {
        return after.isPresent() && !numbers.containsKey(after.get()) ? List.of()
                : part.apply(after.map(numbers::get));
    }

    @Override
    public Optional<RuleCounts> rule(RuleId rule) {
        return tally.rule(rule).or(() -> Optional.of(new RuleCounts(rule, 0, 0)).filter(_ -> rules.containsKey(rule)));
    }

    @Override
    public List<ItemRow> itemsOf(RuleId rule, Optional<ItemId> after, int most) {
        return partOfItems(after, number -> tally.itemsOf(rule, number, most)).stream().map(this::row).toList();
    }

    @Override
    public List<Clash> clashesOf(RuleId rule, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.clashesOf(rule, number, most));
    }

    @Override
    public List<ItemRow> itemsWithoutRule(Optional<Reach> reach, Optional<ItemKind> kind, Optional<ItemId> after,
            int most) {
        return partOfItems(after, number -> LongStream.range(0, number.orElse((long) items.size())).boxed().toList()
                .reversed().stream().map(this::row)
                .filter(row -> row.inSettings() && row.rules() == 0
                        && reach.map(MemoryFeed.reach(row.shownFrom())::equals).orElse(true)
                        && kind.map(row.item().kind()::equals).orElse(true))
                .limit(most).toList());
    }

    @Override
    public Optional<ItemRow> item(ItemId item) {
        return Optional.ofNullable(numbers.get(item)).map(this::row);
    }

    private ItemRow row(long number) {
        var line = items.get((int) number);
        return new ItemRow(line.item(), line.number(), line.shownFrom(), line.isRead(), tally.countRulesOf(number));
    }

    @Override
    public List<RuleCounts> rulesOf(ItemId item, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.rulesOf(numberOf(item), number, most));
    }

    @Override
    public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.hanging(numberOf(item), withClashes, number, most));
    }
}
