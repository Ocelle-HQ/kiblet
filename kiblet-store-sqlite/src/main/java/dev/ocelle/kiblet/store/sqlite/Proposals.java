// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.SqliteStore.SEARCH_WORDS;
import static dev.ocelle.kiblet.store.sqlite.SqliteStore.read;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.search.Question;
import dev.ocelle.kiblet.core.search.Standing;
import dev.ocelle.kiblet.core.store.VisibleRule;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.AskedBy;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.StoredVersion;
import dev.ocelle.kiblet.store.sqlite.SqliteStore.Transaction;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Some of the versions of the rules. The approved and the waiting ones have a table each
 * with a copy of what they say. For the others the table proposal says which, and then their texts are read.
 *
 * <p>In every query for a project ?1 is that project, and ?2 the entry after which its proposals are its own.
 */
final class Proposals {

    /** How many waiting versions are in memory at the same time when the owner goes over all. */
    private static final int PART = 20;

    static final String STATE =
            "(SELECT state FROM effect WHERE effect.version = proposal.version ORDER BY effect.seq DESC LIMIT 1)";
    private static final String HAD_A_YES = "EXISTS (SELECT 1 FROM approved_version"
            + " WHERE approved_version.reach = proposal.reach AND approved_version.version = proposal.version)";
    private static final String IS_OWN = "(proposal.asker_project = ?1 AND proposal.seq > ?2)";

    private static final String APPROVED = "approved_version";
    private static final String WAITING = "waiting_version";
    private static final String FOR_ASKER = " WHERE copy.reach IN ('', ?1)";
    static final String OWN = " WHERE copy.asker_project = ?1 AND copy.seq > ?2 AND copy.reach IN ('', ?1)";
    static final String OWN_NEWEST_FIRST = "SELECT version, rule, reach IN ('', ?1) AS applies, " + STATE + " AS state"
            + " FROM proposal WHERE asker_project = ?1 AND seq > ?2 ORDER BY seq DESC";
    static final String CLOSED_LIKE = "SELECT version, " + STATE
            + " AS state FROM proposal INDEXED BY proposal_by_digest"
            + " WHERE asker_project = ?1 AND digest = ?3 AND seq > ?2 AND reach IN ('', ?1)"
            + " AND state IN ('REJECTED', 'OUTDATED') ORDER BY state = 'OUTDATED', rule, number DESC LIMIT 1";
    /**
     * What may be read of the versions named by ?3: those for the project alone, and of those for all projects its own
     * and those that had a yes. Two looks into the index: for {@code reach IN} SQLite goes through all versions of the
     * rule. And not by the primary key, through which a version of others would be found first and left out then.
     */
    private static final String MAY_READ = "SELECT version FROM proposal INDEXED BY %1$s WHERE %2$s = ?3 AND reach = ?1"
            + " UNION ALL SELECT version FROM proposal INDEXED BY %1$s WHERE %2$s = ?3 AND reach = ''"
            + " AND (" + IS_OWN + " OR " + HAD_A_YES + ")";
    static final String OF_RULE = MAY_READ.formatted("proposal_by_rule", "rule");
    static final String OF_VERSION = MAY_READ.formatted("proposal_by_reach", "version");
    /** About every version of the rules in ?3, also about those that the project does not get. */
    static final String FACTS = "SELECT rule, min(reach = ?1) AS only_for_asker, max(number = 1 AND " + IS_OWN
            + ") AS first_by_asker, max(" + HAD_A_YES + ") AS ever_in_force, max(CASE WHEN " + IS_OWN
            + " THEN number END) AS newest_of_asker FROM json_each(?3) CROSS JOIN proposal ON rule = value"
            + " GROUP BY rule";
    /** The versions named in ?1. */
    static final String TEXTS = " WHERE version.id IN (SELECT value FROM json_each(?1))";
    static final String PARTS_OF_TEXTS = " WHERE version IN (SELECT value FROM json_each(?1))";

    /**
     * The one version of the rule ?3 that a search gives: the given one, else the newest own one. Two looks into the
     * index as in {@link #MAY_READ}.
     */
    static final String TO_SHOW = """
            SELECT version, %1$s = 'IN_FORCE' AND (?2 = 0 OR EXISTS (SELECT 1 FROM public_permission
                WHERE public_permission.version = proposal.version)) AS is_given, %2$s AS is_own
            FROM (SELECT * FROM proposal INDEXED BY proposal_by_rule WHERE rule = ?3 AND reach = ?1
                UNION ALL SELECT * FROM proposal INDEXED BY proposal_by_rule WHERE rule = ?3 AND reach = '') AS proposal
            WHERE is_given OR is_own ORDER BY is_given DESC, number DESC LIMIT 1""".formatted(STATE, IS_OWN);

