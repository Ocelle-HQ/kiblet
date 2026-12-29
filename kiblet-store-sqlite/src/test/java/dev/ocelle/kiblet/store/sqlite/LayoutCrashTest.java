// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** An upgrade over two made-up layouts, killed before each of its statements. */
class LayoutCrashTest {

    /** What each layout file runs: BEGIN, the script, the number, COMMIT. */
    private static final int STATEMENTS_OF_ONE_FILE = 4;

    @TempDir
    Path temp;

    /** Opens the database with both made-up layouts and halts before the given statement. */
    static final class Upgrade {
        public static void main(String[] arguments) {
            var statements = new Statements().before(Statements.halt(Integer.parseInt(arguments[1])));
            Database.open(Path.of(arguments[0]), new Files(),
                    LayoutTest.layoutWith(LayoutTest.NOTES, LayoutTest.MARKS), statements);
        }
    }

    @Test
    void aKilledUpgradeLeavesOneWholeLayoutAndTheNextStartGoesOn() throws Exception {
        var layouts = List.of(layout("none.db"), layout("one.db", LayoutTest.NOTES),
                layout("both.db", LayoutTest.NOTES, LayoutTest.MARKS));
        var full = new Statements();
        var counted = temp.resolve("counted.db");
        LayoutTest.open(counted, LayoutTest.layoutWith());
        Database.open(counted, new Files(), LayoutTest.layoutWith(LayoutTest.NOTES, LayoutTest.MARKS), full).close();
        var all = full.seen();
        var before = all.size() - 2 * STATEMENTS_OF_ONE_FILE;
        assertEquals(List.of("BEGIN IMMEDIATE", "COMMIT", "BEGIN IMMEDIATE", "COMMIT"),
                List.of(all.get(before), all.get(before + 3), all.get(before + 4), all.get(before + 7)));

        ChildProcess.forEach(2 * STATEMENTS_OF_ONE_FILE, number -> {
            try {
                var database = temp.resolve("killed-" + number + ".db");
                LayoutTest.open(database, LayoutTest.layoutWith());

                var child = ChildProcess.run(temp.resolve("child-" + number), Upgrade.class, database.toString(),
                        String.valueOf(before + number));

                assertEquals(Statements.HALTED, child.exitCode(), child.output());
                var done = (number - 1) / STATEMENTS_OF_ONE_FILE;
                assertEquals(layouts.get(done), LayoutTest.layoutOf(database), "killed before statement " + number);
                LayoutTest.open(database, LayoutTest.layoutWith(LayoutTest.NOTES, LayoutTest.MARKS));
                assertEquals(layouts.get(2), LayoutTest.layoutOf(database), "after the next start " + number);
            } catch (Exception e) {
                throw new AssertionError("killed before statement " + number, e);
            }
        });
    }

    private List<String> layout(String name, String... files) throws Exception {
        LayoutTest.open(temp.resolve(name), LayoutTest.layoutWith(files));
        return LayoutTest.layoutOf(temp.resolve(name));
    }
}
