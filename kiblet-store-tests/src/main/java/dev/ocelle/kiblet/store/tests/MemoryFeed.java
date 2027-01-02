// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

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
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Past;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What {@link MemoryStore} gives a graph, worked out anew from all that it keeps. */
final class MemoryFeed {

    private MemoryFeed() {}

    /** {@code newestFirst}: the rules, and the versions of each. */
    static Part since(List<Project> projects, List<Rule> newestFirst, List<Entry> history, List<Past> past,
            List<SourceKey> configured, FeedPosition after, int most) {
        var ruleOf = ruleOf(newestFirst);
        var lastChange = new HashMap<RuleId, Long>();
        for (var number = 1; number <= history.size(); number++) {
            for (var effect : history.get(number - 1).act().effects()) {
                lastChange.put(ruleOf.get(effect.version()), (long) number);
            }
        }
        var lastEntry = new HashMap<ItemId, Long>();
        for (var number = 1; number <= past.size(); number++) {
            lastEntry.put(itemOf(past.get(number - 1)), (long) number);
        }
        var toHistory = end(lastChange, after.history(), most, history.size());
        var toRecords = end(lastEntry, after.records(), most, past.size());
        return new Part(projects.stream().map(Project::id).collect(Collectors.toSet()),
                items(past, configured).stream()
                        .filter(item -> isBetween(lastEntry.get(item.item().id()), after.records(), toRecords)).toList(),
                rules(newestFirst).stream()
                        .filter(rule -> isBetween(lastChange.get(rule.rule()), after.history(), toHistory)).toList(),
                new FeedPosition(toHistory, toRecords), toHistory == history.size() && toRecords == past.size());
    }

    /** {@code last}: when each changed last. Those that one act changed have the same number, so none is cut off. */
    private static long end(Map<?, Long> last, long after, int most, int newest) {
        var later = last.values().stream().filter(number -> number > after).sorted().toList();
        return later.size() <= most ? newest : later.get(most - 1);
    }

    private static boolean isBetween(long number, long after, long to) {
        return number > after && number <= to;
    }

    // All of them, as they stand now

    static List<RuleLine> rules(List<Rule> newestFirst) {
        var ruleOf = ruleOf(newestFirst);
        var lines = new ArrayList<RuleLine>();
        for (var rule : newestFirst) {
            var current = rule.versions().stream().filter(version -> Tally.isCurrent(version.state())).toList();
            lines.add(new RuleLine(rule.id(), (long) newestFirst.size() - lines.size(),
                    current.stream().map(version -> new VersionLine(version.state(), version.content().reach(),
                            version.content().kinds())).toList(),
                    Tally.withCountingLinks(rule.versions(), Version::state).stream()
                            .flatMap(version -> version.madeFrom().stream()).map(Item::id).collect(Collectors.toSet()),
                    links(current, Link.Contradicts.class).map(Link.Contradicts::rule).collect(Collectors.toSet()),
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

    static List<ItemLine> items(List<Past> past, List<SourceKey> configured) {
        var entries = new LinkedHashMap<ItemId, List<Past>>();
        past.forEach(entry -> entries.computeIfAbsent(itemOf(entry), _ -> new ArrayList<>()).add(entry));
        var lines = new ArrayList<ItemLine>();
        entries.forEach((item, own) -> {
            var number = own.getFirst().entry().number();
            var shownFrom = configured.stream()
                    .filter(source -> own.stream().map(Past::source).anyMatch(source::equals))
                    .findFirst().orElse(own.getLast().source());
            lines.add(new ItemLine(new Item(ItemKind.RECORD, item), lines.size() + 1L, number, reach(shownFrom),
                    configured.stream().anyMatch(source -> ItemId.ofRecord(source, number).equals(item)), shownFrom));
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
