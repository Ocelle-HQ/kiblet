// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.AccessChange.ALICE;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.APPLE;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.HASH;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.RUNNING;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.at;
import static dev.ocelle.kiblet.store.sqlite.AccessChange.key;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Opening the access file. This process may read a file as plain bytes only while no connection of its own is open
 * to it, so these tests do so only between calls.
 */
class AccessFileTest {

    private static final long TEN_SECONDS = Duration.ofSeconds(10).toNanos();

    @TempDir
    Path temp;

    private Path folder;
    private Path file;

    @BeforeEach
    void makeTheFolder() throws IOException {
        folder = java.nio.file.Files.createDirectory(temp.resolve("data"));
        file = folder.resolve("access.db");
    }

    // What is refused, and stays as it was

    /** Once as a file that this process never had open, and once as one that it knows. */
    @ParameterizedTest
    @CsvSource({
        "user_version = 2, false, ': this access file has layout 2, and this Kiblet knows only up to 1'",
        "user_version = 2, true, ': this access file has layout 2, and this Kiblet knows only up to 1'",
        "journal_mode = wal, false, ': another program switched this access file to a write-ahead log'",
        "application_id = 7, false, ': this is not a Kiblet access file. It was left as it is.'",
        "application_id = 7, true, ': this is not a Kiblet access file. It was left as it is.'"})
    void aNewerLayoutAndAForeignMarkAreRefused(String changed, boolean isKnown, String message) throws Exception {
        SqliteAccessStore.open(file);
        try (var foreign = LayoutTest.foreign(file)) {
            LayoutTest.execute(foreign, "PRAGMA " + changed);
        }
        if (!isKnown) {
            file = java.nio.file.Files.copy(file, folder.resolve("copy.db"));
        }
        assertRefused(file + message);
    }

    @Test
    void theRulesDatabaseAndAFileThatIsNoDatabaseAreRefused() throws Exception {
        SqliteStore.open(file).close();
        assertRefused(file + ": this is not a Kiblet access file. It was left as it is.");

        file = java.nio.file.Files.writeString(folder.resolve("notes.txt"), "made-up text\n".repeat(20));
        assertRefused(file + ": this is not a Kiblet access file. It was left as it is.");
    }

    @Test
    void leftOverFilesAreRefused() throws Exception {
        var journal = java.nio.file.Files.writeString(folder.resolve("access.db-journal"), "left over");
        assertRefused(journal + ": left over from the database that was at " + file);
        java.nio.file.Files.delete(journal);

        SqliteAccessStore.open(file);
        for (var ending : List.of("-wal", "-shm")) {
            var leftOver = java.nio.file.Files.writeString(folder.resolve("access.db" + ending), "of another program");
            assertRefused(leftOver + ": Kiblet never makes such a file");
            java.nio.file.Files.delete(leftOver);
        }
    }

    /** The server and the commands of the rules database keep to their own mark. */
    @Test
    void anAccessFileIsRefusedAsTheRulesDatabaseAndByBackup() throws Exception {
        SqliteAccessStore.open(file);
        var before = DatabaseTest.files(folder);
        var copy = java.nio.file.Files.copy(file, temp.resolve("copy.db"));

        for (var database : List.of(file, copy)) {
            var refused = assertThrows(DatabaseRefused.class, () -> SqliteStore.open(database));
            assertEquals(database + ": this is not a Kiblet database. It was left as it is.", refused.getMessage());
        }
        var refused = assertThrows(DatabaseRefused.class, () -> Backup.make(copy, temp.resolve("backup.gz")));
        assertEquals(copy + ": this is not a Kiblet database. It was left as it is.", refused.getMessage());
        assertFalse(Files.exists(temp.resolve("backup.gz")));
        assertUnchanged(before);
    }

    /** It would read the plain header, and SQLite would lose the locks of this process. */
    @Test
    void aBackupInAProcessThatUsesTheAccessFileDoesNotTouchIt() {
        SqliteAccessStore.open(file);
        assertThrows(IllegalStateException.class, () -> Backup.make(file, temp.resolve("backup.gz")));
    }

