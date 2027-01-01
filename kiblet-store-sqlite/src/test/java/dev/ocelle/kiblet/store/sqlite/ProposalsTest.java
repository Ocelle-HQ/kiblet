// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.rule;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectView;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Which rows a question about some of the versions reads, and whether the tables for it fit the others. */
class ProposalsTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final Set<String> LONG_TEXTS = Set.of("version", "version_kind", "version_path", "version_link");

    @TempDir
    Path temp;
    private Path database;

    @BeforeEach
    void nameTheDatabase() {
        database = temp.resolve("kiblet.db");
    }

    // The copies

    @Test
    void afterEveryKindOfActTheTablesFitTheOthers() throws Exception {
        try (var store = SqliteStore.open(database)) {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
            HistoryGuardTest.addAll(store, oddTexts());
        }
        assertFits(database);
        try (var foreign = LayoutTest.foreign(database)) {
            for (var table : List.of("proposal", "approved_version", "waiting_version")) {
                assertFalse(LayoutTest.column(foreign, "SELECT version FROM " + table).isEmpty(), table);
            }
        }
    }

    /** With much that a copy could change: a kind, a path and a link of each form, and characters of JSON and SQL. */
    private static List<Act> oddTexts() {
        var text = "\"It's\" {\"a\": [1, null]} C:\\new\\u0041 '';\r\n\tsecond line\u2028 \u00e4\u0436\u65e5"
                + "\uD83D\uDE00 5\u00a0km\u00a0";
        var kinds = Set.of(new WorkKind("tests"), new WorkKind("code"), new WorkKind("docs"));
        var paths = Set.of("src/**", "it's \"odd\"/*.java", "a\\b", "\u00fcber/\u00a0**");
        // More than nine, so that an order by the text of the position is noticed.
        var links = List.<Link>of(new Link.ComesFrom(text), new Link.Replaces(version(1), Optional.of(text)),
                new Link.Replaces(version(3), Optional.empty()), new Link.Contradicts(rule(2)),
                new Link.Contradicts(rule(1)), new Link.ComesFrom("null"), new Link.ComesFrom(""),
                new Link.ComesFrom("[]"), new Link.ComesFrom("z"), new Link.ComesFrom("a"), new Link.ComesFrom("1"),
                new Link.Replaces(version(1), Optional.of("")));
        var acts = new ArrayList<Act>();
        for (var number = 11; number <= 14; number++) {
            var reach = number % 2 == 0 ? new Reach.AllProjects() : new Reach.OneProject(APPLE);
            acts.add(new Act.Proposed(rule(number), version(number), 1,
                    new Content(text, text + "?", Priority.P0, reach, kinds, paths, links), Optional.empty()));
        }
        acts.add(new Act.Approved(version(12), Set.of(), Set.of()));
        acts.add(new Act.Approved(version(11), Set.of(), Set.of()));
        acts.add(new Act.Rejected(version(13)));
        return acts;
    }

    /** Compares every row of the three tables with what the tables of the older layout say. */
    static void assertFits(Path database) throws SQLException {
        try (var foreign = LayoutTest.foreign(database)) {
            assertSame(foreign, "SELECT concat_ws(' ', version, rule, number, seq, quote(asker_project), quote(reach))"
                    + " FROM proposal", """
                    SELECT concat_ws(' ', id, rule, number, version.seq, quote(asker_project),
                        quote(coalesce(reach_project, '')))
                    FROM version JOIN history ON history.seq = version.seq""");
            assertSame(foreign, "SELECT concat_ws(' ', version, quote(asker_project)) FROM waiting_version", """
                    SELECT concat_ws(' ', id, quote(asker_project))
                    FROM version JOIN history ON history.seq = version.seq
                    WHERE 'WAITING' = (SELECT state FROM effect WHERE version = id ORDER BY seq DESC LIMIT 1)""");
            assertCopied(foreign, "approved_version", "SELECT version FROM answer WHERE is_yes = 1");
            assertCopied(foreign, "waiting_version", """
                    SELECT id FROM version
                    WHERE 'WAITING' = (SELECT state FROM effect WHERE version = id ORDER BY seq DESC LIMIT 1)""");
        }
        var digests = new TreeSet<String>();
        try (var store = SqliteStore.open(database)) {
            store.ask(ALICE, OwnerView::rules).forEach(rule -> rule.versions().forEach(version ->
                    digests.add(version.id().value() + " " + version.content().digest())));
        }
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(List.copyOf(digests),
                    LayoutTest.column(foreign, "SELECT version || ' ' || digest FROM proposal ORDER BY 1"));
        }
    }

    /** {@code which}: the versions that the table has to hold. */
    private static void assertCopied(Connection foreign, String table, String which) throws SQLException {
        assertSame(foreign, "SELECT concat_ws(' ', version, seq, quote(reach), priority, quote(text), quote(reason))"
                + " FROM " + table, """
                SELECT concat_ws(' ', id, seq, quote(coalesce(reach_project, '')), priority, quote(text),
                    quote(reason))
                FROM version WHERE id IN (""" + which + ")");
        for (var part : List.of("kind", "path")) {
            assertSame(foreign, "SELECT concat_ws(' ', version, quote(value)) FROM " + table + ", json_each(" + part
                    + "s)", "SELECT concat_ws(' ', version, quote(value)) FROM version_" + part
                    + " WHERE version IN (" + which + ")");
        }
        assertSame(foreign, """
                SELECT concat_ws(' ', version, key + 1, quote(value ->> 0), quote(value ->> 1), quote(value ->> 2),
                    quote(value ->> 3))
                FROM\s""" + table + ", json_each(links)", """
                SELECT concat_ws(' ', version, position, quote(kind), quote(target_rule), quote(target_version),
                    quote(text))
                FROM version_link WHERE version IN (""" + which + ")");
    }

    private static void assertSame(Connection foreign, String copy, String original) throws SQLException {
        var expected = LayoutTest.column(foreign, original + " ORDER BY 1");
        assertEquals(expected, LayoutTest.column(foreign, copy + " ORDER BY 1"), copy);
    }

    // What is read

    /** Beside the texts of others a look for one row takes longer, and no step more shows it. */
    @Test
    void whatIsApprovedOrWaitsIsReadWithoutTheTablesWithTheTextsOfOthers() throws Exception {
        var statements = new Statements();
        try (var store = filled(statements)) {
            assertFalse(store.ask(APPLE, ProjectView::approved).isEmpty());
            assertOnlyTheCopyIsRead("approved_version", statements);
            assertFalse(store.ask(ALICE, OwnerView::approved).isEmpty());
            assertOnlyTheCopyIsRead("approved_version", statements);
            assertFalse(store.ask(APPLE, ProjectView::waiting).isEmpty());
            assertOnlyTheCopyIsRead("waiting_version", statements);
            assertFalse(store.ask(ALICE, view -> {
                var found = new ArrayList<Rule>();
                view.waiting(found::add);
                return found;
            }).isEmpty());
            assertOnlyTheCopyIsRead("waiting_version", statements);
            store.ask(APPLE, view -> view.version(version(1)));
            assertTrue(tablesOf(statements.seen()).containsAll(LONG_TEXTS), "the tables are not seen");
        }
    }

    private void assertOnlyTheCopyIsRead(String copy, Statements statements) throws SQLException {
        var tables = tablesOf(statements.seen());
        assertTrue(tables.contains(copy), tables::toString);
        tables.retainAll(LONG_TEXTS);
        assertEquals(Set.of(), tables, copy);
        statements.restart();
    }

    /** The tables and those of the indexes that SQLite opens for these statements. */
    private Set<String> tablesOf(List<String> statements) throws SQLException {
        var tables = new TreeSet<String>();
        try (var foreign = LayoutTest.foreign(database); var explain = foreign.createStatement()) {
            for (var sql : statements) {
                if (sql.stripLeading().startsWith("SELECT")) {
                    var pages = new ArrayList<Integer>();
                    try (var row = explain.executeQuery("EXPLAIN " + sql)) {
                        while (row.next()) {
                            if (row.getString("opcode").equals("OpenRead")) {
                                pages.add(row.getInt("p2"));
                            }
                        }
                    }
                    for (var page : pages) {
                        tables.addAll(LayoutTest.column(foreign,
                                "SELECT tbl_name FROM sqlite_schema WHERE rootpage = " + page));
                    }
                }
            }
        }
        return tables;
    }

    @Test
    void eachQueryUsesItsIndex() throws Exception {
        SqliteStore.open(database).close();
        for (var query : Map.of(
                "SELECT version FROM waiting_version AS copy" + Proposals.OWN, List.of(
                        "SEARCH copy USING INDEX waiting_version_by_project (asker_project=? AND rowid>?)"),
                "SELECT version FROM waiting_version AS copy" + Proposals.PARTS_OF_TEXTS, List.of(
                        "SEARCH copy USING COVERING INDEX sqlite_autoindex_waiting_version_1 (version=?)"),
                Proposals.OWN_NEWEST_FIRST, List.of(
                        "SEARCH proposal USING INDEX proposal_in_order (asker_project=? AND seq>?)"),
                Proposals.CLOSED_LIKE, List.of(
                        "SEARCH proposal USING INDEX proposal_by_digest (asker_project=? AND digest=?)"),
                Proposals.OF_RULE, List.of(
                        "COMPOUND QUERY", "LEFT-MOST SUBQUERY",
                        "SEARCH proposal USING COVERING INDEX proposal_by_rule (rule=? AND reach=?)",
                        "UNION ALL",
                        "SEARCH proposal USING INDEX proposal_by_rule (rule=? AND reach=?)"),
                Proposals.OF_VERSION, List.of(
                        "COMPOUND QUERY", "LEFT-MOST SUBQUERY",
                        "SEARCH proposal USING COVERING INDEX proposal_by_reach (reach=? AND version=?)",
                        "UNION ALL",
                        "SEARCH proposal USING INDEX proposal_by_reach (reach=? AND version=?)"),
                Proposals.FACTS, List.of(
                        "SCAN json_each VIRTUAL TABLE INDEX 1:",
                        "SEARCH proposal USING INDEX proposal_by_rule (rule=?)"),
                Proposals.STANDING_OF_RULES, List.of(
                        "MATERIALIZE seen", "COMPOUND QUERY", "LEFT-MOST SUBQUERY",
                        "SCAN json_each VIRTUAL TABLE INDEX 1:",
                        "SEARCH proposal USING INDEX proposal_by_rule (rule=? AND reach=?)",
                        "CORRELATED SCALAR SUBQUERY 1", "SEARCH effect USING PRIMARY KEY (version=?)",
                        "CORRELATED SCALAR SUBQUERY 2", "SEARCH public_permission USING PRIMARY KEY (version=?)",
                        "UNION ALL",
                        "SCAN json_each VIRTUAL TABLE INDEX 1:",
                        "SEARCH proposal USING INDEX proposal_by_rule (rule=? AND reach=?)"),
                SearchIndex.STATES, List.of(
                        "SCAN json_each VIRTUAL TABLE INDEX 1:",
                        "SEARCH proposal USING COVERING INDEX proposal_by_rule (rule=?)")).entrySet()) {
            assertEquals(query.getValue(), plan(query.getKey()).subList(0, query.getValue().size()), query.getKey());
        }
    }

    /** issue 18: what others have proposed is not even passed. */
    @Test
    void noQuestionOfAProjectGoesThroughAWholeTable() throws Exception {
        var statements = new Statements();
        try (var store = filled(statements)) {
            for (var question : List.<Function<ProjectView, Object>>of(ProjectView::approved, ProjectView::waiting,
                    view -> view.settled(5), view -> view.closedLike("digest"), view -> view.rule(rule(1)),
                    view -> view.version(version(1)))) {
                statements.restart();
                store.ask(APPLE, question);
                assertNoWholeTable(statements.seen());
            }
        }
    }

    @Test
    void noQuestionOfTheOwnerAboutOneRuleGoesThroughAWholeTable() throws Exception {
        var statements = new Statements();
        try (var store = filled(statements)) {
            for (var question : List.<Consumer<OwnerView>>of(view -> view.rule(rule(1)), view -> view.now(rule(1)),
                    view -> view.version(version(1)))) {
                statements.restart();
                store.ask(ALICE, view -> {
                    question.accept(view);
                    return null;
                });
                assertNoWholeTable(statements.seen());
            }
        }
    }

    private void assertNoWholeTable(List<String> statements) throws SQLException {
        assertTrue(statements.size() > 2, statements::toString);
        for (var sql : statements) {
            if (sql.stripLeading().startsWith("SELECT")) {
                assertEquals(List.of(), plan(sql).stream()
                        .filter(line -> line.startsWith("SCAN") && !line.contains(" VIRTUAL TABLE ")).toList(), sql);
            }
        }
    }

    private List<String> plan(String sql) throws SQLException {
        try (var foreign = LayoutTest.foreign(database); var explain = foreign.createStatement();
                var row = explain.executeQuery("EXPLAIN QUERY PLAN " + sql)) {
            var plan = new ArrayList<String>();
            while (row.next()) {
                plan.add(row.getString("detail"));
            }
            return plan;
        }
    }

    /** The waiting versions come in more than one part. */
    @Test
    void theOwnerGetsEveryWaitingVersionOnce() {
        try (var store = SqliteStore.open(database)) {
            var acts = new ArrayList<Act>();
            for (var number = 1; number <= 45; number++) {
                acts.add(HistoryGuardTest.proposed(number, number, 1));
            }
            HistoryGuardTest.addAll(store, acts);
            var found = new ArrayList<Integer>();
            store.ask(ALICE, view -> {
                view.waiting(rule -> found.add((int) rule.id().value().getLeastSignificantBits()));
                return null;
            });
            assertEquals(IntStream.rangeClosed(1, 45).boxed().toList(), found.stream().sorted().toList());
        }
    }

    private SqliteStore filled(Statements statements) {
        var store = CrashChild.open(database, statements);
        HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
        store.change(APPLE, changes -> {
            changes.propose(Instant.EPOCH, ALICE.person(), HistoryGuardTest.proposed(9, 9, 1));
            return null;
        });
        statements.restart();
        return store;
    }
}
