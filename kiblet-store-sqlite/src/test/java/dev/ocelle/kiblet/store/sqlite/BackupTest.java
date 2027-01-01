// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.sqlite.SQLiteErrorCode;

class BackupTest {

    /** The file steps: make two, pack, delete one, sync, link, delete the other, sync the folder, end. */
    static final int FILE_STEPS = 9;
    static final int LINK = 6;

    @TempDir
    Path temp;

    private Path folder;
    private Path database;
    private Path target;

    @BeforeEach
    void makeADatabaseWithARowInEveryTable() throws IOException {
        folder = java.nio.file.Files.createDirectory(temp.resolve("data"));
        database = folder.resolve("kiblet.db");
        target = java.nio.file.Files.createDirectory(temp.resolve("backups")).resolve("monday.gz");
        fill(database);
    }

    static void fill(Path database) {
        try (var store = SqliteStore.open(database)) {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS_OF_TODAY);
        }
    }

    @Test
    void aRestoredBackupHoldsEverything() throws Exception {
        var before = filesIn(folder);

        Backup.make(database, target);

        assertEquals(before, filesIn(folder));
        assertEquals(Set.of("monday.gz"), filesIn(target.getParent()).keySet());
        var restored = temp.resolve("restored.db");
        Restore.from(target, restored);
        assertEquals(Contents.of(database), Contents.of(restored));
        assertEquals(everyRow(database), everyRow(restored));
    }

    /** Reading the file here would drop the locks that SQLite holds for the open store. */
    @Test
    void theProcessThatHasTheDatabaseOpenMakesNoBackup() throws Exception {
        try (var store = SqliteStore.open(database)) {
            assertThrows(IllegalStateException.class, () -> Backup.make(database, target));
        }
        assertEquals(Set.of(), filesIn(target.getParent()).keySet());
        Backup.make(database, target);
    }

    @Test
    void namesWithSpecialCharactersWork() throws Exception {
        var odd = java.nio.file.Files.createDirectory(temp.resolve("it's 50%20 ?a=b#c"));
        Backup.make(database, odd.resolve("what's? #1.gz"));
        assertEquals(Set.of("what's? #1.gz"), filesIn(odd).keySet());
        Restore.from(odd.resolve("what's? #1.gz"), odd.resolve("k?.db"));
        assertEquals(everyRow(database), everyRow(odd.resolve("k?.db")));
    }

    @Test
    void theNameOfTheDatabaseIsFineInAnotherFolder() throws Exception {
        target = target.resolveSibling("kiblet.db");
        Backup.make(database, target);
        java.nio.file.Files.delete(database);
        Restore.from(target, database);
        assertEquals(Set.of("kiblet.db", "kiblet.db.lock"), filesIn(folder).keySet());
        assertEquals(Set.of("kiblet.db"), filesIn(target.getParent()).keySet());
    }

    /** A finding about SQLite, and the reason for this command. */
    @Test
    void aPlainCopyOfADatabaseInUseMissesContentAndVacuumIntoDoesNot() throws Exception {
        var used = temp.resolve("used.db");
        try (var foreign = LayoutTest.foreign(used)) {
            LayoutTest.execute(foreign, "PRAGMA journal_mode = wal");
            LayoutTest.execute(foreign, "CREATE TABLE t (x)");
            LayoutTest.execute(foreign, "PRAGMA wal_checkpoint");
            LayoutTest.execute(foreign, "INSERT INTO t VALUES (1), (2), (3)");
            java.nio.file.Files.copy(used, temp.resolve("plain.db"));
            LayoutTest.execute(foreign, "VACUUM INTO '" + temp.resolve("complete.db") + "'");
        }
        try (var plain = LayoutTest.foreign(temp.resolve("plain.db"));
                var complete = LayoutTest.foreign(temp.resolve("complete.db"))) {
            assertEquals(List.of(), LayoutTest.column(plain, "SELECT x FROM t"));
            assertEquals(List.of("1", "2", "3"), LayoutTest.column(complete, "SELECT x FROM t"));
        }
    }

    // What is refused

    @Test
    void anExistingTargetIsRefusedAndKept() throws Exception {
        java.nio.file.Files.writeString(target, "of someone else");
        assertRefused(target + ": this file exists already");

        var refused = assertThrows(DatabaseRefused.class, () -> make("monday.gz", new Files(() -> {
            throw new IOException("a step before the refusal");
        }), new Statements()));
        assertTrue(refused.getMessage().contains("exists already"), refused.getMessage());
    }

    @Test
    void aTargetThatAppearsWhileTheBackupIsMadeIsRefusedAndKept() throws Exception {
        var step = new AtomicInteger();
        var files = new Files(() -> {
            if (step.incrementAndGet() == LINK) {
                java.nio.file.Files.writeString(target, "of someone else");
            }
        });
        var refused = assertThrows(DatabaseRefused.class,
                () -> Backup.make(database, target, files, LayoutTest.layoutWith(), UnaryOperator.identity()));
        assertTrue(refused.getMessage().startsWith(target + ": this file exists already"), refused.getMessage());
        assertEquals(Map.of("monday.gz", "of someone else"), filesIn(target.getParent()));
    }

    /** SQLite would read some of these as its own, and Kiblet would delete others. */
    @ParameterizedTest
    @ValueSource(strings = {"", ".new", ".new-journal", ".new-wal", ".new-shm", ".lock", "-journal", "-wal", "-shm",
            ".NEW", "-Journal"})
    void aNameThatBelongsToTheDatabaseIsRefused(String ending) throws Exception {
        java.nio.file.Files.delete(folder.resolve("kiblet.db.lock"));
        var name = "kiblet.db" + ending;
        var link = java.nio.file.Files.createSymbolicLink(temp.resolve("link"), folder);
        var relative = Path.of("").toAbsolutePath().relativize(folder.toRealPath());
        for (var spelled : List.of(folder, link, relative, folder.resolve("..").resolve("data"))) {
            target = spelled.resolve(name);
            assertRefused(target.toAbsolutePath() + (ending.isEmpty() ? ": this file exists already"
                    : ": Kiblet or SQLite uses this name beside " + database + ". Choose another name"));
        }
    }

    @Test
    void aMissingFolderForTheBackupIsRefused() throws Exception {
        target = target.resolveSibling("missing").resolve("monday.gz");
        assertRefused(target + ": there is no folder " + target.getParent());
    }

    @Test
    void withoutADatabaseNothingIsMade() throws Exception {
        java.nio.file.Files.delete(database);
        assertRefused(database + ": there is no database here. Nothing was made.");
        database = temp.resolve("missing").resolve("kiblet.db");
        assertRefused(database + ": there is no database here. Nothing was made.");
    }

    @Test
    void leftOverFilesAreRefused() throws Exception {
        var log = java.nio.file.Files.writeString(folder.resolve("kiblet.db-wal"), "of another program");
        assertRefused(log + ": Kiblet never makes such a file");
        java.nio.file.Files.delete(database);
        assertRefused(log + ": left over from the database that was at " + database);
    }

    @Test
    void aSecondNameOfTheDatabaseIsRefused() throws Exception {
        java.nio.file.Files.createLink(folder.resolve("other.db"), database);
        assertRefused(database + ": this file has a second name");
    }

    @Test
    void aFileThatIsNotFromKibletIsRefused() throws Exception {
        java.nio.file.Files.writeString(database, "something else");
        assertRefused(database + ": this is not a Kiblet database. It was left as it is.");
    }

    /** VACUUM INTO copies such a row, and a restore would always refuse the backup. */
    @Test
    void aDatabaseWithARowThatRefersToNothingIsRefused() throws Exception {
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "INSERT INTO effect (version, seq, state) VALUES ('none', 1, 'WAITING')");
        }
        assertRefused(database + ": this database is damaged. It fails SQLite's foreign key check: "
                + "a row of effect refers to nothing. No backup was made.");
    }

    @Test
    void aDatabaseWithADamagedPageIsRefused() throws Exception {
        int page;
        try (var foreign = LayoutTest.foreign(database)) {
            page = Integer.parseInt(LayoutTest.column(foreign, "SELECT rootpage FROM sqlite_schema"
                    + " WHERE name = 'sqlite_autoindex_version_2'").getFirst());
        }
        var bytes = java.nio.file.Files.readAllBytes(database);
        var size = ByteBuffer.wrap(bytes).getShort(16);
        // One bit of a key in an index. SQLite copies it without a word.
        bytes[page * size - 3] ^= 1;
        java.nio.file.Files.write(database, bytes);
        assertRefused(database + ": this database is damaged. It fails SQLite's integrity check: ");

        Arrays.fill(bytes, (page - 1) * size, page * size, (byte) 0);
        java.nio.file.Files.write(database, bytes);
        assertRefused(database + ": this database is damaged. SQLite cannot read it: ");
    }

    @Test
    void anotherLayoutIsRefused() throws Exception {
        assertRefused(LayoutTest.layoutWith(LayoutTest.NOTES), database + ": this database has layout "
                + LayoutTest.LAST + ", and this Kiblet has layout " + (LayoutTest.LAST + 1)
                + ". Use the Kiblet that runs this database.");
        LayoutTest.open(database, LayoutTest.layoutWith(LayoutTest.NOTES));
        assertRefused(database + ": this database has layout " + (LayoutTest.LAST + 1)
                + ", and this Kiblet knows only up to " + LayoutTest.LAST + ". Use a newer Kiblet.");
    }

    @Test
    void theChangeOfAKilledServerIsRolledBackFirst() throws Exception {
        var killed = CrashTest.killedWithPagesInTheMainFile(temp, 5);
        Backup.make(killed, target);
        assertFalse(Files.exists(Database.beside(killed, "-journal")));
        Restore.from(target, temp.resolve("restored.db"));
        assertEquals(Contents.after(5), Contents.of(temp.resolve("restored.db")));
    }

    // What fails on the way

    @Test
    void aFailureAtAnyFileStepLeavesNothingAndTheNextTryWorks() throws Exception {
        var steps = new AtomicInteger();
        make("counted.gz", new Files(steps::incrementAndGet), new Statements());
        assertEquals(FILE_STEPS, steps.get());
        for (var i = 1; i <= FILE_STEPS; i++) {
            var number = i;
            var step = new AtomicInteger();
            var refused = assertFails("file step " + i, new Files(() -> {
                if (step.incrementAndGet() == number) {
                    throw new FileSystemException("made to fail");
                }
            }), new Statements());
            var isAboutHardLinks = refused.contains(target.getParent() + ": ") && refused.contains("hard link")
                    && refused.contains("Choose another folder");
            assertEquals(i == LINK, isAboutHardLinks, refused);
        }
    }

    @Test
    void aFailureAtAnyStatementLeavesNothingAndTheNextTryWorks() throws Exception {
        var all = new Statements();
        make("counted.gz", new Files(), all);
        assertTrue(all.seen().contains("VACUUM INTO ?"));
        assertEquals("PRAGMA foreign_key_check", all.seen().getLast());
        for (var i = 1; i <= all.seen().size(); i++) {
            assertFails("before statement " + i, new Files(), new Statements().before(Statements.fail(i)));
        }
        assertFails("after the copy", new Files(), new Statements().after(Statements.fail("VACUUM INTO ?")));
        var closing = new Statements();
        closing.failClose();
        assertThrows(DatabaseRefused.class, () -> make("closing.gz", new Files(), closing));
        assertEquals(Set.of("counted.gz"), filesIn(target.getParent()).keySet());
    }

    /** A full disk is that of the backup. Any other failure of SQLite is about the database that it reads. */
    @Test
    void aFailureNamesTheFileThatItIsAbout() throws Exception {
        var full = new Files(() -> {
            throw new IOException("made to fail");
        });
        var ofAFile = assertFails("no space", full, new Statements());
        assertTrue(ofAFile.startsWith(target.resolveSibling("failed.gz") + ": "), ofAFile);
        for (var code : List.of(SQLiteErrorCode.SQLITE_FULL, SQLiteErrorCode.SQLITE_CORRUPT)) {
            var statements = new Statements().before((number, sql) -> {
                if (sql.startsWith("VACUUM")) {
                    leaveAJournal();
                    throw new SQLException("made to fail", null, code.code);
                }
            });
            var about = code == SQLiteErrorCode.SQLITE_FULL ? target.resolveSibling("failed.gz") : database;
            var refused = assertFails(code.name(), new Files(), statements);
            assertTrue(refused.startsWith(about + ": "), refused);
        }
    }

    /** As SQLite does when the disk is full. */
    private void leaveAJournal() {
        try {
            for (var name : filesIn(target.getParent()).keySet()) {
                java.nio.file.Files.writeString(target.resolveSibling(name + "-journal"), "left by SQLite");
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private String assertFails(String where, Files files, Statements statements) throws Exception {
        var others = filesIn(target.getParent());
        var refused = assertThrows(DatabaseRefused.class, () -> make("failed.gz", files, statements), where);
        assertTrue(refused.getMessage().contains("made to fail"), refused.getMessage());
        assertEquals(others, filesIn(target.getParent()), where);
        make("failed.gz", new Files(), new Statements());
        java.nio.file.Files.delete(target.resolveSibling("failed.gz"));
        return refused.getMessage();
    }

    private void make(String name, Files files, Statements statements) {
        Backup.make(database, target.resolveSibling(name), files, LayoutTest.layoutWith(), statements);
    }

    // Settings and private files, for both commands

    @Test
    void bothCommandsOpenEveryConnectionWithTheSettings() throws Exception {
        var settings = new Statements();
        Database.connect(database, settings).close();
        var ofBackup = new Statements();
        make("monday.gz", new Files(), ofBackup);
        var ofRestore = new Statements();
        Restore.from(target, temp.resolve("restored.db"), new Files(), LayoutTest.layoutWith(), ofRestore);

        assertFalse(settings.seen().isEmpty());
        var checks = List.of("PRAGMA integrity_check", "PRAGMA foreign_key_check");
        assertEquals(joined(settings.seen(), List.of("PRAGMA user_version", "VACUUM INTO ?"), settings.seen(), checks),
                ofBackup.seen());
        assertEquals(joined(settings.seen(), checks, List.of(
                "SELECT name FROM sqlite_schema WHERE name = 'record_entry'",
                "SELECT name FROM sqlite_schema WHERE name = 'exception_request'",
                "SELECT at FROM history ORDER BY seq DESC LIMIT 1",
                "SELECT at FROM source_state ORDER BY seq DESC LIMIT 1",
                "SELECT at FROM record_entry ORDER BY seq DESC LIMIT 1",
                "SELECT at FROM report_mark ORDER BY at DESC LIMIT 1",
                "SELECT at FROM exception_request ORDER BY seq DESC LIMIT 1",
                "SELECT at FROM drift_report ORDER BY seq DESC LIMIT 1",
                "SELECT at FROM exception_answer ORDER BY at DESC LIMIT 1",
                "SELECT at FROM exception_withdrawal ORDER BY at DESC LIMIT 1")),
                ofRestore.seen());
    }

    @SafeVarargs
    private static List<String> joined(List<String>... lists) {
        return Stream.of(lists).flatMap(List::stream).toList();
    }

    @Test
    void everyFileOfBothCommandsIsPrivateFromTheMomentItIsMade() throws Exception {
        var seen = new TreeSet<String>();
        var elsewhere = java.nio.file.Files.createDirectory(temp.resolve("elsewhere"));
        var files = new Files(() -> {
            for (var each : List.of(folder, target.getParent(), elsewhere)) {
                try (var all = java.nio.file.Files.list(each)) {
                    for (var file : all.toList()) {
                        seen.add(file.getFileName().toString().replaceAll("backup-.{36}", "backup-*"));
                        assertEquals("rw-------", PosixFilePermissions.toString(
                                java.nio.file.Files.getPosixFilePermissions(file)), file.toString());
                    }
                }
            }
        });
        var statements = new Statements().after((number, sql) -> {
            try {
                files.end();
            } catch (IOException e) {
                throw new SQLException(e);
            }
        });

        make("monday.gz", files, statements);
        Restore.from(target, elsewhere.resolve("new.db"), files, LayoutTest.layoutWith(), statements);

        assertEquals(Set.of("kiblet.db", "kiblet.db.lock", "kiblet-backup-*.tmp", "kiblet-backup-*.gz.tmp", "monday.gz",
                "new.db.lock", "new.db.new", "new.db"), seen);
    }

    // Helpers

    private void assertRefused(String message) throws IOException {
        assertRefused(LayoutTest.layoutWith(), message);
    }

    /** Refused in one line. Every file in both folders is as it was. */
    private void assertRefused(Layout layout, String message) throws IOException {
        var before = List.of(filesIn(folder), filesIn(temp.resolve("backups")));
        var refused = assertThrows(DatabaseRefused.class,
                () -> Backup.make(database, target, new Files(), layout, UnaryOperator.identity()));
        assertTrue(refused.getMessage().startsWith(message), refused.getMessage());
        assertEquals(1, refused.getMessage().lines().count());
        assertEquals(before, List.of(filesIn(folder), filesIn(temp.resolve("backups"))));
    }

    /** Name and bytes of each file. */
    static Map<String, String> filesIn(Path folder) {
        try (var all = java.nio.file.Files.list(folder)) {
            var found = new TreeMap<String, String>();
            for (var file : all.toList()) {
                found.put(file.getFileName().toString(),
                        java.nio.file.Files.readString(file, StandardCharsets.ISO_8859_1));
            }
            return found;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The layout, and every row of every table. */
    static List<String> everyRow(Path database) throws SQLException {
        var found = new ArrayList<>(LayoutTest.layoutOf(database));
        try (var foreign = LayoutTest.foreign(database)) {
            for (var table : LayoutTest.column(foreign,
                    "SELECT name FROM sqlite_schema WHERE type = 'table' ORDER BY name")) {
                var columns = LayoutTest.column(foreign, "SELECT name FROM pragma_table_info('" + table + "')");
                found.add(table);
                found.addAll(LayoutTest.column(foreign, "SELECT quote(" + String.join(") || ' ' || quote(", columns)
                        + ") FROM " + table + " ORDER BY 1"));
            }
        }
        return found;
    }
}