    @Test
    void aLinkThatIsPointedElsewhereAfterOpeningDoesNotMoveTheStore() throws Exception {
        var other = folder.resolve("other.db");
        SqliteAccessStore.open(other);
        SqliteAccessStore.open(file);
        var link = java.nio.file.Files.createSymbolicLink(temp.resolve("link.db"), file);
        var store = SqliteAccessStore.open(link);

        java.nio.file.Files.delete(link);
        java.nio.file.Files.createSymbolicLink(link, other);
        Keys.add(store, key(1));

        assertEquals(List.of(key(1)), SqliteAccessStore.open(file).keys(APPLE));
        assertEquals(List.of(), SqliteAccessStore.open(other).keys(APPLE));
    }

    @Test
    void theAccessFileIsNoBackupToRestore() throws Exception {
        SqliteAccessStore.open(file);
        var before = DatabaseTest.files(folder);

        var refused = assertThrows(DatabaseRefused.class, () -> Restore.from(file, temp.resolve("kiblet.db")));

        assertTrue(refused.getMessage().startsWith(file + ": this backup is damaged."), refused.getMessage());
        assertFalse(Files.exists(temp.resolve("kiblet.db")));
        assertUnchanged(before);
    }

    private void assertRefused(String message) throws IOException {
        var before = DatabaseTest.files(folder);
        var refused = assertThrows(DatabaseRefused.class, () -> SqliteAccessStore.open(file));
        assertTrue(refused.getMessage().startsWith(message), refused.getMessage());
        assertUnchanged(before);
    }

    /** Only an empty lock file may be new. */
    private void assertUnchanged(Map<String, byte[]> before) throws IOException {
        var after = DatabaseTest.files(folder);
        before.forEach((name, bytes) -> assertArrayEquals(bytes, after.get(name), name));
        after.keySet().removeAll(before.keySet());
        after.keySet().remove(file.getFileName() + ".lock");
        assertEquals(Set.of(), after.keySet());
    }

    // The lock

    @Test
    void anOpenStoreLeavesTheLockFree() throws Exception {
        var store = SqliteAccessStore.open(file);
        Database.lock(file, new Files()).close();
        var again = open(clockAt(0, TEN_SECONDS));

        Keys.add(again, key(1));

        assertEquals(List.of(key(1)), store.keys(APPLE));
    }

    @Test
    void openingWaitsForTheLockOfThisProcess() throws Exception {
        var lock = Database.lock(file, new Files());
        var asked = new AtomicInteger();

        var store = open(() -> {
            if (asked.incrementAndGet() == 2) {
                close(lock);
            }
            return 0;
        });

        assertEquals(2, asked.get());
        Keys.add(store, key(1));
    }

