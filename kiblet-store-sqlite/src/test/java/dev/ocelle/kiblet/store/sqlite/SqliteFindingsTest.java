// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/** What SQLite does by itself, and why the adapter does more. If one of these fails, a reason is gone. */
class SqliteFindingsTest {

    @TempDir
    Path temp;

    @Test
    void foreignKeysAreOffByDefault() throws Exception {
        try (var connection = LayoutTest.foreign(temp.resolve("any.db"))) {
            assertEquals(List.of("0"), LayoutTest.column(connection, "PRAGMA foreign_keys"));
            LayoutTest.execute(connection, "CREATE TABLE a (id INTEGER PRIMARY KEY)");
            LayoutTest.execute(connection, "CREATE TABLE b (a INTEGER REFERENCES a (id))");
            LayoutTest.execute(connection, "INSERT INTO b VALUES (77)");
            assertEquals(List.of("77"), LayoutTest.column(connection, "SELECT a FROM b"));
        }
    }

    @Test
    void aTransactionThatReadsFirstAndWritesLaterFailsIfAnotherWroteBetween() throws Exception {
        var file = temp.resolve("any.db");
        try (var first = LayoutTest.foreign(file); var second = LayoutTest.foreign(file)) {
            LayoutTest.execute(first, "PRAGMA journal_mode = wal");
            LayoutTest.execute(first, "CREATE TABLE t (x)");

            LayoutTest.execute(first, "BEGIN");
            LayoutTest.column(first, "SELECT x FROM t");
            LayoutTest.execute(second, "INSERT INTO t VALUES (2)");
            var refused = assertThrows(SQLiteException.class,
                    () -> LayoutTest.execute(first, "INSERT INTO t VALUES (1)"));
            assertEquals(SQLiteErrorCode.SQLITE_BUSY_SNAPSHOT, refused.getResultCode());
            LayoutTest.execute(first, "ROLLBACK");

            LayoutTest.execute(first, "BEGIN IMMEDIATE");
            LayoutTest.column(first, "SELECT x FROM t");
            LayoutTest.execute(first, "INSERT INTO t VALUES (1)");
            LayoutTest.execute(first, "COMMIT");
            assertEquals(List.of("2", "1"), LayoutTest.column(second, "SELECT x FROM t ORDER BY rowid"));
        }
    }

    @Test
    void insertOrReplaceGetsPastTriggersForUpdateAndDelete() throws Exception {
        try (var connection = LayoutTest.foreign(temp.resolve("any.db"))) {
            LayoutTest.execute(connection, """
                    CREATE TABLE t (id INTEGER PRIMARY KEY, x TEXT);
                    CREATE TRIGGER t_no_update BEFORE UPDATE ON t BEGIN SELECT RAISE(ABORT, 'no update'); END;
                    CREATE TRIGGER t_no_delete BEFORE DELETE ON t BEGIN SELECT RAISE(ABORT, 'no delete'); END;
                    INSERT INTO t VALUES (1, 'old');""");
            assertThrows(SQLException.class, () -> LayoutTest.execute(connection, "UPDATE t SET x = 'new'"));

            LayoutTest.execute(connection, "INSERT OR REPLACE INTO t VALUES (1, 'new')");

            assertEquals(List.of("new"), LayoutTest.column(connection, "SELECT x FROM t"));
        }
    }
}