    /**
     * Of each of the rules in ?3 what its {@link Standing} rests on, all of it as {@code Sight} sees it: whether the
     * project gets a version, whether it knows of one that had a yes, and the state of its newest own one. Two looks
     * into the index as in {@link #MAY_READ}.
     */
    static final String STANDING_OF_RULES = """
            WITH seen AS MATERIALIZED (SELECT rule, number, %1$s AS state, %2$s AS is_own,
                    ?2 = 0 OR EXISTS (SELECT 1 FROM public_permission
                        WHERE public_permission.version = proposal.version) AS is_released
                FROM (SELECT proposal.* FROM json_each(?3) CROSS JOIN proposal INDEXED BY proposal_by_rule
                        ON rule = value AND reach = ?1
                    UNION ALL SELECT proposal.* FROM json_each(?3) CROSS JOIN proposal INDEXED BY proposal_by_rule
                        ON rule = value AND reach = '') AS proposal)
            SELECT rule, max(is_released AND state = 'IN_FORCE') AS is_given,
                max(is_released AND state IN ('IN_FORCE', 'REPLACED', 'WITHDRAWN')) AS knows_of_a_yes,
                substr(max(CASE WHEN is_own THEN format('%%010d', number) || state END), 11) AS newest
            FROM seen GROUP BY rule""".formatted(STATE, IS_OWN);

    /** Rows of a table with copies as rows of the table version. CROSS JOIN: SQLite keeps this order. */
    private static final String AS_VERSION = """
            (SELECT version AS id, proposal.rule, proposal.number, copy.seq, text, reason, priority,
                nullif(copy.reach, '') AS reach_project
            FROM %s CROSS JOIN proposal USING (version)%s) AS version""";

    private static final String OF_RULE_FOR_OWNER =
            "SELECT version, " + STATE + " AS state FROM proposal WHERE rule = ?1 ORDER BY number DESC";

    private record Facts(boolean onlyForAsker, boolean firstByAsker, boolean everInForce,
            Optional<Integer> newestOfAsker) {}

    private interface Choice {
        List<StoredVersion> of(Connection on, long ownSince) throws SQLException;
    }

    private Proposals() {}

    // Writing

    /** {@code reach} and {@code asker}: null as in the tables version and history. */
    static void insert(Connection on, String version, String rule, int number, long seq, String asker, String reach,
            Content content) throws SQLException {
        SqliteStore.insert(on, "proposal (version, rule, number, seq, asker_project, reach, digest)",
                version, rule, number, seq, asker, reach == null ? "" : reach, content.digest());
    }

    /** For the versions that were stored before there was this table. Only one of them is in memory at a time. */
    static void fill(Connection on) throws SQLException {
        try (var statement = on.createStatement(); var row = statement.executeQuery("""
                SELECT version.id, version.rule, version.number, version.seq, version.text, version.reach_project,
                    history.asker_project
                FROM version JOIN history ON history.seq = version.seq""")) {
            while (row.next()) {
                var id = row.getString("id");
                var reach = row.getString("reach_project");
                var kinds = read(on, "SELECT value FROM version_kind WHERE version = ?1",
                        kind -> new WorkKind(kind.getString(1)), id);
                var paths = read(on, "SELECT value FROM version_path WHERE version = ?1",
                        path -> path.getString(1), id);
                insert(on, id, row.getString("rule"), row.getInt("number"), row.getLong("seq"),
                        row.getString("asker_project"), reach, new Content(row.getString("text"), "", Priority.P0,
                                reach == null ? new Reach.AllProjects() : new Reach.OneProject(new ProjectId(reach)),
                                Set.copyOf(kinds), Set.copyOf(paths), List.of()));
            }
        }
    }

    // For a project

    static List<VisibleRule> approved(Transaction transaction, ProjectId asker) {
        return visible(transaction, asker, (on, _) -> copies(on, AskedBy.PROJECT, APPROVED, FOR_ASKER, asker.value()));
    }

    static List<VisibleRule> waiting(Transaction transaction, ProjectId asker) {
        return visible(transaction, asker, (on, ownSince) ->
                copies(on, AskedBy.PROJECT, WAITING, OWN, asker.value(), ownSince));
    }

