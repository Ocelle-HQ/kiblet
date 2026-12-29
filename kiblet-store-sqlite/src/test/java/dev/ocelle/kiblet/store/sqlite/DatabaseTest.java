// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.OwnerView;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class DatabaseTest {

    private static final Owner ALICE = new Owner(new Identity("Alice", Identity.Kind.PERSON));
    private static final String IN_USE = ": another Kiblet server or a restore is using this database";
    private static final String NOT_KIBLET = ": this is not a Kiblet database. It was left as it is.";

    @TempDir
    Path temp;

    private Path folder;
    private Path database;

    @BeforeEach
    void makeTheFolder() throws IOException {
        folder = java.nio.file.Files.createDirectory(temp.resolve("data"));
        database = folder.resolve("kiblet.db");
    }

    // What is refused, and stays as it was

    @Test
    void aSecondStartInThisProcessIsRefusedAndTheFirstGoesOn() throws Exception {
        try (var store = SqliteStore.open(database)) {
            assertRefused(database, database + IN_USE);
            addProject(store, "apple");
        }
        assertProjects("apple");
    }

    @Test
    void aSymbolicLinkLeadsToTheSameLock() throws Exception {
        SqliteStore.open(database).close();
        var link = java.nio.file.Files.createSymbolicLink(temp.resolve("link.db"), database);
        try (var store = SqliteStore.open(link)) {
            assertRefused(database, database + IN_USE);
            addProject(store, "apple");
        }
        assertEquals(Set.of("kiblet.db", "kiblet.db.lock"), files(folder).keySet());
        assertFalse(Files.exists(temp.resolve("link.db.lock")));
    }

    @Test
    void aFirstStartThroughALinkToTheFolderLeadsToTheSameLock() throws Exception {
        var link = java.nio.file.Files.createSymbolicLink(temp.resolve("link"), folder);
        try (var store = SqliteStore.open(link.resolve("kiblet.db"))) {
            assertRefused(database, database + IN_USE);
            addProject(store, "apple");
        }
        assertProjects("apple");
    }

    @Test
    void aSecondCloseDoesNotFreeWhatWasOpenedSince() throws Exception {
        var first = Database.open(database);
        first.close();
        try (var second = Database.open(database)) {
            first.close();
            assertRefused(database, database + IN_USE);
        }
    }

    @Test
    void aConnectionToAMissingFileIsRefusedAndMakesNone() {
        assertThrows(SQLException.class, () -> Database.connect(database, UnaryOperator.identity()));
        assertFalse(Files.exists(database));
    }

    @Test
    void aSymbolicLinkToNothingIsRefused() throws Exception {
        var link = java.nio.file.Files.createSymbolicLink(temp.resolve("link.db"), database);
        assertRefused(link, link + ": this is a symbolic link to nothing", "one real name");
    }

    @Test
    void aHardLinkIsRefused() throws Exception {
        SqliteStore.open(database).close();
        var other = java.nio.file.Files.createLink(temp.resolve("other.db"), database);
        assertRefused(database, database.toString(), "hard link", "one real name");
        assertRefused(other, other.toString(), "hard link", "one real name");
    }

    @Test
    void aFolderAndAMissingFolderAreRefused() throws Exception {
        assertRefused(folder, folder + ": this is a folder");
        var missing = folder.resolve("missing");
        assertRefused(missing.resolve("kiblet.db"), "there is no folder " + missing);
    }

    @ParameterizedTest
    @CsvSource({"SQLite's mark, 0, 0", "our mark, 68, 1", "the layout number, 60, 0"})
    void aHeaderThatIsNotFromKibletIsRefused(String part, int position, int value) throws Exception {
        SqliteStore.open(database).close();
        var bytes = java.nio.file.Files.readAllBytes(database);
        ByteBuffer.wrap(bytes).putInt(position, value);
        java.nio.file.Files.write(database, bytes);
        assertRefused(database, database + NOT_KIBLET);
    }

    @Test
    void anEmptyFileAndADatabaseOfAnotherProgramAreRefused() throws Exception {
        java.nio.file.Files.createFile(database);
        assertRefused(database, database + NOT_KIBLET);
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "CREATE TABLE other (x)");
        }
        assertRefused(database, database + NOT_KIBLET);
    }

    @Test
    void aNewerLayoutIsRefused() throws Exception {
        LayoutTest.open(database, LayoutTest.layoutWith(LayoutTest.NOTES));
        assertRefused(database, database + ": this database has layout " + (LayoutTest.LAST + 1)
                + ", and this Kiblet knows only up to " + LayoutTest.LAST, "newer Kiblet");
    }

    /** Opening may roll back a journal, so the plain header is not the last word. */
    @Test
    void theNumberReadThroughSqliteIsCheckedToo() throws Exception {
        SqliteStore.open(database).close();
        UnaryOperator<Connection> raised = real -> new Statements().before((number, sql) -> {
            if (sql.equals("PRAGMA user_version")) {
                LayoutTest.execute(real, "PRAGMA user_version = 9999");
            }
        }).apply(real);
        var refused = assertThrows(DatabaseRefused.class,
                () -> Database.open(database, new Files(), LayoutTest.layoutWith(), raised));
        assertTrue(refused.getMessage().contains("has layout 9999"), refused.getMessage());
    }

    @Test
    void aDatabaseSwitchedToAWriteAheadLogIsRefused() throws Exception {
        SqliteStore.open(database).close();
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "PRAGMA journal_mode = wal");
        }
        assertRefused(database, database + ": another program switched this database to a write-ahead log");
    }

    @Test
    void leftOverFilesWithoutTheirDatabaseAreRefusedAndAllNamed() throws Exception {
        var all = List.of("-journal", "-wal", "-shm");
        for (var ending : all) {
            var file = java.nio.file.Files.writeString(folder.resolve("kiblet.db" + ending), "left over");
            assertRefused(database, file + ": left over from the database that was at " + database,
                    "Put that database back beside them, or move them away");
            java.nio.file.Files.delete(file);
        }
        for (var ending : all) {
            java.nio.file.Files.writeString(folder.resolve("kiblet.db" + ending), "left over");
        }
        assertRefused(database, database + "-journal, " + database + "-wal, " + database + "-shm: ");
    }

    @Test
    void aWriteAheadLogBesideADatabaseIsRefused() throws Exception {
        SqliteStore.open(database).close();
        java.nio.file.Files.writeString(folder.resolve("kiblet.db-wal"), "of another program");
        assertRefused(database, database + "-wal: Kiblet never makes such a file", "keep it");
        java.nio.file.Files.writeString(folder.resolve("kiblet.db-shm"), "of another program");
        assertRefused(database, database + "-wal, " + database + "-shm: ");
        java.nio.file.Files.delete(folder.resolve("kiblet.db-wal"));
        assertRefused(database, database + "-shm: ");
    }

    /** Halts before the commit of a change, so that a real journal stays. */
    static final class HaltsInAChange {
        public static void main(String[] arguments) {
            var statements = new Statements();
            var store = new SqliteStore(
                    Database.open(Path.of(arguments[0]), new Files(), LayoutTest.layoutWith(), statements));
            statements.before((number, sql) -> {
                if (sql.equals("COMMIT")) {
                    Runtime.getRuntime().halt(Statements.HALTED);
                }
            });
            addProject(store, "banana");
        }
    }

    @Test
    void theJournalOfAKilledServerIsKeptUntilItsDatabaseIsBack() throws Exception {
        try (var store = SqliteStore.open(database)) {
            addProject(store, "apple");
        }
        var child = ChildProcess.run(temp.resolve("child"), HaltsInAChange.class, database.toString());
        assertEquals(Statements.HALTED, child.exitCode(), child.output());
        var journal = folder.resolve("kiblet.db-journal");
        assertTrue(java.nio.file.Files.size(journal) > 0);
        var away = java.nio.file.Files.move(database, temp.resolve("away.db"));

        assertRefused(database, journal + ": left over from the database that was at " + database);

        java.nio.file.Files.move(away, database);
        assertProjects("apple");
    }

    // Two processes

    /** Waits before the given file step of the start, and again with an open store. */
    static final class Server {
        public static void main(String[] arguments) throws IOException {
            var wait = Integer.parseInt(arguments[1]);
            var step = new AtomicInteger();
            var files = new Files(() -> {
                if (step.incrementAndGet() == wait) {
                    ChildProcess.waitForParent("waiting");
                }
            });
            try (var store = new SqliteStore(Database.open(Path.of(arguments[0]), files, LayoutTest.layoutWith(),
                    UnaryOperator.identity()))) {
                ChildProcess.waitForParent("open");
                addProject(store, "apple");
            }
        }
    }

    @Test
    void aSecondProcessIsRefusedWhileTheFirstMakesAndUsesTheDatabase() throws Exception {
        try (var child = ChildProcess.start(temp.resolve("child"), Server.class, database.toString(),
                String.valueOf(GIVE_THE_NAME))) {
            child.await("waiting");
            assertRefused(database, database + IN_USE);
            child.goOn();
            child.await("open");
            assertRefused(database, database + IN_USE);
            child.goOn();
            var result = child.end();
            assertEquals(0, result.exitCode(), result.output());
        }
        assertProjects("apple");
    }

    // The first start

    /** The file steps: make the lock, delete two, make, sync, give the name, sync the folder, end. */
    private static final int FILE_STEPS = 8;
    private static final int SYNC = 5;
    private static final int GIVE_THE_NAME = 6;

    /** The first start, halted before a file step or before a statement. */
    static final class FirstStart {
        public static void main(String[] arguments) {
            var target = Integer.parseInt(arguments[2]);
            var step = new AtomicInteger();
            var isFile = arguments[1].equals("file");
            var files = new Files(() -> {
                if (isFile && step.incrementAndGet() == target) {
                    Runtime.getRuntime().halt(Statements.HALTED);
                }
            });
            var statements = new Statements().before(Statements.halt(isFile ? 0 : target));
            Database.open(Path.of(arguments[0]), files, LayoutTest.layoutWith(), statements);
        }
    }

    @Test
    void afterAFirstStartKilledAtAnyFileStepTheNextStartWorks() throws Exception {
        assertEquals(FILE_STEPS, stepsOfAFirstStart(new Statements()));
        assertNextStartWorksAfterEachKill("file", 1, FILE_STEPS);
    }

    @Test
    void afterAFirstStartKilledFromBeginToCommitTheNextStartWorks() throws Exception {
        var statements = new Statements();
        stepsOfAFirstStart(statements);
        var begin = statements.seen().indexOf("BEGIN IMMEDIATE") + 1;
        var commit = statements.seen().lastIndexOf("COMMIT") + 1;
        assertTrue(0 < begin && begin < commit);
        // What comes before only sets the connection and writes nothing.
        assertNextStartWorksAfterEachKill("statement", begin, commit);
    }

    @Test
    void afterAFirstStartThatFailedAtAnyStepTheNextStartWorks() throws Exception {
        var statements = new Statements();
        stepsOfAFirstStart(statements);
        for (var i = 1; i <= FILE_STEPS; i++) {
            var target = i;
            var step = new AtomicInteger();
            var files = new Files(() -> {
                if (step.incrementAndGet() == target) {
                    throw new IOException("made to fail");
                }
            });
            assertFirstStartFails(files, new Statements(), "file step " + i);
        }
        for (var i = 1; i <= statements.seen().size(); i++) {
            assertFirstStartFails(new Files(), new Statements().before(Statements.fail(i)), "statement " + i);
        }
    }

    private int stepsOfAFirstStart(Statements statements) throws Exception {
        var steps = new AtomicInteger();
        Database.open(folder.resolve("counted.db"), new Files(steps::incrementAndGet), LayoutTest.layoutWith(),
                statements).close();
        return steps.get();
    }

    private void assertNextStartWorksAfterEachKill(String kind, int first, int last) throws Exception {
        ChildProcess.forEach(last - first + 1, index -> {
            var number = first + index - 1;
            try {
                var killed = java.nio.file.Files.createDirectory(temp.resolve("own-" + number)).resolve("kiblet.db");
                var child = ChildProcess.run(temp.resolve("child-" + number), FirstStart.class, killed.toString(), kind,
                        String.valueOf(number));
                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                assertNextStartWorks(killed);
            } catch (Exception e) {
                throw new AssertionError("killed at " + kind + " " + number, e);
            }
        });
    }

    private void assertFirstStartFails(Files files, Statements statements, String where) throws Exception {
        var own = java.nio.file.Files.createDirectory(temp.resolve(where)).resolve("kiblet.db");
        var refused = assertThrows(DatabaseRefused.class,
                () -> Database.open(own, files, LayoutTest.layoutWith(), statements), where);
        assertTrue(refused.getMessage().startsWith(own + ": ") && refused.getMessage().contains("made to fail"),
                refused.getMessage());
        assertNextStartWorks(own);
    }

    private static void assertNextStartWorks(Path database) throws Exception {
        try (var store = SqliteStore.open(database)) {
            assertEquals(List.of(), store.ask(ALICE, OwnerView::history));
            addProject(store, "apple");
        }
        assertEquals(Set.of("kiblet.db", "kiblet.db.lock"), files(database.getParent()).keySet());
        try (var foreign = LayoutTest.foreign(database)) {
            assertEquals(List.of("ok"), LayoutTest.column(foreign, "PRAGMA integrity_check"));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "-journal"})
    void aFileThatAppearsDuringTheFirstStartIsNotOverwritten(String ending) throws Exception {
        var appears = folder.resolve("kiblet.db" + ending);
        var step = new AtomicInteger();
        var files = new Files(() -> {
            if (step.incrementAndGet() == SYNC) {
                java.nio.file.Files.writeString(appears, "of another program");
            }
        });
        var refused = assertThrows(DatabaseRefused.class,
                () -> Database.open(database, files, LayoutTest.layoutWith(), UnaryOperator.identity()));
        assertTrue(refused.getMessage().startsWith(appears + ": "), refused.getMessage());
        assertEquals("of another program", java.nio.file.Files.readString(appears));
    }

    // Settings, names, private files

    @Test
    void theConnectionHasTheSettingsThatSurviveAPowerCut() throws Exception {
        try (var open = Database.open(database)) {
            var connection = open.connection();
            assertEquals(List.of("delete"), LayoutTest.column(connection, "PRAGMA journal_mode"));
            assertEquals(List.of("3"), LayoutTest.column(connection, "PRAGMA synchronous"), "3 is EXTRA");
            assertEquals(List.of("1"), LayoutTest.column(connection, "PRAGMA fullfsync"), "for macOS");
            assertEquals(List.of("1"), LayoutTest.column(connection, "PRAGMA foreign_keys"));
            assertEquals(List.of("10000"), LayoutTest.column(connection, "PRAGMA busy_timeout"));
        }
    }

    @Test
    void aSettingThatDoesNotHoldIsRefused() {
        UnaryOperator<Connection> weakened = real -> new Statements().before((number, sql) -> {
            if (sql.equals("PRAGMA synchronous")) {
                LayoutTest.execute(real, "PRAGMA synchronous = 2");
            }
        }).apply(real);
        var refused = assertThrows(DatabaseRefused.class,
                () -> Database.open(database, new Files(), LayoutTest.layoutWith(), weakened));
        assertTrue(refused.getMessage().contains("synchronous is 2 and not 3"), refused.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"a b", "what?.db", "k?foreign_keys=off&cache_size=1", "50%20#1.db", "a?b&&c=="})
    void namesWithSpecialCharactersWork(String name) throws Exception {
        var own = java.nio.file.Files.createDirectory(folder.resolve("x " + name));
        try (var store = SqliteStore.open(own.resolve(name))) {
            addProject(store, "apple");
        }
        assertEquals(Set.of(name, name + ".lock"), files(own).keySet());
        assertEquals(Set.of("x " + name), files(folder).keySet());
    }

    @Test
    void everyFileIsPrivateFromTheMomentItIsMade() throws Exception {
        var seen = new TreeSet<String>();
        var statements = new Statements().before((number, sql) -> noteAndCheckPrivate(seen))
                .after((number, sql) -> noteAndCheckPrivate(seen));
        try (var open = Database.open(database, new Files(() -> noteAndCheckPrivate(seen)), LayoutTest.layoutWith(),
                statements); var store = new SqliteStore(open)) {
            addProject(store, "apple");
        }
        assertEquals(Set.of("kiblet.db", "kiblet.db-journal", "kiblet.db.lock", "kiblet.db.new",
                "kiblet.db.new-journal"), seen);
    }

    private void noteAndCheckPrivate(Set<String> seen) {
        try (var all = java.nio.file.Files.list(folder)) {
            for (var file : all.toList()) {
                seen.add(file.getFileName().toString());
                assertEquals("rw-------",
                        PosixFilePermissions.toString(java.nio.file.Files.getPosixFilePermissions(file)),
                        file.toString());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A zip file system has no permissions and cannot tell how many names a file has. */
    @Test
    void aFileSystemWithoutPermissionsAndLinkCountsIsNoFailure() throws Exception {
        try (var zip = FileSystems.newFileSystem(temp.resolve("files.zip"), Map.of("create", "true"))) {
            var file = zip.getPath("/kiblet.db");
            new Files().make(file);
            Database.refuseSecondName(file);
            assertTrue(Files.exists(file));
        }
    }

    /** Only backup and restore need this step. */
    @Test
    void aLinkIsMadeAfterTheActionAndNeverOverAnExistingName() throws Exception {
        var file = java.nio.file.Files.writeString(folder.resolve("a"), "text");
        var name = folder.resolve("b");
        var existedBefore = new AtomicBoolean(true);
        var files = new Files(() -> existedBefore.set(Files.exists(name)));

        files.link(file, name);

        assertFalse(existedBefore.get());
        assertEquals("text", java.nio.file.Files.readString(name));
        assertThrows(FileAlreadyExistsException.class, () -> files.link(file, name));
    }

    // Helpers

    /** Refused in one line with these parts. No file in the folder but the lock is changed, made or removed. */
    private void assertRefused(Path given, String... parts) throws IOException {
        var before = files(folder);
        var refused = assertThrows(DatabaseRefused.class, () -> SqliteStore.open(given));
        for (var part : parts) {
            assertTrue(refused.getMessage().contains(part), refused.getMessage());
        }
        assertEquals(1, refused.getMessage().lines().count());
        var after = files(folder);
        before.remove("kiblet.db.lock");
        after.remove("kiblet.db.lock");
        assertEquals(before.keySet(), after.keySet());
        before.forEach((name, bytes) -> assertArrayEquals(bytes, after.get(name), name));
    }

    private static Map<String, byte[]> files(Path folder) throws IOException {
        var contents = new TreeMap<String, byte[]>();
        try (var all = java.nio.file.Files.list(folder)) {
            for (var file : all.toList()) {
                contents.put(file.getFileName().toString(),
                        java.nio.file.Files.isDirectory(file) ? new byte[0] : java.nio.file.Files.readAllBytes(file));
            }
        }
        return contents;
    }

    private static void addProject(SqliteStore store, String id) {
        store.change(ALICE, changes -> {
            changes.add(Instant.EPOCH, new Act.ProjectMade(new Project(new ProjectId(id), id, false, Set.of())));
            return null;
        });
    }

    private void assertProjects(String... ids) {
        try (var store = SqliteStore.open(database)) {
            assertEquals(List.of(ids),
                    store.ask(ALICE, OwnerView::projects).stream().map(project -> project.id().value()).toList());
        }
    }
}
