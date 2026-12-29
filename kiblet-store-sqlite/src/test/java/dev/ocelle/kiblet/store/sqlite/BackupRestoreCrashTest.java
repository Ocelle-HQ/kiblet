// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A backup and a restore, killed before each file step and, weekly, each statement. What has its name is complete,
 * and the next try works. This does not show that the files are synced in the right order: only a power cut would.
 */
class BackupRestoreCrashTest {

    private static final String BACKUP = "backup";
    private static final String RESTORE = "restore";
    private static final String FILE = "file";
    private static final String STATEMENT = "statement";

    @TempDir
    Path temp;

    private Path original;
    private Path backup;
    private List<String> content;

    @BeforeEach
    void makeABackup() throws Exception {
        original = temp.resolve("original.db");
        backup = temp.resolve("monday.gz");
        BackupTest.fill(original);
        Backup.make(original, backup);
        content = BackupTest.everyRow(original);
    }

    /** Arguments: which command, from, to, "file" or "statement", the number of the step before which it halts. */
    static final class Killed {
        public static void main(String[] arguments) {
            var target = Integer.parseInt(arguments[4]);
            var isFile = arguments[3].equals(FILE);
            var step = new AtomicInteger();
            var files = new Files(() -> {
                if (isFile && step.incrementAndGet() == target) {
                    Runtime.getRuntime().halt(Statements.HALTED);
                }
            });
            run(arguments[0], Path.of(arguments[1]), Path.of(arguments[2]), files,
                    new Statements().before(Statements.halt(isFile ? 0 : target)));
        }
    }

    private static void run(String command, Path from, Path to, Files files, Statements statements) {
        if (command.equals(BACKUP)) {
            Backup.make(from, to, files, LayoutTest.layoutWith(), statements);
        } else {
            Restore.from(from, to, files, LayoutTest.layoutWith(), statements);
        }
    }

    @Test
    void aBackupKilledAtAnyFileStepHasNoNameOrIsComplete() throws Exception {
        assertCompleteOrNotThere(BACKUP, FILE, BackupTest.FILE_STEPS);
    }

    @Test
    void aRestoreKilledAtAnyFileStepHasNoNameOrIsComplete() throws Exception {
        assertCompleteOrNotThere(RESTORE, FILE, RestoreTest.FILE_STEPS);
    }

    /** All of them run before the name is given, so the kills at the file steps show the same. */
    @Tag("weekly")
    @Test
    void aBackupOrRestoreKilledAtAnyStatementHasNoName() throws Exception {
        assertCompleteOrNotThere(BACKUP, STATEMENT, statementsOf(BACKUP, original));
        assertCompleteOrNotThere(RESTORE, STATEMENT, statementsOf(RESTORE, backup));
    }

    private int statementsOf(String command, Path from) {
        var statements = new Statements();
        run(command, from, temp.resolve("counted " + command), new Files(), statements);
        return statements.seen().size();
    }

    private void assertCompleteOrNotThere(String command, String kind, int last) throws Exception {
        ChildProcess.forEach(last, number -> {
            var where = command + " killed at " + kind + " " + number;
            try {
                var folder = java.nio.file.Files.createDirectory(temp.resolve(where));
                var from = java.nio.file.Files.copy(command.equals(BACKUP) ? original : backup,
                        folder.resolve("from"));
                var to = folder.resolve("to");
                var child = ChildProcess.run(temp.resolve("child of " + where), Killed.class, command,
                        from.toString(), to.toString(), kind, String.valueOf(number));
                assertEquals(Statements.HALTED, child.exitCode(), child.output());

                var naming = command.equals(BACKUP) ? BackupTest.LINK : RestoreTest.GIVE_THE_NAME;
                assertEquals(kind.equals(FILE) && number > naming, Files.exists(to));
                if (!Files.exists(to)) {
                    run(command, from, to, new Files(), new Statements());
                }
                assertComplete(command, to);
            } catch (Exception | AssertionError e) {
                throw new AssertionError(where, e);
            }
        });
    }

    private void assertComplete(String command, Path made) throws Exception {
        var database = made;
        if (command.equals(BACKUP)) {
            database = made.resolveSibling("restored.db");
            Restore.from(made, database);
        }
        SqliteStore.open(database).close();
        assertEquals(content, BackupTest.everyRow(database));
    }
}