    /** It stops as soon as it has enough, however many the project has. */
    static List<VisibleRule> settled(Transaction transaction, ProjectId asker, int most) {
        return visible(transaction, asker, (on, ownSince) -> {
            try (var statement = on.prepareStatement(OWN_NEWEST_FIRST)) {
                statement.setString(1, asker.value());
                statement.setLong(2, ownSince);
                try (var row = statement.executeQuery()) {
                    var rules = new HashSet<String>();
                    var found = new ArrayList<String>();
                    while (found.size() < most && row.next()) {
                        if (rules.add(row.getString("rule")) && row.getBoolean("applies")
                                && !row.getString("state").equals("WAITING")) {
                            found.add(row.getString("version"));
                        }
                    }
                    return texts(on, AskedBy.PROJECT, found);
                }
            }
        });
    }

    static Optional<VisibleRule> closedLike(Transaction transaction, ProjectId asker, String digest) {
        return one(transaction, asker, CLOSED_LIKE, digest);
    }

    static Optional<VisibleRule> rule(Transaction transaction, ProjectId asker, RuleId rule) {
        return one(transaction, asker, OF_RULE, rule.value().toString());
    }

    static Optional<VisibleRule> version(Transaction transaction, ProjectId asker, VersionId version) {
        return one(transaction, asker, OF_VERSION, version.value().toString());
    }

    static List<VisibleRule> alike(Transaction transaction, ProjectId asker, Question question, RuleId without,
            int most) {
        var order = new ArrayList<RuleId>();
        var found = visible(transaction, asker, (on, ownSince) -> {
            order.addAll(SearchIndex.alike(transaction, asker, ownSince, question, without, most));
            var shown = new ArrayList<VersionId>();
            try (var statement = on.prepareStatement(TO_SHOW)) {
                for (var rule : order) {
                    shown.addAll(read(statement, row -> new VersionId(UUID.fromString(row.getString("version"))),
                            asker.value(), ownSince, rule.value().toString()));
                }
            }
            var known = transaction.read;
            var versions = new ArrayList<>(texts(on, AskedBy.PROJECT, shown.stream()
                    .filter(id -> !known.containsKey(id)).map(id -> id.value().toString()).toList()));
            shown.stream().filter(known::containsKey).map(known::get).forEach(versions::add);
            return versions;
        });
        return found.stream().sorted(Comparator.comparingInt(rule -> order.indexOf(rule.id()))).toList();
    }

    static Map<RuleId, Standing> standings(Connection on, ProjectId asker, long ownSince, String rules)
            throws SQLException {
        return read(on, STANDING_OF_RULES, row -> Map.entry(new RuleId(UUID.fromString(row.getString("rule"))),
                row.getBoolean("is_given") ? Standing.IN_FORCE : Standing.ofProposal(
                        State.valueOf(row.getString("newest")), row.getBoolean("knows_of_a_yes"))),
                asker.value(), ownSince, rules).stream().collect(Collectors.toMap(Map.Entry::getKey,
                        Map.Entry::getValue));
    }

    private static Optional<VisibleRule> one(Transaction transaction, ProjectId asker, String sql, String about) {
        return visible(transaction, asker, (on, ownSince) ->
                texts(on, AskedBy.PROJECT, versions(on, sql, asker.value(), ownSince, about)))
                .stream().findFirst();
    }

    /** The rules in the order in which their versions were stored, the last one first, as {@link #settled} needs it. */
    private static List<VisibleRule> visible(Transaction transaction, ProjectId asker, Choice choice) {
        return transaction.run(on -> {
            var ownSince = SqliteStore.readOwnSince(on, asker);
            var versions = choice.of(on, ownSince);
            versions.forEach(stored -> transaction.read.put(stored.version().id(), stored));
            var rules = SqliteStore.byRule(versions.reversed());
            if (rules.isEmpty()) {
                return List.of();
            }
            var facts = facts(on, asker, ownSince, rules.keySet());
            return rules.entrySet().stream().map(rule -> {
                var about = facts.get(rule.getKey());
                return new VisibleRule(rule.getKey(),
                        rule.getValue().stream().map(stored -> SqliteStore.visible(stored, asker, ownSince)).toList(),
                        about.onlyForAsker(), about.firstByAsker(), about.everInForce(), about.newestOfAsker());
            }).toList();
        });
    }

