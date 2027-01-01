// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.RuleId;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.store.Act;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Another program with SQLite's defaults cannot change, delete or replace a row of any table. One table is no history:
 * a row of waiting_version goes when its version no longer waits, and not before.
 */
class HistoryGuardTest {

    static final Owner ALICE = new Owner(new Identity("Alice", Identity.Kind.PERSON));

    /** Every other column seq refers to history. */
    private static final Set<String> NUMBER_THEMSELVES = Set.of("history", "source", "source_state", "record_entry",
            "exception_request", "drift_report", "item");

    /**
     * Every kind of act. Together with {@link SourceRecordsTest#CHANGES}, {@link ExceptionRecordsTest#CHANGES} and
     * {@link ItemsTest#MADE_FROM_A_RECORD} they fill every table, so a new table needs its act or change there.
     */
    static final List<Act> ACTS = List.of(
            new Act.ProjectMade(project("Apple")),
            new Act.ProjectChanged(project("Green apple")),
            proposed(1, 1, 1),
            new Act.Approved(version(1), Set.of(), Set.of()),
            new Act.AllowedInPublic(version(1)),
            proposed(1, 2, 2, new Link.ComesFrom("a meeting"), new Link.Contradicts(rule(1)),
                    new Link.Replaces(version(1), Optional.of("the end"))),
            new Act.Rejected(version(2)),
            proposed(2, 3, 1, new Link.Replaces(version(1), Optional.empty())),
            proposed(1, 4, 3),
            new Act.Approved(version(3), Set.of(version(1)), Set.of(version(4))),
            proposed(2, 5, 2),
            new Act.Withdrawn(version(3), Optional.of(version(5))),
            // It stays waiting, so that waiting_version has a row.
            proposed(3, 6, 1));

    /** With an act that has what no older layout can hold. */
    static final List<Act> ACTS_OF_TODAY = Stream.concat(ACTS.stream(), Stream.of(new Act.Proposed(rule(4),
            version(7), 1, content(), Optional.empty(), List.of("kaas", "cheese")))).toList();

    /** The index of the words and what FTS5 keeps it in. It is a copy that can be made again, not history. */
    private static final List<String> INDEX =
            List.of("search", "search_config", "search_data", "search_docsize", "search_idx");

    @TempDir
    Path temp;

    static RuleId rule(int number) {
        return new RuleId(new UUID(1, number));
    }

    static VersionId version(int number) {
        return new VersionId(new UUID(2, number));
    }

    static Act.Proposed proposed(int rule, int version, int number, Link... links) {
        return new Act.Proposed(rule(rule), version(version), number, content(links), Optional.empty());
    }

    private static Content content(Link... links) {
        return new Content("text", "because", Priority.P2, new Reach.AllProjects(), Set.of(new WorkKind("java")),
                Set.of("src/*.java"), List.of(links));
    }

    private static Project project(String name) {
        return new Project(new ProjectId("apple"), name, true, Set.of(new WorkKind("java")));
    }

    static void addAll(SqliteStore store, List<Act> acts) {
        store.change(ALICE, changes -> {
            acts.forEach(act -> changes.add(Instant.EPOCH, act));
            return null;
        });
    }

    @Test
    void noRowOfAnyTableCanBeChangedDeletedOrReplaced() throws Exception {
        assertEquals(Set.of(Act.class.getPermittedSubclasses()),
                ACTS.stream().map(Act::getClass).collect(Collectors.toSet()), "a kind of act is missing");
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            addAll(store, ACTS_OF_TODAY);
            SourceRecordsTest.CHANGES.forEach(change -> change.accept(store));
            ExceptionRecordsTest.CHANGES.forEach(change -> change.accept(store));
            addAll(store, List.of(ItemsTest.MADE_FROM_A_RECORD));
        }

