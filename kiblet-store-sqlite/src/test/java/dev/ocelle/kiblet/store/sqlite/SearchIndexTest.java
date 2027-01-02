// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.ALICE;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.rule;
import static dev.ocelle.kiblet.store.sqlite.HistoryGuardTest.version;
import static dev.ocelle.kiblet.store.sqlite.SearchTwins.NO_RULE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Project;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.State;
import dev.ocelle.kiblet.core.store.Act;
import dev.ocelle.kiblet.core.store.VisibleRule;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The rows of the index, and how many of them a question reads. */
class SearchIndexTest {

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final ProjectId BANANA = new ProjectId("banana");
    private static final Reach ALL = new Reach.AllProjects();
    private static final String QUESTION = "kaas boter";
    private static final int MANY = 300;

    @TempDir
    Path temp;

    /** Every word of the index with its row, compared with those that the upgrade gives for the same database. */
    static void assertAsMadeAgain(Path database) throws SQLException {
        try (var foreign = LayoutTest.foreign(database)) {
            var before = words(foreign);
            LayoutTest.execute(foreign, "BEGIN");
            throwAway(foreign);
            assertEquals(List.of(), words(foreign));
            SearchIndex.fill(foreign);
            assertEquals(words(foreign), before, "the words of the index");
            LayoutTest.execute(foreign, "ROLLBACK");
        }
    }

    private static void throwAway(Connection foreign) throws SQLException {
        LayoutTest.execute(foreign, "INSERT INTO search (search) VALUES ('delete-all')");
    }

    private static List<String> words(Connection foreign) throws SQLException {
        LayoutTest.execute(foreign,
                "CREATE VIRTUAL TABLE IF NOT EXISTS temp.words USING fts5vocab(main, search, instance)");
        return LayoutTest.column(foreign, "SELECT doc || ' ' || term FROM temp.words ORDER BY doc, term");
    }

    private List<String> words() throws SQLException {
        try (var foreign = LayoutTest.foreign(temp.resolve("kiblet.db"))) {
            return words(foreign);
        }
    }

