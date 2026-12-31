// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.SOURCE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.STATE;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.at;
import static dev.ocelle.kiblet.store.sqlite.SourceRecordsTest.entry;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.DriftReport;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.store.ReportKind;
import dev.ocelle.kiblet.core.store.Store;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RestoreTest {

    /** The file steps: make the lock, delete two, make, unpack, sync, give the name, sync the folder, end. */
    static final int FILE_STEPS = 9;
    static final int GIVE_THE_NAME = 7;
    private static final int UNPACK = 5;
    /** The first step with the lock. */
    private static final int LOCKED = 2;

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final DriftReport ABOUT =
            new DriftReport(HistoryGuardTest.version(3), new Case("work", "place"), "wrong");
    private static final RequestTexts TEXTS = new RequestTexts("reason", "side effects", Optional.empty());

    @TempDir
    Path temp;

    private Path original;
    private Path backup;
    private Path folder;
    private Path database;

    @BeforeEach
    void makeABackup() throws IOException {
        original = temp.resolve("original.db");
        backup = temp.resolve("monday.gz");
        folder = java.nio.file.Files.createDirectory(temp.resolve("data"));
        database = folder.resolve("kiblet.db");
        BackupTest.fill(original);
        Backup.make(original, backup);
    }

    // The time

    @Test
    void theTimeOfTheLastEntryIsReturnedAlsoIfAnEarlierOneHasALaterTime() throws Exception {
        try (var store = SqliteStore.open(original)) {
            store.change(HistoryGuardTest.ALICE, changes -> {
                changes.add(Instant.ofEpochMilli(9_000), HistoryGuardTest.proposed(8, 80, 1));
                changes.add(Instant.ofEpochMilli(7_001), HistoryGuardTest.proposed(9, 90, 1));
                return null;
            });
        }
        Backup.make(original, temp.resolve("tuesday.gz"));
        assertEquals(Optional.of(Instant.ofEpochMilli(7_001)), Restore.from(temp.resolve("tuesday.gz"), database));
    }

    /** After each change the time is that of the change, whatever later times stand in rows added earlier. */
    @Test
    void theTimeIsThatOfTheLastChangeOfAnyKind() {
        var first = entry(1, 1, ReportKind.NEW, null);
        var second = entry(2, 2, ReportKind.NEW, null);
        assertEquals(1_001, timeAfter(store -> store.change(SOURCE, changes -> {
            changes.noticed(at(9_000), first);
            changes.noticed(at(1_001), second);
            changes.state(at(9_000), STATE);
            changes.state(at(1_000), STATE);
            return null;
        })));
        assertEquals(1_002, timeAfter(store -> store.change(SOURCE, changes -> {
            changes.state(at(1_002), STATE);
            return null;
        })));
        assertEquals(1_003, timeAfter(store -> store.change(ALICE, changes -> {
            changes.dealtWith(at(1_003), first.id());
            changes.dealtWith(at(1_000), second.id());
            return null;
        })));
        assertEquals(1_004, timeAfter(store -> store.change(ALICE, changes -> {
            changes.add(at(1_004), HistoryGuardTest.proposed(8, 80, 1));
            return null;
        })));
        assertEquals(1_005, timeAfter(store -> store.change(APPLE, changes -> {
            changes.ask(at(9_000), ALICE.person(), ExceptionRecordsTest.id(1), ABOUT, TEXTS, "digest");
            changes.ask(at(1_005), ALICE.person(), ExceptionRecordsTest.id(2), ABOUT, TEXTS, "digest");
            return null;
        })));
        assertEquals(1_006, timeAfter(store -> store.change(ALICE, changes -> {
            changes.answer(at(1_006), ExceptionRecordsTest.id(1), true);
            changes.answer(at(1_000), ExceptionRecordsTest.id(2), true);
            return null;
        })));
        assertEquals(1_007, timeAfter(store -> store.change(ALICE, changes -> {
            changes.withdraw(at(1_007), ExceptionRecordsTest.id(1));
            changes.withdraw(at(1_000), ExceptionRecordsTest.id(2));
            return null;
        })));
        assertEquals(1_008, timeAfter(store -> store.change(APPLE, changes -> {
            changes.drift(at(9_000), ALICE.person(), ABOUT, "digest");
            changes.drift(at(1_008), ALICE.person(), ABOUT, "digest");
            return null;
        })));
    }

    private long timeAfter(Consumer<Store> change) {
        try (var store = SqliteStore.open(original)) {
            change.accept(store);
        }
        var name = UUID.randomUUID().toString();
        Backup.make(original, temp.resolve(name + ".gz"));
        return Restore.from(temp.resolve(name + ".gz"), temp.resolve(name + ".db")).orElseThrow().toEpochMilli();
    }

    @Test
    void aBackupFromBeforeThereWereSourcesHasTheTimeOfItsHistory() throws Exception {
        var older = temp.resolve("older.db");
        var layout = LayoutTest.withoutSources();
        try (var store = new SqliteStore(Database.open(older, new Files(), layout, UnaryOperator.identity()))) {
            HistoryGuardTest.addAll(store, HistoryGuardTest.ACTS);
        }
        Backup.make(older, temp.resolve("older.gz"), new Files(), layout, UnaryOperator.identity());
        assertEquals(Optional.of(Instant.EPOCH), Restore.from(temp.resolve("older.gz"), database));
        assertEquals("1", LayoutTest.layoutOf(database).getFirst());
    }

    @Test
    void aBackupFromBeforeThereWereExceptionsHasTheTimeOfItsLastEntry() throws Exception {
        var older = temp.resolve("older.db");
        var layout = LayoutTest.withoutExceptions();
        try (var store = new SqliteStore(Database.open(older, new Files(), layout, UnaryOperator.identity()))) {
            SourceRecordsTest.CHANGES.forEach(change -> change.accept(store));
            store.change(ALICE, changes -> {
                changes.add(at(7_001), HistoryGuardTest.proposed(8, 80, 1));
                return null;
            });
        }
        Backup.make(older, temp.resolve("older.gz"), new Files(), layout, UnaryOperator.identity());
        assertEquals(Optional.of(at(7_001)), Restore.from(temp.resolve("older.gz"), database));
        assertEquals("2", LayoutTest.layoutOf(database).getFirst());
    }

    @Test
    void aBackupWithoutAnyEntryHasNoTime() {
        SqliteStore.open(temp.resolve("empty.db")).close();
        Backup.make(temp.resolve("empty.db"), temp.resolve("empty.gz"));
        assertEquals(Optional.empty(), Restore.from(temp.resolve("empty.gz"), database));
    }

    // Files in the way

    @Test
    void eachFileInTheWayIsNamedAndKept() throws Exception {
        var endings = List.of("", "-wal", "-shm", "-journal");
        for (var ending : endings) {
            var file = java.nio.file.Files.writeString(folder.resolve("kiblet.db" + ending), "in the way");
            assertRefused(backup, file + ": in the way");
            java.nio.file.Files.delete(file);
        }
        for (var ending : endings) {
            java.nio.file.Files.writeString(folder.resolve("kiblet.db" + ending), "in the way");
        }
        assertRefused(backup, database + ", " + database + "-wal, " + database + "-shm, " + database
                + "-journal: in the way");
    }

    @Test
    void aFileThatAppearsDuringTheRestoreIsKept() throws Exception {
        var step = new AtomicInteger();
        var files = new Files(() -> {
            if (step.incrementAndGet() == UNPACK) {
                java.nio.file.Files.writeString(database, "of another program");
            }
        });
        assertThrows(DatabaseRefused.class, () -> restore(files, new Statements()));
        assertEquals("of another program", java.nio.file.Files.readString(database));
        assertEquals(Set.of("kiblet.db", "kiblet.db.lock"), BackupTest.filesIn(folder).keySet());
    }

    // A backup that cannot be used

    @Test
    void aMissingBackupIsRefused() throws Exception {
        assertRefused(temp.resolve("missing.gz"), temp.resolve("missing.gz") + ": there is no such file");
        assertRefused(temp, temp + ": there is no such file");
    }

    /** The restore would delete some of these before it reads them. */
    @ParameterizedTest
    @ValueSource(strings = {"", ".new", ".new-journal", ".new-wal", ".new-shm", ".lock", "-journal", "-wal", "-shm"})
    void aBackupWithANameThatBelongsToTheDatabaseIsRefusedAndKept(String ending) throws Exception {
        var file = folder.resolve("kiblet.db" + ending);
        var toTheFolder = java.nio.file.Files.createSymbolicLink(temp.resolve("link"), folder);
        var toTheFile = java.nio.file.Files.createSymbolicLink(temp.resolve("link.gz"), file);
        var relative = Path.of("").toAbsolutePath().relativize(folder.toRealPath());
        java.nio.file.Files.copy(backup, file);
        for (var spelled : List.of(file, toTheFolder.resolve(file.getFileName()), toTheFile,
                relative.resolve(file.getFileName()))) {
            assertNameRefused(spelled);
        }
        if (!ending.isEmpty()) {
            java.nio.file.Files.delete(file);
            java.nio.file.Files.createSymbolicLink(file, backup);
            assertNameRefused(file);
            // A link to that link.
            assertNameRefused(toTheFile);
        }
    }

    /** On some file systems these are the same files. */
    @ParameterizedTest
    @ValueSource(strings = {".NEW", ".new-WAL", "-Journal"})
    void upperAndLowerCaseCountAsTheSameName(String ending) throws Exception {
        assertNameRefused(java.nio.file.Files.copy(backup, folder.resolve("Kiblet.db" + ending)));
    }

    /** Not even a lock is made. */
    private void assertNameRefused(Path from) {
        var before = BackupTest.filesIn(folder);
        var refused = assertThrows(DatabaseRefused.class, () -> Restore.from(from, database));
        assertEquals(from + ": Kiblet or SQLite uses this name beside " + database
                + ". Choose another name for the backup.", refused.getMessage());
        assertEquals(before, BackupTest.filesIn(folder));
    }

    @Test
    void aBackupWithoutItsChecksumIsRefused() throws Exception {
        var damaged = ": this backup is damaged. Its checksum could not be confirmed: ";
        var whole = java.nio.file.Files.readAllBytes(backup);
        for (var length : List.of(0, 5, whole.length / 2, whole.length - 8, whole.length - 1)) {
            java.nio.file.Files.write(backup, Arrays.copyOf(whole, length));
            assertRefused(backup, backup + damaged + "it is cut off.");
        }
        java.nio.file.Files.copy(original, backup, StandardCopyOption.REPLACE_EXISTING);
        assertRefused(backup, backup + damaged);
    }

    @Test
    void aBackupOfSomethingElseIsRefused() throws Exception {
        for (var content : List.of("", "something else", "x".repeat(10_000))) {
            pack(content.getBytes(StandardCharsets.UTF_8));
            assertRefused(backup, backup + ": this is not a Kiblet database. It was left as it is.");
        }
        var otherMark = unpacked();
        ByteBuffer.wrap(otherMark).putInt(68, 1);
        pack(otherMark);
        assertRefused(backup, backup + ": this is not a Kiblet database. It was left as it is.");
    }

    @Test
    void aBackupOfANewerLayoutIsRefused() throws Exception {
        LayoutTest.open(original, LayoutTest.layoutWith(LayoutTest.NOTES));
        pack(java.nio.file.Files.readAllBytes(original));
        assertRefused(backup, backup + ": this database has layout " + (LayoutTest.LAST + 1)
                + ", and this Kiblet knows only up to " + LayoutTest.LAST + ". Use a newer Kiblet.");
    }

    @Test
    void aBackupThatFailsTheIntegrityCheckIsRefused() throws Exception {
        try (var foreign = LayoutTest.foreign(original)) {
            LayoutTest.execute(foreign, "PRAGMA writable_schema = 1");
            // The index of this key no longer fits the table.
            LayoutTest.execute(foreign, "UPDATE sqlite_schema SET sql = replace(sql, 'UNIQUE (rule, number)',"
                    + " 'UNIQUE (number, rule)') WHERE name = 'version'");
        }
        pack(java.nio.file.Files.readAllBytes(original));
        assertRefused(backup, backup + ": this backup is damaged. It fails SQLite's integrity check: ");
    }

    @Test
    void aBackupWithARowThatRefersToNothingIsRefused() throws Exception {
        try (var foreign = LayoutTest.foreign(original)) {
            LayoutTest.execute(foreign, "INSERT INTO effect (version, seq, state) VALUES ('none', 1, 'WAITING')");
        }
        pack(java.nio.file.Files.readAllBytes(original));
        assertRefused(backup, backup + ": this backup is damaged. It fails SQLite's foreign key check: "
                + "a row of effect refers to nothing.");
    }

    /** All bits of the first and last ten bytes, and one bit of every tenth byte between them. */
    @Test
    void noFlippedBitGivesAnotherContent() throws Exception {
        assertNoFlippedBitGivesAnotherContent(10);
    }

    @Tag("weekly")
    @Test
    void noFlippedBitOfAnyByteGivesAnotherContent() throws Exception {
        assertNoFlippedBitGivesAnotherContent(1);
    }

    private void assertNoFlippedBitGivesAnotherContent(int stride) throws Exception {
        var content = unpacked();
        var whole = java.nio.file.Files.readAllBytes(backup);
        var restored = 0;
        var refused = 0;
        for (var i = 0; i < whole.length; i++) {
            var isAtAnEnd = i < 10 || i >= whole.length - 10;
            if (!isAtAnEnd && i % stride != 0) {
                continue;
            }
            var bits = isAtAnEnd ? List.of(0, 1, 2, 3, 4, 5, 6, 7) : List.of(i / stride % 8);
            for (var bit : bits) {
                var flipped = whole.clone();
                flipped[i] ^= (byte) (1 << bit);
                java.nio.file.Files.write(backup, flipped);
                try {
                    Restore.from(backup, database);
                    assertArrayEquals(content, java.nio.file.Files.readAllBytes(database),
                            "byte " + i + ", bit " + bit);
                    java.nio.file.Files.delete(database);
                    restored++;
                } catch (DatabaseRefused e) {
                    assertFalse(Files.exists(database));
                    refused++;
                }
            }
        }
        // Some bits mean nothing, such as the time in the first ten bytes. No other part has so many.
        assertTrue(restored < 80 && refused > whole.length / stride,
                refused + " refused and " + restored + " restored");
    }

    // An older layout

    @Test
    void anOlderLayoutIsRestoredAsItIsAndUpgradedAtTheNextStart() throws Exception {
        var newer = LayoutTest.layoutWith(LayoutTest.NOTES);
        Restore.from(backup, database, new Files(), newer, UnaryOperator.identity());
        assertEquals(LayoutTest.layoutOf(original), LayoutTest.layoutOf(database));

        LayoutTest.open(database, newer);

        LayoutTest.open(original, newer);
        assertEquals(LayoutTest.layoutOf(original), LayoutTest.layoutOf(database));
        assertEquals(BackupTest.everyRow(original), BackupTest.everyRow(database));
    }

    // Others at the same time

    /** Waits before the given file step. */
    static final class Waits {
        public static void main(String[] arguments) {
            var step = new AtomicInteger();
            var files = new Files(() -> {
                if (step.incrementAndGet() == Integer.parseInt(arguments[2])) {
                    ChildProcess.waitForParent("waiting");
                }
            });
            Restore.from(Path.of(arguments[0]), Path.of(arguments[1]), files, LayoutTest.layoutWith(),
                    UnaryOperator.identity());
        }
    }

    @Test
    void aServerAndASecondRestoreAreRefusedUntilTheRestoreHasEnded() throws Exception {
        var other = temp.resolve("empty.gz");
        SqliteStore.open(temp.resolve("empty.db")).close();
        Backup.make(temp.resolve("empty.db"), other);
        for (var step : List.of(LOCKED, FILE_STEPS)) {
            try (var child = ChildProcess.start(temp.resolve("child"), Waits.class, backup.toString(),
                    database.toString(), String.valueOf(step))) {
                child.await("waiting");
                var inUse = database + ": another Kiblet server or a restore is using this database";
                assertRefused(other, inUse);
                var before = BackupTest.filesIn(folder);
                var server = assertThrows(DatabaseRefused.class, () -> SqliteStore.open(database));
                assertTrue(server.getMessage().startsWith(inUse), server.getMessage());
                assertEquals(before, BackupTest.filesIn(folder));
                child.goOn();
                var result = child.end();
                assertEquals(0, result.exitCode(), result.output());
            }
            assertEquals(BackupTest.everyRow(original), BackupTest.everyRow(database));
            java.nio.file.Files.delete(database);
        }
    }

    // What fails on the way

    @Test
    void afterAFailureAtAnyStepThereIsNoDatabaseOrTheCompleteOne() throws Exception {
        var steps = new AtomicInteger();
        var statements = new Statements();
        restore(new Files(steps::incrementAndGet), statements);
        assertEquals(FILE_STEPS, steps.get());
        java.nio.file.Files.delete(database);
        for (var i = 1; i <= FILE_STEPS; i++) {
            var number = i;
            var step = new AtomicInteger();
            assertFails(i > GIVE_THE_NAME, "file step " + i, new Files(() -> {
                if (step.incrementAndGet() == number) {
                    throw new IOException("made to fail");
                }
            }), new Statements());
        }
        for (var i = 1; i <= statements.seen().size(); i++) {
            assertFails(false, "statement " + i, new Files(), new Statements().before(Statements.fail(i)));
        }
    }

    private void assertFails(boolean hasItsName, String where, Files files, Statements statements) throws Exception {
        var refused = assertThrows(DatabaseRefused.class, () -> restore(files, statements), where);
        assertTrue(refused.getMessage().contains("made to fail"), refused.getMessage());
        var left = BackupTest.filesIn(folder).keySet();
        left.remove("kiblet.db.lock");
        assertEquals(hasItsName ? Set.of("kiblet.db") : Set.of(), left, where);
        if (!hasItsName) {
            restore(new Files(), new Statements());
        }
        assertEquals(BackupTest.everyRow(original), BackupTest.everyRow(database), where);
        java.nio.file.Files.delete(database);
    }

    // Helpers

    private void restore(Files files, Statements statements) {
        Restore.from(backup, database, files, LayoutTest.layoutWith(), statements);
    }

    /** Refused in one line. No file in the folder but the lock is changed, made or removed. */
    private void assertRefused(Path from, String message) throws IOException {
        var before = BackupTest.filesIn(folder);
        before.put("kiblet.db.lock", "");
        var refused = assertThrows(DatabaseRefused.class, () -> Restore.from(from, database));
        assertTrue(refused.getMessage().startsWith(message), refused.getMessage());
        assertEquals(1, refused.getMessage().lines().count());
        var after = BackupTest.filesIn(folder);
        after.put("kiblet.db.lock", "");
        assertEquals(before, after);
    }

    private byte[] unpacked() throws IOException {
        try (var in = new GZIPInputStream(new ByteArrayInputStream(java.nio.file.Files.readAllBytes(backup)))) {
            return in.readAllBytes();
        }
    }

    private void pack(byte[] content) throws IOException {
        var packed = new ByteArrayOutputStream();
        try (var out = new GZIPOutputStream(packed)) {
            out.write(content);
        }
        java.nio.file.Files.write(backup, packed.toByteArray());
    }
}
