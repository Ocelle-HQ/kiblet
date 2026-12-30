// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipException;

/** Restores a backup where there is no database. */
public final class Restore {

    private Restore() {}

    /**
     * Unpacks and checks the backup, and gives it the name {@code database} only then. When this returns, the
     * database is complete and on disk. Until then no server and no other restore can use that name. A backup with
     * an older layout stays as it is; the next start upgrades it.
     *
     * @return the time of the last change, or nothing if there is none: the latest time of the last entry of the
     *     history, the last state of a source, the last entry about a record, the last request for an exception and
     *     the last drift report, each in the order added, and of the marks, the answers to requests and the withdrawals
     * @throws DatabaseRefused if it did not succeed; nothing that existed was changed
     */
    public static Optional<Instant> from(Path backup, Path database) {
        try {
            return from(backup, database, new Files(), Layout.shipped(Layout.RULES), UnaryOperator.identity());
        } catch (IOException e) {
            throw new DatabaseRefused(database, e);
        }
    }

    /** The way in for tests. */
    static Optional<Instant> from(Path backup, Path given, Files files, Layout layout,
            UnaryOperator<Connection> wrap) {
        try {
            if (!java.nio.file.Files.isRegularFile(backup)) {
                throw new DatabaseRefused(backup + ": there is no such file.");
            }
            var database = Database.realPath(given);
            Backup.refuseNameOfDatabase(backup, database);
            try (var _ = Database.lock(database, files)) {
                refuseFilesInTheWay(database);
                var last = restore(backup, database, files, layout.newest(), wrap);
                files.end();
                return last;
            }
        } catch (IOException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    private static void refuseFilesInTheWay(Path database) {
        var found = Database.existing(database, "", "-wal", "-shm", "-journal");
        if (!found.isEmpty()) {
            throw new DatabaseRefused(Database.names(found) + ": in the way. A backup is restored only where there is "
                    + "no database and none of these files. Choose another place, or move them away.");
        }
    }

    private static Optional<Instant> restore(Path backup, Path database, Files files, int newest,
            UnaryOperator<Connection> wrap) throws IOException {
        var unfinished = Database.makeUnfinished(database, files);
        try {
            files.step(() -> unpack(backup, unfinished));
            var last = check(backup, unfinished, newest, wrap);
            Database.giveName(unfinished, database, files);
            return last;
        } catch (IOException | RuntimeException e) {
            try {
                files.delete(unfinished);
            } catch (IOException another) {
                e.addSuppressed(another);
            }
            throw e;
        }
    }

    private static void unpack(Path backup, Path unfinished) throws IOException {
        try (var in = new GZIPInputStream(java.nio.file.Files.newInputStream(backup));
                var out = java.nio.file.Files.newOutputStream(unfinished, StandardOpenOption.WRITE)) {
            in.transferTo(out);
        } catch (EOFException e) {
            throw damaged(backup, "it is cut off");
        } catch (ZipException e) {
            throw damaged(backup, e.getMessage());
        }
    }

    private static DatabaseRefused damaged(Path backup, String why) {
        return new DatabaseRefused(backup + ": this backup is damaged. Its checksum could not be confirmed: " + why
                + ".");
    }

    private static Optional<Instant> check(Path backup, Path unfinished, int newest, UnaryOperator<Connection> wrap)
            throws IOException {
        try {
            Database.checkHeader(unfinished, Database.Kind.RULES, newest);
        } catch (DatabaseRefused e) {
            // The operator knows the backup, not the file it was unpacked into.
            throw new DatabaseRefused(e.getMessage().replace(unfinished.toString(), backup.toString()));
        }
        try (var connection = Database.connect(unfinished, wrap)) {
            var damage = damage(connection);
            if (damage.isPresent()) {
                throw new DatabaseRefused(backup + ": this backup is damaged. " + damage.get());
            }
            return lastChange(connection);
        } catch (SQLException e) {
            throw new DatabaseRefused(backup, e);
        }
    }

    private static Optional<Instant> lastChange(Connection connection) throws SQLException {
        var queries = new ArrayList<>(List.of("SELECT at FROM history ORDER BY seq DESC LIMIT 1"));
        // A backup with the first layout has only the history.
        if (first(connection, "SELECT name FROM sqlite_schema WHERE name = 'record_entry'").isPresent()) {
            queries.add("SELECT at FROM source_state ORDER BY seq DESC LIMIT 1");
            queries.add("SELECT at FROM record_entry ORDER BY seq DESC LIMIT 1");
            // Marks have no order.
            queries.add("SELECT at FROM report_mark ORDER BY at DESC LIMIT 1");
        }
        // One with the first two has no exceptions.
        if (first(connection, "SELECT name FROM sqlite_schema WHERE name = 'exception_request'").isPresent()) {
            queries.add("SELECT at FROM exception_request ORDER BY seq DESC LIMIT 1");
            queries.add("SELECT at FROM drift_report ORDER BY seq DESC LIMIT 1");
            // Like marks.
            queries.add("SELECT at FROM exception_answer ORDER BY at DESC LIMIT 1");
            queries.add("SELECT at FROM exception_withdrawal ORDER BY at DESC LIMIT 1");
        }
        var times = new ArrayList<Instant>();
        for (var query : queries) {
            first(connection, query).map(Long::parseLong).map(Instant::ofEpochMilli).ifPresent(times::add);
        }
        return times.stream().max(Comparator.naturalOrder());
    }

    /** The check of SQLite that fails, as a sentence, or nothing. For the content of a backup, before and after. */
    static Optional<String> damage(Connection connection) throws SQLException {
        var integrity = first(connection, "PRAGMA integrity_check").orElseThrow();
        if (!integrity.equals("ok")) {
            return Optional.of("It fails SQLite's integrity check: " + integrity.lines().findFirst().orElseThrow()
                    + ".");
        }
        return first(connection, "PRAGMA foreign_key_check")
                .map(table -> "It fails SQLite's foreign key check: a row of " + table + " refers to nothing.");
    }

    private static Optional<String> first(Connection connection, String sql) throws SQLException {
        try (var statement = connection.createStatement(); var rows = statement.executeQuery(sql)) {
            return rows.next() ? Optional.of(rows.getString(1)) : Optional.empty();
        }
    }
}
