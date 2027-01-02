// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Reach;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.LongStream;

/**
 * The overview of the owner. {@link Tally} of the core does the counting; this class gives it the rules, the items and
 * the sources, and finds the place of what a part comes after. It reads everything anew for each question. A database
 * gives the tally the numbers of a rule and its items, and never a text.
 */
final class MapSide implements MapView {

    private final Position position;
    private final Tally tally = new Tally();
    private final Map<RuleId, Long> rules = new HashMap<>();
    /** In the order of their first entries; the place of one in this list is its number for the tally. */
    private final List<ItemLine> items;
    private final Map<ItemId, Long> numbers = new HashMap<>();

    MapSide(Memory.Data data, List<SourceKey> configured) {
        position = new Position((long) data.entries().size() + data.past().size(), true);
        items = FeedSide.items(data, configured);
        items.forEach(item -> numbers.put(item.item().id(), (long) numbers.size()));
        var lines = FeedSide.rules(data);
        for (var rule : lines) {
            rules.put(rule.rule(), rule.place());
            tally.rule(rule.rule(), rule.place(), lines(rule));
        }
        // The tally must have all rules before the links between them.
        for (var rule : lines) {
            rule.contradicts().forEach(other -> tally.contradicts(rule.rule(), other));
            rule.replacesPartOf().forEach(other -> tally.replacesPart(rule.rule(), other));
        }
        Projects.in(data.entries()).forEach(project -> tally.holds(new Reach.OneProject(project.id()), 0));
        configured.forEach(source -> tally.holds(FeedSide.reach(source), 0));
        for (var item : items) {
            if (item.isRead()) {
                tally.holds(item.reach(), 1);
            }
            tally.linked(numberOf(item.item().id()), item.reach(), item.isRead());
        }
    }

    /** Each version with all items, as the links that do not count are left out already. */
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
                        && reach.map(FeedSide.reach(row.shownFrom())::equals).orElse(true)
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