    @Test
    void eachActLeavesTheRowsOfTheOnesWhoMayFindByThem() throws Exception {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            make(store, APPLE, false);
            make(store, BANANA, true);
            // Entry 3, so rows 9, 10 and 11.
            propose(store, APPLE, 1, "Kaas", new Reach.OneProject(APPLE), "Melk");
            assertEquals(List.of("9 a_apple_kaas", "9 a_apple_melk", "9 o_kaas", "9 o_melk"), words());
            add(store, new Act.Approved(version(1), Set.of(), Set.of()));
            assertEquals(List.of("10 y_apple_kaas"), words().subList(4, 5));
            add(store, new Act.AllowedInPublic(version(1)));
            assertEquals(List.of("10 y_apple_kaas", "11 p_apple_kaas"), words().subList(4, 6));
            add(store, new Act.Withdrawn(version(1), Optional.empty()));
            assertEquals(List.of("9 a_apple_kaas", "9 a_apple_melk", "9 o_kaas", "9 o_melk"), words());

            // Entry 7. Banana is public since entry 2.
            propose(store, BANANA, 2, "Kaas", ALL);
            assertEquals(List.of("21 a_banana_kaas", "21 b_banana_2_kaas", "21 o_kaas"), words().subList(4, 7));
            add(store, new Act.Approved(version(2), Set.of(), Set.of()));
            assertEquals(List.of("22 y__kaas"), words().subList(7, 8));
            // Entry 9. The owner proposes for nobody in particular.
            add(store, new Act.Proposed(rule(3), version(3), 1, content("Boter", ALL), Optional.empty()));
            assertEquals(List.of("27 o_boter"), words().subList(8, 9));
            // Entry 11. Private since entry 10, and then public since entry 12.
            change(store, BANANA, false);
            propose(store, BANANA, 4, "Ei", ALL);
            change(store, BANANA, true);
            change(store, BANANA, true);
            // Entry 14.
            propose(store, BANANA, 5, "Ei", ALL);
            assertEquals(List.of("33 a_banana_ei", "33 o_ei", "42 a_banana_ei", "42 b_banana_12_ei", "42 o_ei"),
                    words().subList(9, 14));
        }
        assertAsMadeAgain(temp.resolve("kiblet.db"));
    }

    /**
     * issue 28: what a project proposed for another project has no row under a name that it asks, so it counts in no
     * order. The core refuses such a proposal; a store can hold one.
     */
    @Test
    void anOwnProposalForAnotherProjectHasNoRowThatTheProjectAsks() throws Exception {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            make(store, APPLE, false);
            make(store, BANANA, false);
            propose(store, APPLE, 1, "Kaas", new Reach.OneProject(BANANA), "melk");
            assertEquals(List.of("9 o_kaas", "9 o_melk"), words());
        }
        for (var isPublic : List.of(true, false)) {
            assertReadsNoMore(isPublic, store -> proposeMany(store, APPLE, new Reach.OneProject(BANANA)));
        }
    }

    /** The index is a copy: nothing is lost with it. */
    @Test
    void anIndexThatWasThrownAwayIsMadeAgainByTheStepOfTheUpgrade() throws Exception {
        var database = temp.resolve("kiblet.db");
        try (var store = SqliteStore.open(database)) {
            make(store, APPLE, true);
            propose(store, APPLE, 1, "Kaas en boter", ALL, "melk");
        }
        try (var foreign = LayoutTest.foreign(database)) {
            throwAway(foreign);
        }
        try (var store = SqliteStore.open(database)) {
            assertEquals(List.of(), store.ask(ALICE, view -> view.find(QUESTION)));
        }
        try (var foreign = LayoutTest.foreign(database)) {
            LayoutTest.execute(foreign, "BEGIN");
            SearchIndex.fill(foreign);
            LayoutTest.execute(foreign, "COMMIT");
        }
        try (var store = SqliteStore.open(database)) {
            assertEquals(List.of(rule(1)), store.ask(ALICE, view -> view.find("melk")));
            assertEquals(1, store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10)).size());
        }
    }

    /** issue 28: agents do not get search words, so no question of a project reads one, and none takes longer. */
    @Test
    void noQuestionOfAProjectReadsSearchWords() {
        var statements = new Statements();
        try (var store = CrashChild.open(temp.resolve("kiblet.db"), statements)) {
            make(store, APPLE, false);
            propose(store, APPLE, 1, "Kaas", ALL, "melk");
            propose(store, APPLE, 2, "Kaas", ALL, "melk");
            add(store, new Act.Approved(version(1), Set.of(), Set.of()));
            statements.restart();
            store.ask(APPLE, view -> List.of(view.approved(), view.waiting(), view.settled(5), view.rule(rule(1)),
                    view.version(version(2)), view.closedLike("none"), view.alike("melk", NO_RULE, 5)));
            assertEquals(List.of(), statements.seen().stream().filter(sql -> sql.contains("search_word")).toList());
            store.ask(ALICE, view -> view.rule(rule(1)));
            assertTrue(statements.seen().stream().anyMatch(sql -> sql.contains("search_word")),
                    "the statements are not seen");
        }
    }

    /** Small words stand in very many rules, and only another word decides. So the project does not look for them. */
    @Test
    void aProjectAsksTheIndexOnlyForTheWordsThatCount() {
        var matches = new ArrayList<String>();
        try (var store = new SqliteStore(Database.open(temp.resolve("kiblet.db"), new Files(), LayoutTest.layoutWith(),
                real -> recording(real, matches)))) {
            make(store, APPLE, false);
            store.ask(APPLE, view -> view.alike("de kaas en het 設", NO_RULE, 10));
            assertEquals(List.of("\"a_apple_kaas\" *", "\"a_apple_設\""), matches);
            matches.clear();
            store.ask(APPLE, view -> view.alike("de het", NO_RULE, 10));
            assertEquals(List.of("\"a_apple_de\"", "\"a_apple_het\""), matches);
            matches.clear();
            store.ask(ALICE, view -> view.find("de kaas en het 設"));
            assertEquals(List.of("\"o_de\"", "\"o_kaas\" *", "\"o_en\"", "\"o_het\"", "\"o_設\" *"), matches);
        }
    }

    /**
     * Each act leaves a new part of the index, and a question looks for its words in every part. With the merge there
     * are at most 3 here. Without it there are up to 15, because FTS5 itself waits for 16.
     */
    @Test
    void theIndexStaysInFewPartsAfterManyActs() throws Exception {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            make(store, APPLE, false);
            var most = 0;
            for (var number = 1; number <= 200; number++) {
                propose(store, APPLE, number, QUESTION + " number" + number, ALL);
                most = Math.max(most, parts());
            }
            assertTrue(most <= 6, most + " parts");
        }
    }

    private int parts() throws SQLException {
        try (var foreign = LayoutTest.foreign(temp.resolve("kiblet.db"))) {
            return Integer.parseInt(
                    LayoutTest.column(foreign, "SELECT count(DISTINCT segid) FROM search_idx").getFirst());
        }
    }

    /** issue 28: the state is read for rules that fit equally well, and else not. */
    @Test
    void theStateIsAskedOnceAndOnlyBetweenEquals() {
        var statements = new Statements();
        try (var store = CrashChild.open(temp.resolve("kiblet.db"), statements)) {
            make(store, APPLE, false);
            propose(store, APPLE, MANY + 2, QUESTION, ALL);
            propose(store, APPLE, MANY + 3, QUESTION + " melk", ALL);
            assertEquals(List.of(0L, 0L), questionsForStates(store, statements, QUESTION + " melk"));
            proposeMany(store, BANANA, new Reach.OneProject(BANANA));
            propose(store, APPLE, MANY + 1, QUESTION, ALL);
            assertEquals(List.of(1L, 1L), questionsForStates(store, statements, QUESTION));
        }
    }

    private static List<Long> questionsForStates(SqliteStore store, Statements statements, String question) {
        statements.restart();
        store.ask(APPLE, view -> view.alike(question, NO_RULE, 10));
        var ofTheProject = statements.seen().stream().filter(Proposals.STANDING_OF_RULES::equals).count();
        store.ask(ALICE, view -> view.find(question));
        return List.of(ofTheProject, statements.seen().stream().filter(SearchIndex.STATES::equals).count());
    }

    /** issue 28: the one that waits was stored first, so only its state puts it before those that have ended. */
    @Test
    void amongEqualsWhatWaitsComesBeforeWhatHasEnded() {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            make(store, APPLE, false);
            IntStream.rangeClosed(1, 4).forEach(number -> propose(store, APPLE, number, QUESTION, ALL));
            add(store, new Act.Approved(version(2), Set.of(), Set.of()));
            add(store, new Act.Withdrawn(version(2), Optional.empty()));
            add(store, new Act.Proposed(rule(3), version(5), 2, content(QUESTION, ALL), Optional.of(version(3))));
            add(store, new Act.Rejected(version(4)));
            assertEquals(List.of(State.WAITING, State.REJECTED, State.OUTDATED, State.WITHDRAWN), statesFound(store));
            // Its version 9 was rejected and its version 10 waits. As a text, 9 comes after 10.
            propose(store, APPLE, 6, QUESTION, ALL);
            IntStream.rangeClosed(2, 10).forEach(number -> {
                add(store, new Act.Rejected(version(number + 4)));
                store.change(APPLE, changes -> {
                    changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(rule(6), version(number + 5),
                            number, content(QUESTION, ALL), Optional.empty()));
                    return number;
                });
            });
            assertEquals(List.of(State.WAITING, State.WAITING, State.REJECTED, State.OUTDATED, State.WITHDRAWN),
                    statesFound(store));
            // Of two that wait, the one stored last. If Kiblet took this one for rejected, it would come second.
            assertEquals(rule(6), store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10)).getFirst().id());
        }
    }

    private static List<State> statesFound(SqliteStore store) {
        return store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10)).stream()
                .map(rule -> rule.versions().getFirst().state()).toList();
    }

    /** A common word is in every rule. A statement for each of them made a proposal slow. */
    @Test
    void howManyStatementsAQuestionNeedsDoesNotGrowWithWhatItFinds() {
        var statements = new Statements();
        try (var store = CrashChild.open(temp.resolve("kiblet.db"), statements)) {
            make(store, APPLE, false);
            IntStream.rangeClosed(1, 10).forEach(number -> propose(store, APPLE, MANY + number, QUESTION, ALL));
            var few = statementsOfQuestions(store, statements, 10);
            proposeMany(store, APPLE, ALL);
            assertEquals(few, statementsOfQuestions(store, statements, MANY + 10));
        }
    }

    /** The ten rules that a project sees, and all that the owner finds. */
    private static List<Integer> statementsOfQuestions(SqliteStore store, Statements statements, int all) {
        statements.restart();
        assertEquals(10, store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10)).size());
        var ofTheProject = statements.seen().size();
        statements.restart();
        assertEquals(all, store.ask(ALICE, view -> view.find(QUESTION)).size());
        return List.of(ofTheProject, statements.seen().size());
    }

    /** What a call has read is not read twice, but what the call has changed since is. */
    @Test
    void aQuestionAfterAChangeInTheSameCallSeesTheChange() {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            make(store, APPLE, false);
            propose(store, APPLE, 1, QUESTION, ALL);
            var states = store.change(APPLE, changes -> {
                assertEquals(1, changes.waiting().size());
                changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(rule(2), version(2), 1,
                        content(QUESTION, ALL), Optional.of(version(1))));
                return changes.alike(QUESTION, NO_RULE, 10).stream()
                        .map(rule -> rule.versions().getFirst().state()).toList();
            });
            assertEquals(List.of(State.WAITING, State.OUTDATED), states);
        }
    }

    /**
     * issue 28: how long a question takes does not tell a public project what it proposed before it became public. The
     * steps of SQLite do not count what FTS5 reads, so this counts the rows of the words that are asked.
     */
    @Test
    void aPublicProjectReadsNothingFromBeforeItBecamePublic() throws Exception {
        assertReadsNoMore(true, store -> {
            change(store, APPLE, false);
            proposeMany(store, APPLE, ALL);
            change(store, APPLE, true);
        });
        // What the asker once had for itself is still there. A question for it would show.
        assertNotEquals(rowsOf("\"a_apple_kaas\"", "without.db"), rowsOf("\"a_apple_kaas\"", "with.db"),
                "the rows are not counted");
    }

    @Test
    void theProposalsOfOthersAreNotRead() throws Exception {
        for (var isPublic : List.of(true, false)) {
            assertReadsNoMore(isPublic, store -> proposeMany(store, BANANA, ALL));
        }
    }

    @Test
    void aPublicProjectReadsNothingOfAYesWithoutAPermission() throws Exception {
        assertReadsNoMore(true, store -> {
            proposeMany(store, BANANA, ALL);
            approveMany(store);
        });
    }

    @Test
    void aPrivateProjectReadsNothingOfTheRulesOfAnotherProject() throws Exception {
        assertReadsNoMore(false, store -> {
            proposeMany(store, BANANA, new Reach.OneProject(BANANA));
            approveMany(store);
        });
    }

    /**
     * issue 28: each word that is asked takes time. A public project may not see from it that there is a yes which it
     * does not get.
     */
    @Test
    void aPublicProjectAsksForTheSameWordsWhenThereIsAYesThatItDoesNotGet() throws Exception {
        for (var reach : List.of(ALL, new Reach.OneProject(APPLE))) {
            var asked = new ArrayList<List<String>>();
            for (var hasAYes : List.of(false, true)) {
                var database = temp.resolve("kiblet.db");
                java.nio.file.Files.deleteIfExists(database);
                var matches = new ArrayList<String>();
                try (var store = new SqliteStore(Database.open(database, new Files(), LayoutTest.layoutWith(),
                        real -> recording(real, matches)))) {
                    make(store, APPLE, true);
                    add(store, new Act.Proposed(rule(1), version(1), 1, content(QUESTION, reach), Optional.empty()));
                    if (hasAYes) {
                        add(store, new Act.Approved(version(1), Set.of(), Set.of()));
                    }
                    assertEquals(List.of(), store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10)));
                }
                assertFalse(matches.isEmpty(), "no word was recorded");
                asked.add(matches);
            }
            assertEquals(asked.getFirst(), asked.getLast(), "the words that apple asks for, reach: " + reach);
        }
    }

    /** A question of apple reads as many rows as in a database without what {@code hide} adds; the owner reads more. */
    private void assertReadsNoMore(boolean isPublic, Consumer<SqliteStore> hide) throws Exception {
        var asked = new ArrayList<Long>();
        var ofTheOwner = new ArrayList<Long>();
        for (var name : List.of("without.db", "with.db")) {
            var database = temp.resolve(name);
            java.nio.file.Files.deleteIfExists(database);
            var matches = new ArrayList<String>();
            try (var store = new SqliteStore(Database.open(database, new Files(), LayoutTest.layoutWith(),
                    real -> recording(real, matches)))) {
                make(store, APPLE, isPublic);
                make(store, BANANA, false);
                if (name.equals("with.db")) {
                    hide.accept(store);
                }
                propose(store, APPLE, MANY + 1, QUESTION, ALL);
                add(store, new Act.Proposed(rule(MANY + 2), version(MANY + 2), 1, content(QUESTION, ALL),
                        Optional.empty()));
                add(store, new Act.Approved(version(MANY + 2), Set.of(), Set.of()));
                add(store, new Act.AllowedInPublic(version(MANY + 2)));

                var found = store.ask(APPLE, view -> view.alike(QUESTION, NO_RULE, 10));
                assertEquals(List.of(rule(MANY + 2), rule(MANY + 1)), found.stream().map(VisibleRule::id).toList());
                assertFalse(matches.isEmpty(), "no word was recorded");
                asked.add(rowsOf(matches, name));
                matches.clear();
                store.ask(ALICE, view -> view.find(QUESTION));
                ofTheOwner.add(rowsOf(matches, name));
            }
        }
        assertEquals(asked.getFirst(), asked.getLast(), "the rows that apple reads, public: " + isPublic);
        assertEquals(ofTheOwner.getFirst() + 2 * MANY, ofTheOwner.getLast(), "the rows are not counted");
    }

    /** Notes what each question to the index is bound to. */
    private static Connection recording(Connection real, List<String> matches) {
        return proxy(Connection.class, real, (name, arguments, result) -> {
            if (!name.equals("prepareStatement") || !((String) arguments[0]).contains("MATCH")) {
                return result;
            }
            return proxy(PreparedStatement.class, (PreparedStatement) result, (setter, values, done) -> {
                if (setter.equals("setObject")) {
                    matches.add((String) values[1]);
                }
                return done;
            });
        });
    }

    private interface Seen {
        Object after(String method, Object[] arguments, Object result);
    }

    private static <T> T proxy(Class<T> type, T real, Seen seen) {
        return type.cast(Proxy.newProxyInstance(SearchIndexTest.class.getClassLoader(), new Class<?>[] {type},
                (self, method, arguments) -> {
                    try {
                        return seen.after(method.getName(), arguments, method.invoke(real, arguments));
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                }));
    }

    private long rowsOf(List<String> matches, String database) throws SQLException {
        long rows = 0;
        for (var match : matches) {
            rows += rowsOf(match, database);
        }
        return rows;
    }

    /** How many rows have the word, or a word with this beginning. */
    private long rowsOf(String match, String database) throws SQLException {
        var word = match.substring(1, match.lastIndexOf('"'));
        try (var foreign = LayoutTest.foreign(temp.resolve(database))) {
            LayoutTest.execute(foreign, "CREATE VIRTUAL TABLE temp.counted USING fts5vocab(main, search, row)");
            return Long.parseLong(LayoutTest.column(foreign, "SELECT coalesce(sum(doc), 0) FROM temp.counted WHERE "
                    + (match.endsWith("*") ? "substr(term, 1, " + word.length() + ")" : "term") + " = '" + word + "'")
                    .getFirst());
        }
    }

    private static void proposeMany(SqliteStore store, ProjectId project, Reach reach) {
        store.change(project, changes -> {
            IntStream.rangeClosed(1, MANY).forEach(number -> changes.propose(Instant.EPOCH, ALICE.person(),
                    new Act.Proposed(rule(number), version(number), 1, content(QUESTION, reach), Optional.empty())));
            return null;
        });
    }

    private static void approveMany(SqliteStore store) {
        HistoryGuardTest.addAll(store, IntStream.rangeClosed(1, MANY)
                .<Act>mapToObj(number -> new Act.Approved(version(number), Set.of(), Set.of())).toList());
    }

    private static void make(SqliteStore store, ProjectId project, boolean isPublic) {
        add(store, new Act.ProjectMade(new Project(project, "name", isPublic, Set.of())));
    }

    private static void change(SqliteStore store, ProjectId project, boolean isPublic) {
        add(store, new Act.ProjectChanged(new Project(project, "name", isPublic, Set.of())));
    }

    private static void propose(SqliteStore store, ProjectId project, int number, String text, Reach reach,
            String... searchWords) {
        store.change(project, changes -> {
            changes.propose(Instant.EPOCH, ALICE.person(), new Act.Proposed(rule(number), version(number), 1,
                    content(text, reach), Optional.empty(), List.of(searchWords)));
            return null;
        });
    }

    private static Content content(String text, Reach reach) {
        return new Content(text, "", Priority.P0, reach, Set.of(), Set.of(), List.of());
    }

    private static void add(SqliteStore store, Act act) {
        HistoryGuardTest.addAll(store, List.of(act));
    }
}
