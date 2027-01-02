// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.map.Choice;
import dev.ocelle.kiblet.core.map.GroupKey;
import dev.ocelle.kiblet.core.map.Item;
import dev.ocelle.kiblet.core.map.ItemId;
import dev.ocelle.kiblet.core.map.ItemKind;
import dev.ocelle.kiblet.core.map.MapView;
import dev.ocelle.kiblet.core.map.Tally;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The overview of the owner. Each answer goes once through all versions, without their texts, and hands them to
 * {@link Tally}. A rule has the {@code seq} of its first version as its number there, and an item its own.
 */
record SqliteMap(Transaction transaction, List<SourceKey> configured) implements MapView {

    /**
     * All versions of one rule together, the newest first. The one with the number 1 is the last of its rule. Not from
     * the table {@code version}, where the texts are.
     */
    static final String VERSIONS = """
            SELECT p.rule AS rule, p.number AS number, p.version AS id, p.seq AS seq, p.reach AS reach,
                   (SELECT e.state FROM effect AS e WHERE e.version = p.version ORDER BY e.seq DESC LIMIT 1) AS state,
                   (SELECT group_concat(i.item) FROM version_item AS i WHERE i.version = p.version) AS items
              FROM proposal AS p
             ORDER BY p.rule, p.number DESC""";
    static final String KINDS = "SELECT value FROM version_kind WHERE version = ?";
    static final String CONTRADICTED =
            "SELECT target_rule AS rule FROM version_link WHERE version = ? AND target_rule IS NOT NULL";
    /** A link that replaces a version as a whole has no text. */
    static final String REPLACED_IN_PART = """
            SELECT p.rule AS rule FROM version_link AS l CROSS JOIN proposal AS p ON p.version = l.target_version
             WHERE l.version = ? AND l.text IS NOT NULL""";
    static final String LINKED = "SELECT seq, place FROM item WHERE seq IN (SELECT item FROM version_item)";
    static final String IN_PLACES = "SELECT place, count(*) AS items FROM item GROUP BY place";

    /** Not by the index of the places, which would put all of their items in order first. */
    static final String ITEMS_BEFORE = """
            SELECT seq, id, kind, place, number FROM item NOT INDEXED
             WHERE seq < ?1 AND place IN (SELECT value FROM json_each(?2)) AND (?3 IS NULL OR kind = ?3)
             ORDER BY seq DESC""";
    private static final String PLACE = "place";
    private static final String ITEM = "SELECT seq, id, kind, place, number FROM item WHERE ";

    /** The last entry of record ?2 in the sources whose rows are listed in ?1. */
    static final String LAST_ENTRY = """
            SELECT r.source AS source, r.seq AS seq FROM json_each(?1) AS s
              CROSS JOIN record_entry AS r INDEXED BY record_entry_by_record ON r.source = s.value AND r.number = ?2
             ORDER BY r.seq DESC LIMIT 1""";

    record Row(long seq, ItemId id, ItemKind kind, long place, int number) {}

    /** The sources that were ever read, by their rows, and the rows that are places which configured sources read. */
    record Places(Map<Long, SourceKey> sources, Set<Long> read) {

        /** The rows of all sources that read the place of this one. */
        Map<SourceKey, Long> besides(long source) {
            return sources.entrySet().stream()
                    .filter(other -> isSamePlace(other.getValue(), sources.get(source)))
                    .collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
        }
    }

    @Override
    public Position position() {
        // Nothing is ever deleted, so the last numbers are the numbers of rows.
        return transaction.run(on -> new Position(read(on, "SELECT (SELECT coalesce(max(seq), 0) FROM history)"
                + " + (SELECT coalesce(max(seq), 0) FROM record_entry)", row -> row.getLong(1)).getFirst(), true));
    }

    @Override
    public Groups groups(Choice choice, By by, Optional<GroupKey> after, int most) {
        // What it refuses is no failure of the database.
        return transaction.run(this::everything).groups(choice, by, after, most);
    }

    /** Also what the places hold. */
    private Tally everything(Connection on) throws SQLException {
        var tally = rulesAndClashes(on);
        var places = places(on);
        read(on, "SELECT DISTINCT project FROM project_entry", row -> {
            tally.holds(reach(row.getString("project")), 0);
            return null;
        });
        configured.forEach(source -> tally.holds(reach(source), 0));
        read(on, IN_PLACES, row -> {
            var place = row.getLong(PLACE);
            if (places.read().contains(place)) {
                tally.holds(reach(places.sources().get(place)), row.getInt("items"));
            }
            return null;
        });
        read(on, LINKED, row -> {
            var place = row.getLong(PLACE);
            tally.linked(row.getLong("seq"), reach(places.sources().get(place)), places.read().contains(place));
            return null;
        });
        return tally;
    }

