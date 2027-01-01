// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LayoutTest {

    /** Made-up layouts in the test resources. They get the numbers after the last real one. */
    static final String NOTES = "notes";
    static final String MARKS = "marks";
    private static final String BROKEN = "broken";

    /** The number of the last real layout. */
    static final int LAST = realFiles().size();

    @TempDir
    Path temp;

    /** The real layout, followed by these made-up ones. */
    static Layout layoutWith(String... madeUp) {
        var files = new ArrayList<>(realFiles());
        for (var name : madeUp) {
            files.add(String.format(Locale.ROOT, "%04d-%s.sql", files.size() + 1, name));
        }
        return new Layout(files, file -> Integer.parseInt(file.substring(0, 4)) <= LAST
                ? resource("layout/" + file) : resource("/layouts/" + file.substring(5)));
    }

    /** The layout before there were sources. */
    static Layout withoutSources() {
        return new Layout(realFiles().subList(0, 1), file -> resource("layout/" + file));
    }

    /** The layout before there were requests for an exception and drift reports. */
    static Layout withoutExceptions() {
        return new Layout(realFiles().subList(0, 2), file -> resource("layout/" + file));
    }

    /** The layout before the tables about proposals. */
    static Layout withoutProposals() {
        return new Layout(realFiles().subList(0, 3), file -> resource("layout/" + file));
    }

    /** The layout before the index of the words. */
    static Layout withoutSearch() {
        return new Layout(realFiles().subList(0, 4), file -> resource("layout/" + file));
    }

    /** The layout before the tables about what rules are made from. */
    static Layout withoutOrigin() {
        return new Layout(realFiles().subList(0, 5), file -> resource("layout/" + file));
    }

    /**
     * Makes a database of an older layout with these changes in it. The store of today cannot write into one, so it
     * writes into a database of its own, and the rows of the tables that the older layout has are copied, except where
     * a trigger has already made them from the others.
     */
    static void fillOlder(Path database, Layout older, Consumer<SqliteStore> changes) throws IOException, SQLException {
        var today = database.resolveSibling(database.getFileName() + "-today");
        try (var store = SqliteStore.open(today)) {
            changes.accept(store);
        }
        open(database, older);
        try (var foreign = foreign(database)) {
            execute(foreign, "ATTACH '" + today + "' AS today");
            for (var table : column(foreign, "SELECT name FROM main.sqlite_schema WHERE type = 'table'")) {
                if (column(foreign, "SELECT 1 FROM main." + table + " LIMIT 1").isEmpty()) {
                    execute(foreign, "INSERT INTO main." + table + " SELECT * FROM today." + table);
                }
            }
        }
    }

    private static List<String> realFiles() {
        return resource("layout/files.txt").lines().toList();
    }

    private static String resource(String name) {
        try (var in = LayoutTest.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static void open(Path database, Layout layout) throws IOException, SQLException {
        Database.open(database, new Files(), layout, UnaryOperator.identity()).close();
    }

    /** Everything that makes up the layout: number, mark, and the text of every table, index and trigger. */
    static List<String> layoutOf(Path database) throws SQLException {
        try (var foreign = foreign(database)) {
            var found = new ArrayList<String>();
            found.addAll(column(foreign, "PRAGMA user_version"));
            found.addAll(column(foreign, "PRAGMA application_id"));
            found.addAll(column(foreign, """
                    SELECT type || ' ' || name || ' ' || coalesce(sql, '') FROM sqlite_schema ORDER BY name"""));
            return found;
        }
    }

    /** A connection of another program, with the defaults of SQLite. */
    static Connection foreign(Path database) throws SQLException {
        return DriverManager.getConnection("jdbc:sqlite:" + database);
    }

    static List<String> column(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            var values = new ArrayList<String>();
            while (rows.next()) {
                values.add(rows.getString(1));
            }
            return values;
        }
    }

    static void execute(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    /** Fails for a double number or a gap in the folder of layout files. */
    @ParameterizedTest
    @ValueSource(strings = {Layout.RULES, Layout.ACCESS})
    void theShippedFilesAreNumberedWithoutAGap(String folder) throws IOException {
        assertTrue(Layout.shipped(folder).newest() >= 1);
    }

    @Test
    void aDoubleNumberAGapOrAnotherNameIsRefused() {
        for (var files : List.of(
                List.of("0001-a.sql", "0001-b.sql"),
                List.of("0001-a.sql", "0003-c.sql"),
                List.of("0002-b.sql"),
                List.of("0001-a.sql", "0002.sql"),
                List.of("0001-a.sql", "notes.txt"))) {
            assertThrows(IllegalArgumentException.class, () -> new Layout(files, file -> ""), files::toString);
        }
    }

    /** Some languages write other digits. */
    @Test
    void theLanguageOfTheSystemDoesNotMatter() {
        var before = Locale.getDefault();
        try {
            for (var language : List.of("ar-EG", "fa-IR", "mr-IN", "bn-BD")) {
                Locale.setDefault(Locale.forLanguageTag(language));
                assertEquals(1, new Layout(List.of("0001-a.sql"), file -> "").newest());
            }
        } finally {
            Locale.setDefault(before);
        }
    }

    /** A lost priority would come back as P0, so the database refuses it. */
    @Test
    void aVersionWithoutPriorityIsRefused() throws Exception {
        var database = temp.resolve("kiblet.db");
        open(database, layoutWith());

        try (var foreign = foreign(database)) {
            var refused = assertThrows(SQLException.class, () -> execute(foreign, """
                    INSERT INTO version (id, rule, number, seq, text, reason) VALUES ('v', 'r', 1, 1, 't', 'r')"""));
            assertTrue(refused.getMessage().contains("NOT NULL constraint failed: version.priority"),
                    refused.getMessage());
        }
    }

    @Test
    void anOlderDatabaseIsUpgradedToTheSameLayoutAsANewOneAndKeepsItsContent() throws Exception {
        var older = temp.resolve("older.db");
        var fresh = temp.resolve("fresh.db");
        open(older, layoutWith());
        try (var foreign = foreign(older)) {
            execute(foreign, "INSERT INTO history (seq, at, who, who_kind, act)"
                    + " VALUES (1, 5, 'Alice', 'PERSON', 'project-made')");
        }

        open(older, layoutWith(NOTES, MARKS));
        open(fresh, layoutWith(NOTES, MARKS));

        assertEquals(String.valueOf(LAST + 2), layoutOf(older).getFirst());
        assertEquals(layoutOf(fresh), layoutOf(older));
        try (var foreign = foreign(older)) {
            assertEquals(List.of("Alice"), column(foreign, "SELECT who FROM history"));
            assertEquals(List.of("first"), column(foreign, "SELECT note FROM made_up_mark"));
        }
    }

    @Test
    void aLayoutFileThatFailsLeavesTheLayoutBeforeIt() throws Exception {
        var database = temp.resolve("kiblet.db");
        open(database, layoutWith());
        var before = layoutOf(database);

        var refused = assertThrows(DatabaseRefused.class, () -> open(database, layoutWith(BROKEN)));

        assertTrue(refused.getMessage().contains("no_such_table"), refused.getMessage());
        assertEquals(before, layoutOf(database));
        open(database, layoutWith(NOTES));
        assertEquals(String.valueOf(LAST + 1), layoutOf(database).getFirst());
    }

    /** A kill inside the commit: the new pages are in the file, the journal still holds the old ones. */
    @Test
    void aHeaderWithTheNewNumberBesideTheJournalOfTheOldStateIsUpgraded() throws Exception {
        var database = temp.resolve("kiblet.db");
        var journal = temp.resolve("kiblet.db-journal");
        open(database, layoutWith());
        byte[] ofTheOldState;
        try (var foreign = foreign(database)) {
            execute(foreign, "BEGIN IMMEDIATE");
            execute(foreign, resource("/layouts/notes.sql") + "PRAGMA user_version = " + (LAST + 1));
            // Makes SQLite write pages early, so that the journal is complete and synced.
            execute(foreign, "PRAGMA cache_size = 1");
            execute(foreign, """
                    WITH RECURSIVE n (i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 50)
                    INSERT INTO made_up_note SELECT i, hex(zeroblob(2000)) FROM n""");
            ofTheOldState = java.nio.file.Files.readAllBytes(journal);
            execute(foreign, "COMMIT");
        }
        java.nio.file.Files.write(journal, ofTheOldState);
        assertEquals(LAST + 1, ByteBuffer.wrap(java.nio.file.Files.readAllBytes(database)).getInt(60));

        open(database, layoutWith(NOTES));

        assertEquals(String.valueOf(LAST + 1), layoutOf(database).getFirst());
        try (var foreign = foreign(database)) {
            assertEquals(List.of("first"), column(foreign, "SELECT id FROM made_up_note"),
                    "the journal was not rolled back, so this test shows nothing");
            assertEquals(List.of("ok"), column(foreign, "PRAGMA integrity_check"));
        }
    }
}
