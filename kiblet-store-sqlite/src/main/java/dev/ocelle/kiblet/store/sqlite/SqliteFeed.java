// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.readGroups;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.graph.FeedPosition;
import dev.ocelle.kiblet.core.graph.ItemLine;
import dev.ocelle.kiblet.core.graph.Part;
import dev.ocelle.kiblet.core.graph.RuleLine;
import dev.ocelle.kiblet.core.graph.VersionLine;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.Tally;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * What a graph is fed with. Others wait for the database meanwhile, so each part looks only at what changed: once through
 * all effects, which are short, and then at the rules and records it gives.
 */
record SqliteFeed(Transaction transaction, List<SourceKey> configured) {

    /**
     * Each rule that an act after ?1 changed, with the last one that did. First by version, in the order of the key, so
     * that the rule is looked up once for each version and not for each effect.
     */
    static final String CHANGED = """
            SELECT p.rule AS rule, max(e.last) AS last
              FROM (SELECT version, max(seq) AS last FROM effect WHERE seq > ? GROUP BY version) AS e
              CROSS JOIN proposal AS p ON p.version = e.version
             GROUP BY p.rule ORDER BY last""";

    /** All versions of the rules in ?1, those of one rule together and the newest first. */
    static final String VERSIONS = """
            SELECT p.rule AS rule, p.version AS version, p.seq AS seq, p.reach AS reach,
                   (SELECT e.state FROM effect AS e WHERE e.version = p.version ORDER BY e.seq DESC LIMIT 1) AS state
              FROM json_each(?) AS wanted CROSS JOIN proposal AS p ON p.rule = wanted.value
             ORDER BY p.rule, p.number DESC""";
    private static final String OF_VERSIONS = " FROM json_each(?) AS wanted CROSS JOIN ";
    private static final String ITEMS = "SELECT v.version, i.id AS id" + OF_VERSIONS
            + "version_item AS v ON v.version = wanted.value CROSS JOIN item AS i ON i.seq = v.item";
    private static final String KINDS = "SELECT k.version, k.value AS value" + OF_VERSIONS
            + "version_kind AS k ON k.version = wanted.value";
    private static final String CONTRADICTED = "SELECT l.version, l.target_rule AS rule" + OF_VERSIONS
            + "version_link AS l ON l.version = wanted.value WHERE l.target_rule IS NOT NULL";
    /** As {@link SqliteMap#REPLACED_IN_PART}. */
    private static final String REPLACED_IN_PART = "SELECT l.version, p.rule AS rule" + OF_VERSIONS
            + "version_link AS l ON l.version = wanted.value CROSS JOIN proposal AS p ON p.version = l.target_version"
            + " WHERE l.text IS NOT NULL";

    /** A part with so many versions takes no further rule. */
    private static final int VERSIONS_AT_ONCE = 2_000;
    /** How many entries of records one part looks at. */
    private static final int ENTRIES_AT_ONCE = 2_000;
    static final String ENTRIES =
            "SELECT seq, source, number FROM record_entry WHERE seq > ? ORDER BY seq LIMIT " + ENTRIES_AT_ONCE;

    private record Changed(String rule, long last) {}

    private record VersionRow(String rule, String id, long seq, State state, Reach reach) {}

    /** What is known of some versions, by their identifiers. */
    private record Linked(Map<String, List<ItemId>> items, Map<String, List<WorkKind>> kinds,
            Map<String, List<RuleId>> contradicted, Map<String, List<RuleId>> replacedInPart) {}

    /** {@code place}: as in the table of the items. */
    private record RecordAt(long place, int number) {}

    private record EntryRow(long seq, RecordAt about) {}

    Part since(FeedPosition after, int most) {
        return transaction.run(on -> {
            var newest = read(on, "SELECT (SELECT coalesce(max(seq), 0) FROM history) AS history,"
                            + " (SELECT coalesce(max(seq), 0) FROM record_entry) AS records",
                    row -> new FeedPosition(row.getLong("history"), row.getLong("records"))).getFirst();
            var changed = read(on, CHANGED, row -> new Changed(row.getString("rule"), row.getLong("last")),
                    after.history());
            var taken = taken(on, changed, most);
            var areAll = taken.size() == changed.size();
            var items = new ArrayList<ItemLine>();
            // While rules are left, the records wait for a later part: both together take too long.
            var upTo = areAll ? new FeedPosition(newest.history(), addItems(on, after.records(), most, items))
                    : new FeedPosition(taken.getLast().last(), after.records());
            var rules = rules(on, taken.stream().map(Changed::rule).toList());
            return new Part(Set.copyOf(read(on, "SELECT DISTINCT project FROM project_entry",
                    row -> new ProjectId(row.getString("project")))), items, rules, upTo, upTo.equals(newest));
        });
    }

