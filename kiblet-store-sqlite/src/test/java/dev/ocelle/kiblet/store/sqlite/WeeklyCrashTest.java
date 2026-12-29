// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.store.sqlite.CrashChild.Changes;
import dev.ocelle.kiblet.store.sqlite.CrashChild.Contents;
import java.nio.file.Path;
import java.time.Duration;
import java.util.SplittableRandom;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Kills at random moments. What a power cut would lose is not shown here either. */
@Tag("weekly")
class WeeklyCrashTest {

    private static final int KILLS = 200;
    private static final long LONGEST_WAIT_MICROS = 100_000;

    @TempDir
    Path temp;

    /** Changes a new database without end, and prints a line before and after each change. */
    static final class Writes {
        public static void main(String[] arguments) {
            var changes = new Changes(SqliteStore.open(Path.of(arguments[0])));
            for (var i = 1; ; i++) {
                System.out.println("begin " + i);
                changes.next();
                System.out.println("done " + i);
            }
        }
    }

    @Test
    void aKillAtAnyMomentLeavesTheLastConfirmedChangeOrTheOneAfterIt() throws Exception {
        var given = System.getProperty("seed");
        var seed = given == null ? ThreadLocalRandom.current().nextLong() : Long.parseLong(given);
        System.out.println("Kills at random moments, seed=" + seed);
        var waits = new SplittableRandom(seed).longs(KILLS, 0, LONGEST_WAIT_MICROS).toArray();
        var kills = new AtomicInteger();
        var inAChange = new AtomicInteger();

        ChildProcess.forEach(KILLS, number -> {
            try {
                var database = temp.resolve(number + ".db");
                String output;
                try (var child = ChildProcess.start(temp.resolve("child-" + number), Writes.class,
                        database.toString())) {
                    child.await("done 1");
                    Thread.sleep(Duration.ofNanos(waits[number - 1] * 1_000));
                    child.kill();
                    var result = child.end();
                    assertEquals(128 + 9, result.exitCode(), result.output());
                    output = result.output();
                }
                var begun = count(output, "begin ");
                var confirmed = count(output, "done ");

                var found = Contents.of(database);

                var stored = found.history().size();
                assertTrue(stored == confirmed || stored == confirmed + 1 && begun == stored,
                        stored + " changes stored, " + begun + " begun, " + confirmed + " confirmed");
                assertEquals(Contents.after(stored), found);
                kills.incrementAndGet();
                if (begun > confirmed) {
                    inAChange.incrementAndGet();
                }
            } catch (Exception | AssertionError e) {
                throw new AssertionError("kill " + number + ", seed=" + seed, e);
            }
        });

        System.out.println(kills + " kills, " + inAChange + " of them in a change that was not confirmed");
        assertEquals(KILLS, kills.get());
        assertTrue(inAChange.get() > 0, "no kill hit a change");
    }

    private static int count(String output, String start) {
        return (int) output.lines().filter(line -> line.startsWith(start)).count();
    }
}