    @Override
    public List<Pair> connections(Choice choice, By by, Optional<PairKey> after, int most) {
        return transaction.run(SqliteMap::rulesAndClashes).connections(choice, by, after, most);
    }

    @Override
    public List<RuleCounts> rules(Choice choice, Optional<RuleId> after, int most) {
        return transaction.run(on -> {
            var number = after.isEmpty() ? Optional.<Long>empty() : numberOf(on, after.get());
            return isUnknown(after, number) ? List.of() : rulesAndClashes(on).rules(choice, number, most);
        });
    }

    /** Nothing comes after what never existed. */
    private static boolean isUnknown(Optional<?> after, Optional<Long> number) {
        return after.isPresent() && number.isEmpty();
    }

    private static Optional<Long> numberOf(Connection on, RuleId rule) throws SQLException {
        return read(on, "SELECT seq FROM proposal WHERE rule = ? AND number = 1", row -> row.getLong(1),
                rule.value().toString()).stream().findFirst();
    }

    private static Optional<Row> find(Connection on, ItemId item) throws SQLException {
        return read(on, ITEM + "id = ?", SqliteMap::row, item.value().toString()).stream().findFirst();
    }

    /** {@code place}: the row of a source, the first one of its place. */
    static Row find(Connection on, long place, int number) throws SQLException {
        return read(on, ITEM + "place = ? AND number = ?", SqliteMap::row, place, number).getFirst();
    }

    private static Row row(ResultSet row) throws SQLException {
        var item = Items.item(row);
        return new Row(row.getLong("seq"), item.id(), item.kind(), row.getLong(PLACE), row.getInt("number"));
    }

    @Override
    public Optional<RuleCounts> rule(RuleId rule) {
        return transaction.run(on -> numberOf(on, rule).isEmpty() ? Optional.empty()
                : rulesAndClashes(on).rule(rule).or(() -> Optional.of(new RuleCounts(rule, 0, 0))));
    }

    @Override
    public List<ItemRow> itemsOf(RuleId rule, Optional<ItemId> after, int most) {
        return transaction.run(on -> {
            var number = after.isEmpty() ? Optional.<Long>empty() : find(on, after.get()).map(Row::seq);
            if (isUnknown(after, number)) {
                return List.of();
            }
            var tally = rules(on, new HashMap<>());
            var rows = new ArrayList<Row>();
            for (var item : tally.itemsOf(rule, number, most)) {
                rows.addAll(read(on, ITEM + "seq = ?", SqliteMap::row, item));
            }
            return shown(on, tally, rows);
        });
    }

    @Override
    public List<Clash> clashesOf(RuleId rule, Optional<RuleId> after, int most) {
        return transaction.run(on -> {
            var number = after.isEmpty() ? Optional.<Long>empty() : numberOf(on, after.get());
            return isUnknown(after, number) ? List.of() : rulesAndClashes(on).clashesOf(rule, number, most);
        });
    }

    @Override
    public List<ItemRow> itemsWithoutRule(Optional<Reach> reach, Optional<ItemKind> kind, Optional<ItemId> after,
            int most) {
        return transaction.run(on -> {
            var number = after.isEmpty() ? Optional.of(Long.MAX_VALUE) : find(on, after.get()).map(Row::seq);
            if (number.isEmpty()) {
                return List.of();
            }
            var tally = rules(on, new HashMap<>());
            var places = places(on);
            var wanted = places.read().stream().filter(place -> reach.map(reach(places.sources().get(place))::equals)
                    .orElse(true)).collect(Collectors.toSet());
            var rows = new ArrayList<Row>();
            try (var statement = SqliteStore.prepare(on, ITEMS_BEFORE, number.get(), wanted.toString(),
                    kind.map(ItemKind::name).orElse(null)); var found = statement.executeQuery()) {
                while (rows.size() < most && found.next()) {
                    if (tally.countRulesOf(found.getLong("seq")) == 0) {
                        rows.add(row(found));
                    }
                }
            }
            return shown(on, tally, rows);
        });
    }

    @Override
    public Optional<ItemRow> item(ItemId item) {
        return transaction.run(on -> {
            var row = find(on, item);
            return row.isEmpty() ? Optional.empty()
                    : shown(on, rules(on, new HashMap<>()), List.of(row.get())).stream().findFirst();
        });
    }

    @Override
    public List<RuleCounts> rulesOf(ItemId item, Optional<RuleId> after, int most) {
        return transaction.run(on -> {
            var row = find(on, item);
            var number = after.isEmpty() ? Optional.<Long>empty() : numberOf(on, after.get());
            return row.isEmpty() || isUnknown(after, number) ? List.of()
                    : rulesAndClashes(on).rulesOf(row.get().seq(), number, most);
        });
    }

