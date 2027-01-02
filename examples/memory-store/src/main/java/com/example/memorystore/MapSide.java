// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Tally;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Past;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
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

    private final List<SourceKey> configured;
    private final Position position;
    private final Tally tally = new Tally();
    private final Map<RuleId, Long> rules = new HashMap<>();
    /** Each item with its entries, in the order of the first ones. */
    private final Map<ItemId, List<Past>> entries = new LinkedHashMap<>();
    /** The items in the same order; the place of one is its number for the tally. */
    private final List<ItemId> items;

    MapSide(Memory.Data data, List<SourceKey> configured) {
        this.configured = configured;
        position = new Position((long) data.entries().size() + data.past().size(), true);
        data.past().forEach(entry -> entries.computeIfAbsent(
                ItemId.ofRecord(entry.source(), entry.entry().number()), item -> new ArrayList<>()).add(entry));
        items = List.copyOf(entries.keySet());
        var inOrder = new RuleBook(data.entries()).rules();
        for (var rule : inOrder) {
            rules.put(rule.id(), (long) rules.size());
            tally.rule(rule.id(), rules.get(rule.id()),
                    rule.versions().reversed().stream().map(this::line).toList());
        }
        var ruleOf = new HashMap<VersionId, RuleId>();
        inOrder.forEach(rule -> rule.versions().forEach(version -> ruleOf.put(version.id(), rule.id())));
        inOrder.forEach(rule -> addLinks(rule, ruleOf));
        Projects.in(data.entries()).forEach(project -> tally.holds(new Reach.OneProject(project.id()), 0));
        configured.forEach(source -> tally.holds(reach(source), 0));
        for (var item : items) {
            if (isRead(item)) {
                tally.holds(heldBy(item), 1);
            }
            tally.linked(items.indexOf(item), heldBy(item), isRead(item));
        }
    }

    private Tally.Line line(Version version) {
        return new Tally.Line(version.state(), version.content().reach(), version.content().kinds(),
                version.madeFrom().stream().map(item -> (long) items.indexOf(item.id())).toList());
    }

    /** {@code rules}: the rule of each version. A source and a replacement as a whole connect nothing. */
    private void addLinks(Rule rule, Map<VersionId, RuleId> rules) {
        rule.versions().stream().filter(version -> Tally.isCurrent(version.state()))
                .flatMap(version -> version.content().links().stream()).forEach(link -> {
                    if (link instanceof Link.Contradicts(var other)) {
                        tally.contradicts(rule.id(), other);
                    } else if (link instanceof Link.Replaces(var version, var part) && part.isPresent()) {
                        tally.replacesPart(rule.id(), rules.get(version));
                    }
                });
    }

    private static Reach reach(SourceKey source) {
        return source.project().<Reach>map(Reach.OneProject::new).orElseGet(Reach.AllProjects::new);
    }

    private Reach heldBy(ItemId item) {
        return reach(entries.get(item).getFirst().source());
    }

    private boolean isRead(ItemId item) {
        var number = entries.get(item).getFirst().entry().number();
        return configured.stream().anyMatch(source -> ItemId.ofRecord(source, number).equals(item));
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
        return after.isPresent() && !entries.containsKey(after.get()) ? List.of()
                : part.apply(after.map(item -> (long) items.indexOf(item)));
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
                        && reach.map(heldBy(row.item().id())::equals).orElse(true)
                        && kind.map(row.item().kind()::equals).orElse(true))
                .limit(most).toList());
    }

    @Override
    public Optional<ItemRow> item(ItemId item) {
        return Optional.of(item).filter(entries::containsKey).map(found -> row(items.indexOf(found)));
    }

    private ItemRow row(long number) {
        var item = items.get((int) number);
        var own = entries.get(item);
        var shownFrom = configured.stream().filter(source -> own.stream().map(Past::source).anyMatch(source::equals))
                .findFirst().orElse(own.getLast().source());
        return new ItemRow(new Item(ItemKind.RECORD, item), own.getFirst().entry().number(), shownFrom, isRead(item),
                tally.countRulesOf(number));
    }

    @Override
    public List<RuleCounts> rulesOf(ItemId item, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.rulesOf(items.indexOf(item), number, most));
    }

    @Override
    public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
        return partOfRules(after, number -> tally.hanging(items.indexOf(item), withClashes, number, most));
    }
}
