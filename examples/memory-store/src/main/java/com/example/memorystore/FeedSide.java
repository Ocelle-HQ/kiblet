// SPDX-License-Identifier: EUPL-1.2
package com.example.memorystore;

import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.Version;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.graph.VersionLine;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.Tally;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Past;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The rules and the items as they stand now, for a graph and for {@link MapSide}. It works out all of them for each
 * part. A database looks only for what changed after the position, and reads no text.
 */
final class FeedSide {

    private FeedSide() {}

    static Part since(Memory.Data data, List<SourceKey> configured, FeedPosition after, int most) {
        var acts = data.entries().size();
        var entries = data.past().size();
        var changed = lastChanges(data);
        var entered = lastEntries(data);
        // The last act or entry of this part. What changed together has the same number, so a part never cuts it.
        var toAct = end(changed, after.history(), most, acts);
        var toEntry = end(entered, after.records(), most, entries);
        return new Part(Projects.in(data.entries()).stream().map(Project::id).collect(Collectors.toSet()),
                items(data, configured).stream()
                        .filter(item -> isBetween(entered.get(item.item().id()), after.records(), toEntry)).toList(),
                rules(data).stream()
                        .filter(rule -> isBetween(changed.get(rule.rule()), after.history(), toAct)).toList(),
                new FeedPosition(toAct, toEntry), toAct == acts && toEntry == entries);
    }

    /** The number of the last act that changed each rule. */
    private static Map<RuleId, Long> lastChanges(Memory.Data data) {
        var ruleOf = ruleOf(new RuleBook(data.entries()).rules());
        var last = new HashMap<RuleId, Long>();
        var number = 0L;
        for (var entry : data.entries()) {
            number++;
            for (var effect : entry.act().effects()) {
                last.put(ruleOf.get(effect.version()), number);
            }
        }
        return last;
    }

    private static Map<ItemId, Long> lastEntries(Memory.Data data) {
        var last = new HashMap<ItemId, Long>();
        var number = 0L;
        for (var entry : data.past()) {
            number++;
            last.put(itemOf(entry), number);
        }
        return last;
    }

    private static long end(Map<?, Long> last, long after, int most, int newest) {
        var later = last.values().stream().filter(number -> number > after).sorted().toList();
        return later.size() <= most ? newest : later.get(most - 1);
    }

    private static boolean isBetween(long number, long after, long to) {
        return number > after && number <= to;
    }

    /** In the order of their first versions. */
    static List<RuleLine> rules(Memory.Data data) {
        var rules = new RuleBook(data.entries()).rules();
        var ruleOf = ruleOf(rules);
        var lines = new ArrayList<RuleLine>();
        for (var rule : rules) {
            var current = rule.versions().stream().filter(version -> Tally.isCurrent(version.state())).toList();
            lines.add(new RuleLine(rule.id(), lines.size() + 1L,
                    current.stream().map(version -> new VersionLine(version.state(), version.content().reach(),
                            version.content().kinds())).toList(),
                    Tally.withCountingLinks(rule.versions().reversed(), Version::state).stream()
                            .flatMap(version -> version.madeFrom().stream()).map(Item::id).collect(Collectors.toSet()),
                    links(current, Link.Contradicts.class).map(Link.Contradicts::rule).collect(Collectors.toSet()),
                    // A replacement as a whole connects nothing.
                    links(current, Link.Replaces.class).filter(link -> link.part().isPresent())
                            .map(link -> ruleOf.get(link.version())).collect(Collectors.toSet())));
        }
        return lines;
    }

    private static Map<VersionId, RuleId> ruleOf(List<Rule> rules) {
        var ruleOf = new HashMap<VersionId, RuleId>();
        rules.forEach(rule -> rule.versions().forEach(version -> ruleOf.put(version.id(), rule.id())));
        return ruleOf;
    }

    private static <L extends Link> Stream<L> links(List<Version> versions, Class<L> kind) {
        return versions.stream().flatMap(version -> version.content().links().stream()).filter(kind::isInstance)
                .map(kind::cast);
    }

    /** In the order of their first entries. */
    static List<ItemLine> items(Memory.Data data, List<SourceKey> configured) {
        var entries = new LinkedHashMap<ItemId, List<Past>>();
        data.past().forEach(entry -> entries.computeIfAbsent(itemOf(entry), item -> new ArrayList<>()).add(entry));
        var lines = new ArrayList<ItemLine>();
        entries.forEach((item, own) -> {
            var number = own.getFirst().entry().number();
            var shownFrom = configured.stream()
                    .filter(source -> own.stream().map(Past::source).anyMatch(source::equals))
                    .findFirst().orElse(own.getLast().source());
            var isRead = configured.stream().anyMatch(source -> ItemId.ofRecord(source, number).equals(item));
            lines.add(new ItemLine(new Item(ItemKind.RECORD, item), lines.size() + 1L, number, reach(shownFrom), isRead,
                    shownFrom));
        });
        return lines;
    }

    private static ItemId itemOf(Past entry) {
        return ItemId.ofRecord(entry.source(), entry.entry().number());
    }

    static Reach reach(SourceKey source) {
        return source.project().<Reach>map(Reach.OneProject::new).orElseGet(Reach.AllProjects::new);
    }
}