    /** The first ones, with all that the same act changed as the last of them. */
    private static List<Changed> taken(Connection on, List<Changed> changed, int most) throws SQLException {
        var versions = 0;
        try (var count = on.prepareStatement("SELECT count(*) FROM proposal WHERE rule = ?")) {
            for (var number = 0; number < changed.size(); number++) {
                var isFull = number >= most || versions >= VERSIONS_AT_ONCE;
                if (isFull && changed.get(number).last() > changed.get(number - 1).last()) {
                    return changed.subList(0, number);
                }
                versions += read(count, row -> row.getInt(1), changed.get(number).rule()).getFirst();
            }
        }
        return changed;
    }

    private static List<RuleLine> rules(Connection on, List<String> changed) throws SQLException {
        var versions = new LinkedHashMap<String, List<VersionRow>>();
        read(on, VERSIONS, row -> new VersionRow(row.getString("rule"), row.getString("version"), row.getLong("seq"),
                State.valueOf(row.getString("state")), SqliteMap.reach(row.getString("reach"))), array(changed))
                .forEach(version -> versions.computeIfAbsent(version.rule(), _ -> new ArrayList<>()).add(version));
        var counting = versions.values().stream()
                .flatMap(ofOne -> Tally.withCountingLinks(ofOne, VersionRow::state).stream()).map(VersionRow::id)
                .toList();
        var current = array(versions.values().stream().flatMap(List::stream)
                .filter(version -> Tally.isCurrent(version.state())).map(VersionRow::id).toList());
        var linked = new Linked(
                readGroups(on, ITEMS, row -> new ItemId(UUID.fromString(row.getString("id"))), array(counting)),
                readGroups(on, KINDS, row -> new WorkKind(row.getString("value")), current),
                readGroups(on, CONTRADICTED, SqliteMap::rule, current),
                readGroups(on, REPLACED_IN_PART, SqliteMap::rule, current));
        return versions.values().stream().map(ofOne -> line(ofOne, linked)).toList();
    }

    private static RuleLine line(List<VersionRow> newestFirst, Linked linked) {
        var first = newestFirst.getLast();
        return new RuleLine(new RuleId(UUID.fromString(first.rule())), first.seq(),
                newestFirst.stream().filter(version -> Tally.isCurrent(version.state()))
                        .map(version -> new VersionLine(version.state(), version.reach(),
                                Set.copyOf(linked.kinds().getOrDefault(version.id(), List.of())))).toList(),
                all(newestFirst, linked.items()), all(newestFirst, linked.contradicted()),
                all(newestFirst, linked.replacedInPart()));
    }

    private static <T> Set<T> all(List<VersionRow> versions, Map<String, List<T>> linked) {
        return versions.stream().flatMap(version -> linked.getOrDefault(version.id(), List.of()).stream())
                .collect(Collectors.toSet());
    }

    /** For {@code json_each}. An identifier needs no escape. */
    private static String array(List<String> identifiers) {
        return identifiers.stream().collect(Collectors.joining("\",\"", "[\"", "\"]"));
    }

    /** Adds each record whose last entry is among those that it looks at, and returns the last one of them. */
    private long addItems(Connection on, long after, int most, List<ItemLine> items) throws SQLException {
        var map = new SqliteMap(transaction, configured);
        var places = map.places(on);
        var entries = read(on, ENTRIES, row -> new EntryRow(row.getLong("seq"), new RecordAt(
                Collections.min(places.besides(row.getLong("source")).values()), row.getInt("number"))), after);
        var lastHere = new HashMap<RecordAt, Long>();
        entries.forEach(entry -> lastHere.put(entry.about(), entry.seq()));
        var upTo = after;
        for (var entry : entries) {
            if (items.size() == most) {
                break;
            }
            upTo = entry.seq();
            var record = entry.about();
            if (lastHere.get(record) == upTo && SqliteMap.lastEntry(on, "seq",
                    places.besides(record.place()).values(), record.number()).getFirst() == upTo) {
                items.add(line(on, map, places, record));
            }
        }
        return upTo;
    }

    private static ItemLine line(Connection on, SqliteMap map, SqliteMap.Places places, RecordAt record)
            throws SQLException {
        var row = SqliteMap.find(on, record.place(), record.number());
        return new ItemLine(new Item(row.kind(), row.id()), row.seq(), row.number(),
                SqliteMap.reach(places.sources().get(row.place())), places.read().contains(row.place()),
                map.shownFrom(on, places, row));
    }
}