    private static Map<RuleId, Facts> facts(Connection on, ProjectId asker, long ownSince, Set<RuleId> rules)
            throws SQLException {
        var facts = new HashMap<RuleId, Facts>();
        read(on, FACTS, row -> facts.put(new RuleId(UUID.fromString(row.getString("rule"))),
                        new Facts(row.getBoolean("only_for_asker"), row.getBoolean("first_by_asker"),
                                row.getBoolean("ever_in_force"),
                                Optional.of(row.getInt("newest_of_asker")).filter(number -> number > 0))),
                asker.value(), ownSince, json(rules.stream().map(rule -> rule.value().toString())));
        return facts;
    }

    // For the owner

    static List<Rule> approved(Transaction transaction) {
        return transaction.run(on -> SqliteStore.rules(copies(on, AskedBy.OWNER, APPROVED, "")));
    }

    static Optional<Rule> rule(Transaction transaction, RuleId rule) {
        return transaction.run(on -> rules(on, versions(on, OF_RULE_FOR_OWNER, rule.value().toString())))
                .stream().findFirst();
    }

    static Optional<Rule> now(Transaction transaction, RuleId rule) {
        return transaction.run(on -> {
            var all = read(on, OF_RULE_FOR_OWNER,
                    row -> Map.entry(row.getString("version"), row.getString("state")), rule.value().toString());
            var now = all.stream()
                    .filter(version -> Set.of("WAITING", "IN_FORCE").contains(version.getValue())).toList();
            return rules(on, (now.isEmpty() ? all.stream().limit(1) : now.stream()).map(Map.Entry::getKey).toList());
        }).stream().findFirst();
    }

    static Optional<Rule> version(Transaction transaction, VersionId version) {
        return transaction.run(on -> rules(on, List.of(version.value().toString()))).stream().findFirst();
    }

    static void waiting(Transaction transaction, Consumer<Rule> each) {
        var all = transaction.run(on -> versions(on, "SELECT version FROM waiting_version"));
        for (var from = 0; from < all.size(); from += PART) {
            var part = all.subList(from, Math.min(all.size(), from + PART));
            // Outside of run: what the caller throws is no failure of the database.
            transaction.run(on -> SqliteStore.rules(copies(on, AskedBy.OWNER, WAITING, PARTS_OF_TEXTS,
                    json(part.stream()))))
                    .forEach(each);
        }
    }

    private static List<Rule> rules(Connection on, List<String> versions) throws SQLException {
        return SqliteStore.rules(texts(on, AskedBy.OWNER, versions));
    }

    // For both

    private static List<String> versions(Connection on, String sql, Object... values) throws SQLException {
        return read(on, sql, row -> row.getString("version"), values);
    }

    /**
     * What the rows of one of the tables {@code approved_version} and {@code waiting_version} say, from it alone: in
     * version and its three tables the texts of others stand between them. {@code which} calls the table copy.
     */
    private static List<StoredVersion> copies(Connection on, AskedBy askedBy, String table, String which,
            Object... values) throws SQLException {
        var copy = table + " AS copy";
        return SqliteStore.readVersions(on, askedBy, AS_VERSION.formatted(copy, which), "", new SqliteStore.PartsOf(
                "SELECT version, value FROM " + copy + ", json_each(kinds)" + which,
                "SELECT version, value FROM " + copy + ", json_each(paths)" + which,
                """
                SELECT version, link.value ->> 0 AS kind, link.value ->> 1 AS target_rule,
                    link.value ->> 2 AS target_version, link.value ->> 3 AS text
                FROM\s""" + copy + ", json_each(links) AS link" + which + " ORDER BY version, link.key",
                SEARCH_WORDS.formatted(copy + " CROSS JOIN version_search_word USING (version)" + which),
                Items.OF_VERSIONS.formatted(copy + " CROSS JOIN version_item USING (version)" + Items.OF_LINKS
                        + which)), values);
    }

    private static List<StoredVersion> texts(Connection on, AskedBy askedBy, List<String> versions)
            throws SQLException {
        return versions.isEmpty() ? List.of()
                : SqliteStore.readVersions(on, askedBy, TEXTS, PARTS_OF_TEXTS, json(versions.stream()));
    }

    /** Identifiers have no character that JSON would write in another way. */
    static String json(Stream<String> identifiers) {
        return identifiers.collect(Collectors.joining("\",\"", "[\"", "\"]"));
    }
}
