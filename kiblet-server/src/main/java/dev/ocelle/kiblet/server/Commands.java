// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.store.sqlite.Backup;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import dev.ocelle.kiblet.store.sqlite.Restore;
import java.io.PrintStream;

/** The two commands of the operator. They start no server. */
final class Commands {

    private static final String USAGE = """
            java -jar kiblet-server.jar
            java -jar kiblet-server.jar backup <database> <backup>
            java -jar kiblet-server.jar restore <backup> <database>""";

    private Commands() {}

    /** Returns the exit code: 0 done, 1 refused with one line on {@code err}, 2 wrong use. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        var command = args.length == 3 ? args[0] : "";
        if (!command.equals("backup") && !command.equals("restore")) {
            err.println(USAGE);
            return 2;
        }
        try {
            var from = BadFileName.path(args[1]);
            var to = BadFileName.path(args[2]);
            if (command.equals("backup")) {
                Backup.make(from, to);
                out.println("Backup made: " + to);
            } else {
                var last = Restore.from(from, to);
                out.println("Restored: " + to);
                out.println(last.map(at -> "The last change in it was made at " + at + " (UTC).")
                        .orElse("There is no change in it yet."));
                out.println("Everything after this backup is undone. Rules that were withdrawn or replaced can be in "
                        + "force again, and projects can be public or private as they were then. Check both before "
                        + "anyone uses them.");
            }
            return 0;
        } catch (DatabaseRefused | BadFileName e) {
            err.println(e.getMessage());
            return 1;
        }
    }
}