    @Override
    public List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most) {
        return transaction.run(on -> {
            var row = find(on, item);
            var number = after.isEmpty() ? Optional.<Long>empty() : numberOf(on, after.get());
            if (row.isEmpty() || isUnknown(after, number)) {
                return List.of();
            }
            var current = new HashMap<String, RuleId>();
            var tally = rules(on, current);
            eachLink(on, CONTRADICTED, current, tally::contradicts);
            eachLink(on, REPLACED_IN_PART, current, tally::replacesPart);
            return tally.hanging(row.get().seq(), withClashes, number, most);
        });
    }

    // What the tally is given

    private static Tally rulesAndClashes(Connection on) throws SQLException {
        var current = new HashMap<String, RuleId>();
        var tally = rules(on, current);
        eachLink(on, CONTRADICTED, current, tally::contradicts);
        return tally;
    }

    /** {@code link} gets the rule of each current version and, one after the other, those that it names. */
    private static void eachLink(Connection on, String named, Map<String, RuleId> current,
            BiConsumer<RuleId, RuleId> link) throws SQLException {
        try (var statement = on.prepareStatement(named)) {
            for (var version : current.entrySet()) {
                read(statement, SqliteMap::rule, version.getKey())
                        .forEach(other -> link.accept(version.getValue(), other));
            }
        }
    }

    /** {@code current} gets each current version with its rule. */
    private static Tally rules(Connection on, Map<String, RuleId> current) throws SQLException {
        var tally = new Tally();
        var versions = new ArrayList<Tally.Line>();
        var known = new HashMap<String, WorkKind>();
        try (var kinds = on.prepareStatement(KINDS)) {
            read(on, VERSIONS, row -> {
                var state = State.valueOf(row.getString("state"));
                var id = row.getString("id");
                if (Tally.isCurrent(state)) {
                    current.put(id, rule(row));
                }
                versions.add(new Tally.Line(state, reach(row.getString("reach")),
                        Tally.isCurrent(state) ? kinds(kinds, id, known) : Set.of(), items(row)));
                if (row.getInt("number") == 1) {
                    tally.rule(rule(row), row.getLong("seq"), versions);
                    versions.clear();
                }
                return null;
            });
        }
        return tally;
    }

    static RuleId rule(ResultSet row) throws SQLException {
        return new RuleId(UUID.fromString(row.getString("rule")));
    }

    private static Set<WorkKind> kinds(PreparedStatement kinds, String version, Map<String, WorkKind> known)
            throws SQLException {
        return Set.copyOf(read(kinds, row -> known.computeIfAbsent(row.getString("value"), WorkKind::new), version));
    }

    private static List<Long> items(ResultSet row) throws SQLException {
        var items = row.getString("items");
        return items == null ? List.of() : Stream.of(items.split(",")).map(Long::valueOf).toList();
    }

    /** An empty text is for all projects. */
    static Reach reach(String project) {
        return project.isEmpty() ? new Reach.AllProjects() : new Reach.OneProject(new ProjectId(project));
    }

    static Reach reach(SourceKey source) {
        return source.project().<Reach>map(Reach.OneProject::new).orElseGet(Reach.AllProjects::new);
    }

    // Where items are

    Places places(Connection on) throws SQLException {
        var sources = SourceRecords.readKeys(on, "");
        return new Places(sources, sources.entrySet().stream()
                .filter(source -> configured.stream().anyMatch(other -> isSamePlace(source.getValue(), other)))
                .map(Map.Entry::getKey).collect(Collectors.toSet()));
    }

    private static boolean isSamePlace(SourceKey one, SourceKey other) {
        return one.project().equals(other.project()) && one.address().equals(other.address())
                && one.branch().equals(other.branch()) && one.folder().equals(other.folder());
    }

    private List<ItemRow> shown(Connection on, Tally tally, List<Row> rows) throws SQLException {
        var places = places(on);
        var shown = new ArrayList<ItemRow>();
        for (var row : rows) {
            shown.add(new ItemRow(new Item(row.kind(), row.id()), row.number(), shownFrom(on, places, row),
                    places.read().contains(row.place()), tally.countRulesOf(row.seq())));
        }
        return shown;
    }

    /** The first configured source with an entry, or else the one with the last entry. */
    SourceKey shownFrom(Connection on, Places places, Row row) throws SQLException {
        var same = places.besides(row.place());
        for (var source : configured) {
            if (same.containsKey(source)
                    && !lastEntry(on, "source", List.of(same.get(source)), row.number()).isEmpty()) {
                return source;
            }
        }
        return places.sources().get(lastEntry(on, "source", same.values(), row.number()).getFirst());
    }

    /** {@code column}: {@code source} or {@code seq}. Nothing if the record has no entry in these sources. */
    static List<Long> lastEntry(Connection on, String column, Collection<Long> sources, int number)
            throws SQLException {
        return read(on, LAST_ENTRY, row -> row.getLong(column), List.copyOf(sources).toString(), number);
    }
}