        try (var foreign = LayoutTest.foreign(database)) {
            var tables = tablesOfHistory(foreign);
            assertFalse(tables.isEmpty());
            var before = contents(foreign, tables);
            for (var table : tables) {
                assertGuarded(foreign, table);
            }
            assertEquals(before, contents(foreign, tables));
        }
    }

    /** All tables but those of the index, which must be what they are named here for. */
    private static List<String> tablesOfHistory(Connection foreign) throws SQLException {
        var tables = new ArrayList<>(strings(foreign, "SELECT name FROM sqlite_schema WHERE type = 'table'"));
        assertEquals(List.of("search virtual", "search_config shadow", "search_data shadow", "search_docsize shadow",
                "search_idx shadow"), strings(foreign, "SELECT name || ' ' || type FROM pragma_table_list"
                + " WHERE schema = 'main' AND name IN ('" + String.join("', '", INDEX) + "') ORDER BY name"),
                "a table under a name of the index is not of the index");
        tables.removeAll(INDEX);
        return tables;
    }

    /** issue 28, criterion 10: the exception is for the index, not for its names. */
    @Test
    void aNormalTableUnderANameOfTheIndexIsNoticed() throws Exception {
        for (var name : INDEX) {
            var database = temp.resolve(name + ".db");
            SqliteStore.open(database).close();
            try (var foreign = LayoutTest.foreign(database)) {
                LayoutTest.execute(foreign, "DROP TABLE search");
                LayoutTest.execute(foreign, "CREATE TABLE " + name + " (word TEXT)");
                var failure = assertThrows(AssertionError.class, () -> tablesOfHistory(foreign));
                assertTrue(failure.getMessage().contains("is not of the index"), failure::getMessage);
            }
        }
        var database = temp.resolve("another.db");
        SqliteStore.open(database).close();
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "CREATE TABLE search_other (word TEXT)");
            assertTrue(tablesOfHistory(foreign).contains("search_other"), "a name that only looks like the index");
        }
    }

    @Test
    void aRowOfWaitingVersionGoesWithTheActThatEndsTheWaitingAndInNoOtherWay() throws Exception {
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            addAll(store, List.of(proposed(1, 1, 1), proposed(2, 2, 1), proposed(3, 3, 1), proposed(4, 4, 1)));
        }
        try (var foreign = LayoutTest.foreign(database)) {
            var before = rows(foreign, "SELECT * FROM waiting_version");
            assertEquals(4, before.size());
            var one = "'" + version(1).value() + "'";
            assertRefused(foreign, "DELETE FROM waiting_version WHERE version = " + one, "this version still waits");
            assertRefused(foreign, "UPDATE waiting_version SET asker_project = 'banana' WHERE version = " + one,
                    "a row is never changed");
            for (var insert : List.of("INSERT", "INSERT OR REPLACE", "INSERT OR IGNORE")) {
                for (var same : List.of("5, " + one, "1, 'another'")) {
                    assertRefused(foreign, insert + " INTO waiting_version (seq, version, asker_project, reach,"
                            + " priority, kinds, paths, links, reason, text) VALUES (" + same
                            + ", 'banana', '', 'P0', '[]', '[]', '[]', '', '')", "a row is never replaced");
                }
            }
            assertEquals(before, rows(foreign, "SELECT * FROM waiting_version"));
        }
        try (var store = SqliteStore.open(database)) {
            addAll(store, List.of(new Act.Rejected(version(1)),
                    new Act.Approved(version(2), Set.of(), Set.of(version(3)))));
        }
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(List.of(version(4).value().toString()),
                    strings(foreign, "SELECT version FROM waiting_version"));
        }
    }

    private static void assertGuarded(Connection foreign, String table) throws SQLException {
        var columns = strings(foreign, "SELECT name FROM pragma_table_info('" + table + "')");
        var rows = rows(foreign, "SELECT * FROM " + table);
        assertFalse(rows.isEmpty(),
                table + " has no row, so its triggers are not tested: add an act or a change that fills it");

        assertEquals(List.of("1"), strings(foreign, "SELECT strict FROM pragma_table_list('" + table + "')"),
                table + " is not STRICT");
        var hasRowNumber = strings(foreign, "SELECT wr FROM pragma_table_list('" + table + "')").equals(List.of("0"));
        if (hasRowNumber) {
            assertEquals(List.of("seq INTEGER"),
                    strings(foreign, "SELECT name || ' ' || type FROM pragma_table_info('" + table + "') WHERE pk > 0"),
                    table + " has a hidden row number, which is a way past the guard");
        }

        var references = strings(foreign, "SELECT \"from\" || ' ' || \"table\" || ' ' || \"to\""
                + " FROM pragma_foreign_key_list('" + table + "')");
        if (columns.contains("seq") && !NUMBER_THEMSELVES.contains(table)) {
            assertTrue(references.contains("seq history seq"), table + ".seq does not refer to history");
        }
        if (columns.contains("source")) {
            assertTrue(references.contains("source source seq"), table + ".source does not refer to source");
        }
        if (columns.contains("entry")) {
            assertTrue(references.contains("entry record_entry id"), table + ".entry does not refer to record_entry");
        }
        if (columns.contains("version")) {
            assertTrue(references.contains("version version id"), table + ".version does not refer to version");
        }
        if (table.equals("item")) {
            assertTrue(references.contains("place source seq"), table + ".place does not refer to source");
        }
        if (columns.contains("item")) {
            assertTrue(references.contains("item item seq"), table + ".item does not refer to item");
        }
        if (columns.contains("exception")) {
            assertTrue(references.contains("exception exception_request id"),
                    table + ".exception does not refer to exception_request");
        }
        if (columns.contains("target_version")) {
            assertTrue(references.contains("target_version version id"),
                    table + ".target_version does not refer to version");
        }

        for (var column : columns) {
            assertRefused(foreign, "UPDATE " + table + " SET " + column + " = " + column,
                    table + ": a row is never changed");
        }
        var kept = table.equals("waiting_version") ? "waiting_version: this version still waits"
                : table + ": a row is never deleted";
        assertRefused(foreign, "DELETE FROM " + table, kept);
        for (var key : uniqueKeys(foreign, table, hasRowNumber)) {
            assertReplaceRefused(foreign, table, columns, columns, key, rows.getFirst(),
                    table + ": a row is never replaced");
        }

        // Through the hidden name of the row number.
        var one = " WHERE _rowid_ = (SELECT min(_rowid_) FROM " + table + ")";
        assertRefused(foreign, "UPDATE " + table + " SET " + columns.getLast() + " = NULL" + one,
                hasRowNumber ? table + ": a row is never changed" : "no such column: _rowid_");
        assertRefused(foreign, "DELETE FROM " + table + one, hasRowNumber ? kept : "no such column: _rowid_");
        var hidden = new ArrayList<>(columns);
        hidden.set(hasRowNumber ? columns.indexOf("seq") : 0, "_rowid_");
        assertReplaceRefused(foreign, table, columns, hidden, List.of(hasRowNumber ? "seq" : columns.getFirst()),
                rows.getFirst(), hasRowNumber ? table + ": a row is never replaced" : "has no column named _rowid_");
    }

    private static List<List<String>> uniqueKeys(Connection foreign, String table, boolean hasRowNumber)
            throws SQLException {
        var keys = new ArrayList<List<String>>();
        if (hasRowNumber) {
            // SQLite does not list this key as an index.
            keys.add(List.of("seq"));
        }
        for (var index : strings(foreign, "SELECT name FROM pragma_index_list('" + table + "') WHERE \"unique\" = 1")) {
            keys.add(strings(foreign, "SELECT name FROM pragma_index_info('" + index + "')"));
        }
        assertFalse(keys.isEmpty(), table);
        return keys;
    }

    /** A row that has only this key in common with an existing one. */
    private static void assertReplaceRefused(Connection foreign, String table, List<String> columns,
            List<String> writtenAs, List<String> key, List<Object> row, String message) throws SQLException {
        var marks = String.join(", ", columns.stream().map(column -> "?").toList());
        var sql = "INSERT OR REPLACE INTO " + table + " (" + String.join(", ", writtenAs) + ") VALUES (" + marks + ")";
        var refused = assertThrows(SQLException.class, () -> {
            try (var statement = foreign.prepareStatement(sql)) {
                for (var i = 0; i < columns.size(); i++) {
                    statement.setObject(i + 1, key.contains(columns.get(i)) ? row.get(i) : another(row.get(i)));
                }
                statement.executeUpdate();
            }
        }, () -> sql + " through " + key);
        assertTrue(refused.getMessage().contains(message), () -> sql + ": " + refused.getMessage());
    }

    private static Object another(Object value) {
        return switch (value) {
            case null -> null;
            case Number number -> number.longValue() + 1000;
            default -> value + "x";
        };
    }

    private static void assertRefused(Connection foreign, String sql, String message) {
        var refused = assertThrows(SQLException.class, () -> LayoutTest.execute(foreign, sql), sql);
        assertTrue(refused.getMessage().contains(message), () -> sql + ": " + refused.getMessage());
    }

    private static List<List<List<Object>>> contents(Connection foreign, List<String> tables) throws SQLException {
        var contents = new ArrayList<List<List<Object>>>();
        for (var table : tables) {
            contents.add(rows(foreign, "SELECT * FROM " + table));
        }
        return contents;
    }

    private static List<String> strings(Connection foreign, String sql) throws SQLException {
        return LayoutTest.column(foreign, sql);
    }

    private static List<List<Object>> rows(Connection foreign, String sql) throws SQLException {
        try (var statement = foreign.createStatement(); var found = statement.executeQuery(sql)) {
            var rows = new ArrayList<List<Object>>();
            while (found.next()) {
                var row = new ArrayList<Object>();
                for (var i = 1; i <= found.getMetaData().getColumnCount(); i++) {
                    row.add(found.getObject(i));
                }
                rows.add(row);
            }
            return rows;
        }
    }
}
