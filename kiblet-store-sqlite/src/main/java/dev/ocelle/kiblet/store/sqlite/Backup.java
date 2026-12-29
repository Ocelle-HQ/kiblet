// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.zip.GZIPOutputStream;
import org.sqlite.SQLiteErrorCode;

/** Makes a complete backup of a database, also while a server uses it. */
public final class Backup {

    /** Kept private and beside the target. The names differ for each run, so a killed one is never in the way. */
    private final Path raw;
    private final Path packed;
    private final Path target;
    private final Files files;
    private boolean named;

    private Backup(Path target, Files files) {
        var unfinished = "kiblet-backup-" + UUID.randomUUID();
        this.raw = target.resolveSibling(unfinished + ".tmp");
        this.packed = target.resolveSibling(unfinished + ".gz.tmp");
        this.target = target;
        this.files = files;
    }

    /**
     * Writes one complete moment of the database into a new file, packed with gzip, whose checksum covers all of it.
     * When this returns, the backup is complete and on disk. The database is not changed; only the unfinished change
     * of a killed server is rolled back, as the next start would do.
     *
     * @throws DatabaseRefused if it did not succeed; then no backup is left under that name
     * @throws IllegalStateException in a process that has the database open: SQLite would lose its locks there
     */
    public static void make(Path database, Path backup) {
        try {
            make(database, backup, new Files(), Layout.shipped(Layout.RULES), UnaryOperator.identity());
        } catch (IOException e) {
            throw new DatabaseRefused(database, e);
        }
    }

    /** The way in for tests. */
    static void make(Path given, Path backup, Files files, Layout layout, UnaryOperator<Connection> wrap) {
        try {
            if (!Files.exists(given)) {
                Database.refuseLeftOvers(given);
                throw new DatabaseRefused(given + ": there is no database here. Nothing was made.");
            }
            var database = Database.realPath(given);
            if (Database.isHeldHere(database)) {
                throw new IllegalStateException("this process has the database open; make the backup in another one");
            }
            Database.refuseLeftOvers(database);
            Database.checkHeader(database, Database.Kind.RULES, layout.newest());
            var target = backup.toAbsolutePath();
            refuseTarget(target);
            refuseNameOfDatabase(target, database);
            new Backup(target, files).write(database, layout.newest(), wrap);
        } catch (IOException e) {
            throw new DatabaseRefused(given, e);
        }
    }

    private static void refuseTarget(Path target) {
        if (Files.exists(target)) {
            throw exists(target);
        }
        if (!java.nio.file.Files.isDirectory(target.getParent())) {
            throw new DatabaseRefused(target + ": there is no folder " + target.getParent() + ". Make it first.");
        }
    }

    /** SQLite would read a backup with such a name as its own file, or Kiblet would delete it. */
    static void refuseNameOfDatabase(Path backup, Path database) throws IOException {
        var folder = backup.toAbsolutePath().getParent().toRealPath();
        var name = backup.getFileName().toString();
        for (var ending : List.of("", ".new", ".new-journal", ".new-wal", ".new-shm", ".lock", "-journal", "-wal",
                "-shm")) {
            var used = Database.beside(database, ending);
            // Some file systems do not tell upper and lower case apart. The second part finds links.
            if (used.getParent().equals(folder) && used.getFileName().toString().equalsIgnoreCase(name)
                    || java.nio.file.Files.exists(used) && java.nio.file.Files.exists(backup)
                            && java.nio.file.Files.isSameFile(used, backup)) {
                throw new DatabaseRefused(backup + ": Kiblet or SQLite uses this name beside " + database
                        + ". Choose another name for the backup.");
            }
        }
    }

    private static DatabaseRefused exists(Path target) {
        return new DatabaseRefused(target + ": this file exists already. It was left as it is. Choose another name.");
    }

    private void write(Path database, int newest, UnaryOperator<Connection> wrap) {
        try {
            copy(database, newest, wrap);
            checkCopy(database, wrap);
            files.make(packed);
            files.step(this::pack);
            files.delete(raw);
            files.sync(packed);
            giveName();
            files.delete(packed);
            files.syncFolder(target.getParent());
            files.end();
        } catch (DatabaseRefused e) {
            cleanUp(e);
            throw e;
        } catch (IOException e) {
            cleanUp(e);
            throw new DatabaseRefused(target, e);
        } catch (SQLException e) {
            cleanUp(e);
            var code = e.getErrorCode() & 0xFF;
            if (code == SQLiteErrorCode.SQLITE_CORRUPT.code) {
                throw damaged(database, "SQLite cannot read it: " + e.getMessage() + ".");
            }
            // SQLite reads the database and writes only here.
            throw new DatabaseRefused(code == SQLiteErrorCode.SQLITE_FULL.code ? target : database, e);
        }
    }

    private void copy(Path database, int newest, UnaryOperator<Connection> wrap) throws IOException, SQLException {
        try (var connection = Database.connect(database, wrap)) {
            var number = Database.layoutNumber(connection, database, Database.Kind.RULES, newest);
            if (number < newest) {
                throw new DatabaseRefused(database + ": this database has layout " + number + ", and this Kiblet has "
                        + "layout " + newest + ". Use the Kiblet that runs this database.");
            }
            // SQLite keeps the permissions of an empty file that is there already.
            files.make(raw);
            try (var statement = connection.prepareStatement("VACUUM INTO ?")) {
                statement.setString(1, raw.toString());
                statement.executeUpdate();
            }
        }
    }

    /** SQLite copies some damage without a word, and a restore would refuse such a backup. */
    private void checkCopy(Path database, UnaryOperator<Connection> wrap) throws SQLException {
        try (var connection = Database.connect(raw, wrap)) {
            var damage = Restore.damage(connection);
            if (damage.isPresent()) {
                throw damaged(database, damage.get());
            }
        }
    }

    private static DatabaseRefused damaged(Path database, String why) {
        return new DatabaseRefused(database + ": this database is damaged. " + why + " No backup was made.");
    }

    private void pack() throws IOException {
        try (var out = new GZIPOutputStream(
                java.nio.file.Files.newOutputStream(packed, StandardOpenOption.WRITE))) {
            java.nio.file.Files.copy(raw, out);
        }
    }

    /** With a hard link, because a move would replace a file that took this name meanwhile. */
    private void giveName() {
        try {
            files.link(packed, target);
            named = true;
        } catch (FileAlreadyExistsException e) {
            throw exists(target);
        } catch (IOException e) {
            throw new DatabaseRefused(target.getParent() + ": the backup could not get its name here, for which Kiblet "
                    + "needs a hard link (" + e.getMessage() + "). Choose another folder.");
        }
    }

    private void cleanUp(Exception failure) {
        tryTo(failure, () -> files.delete(raw));
        tryTo(failure, () -> files.delete(Database.beside(raw, "-journal")));
        tryTo(failure, () -> files.delete(packed));
        if (named) {
            tryTo(failure, () -> files.delete(target));
            tryTo(failure, () -> files.syncFolder(target.getParent()));
        }
    }

    private static void tryTo(Exception failure, Files.Action action) {
        try {
            action.run();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
    }
}