    @Test
    void openingWaitsForTheLockOfAnotherProcess() throws Exception {
        try (var child = ChildProcess.start(temp.resolve("child"), HoldsTheLock.class, file.toString())) {
            child.await("held");
            var asked = new AtomicInteger();

            var store = open(() -> {
                if (asked.incrementAndGet() == 2) {
                    goOn(child);
                }
                return 0;
            });

            assertTrue(asked.get() >= 2);
            Keys.add(store, key(1));
            assertEquals(0, child.end().exitCode());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void openingIsRefusedAfterTenSeconds(boolean isAnotherProcess) throws Exception {
        try (var child = isAnotherProcess
                ? ChildProcess.start(temp.resolve("child"), HoldsTheLock.class, file.toString()) : null;
                var _ = isAnotherProcess ? null : Database.lock(file, new Files())) {
            if (child != null) {
                child.await("held");
            }
            // An unexpected third question would fail.
            var refused = assertThrows(DatabaseRefused.class, () -> open(clockAt(5, 4 + TEN_SECONDS, 5 + TEN_SECONDS)));
            assertTrue(refused.getMessage().startsWith(file + ": this file was in use for 10 seconds"),
                    refused.getMessage());
        }
        assertEquals(Set.of("access.db.lock"), DatabaseTest.files(folder).keySet());
        SqliteAccessStore.open(file);
    }

    @Test
    void anInterruptEndsTheWaitAndIsKept() throws Exception {
        try (var _ = Database.lock(file, new Files())) {
            Thread.currentThread().interrupt();
            assertThrows(DatabaseRefused.class, () -> open(() -> 0));
            assertTrue(Thread.interrupted());
        }
    }

    static final class HoldsTheLock {
        public static void main(String[] arguments) throws IOException {
            try (var _ = Database.lock(Path.of(arguments[0]), new Files())) {
                ChildProcess.waitForParent("held");
            }
        }
    }

    private SqliteAccessStore open(LongSupplier nanoTime) {
        return SqliteAccessStore.open(file, new Files(), UnaryOperator.identity(), nanoTime);
    }

    private static LongSupplier clockAt(long... times) {
        return Arrays.stream(times).iterator()::nextLong;
    }

    private static void close(Database.Lock lock) {
        try {
            lock.close();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void goOn(ChildProcess child) {
        try {
            child.goOn();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // SQLite's own locks

    /** Another program that writes at once or gives up. */
    static final class Writes {
        public static void main(String[] arguments) throws Exception {
            try (var foreign = LayoutTest.foreign(Path.of(arguments[0]))) {
                LayoutTest.execute(foreign, "PRAGMA busy_timeout = 0");
                LayoutTest.execute(foreign, "DELETE FROM agent_key");
            }
        }
    }

    /** Closing a second handle on the file would free the locks of the change that is running. */
    @Test
    void openingAgainDuringAChangeLetsNoOtherProcessIn() throws Exception {
        var first = SqliteAccessStore.open(file);
        first.makeOwner(ALICE);
        first.addSignIn(RUNNING, HASH);
        first.addKey(key(1), RUNNING.id(), at(1));
        var isTried = new AtomicBoolean();
        var statements = new Statements();
        var store = SqliteAccessStore.open(file, new Files(), statements, System::nanoTime);
        statements.before((number, sql) -> {
            if (sql.equals("COMMIT")) {
                SqliteAccessStore.open(file);
                assertThrows(DatabaseRefused.class, () -> SqliteStore.open(file));
                assertThrows(IllegalStateException.class, () -> Backup.make(file, temp.resolve("backup.gz")));
                var child = run(Writes.class);
                assertEquals(1, child.exitCode(), "the other process could write");
                assertTrue(child.output().contains("SQLITE_BUSY"), child.output());
                isTried.set(true);
            }
        });

        assertTrue(store.addKey(key(2), RUNNING.id(), at(1)));

        assertTrue(isTried.get());
        assertEquals(Set.of(key(1), key(2)), Set.copyOf(SqliteAccessStore.open(file).keys(APPLE)));
    }

    private ChildProcess.Result run(Class<?> main) {
        try {
            return ChildProcess.run(temp.resolve("child"), main, file.toString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
    }

    // Private files

    @Test
    void everyFileIsPrivateFromTheMomentItIsMade() {
        var seen = new TreeSet<String>();
        var statements = new Statements().before((number, sql) -> noteAndCheckPrivate(seen))
                .after((number, sql) -> noteAndCheckPrivate(seen));

        Keys.add(SqliteAccessStore.open(file, new Files(() -> noteAndCheckPrivate(seen)), statements,
                System::nanoTime), key(1));

        assertEquals(Set.of("access.db", "access.db-journal", "access.db.lock", "access.db.new",
                "access.db.new-journal"), seen);
    }

    private void noteAndCheckPrivate(Set<String> seen) {
        try (var all = java.nio.file.Files.list(folder)) {
            for (var each : all.toList()) {
                seen.add(each.getFileName().toString());
                assertEquals("rw-------",
                        PosixFilePermissions.toString(java.nio.file.Files.getPosixFilePermissions(each)),
                        each.toString());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
