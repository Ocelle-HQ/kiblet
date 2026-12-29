// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashChild.Changes;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.FutureTask;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BackupWhileWritingTest {

    @TempDir
    Path temp;

    static final class MakesABackup {
        public static void main(String[] arguments) throws IOException {
            ChildProcess.waitForParent("ready");
            Backup.make(Path.of(arguments[0]), Path.of(arguments[1]));
        }
    }

    /** The backup runs in a process of its own: a second handle in this one would drop the locks of the store. */
    @Test
    void aBackupBesideAWritingServerIsTheStateAfterOneChange() throws Exception {
        var database = temp.resolve("kiblet.db");
        var backup = temp.resolve("monday.gz");
        var confirmed = 0;
        int confirmedBefore;
        try (var store = SqliteStore.open(database);
                var child = ChildProcess.start(temp.resolve("child"), MakesABackup.class, database.toString(),
                        backup.toString())) {
            var changes = new Changes(store);
            child.await("ready");
            for (; confirmed < 20; confirmed++) {
                changes.next();
            }
            confirmedBefore = confirmed;
            var end = new FutureTask<>(child::end);
            Thread.ofPlatform().daemon().start(end);
            child.goOn();
            // A change that failed would throw here.
            for (; !end.isDone(); confirmed++) {
                changes.next();
            }
            assertEquals(0, end.get().exitCode(), end.get().output());
        }
        assertTrue(confirmed > confirmedBefore, "nothing was written while the backup was made");

        Restore.from(backup, temp.resolve("restored.db"));
        var restored = Contents.of(temp.resolve("restored.db"));
        var number = restored.history().size();
        assertTrue(confirmedBefore <= number && number <= confirmed, number + " changes in the backup");
        assertEquals(Contents.after(number), restored);
        assertEquals(Contents.after(confirmed), Contents.of(database));
    }
}
