// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Rule;
import dev.ocelle.kiblet.core.store.Entry;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Makes a new database and the first {@link Changes} in it, and ends in the next change before or after one of its
 * statements, as a kill would.
 *
 * <p>Nothing here or in the tests that use it shows what a power cut would lose: a killed process leaves
 * everything that it gave to the system, synced or not.
 */
final class CrashChild {

    static final Identity ALICE = new Identity("Alice", Identity.Kind.PERSON);

    /** Everything that the owner can read. */
    record Contents(List<Project> projects, List<Rule> rules, List<Entry> history) {

        static Contents of(Store store) {
            var desk = desk(store);
            return new Contents(desk.projects(), desk.rules(), desk.history());
        }

        /** Opens the database as a server does, and also asks SQLite whether it is sound. */
        static Contents of(Path database) throws Exception {
            Contents contents;
            try (var store = SqliteStore.open(database)) {
                contents = of(store);
            }
            try (var foreign = LayoutTest.foreign(database)) {
                assertEquals(List.of("ok"), LayoutTest.column(foreign, "PRAGMA integrity_check"));
                assertEquals(List.of(), LayoutTest.column(foreign, "PRAGMA foreign_key_check"));
            }
            return contents;
        }

        /** What must be there after so many changes, from a store that has no files. */
        static Contents after(int changes) {
            try (var store = new MemoryStore()) {
                var all = new Changes(store);
                for (var i = 0; i < changes; i++) {
                    all.next();
                }
                return of(store);
            }
        }
    }

    /** An endless row of changes through the core. In an empty store it is the same each time. */
    static final class Changes {

        /** A yes to version 2 while version 1 is in force. */
        static final int APPROVAL = 4;
        /** A yes that replaces another rule as a whole while a newer version of that rule waits. */
        static final int REPLACEMENT = 7;

        private final OwnerDesk desk;
        private int number;
        private Proposal first;
        private Proposal second;
        private Proposal other;

        Changes(Store store) {
            desk = desk(store);
        }

        void next() {
            number++;
            switch ((number - 1) % REPLACEMENT + 1) {
                case 1 -> first = desk.proposeRule(content("one"));
                case 2 -> desk.yes(first.version());
                case 3 -> second = desk.proposeVersion(first.rule(), content("two"));
                case APPROVAL -> desk.yes(second.version());
                case 5 -> desk.proposeVersion(first.rule(), content("three"));
                case 6 -> other = desk.proposeRule(
                        content("other", new Link.Replaces(second.version(), Optional.empty())));
                default -> desk.yes(other.version());
            }
        }

        private Content content(String text, Link... links) {
            return new Content(text + " of change " + number, "because", Priority.P0, new Reach.AllProjects(),
                    Set.of(), Set.of("src/*.java"), List.of(links));
        }
    }

    private CrashChild() {}

    /** Gives the same identifiers and times in the same order for each new desk. */
    static OwnerDesk desk(Store store) {
        var times = new AtomicLong();
        var ids = new AtomicLong();
        return new Kiblet(store, () -> Instant.ofEpochMilli(times.incrementAndGet()),
                () -> new UUID(3, ids.incrementAndGet())).forOwner(ALICE);
    }

    static SqliteStore open(Path database, Statements statements) {
        return new SqliteStore(Database.open(database, new Files(), LayoutTest.layoutWith(), statements));
    }

    /** Arguments: the database, how many changes to confirm first, "before" or "after", the number of the statement. */
    public static void main(String[] arguments) {
        var statements = new Statements();
        var changes = new Changes(open(Path.of(arguments[0]), statements));
        for (var i = 0; i < Integer.parseInt(arguments[1]); i++) {
            changes.next();
        }
        haltAt(statements, arguments[2], Integer.parseInt(arguments[3]));
        changes.next();
    }

    /** Counts from here. {@code when} is "before" or "after". */
    static void haltAt(Statements statements, String when, int target) {
        statements.restart();
        Statements.Step step = (number, sql) -> {
            if (number == target) {
                System.out.println("halted at " + sql);
            }
            Statements.halt(target).at(number, sql);
        };
        if (when.equals("before")) {
            statements.before(step);
        } else {
            statements.after(step);
        }
    }
}
