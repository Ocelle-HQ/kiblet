// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AccessCommandsTest {

    private static final String NAME = "Robin Example";
    private static final String FIRST = "fake password one";
    private static final String SECOND = "fake password two";
    private static final Instant BEGIN = Instant.parse("2026-01-05T09:30:00Z");

    static final String DAMAGED = ": the access file failed; nothing was stored. The cause: "
            + "org.sqlite.SQLiteException: [SQLITE_CORRUPT] The database disk image is malformed (database disk image is "
            + "malformed). If the file is damaged, move it away and start the server. Then make the owner account "
            + "and new keys again.";

    private final Passwords passwords = new Passwords(4);
    private final Person person = new Person();
    private Path temp;
    private Path file;
    private long account;

    @BeforeEach
    void prepare(@TempDir Path given) throws IOException {
        temp = given.toRealPath();
        file = temp.resolve("kiblet-access.db");
        account = accountOf(temp);
    }

    @Test
    void theOwnerAccountIsMade() throws IOException {
        person.types(NAME, FIRST, FIRST);
        var before = Instant.now().minusMillis(1);

        var result = run("make-owner");

        assertEquals(0, result.code(), result.errors());
        assertEquals(List.of(
                "Access file: " + file + " (a new one)",
                "The owner account is made: " + file,
                "This file belongs to the account " + Files.getOwner(file).getName()
                        + ". The server must run under the same one."), result.out().lines().toList());
        assertEquals("", result.errors());
        var owner = SqliteAccessStore.open(file).owner().orElseThrow();
        assertEquals(NAME, owner.name());
        assertTrue(passwords.matches(new Secret(FIRST), owner.passwordHash()));
        assertTrue(owner.passwordSetAt().isAfter(before) && !owner.passwordSetAt().isAfter(Instant.now()));
        assertFalse(Files.exists(temp.resolve("kiblet.db")));
        assertEquals(List.of("shown", "hidden", "hidden"), person.asked);
    }

    /** As after a first start of the server. */
    @Test
    void theAccountOfTheComputerIsNamedOnlyForANewFile() {
        SqliteAccessStore.open(file);
        person.types(NAME, FIRST, FIRST);

        assertEquals(List.of("Access file: " + file, "The owner account is made: " + file),
                run("make-owner").out().lines().toList());
    }

    @Test
    void theSettingNamesAnotherFile() {
        var other = temp.resolve("other");
        person.types(NAME, FIRST, FIRST);

        assertEquals(0, run("make-owner", "--kiblet.access-file=" + other).code());

        assertTrue(SqliteAccessStore.open(other).owner().isPresent());
        assertFalse(Files.exists(file));
    }

    @Test
    void theSettingsAreReadFromAFileAsTheServerDoes() throws IOException {
        var other = temp.resolve("from-a-file.db");
        var settings = Files.writeString(temp.resolve("application.properties"),
                "folder=" + temp + "\nkiblet.access-file=${folder}/from-a-file.db\n");
        person.types(NAME, FIRST, FIRST);

        var result = run("make-owner", "--spring.config.additional-location=file:" + settings);

        assertEquals(0, result.code(), result.errors());
        assertTrue(Files.exists(other));
    }

    @Test
    void aNewPasswordEndsAllSignInsAndKeepsKeys() throws IOException {
        ownerWithSignInAndKey();
        person.types(SECOND, SECOND);

        var result = run("new-password");

        assertEquals(0, result.code(), result.errors());
        assertEquals(List.of("The new password is set, and all sign-ins have ended: " + file),
                result.out().lines().toList());
        var store = SqliteAccessStore.open(file);
        var owner = store.owner().orElseThrow();
        assertEquals(NAME, owner.name());
        assertTrue(passwords.matches(new Secret(SECOND), owner.passwordHash()));
        assertFalse(passwords.matches(new Secret(FIRST), owner.passwordHash()));
        assertTrue(owner.passwordSetAt().isAfter(BEGIN));
        assertEquals(List.of(), store.signIns());
        assertEquals(Optional.empty(), store.keys(new ProjectId("demo")).getFirst().withdrawnAt());
        assertEquals(List.of("hidden", "hidden"), person.asked);
    }

    // Refusals

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void withoutATerminalNothingIsAsked(String command) throws IOException {
        if (command.equals("new-password")) {
            ownerWithSignInAndKey();
        }
        person.isThere = false;
        person.types(command.equals("make-owner") ? List.of(NAME, FIRST, FIRST) : List.of(FIRST, FIRST));

        assertRefused("The password is asked on a terminal, and there is none here. In a container, open one, for "
                + "example with: docker exec -it <container> java -jar kiblet-server.jar " + command, command);
        assertEquals(List.of(), person.asked);
    }

    /** The tests run without a terminal, and what is on standard input is not looked at. */
    @Test
    void theRealTerminalIsNoPipe() {
        var terminal = Terminal.ofThisComputer();

        assertFalse(terminal.isThere());
        var err = new ByteArrayOutputStream();
        assertEquals(1, Commands.ofThisComputer().run(
                new String[] {"make-owner", "--kiblet.access-file=" + file}, System.out, new PrintStream(err)));
        assertTrue(err.toString(StandardCharsets.UTF_8).startsWith("The password is asked on a terminal"));
        assertFalse(Files.exists(file));
    }

    @Test
    void aSecondOwnerIsRefused() throws IOException {
        ownerWithSignInAndKey();
        person.types("Kim Example", SECOND, SECOND);

        assertRefused(file + ": there is an owner account already. new-password sets a new password.", "make-owner");
        assertEquals(List.of(), person.asked);
    }

    @Test
    void anOwnerThatIsMadeWhileTheQuestionsAreAskedStays() throws IOException {
        SqliteAccessStore.open(file);
        person.types("Kim Example", SECOND, SECOND);
        person.meanwhile = () -> SqliteAccessStore.open(file).makeOwner(new OwnerAccount(NAME, "made-up hash", BEGIN));

        assertRefusal(file + ": there is an owner account already. new-password sets a new password.", "make-owner");

        assertEquals(NAME, SqliteAccessStore.open(file).owner().orElseThrow().name());
    }

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void aDamagedFileIsNamedWithTheCause(String command) throws IOException {
        damaged(file);
        person.types(SECOND, SECOND);

        assertRefused(file + DAMAGED, command);
    }

    /** The first page is good, and all others are not. */
    static Path damaged(Path file) throws IOException {
        SqliteAccessStore.open(file);
        var bytes = Files.readAllBytes(file);
        Arrays.fill(bytes, 4096, bytes.length, (byte) 0xFF);
        return Files.write(file, bytes);
    }

    @Test
    void aNewPasswordNeedsTheFile() throws IOException {
        person.types(FIRST, FIRST);

        assertRefused(noOwner(), "new-password");
        assertEquals(List.of(), person.asked);
    }

    @Test
    void aNewPasswordNeedsAnAccountInTheFile() throws IOException {
        SqliteAccessStore.open(file);
        person.types(FIRST, FIRST);

        assertRefused(noOwner(), "new-password");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 14, 73})
    void aPasswordThatBreaksTheRuleIsRefused(int length) throws IOException {
        var password = "x".repeat(length);
        person.types(NAME, password, password);
        assertRefused("The password needs at least 15 characters and at most 72 bytes.", "make-owner");

        ownerWithSignInAndKey();
        person.types(password, password);
        assertRefused("The password needs at least 15 characters and at most 72 bytes.", "new-password");
    }

    @Test
    void twoDifferentPasswordsAreRefused() throws IOException {
        var message = "The two passwords are not the same. Type the same one twice.";
        person.types(NAME, FIRST, SECOND);
        assertRefused(message, "make-owner");

        ownerWithSignInAndKey();
        person.types(SECOND, FIRST);
        assertRefused(message, "new-password");
    }

    /** Without a UTF-8 character set the terminal gives U+FFFD for each byte of such a letter. */
    @Test
    void whatTheTerminalCouldNotReadIsRefused() throws IOException {
        var message = "Not every letter that was typed could be read. Set a UTF-8 character set, for example "
                + "LC_ALL=C.UTF-8, and in a container: docker exec -it -e LC_ALL=C.UTF-8 <container> ...";
        var unread = "f\uFFFD\uFFFDke password one";
        person.types("Zo\uFFFD\uFFFD", FIRST, FIRST);
        assertRefused(message, "make-owner");
        person.types(NAME, unread, unread);
        assertRefused(message, "make-owner");

        ownerWithSignInAndKey();
        person.types(unread, unread);
        assertRefused(message, "new-password");
        // Also when it is too short, so that the remedy is shown first.
        person.types("\uFFFD", "\uFFFD");
        assertRefused(message, "new-password");
    }

    @Test
    void theCommandsOfThisComputerUseTheSlowHash() {
        assertTrue(Commands.ofThisComputer().passwords.hash(new Secret(FIRST)).startsWith("$2a$12$"));
    }

    @Test
    void aNameHasAtMost100Characters() throws IOException {
        var smile = "\uD83D\uDE00";
        person.types(smile.repeat(101), FIRST, FIRST);
        assertRefused("The name is longer than 100 characters.", "make-owner");

        person.types(smile.repeat(100), FIRST, FIRST);
        assertEquals(0, run("make-owner").code());
    }

    @Test
    void aNameThatTheCoreRefusesIsRefused() throws IOException {
        for (var name : List.of("", " ", "\u200D")) {
            person.types(name, FIRST, FIRST);
            assertRefused("The name has nothing in it that can be seen.", "make-owner");
        }
        person.types("Robin\u202EExample", FIRST, FIRST);
        assertRefused("The name has a character that cannot be used: U+202E at position 6.", "make-owner");
    }

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void anotherAccountOfTheComputerIsRefused(String command) throws IOException {
        ownerWithSignInAndKey();
        account++;
        person.types(command.equals("make-owner") ? List.of(NAME, SECOND, SECOND) : List.of(SECOND, SECOND));

        assertRefused(file + ": this file belongs to the account " + Files.getOwner(file).getName()
                + ". Run the command under that one.", command);
        assertEquals(List.of(), person.asked);
    }

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void aForeignOrNewerFileIsRefused(String command) throws Exception {
        var typed = command.equals("make-owner") ? List.of(NAME, SECOND, SECOND) : List.of(SECOND, SECOND);
        var foreign = Files.writeString(temp.resolve("notes.txt"), "not an access file");
        person.types(typed);
        assertRefusedWhenOpened(foreign + ": this is not a Kiblet access file. It was left as it is.",
                command, "--kiblet.access-file=" + foreign);

        var rules = temp.resolve("rules.db");
        SqliteStore.open(rules).close();
        person.types(typed);
        assertRefusedWhenOpened(rules + ": this is not a Kiblet access file. It was left as it is.",
                command, "--kiblet.access-file=" + rules);

        // Made by hand: in this process Kiblet has never opened it, as in a command.
        var newer = temp.resolve("newer.db");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + newer);
                var statement = connection.createStatement()) {
            statement.executeUpdate("PRAGMA application_id = " + 0x4B494241);
            statement.executeUpdate("PRAGMA user_version = 99");
        }
        person.types(typed);
        assertRefusedWhenOpened(newer + ": this access file has layout 99, and this Kiblet knows only up to 1. Use a "
                + "newer Kiblet.", command, "--kiblet.access-file=" + newer);
    }

    @Test
    void leftOverFilesOfSqliteAreRefused() throws IOException {
        var journal = Files.writeString(temp.resolve("kiblet-access.db-journal"), "made by the test");
        person.types(NAME, FIRST, FIRST);
        assertRefusedWhenOpened(journal + ": left over from the database that was at " + file
                + ". Put that database back beside them, or move them away.", "make-owner");
        Files.delete(journal);

        ownerWithSignInAndKey();
        var log = Files.writeString(temp.resolve("kiblet-access.db-wal"), "made by the test");
        for (var command : List.of("make-owner", "new-password")) {
            person.types(command.equals("make-owner") ? List.of(NAME, SECOND, SECOND) : List.of(SECOND, SECOND));
            assertRefusedWhenOpened(log + ": Kiblet never makes such a file. It may hold changes that another program "
                    + "made to " + file + ", so keep it. Kiblet does not start beside it.", command);
        }
    }

    @Test
    void aNameThatThisComputerCannotUseIsRefused() throws IOException {
        var before = folder();

        var result = run("make-owner", "--kiblet.access-file=a\0b");

        assertEquals(1, result.code());
        assertTrue(result.errors().contains("cannot use this file name"), result.errors());
        assertEquals(before, folder());
    }

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void aSettingThatCannotBeResolvedIsRefused(String command) throws IOException {
        var before = folder();

        var result = run(command, "--kiblet.access-file=${nothing}");

        assertEquals(1, result.code());
        assertEquals(1, result.errors().lines().count(), result.errors());
        assertTrue(result.errors().contains("nothing"), result.errors());
        assertEquals(before, folder());
    }

    @ParameterizedTest
    @ValueSource(strings = {"make-owner", "new-password"})
    void aPasswordIsNoArgument(String command) throws IOException {
        var before = folder();

        for (var more : List.of(List.of(FIRST), List.of("--kiblet.database=x.db", FIRST), List.of("-p", FIRST))) {
            var args = new ArrayList<>(List.of(command));
            args.addAll(more);
            var result = runExactly(args.toArray(String[]::new));

            assertEquals(2, result.code());
            assertEquals(5, result.errors().lines().count(), result.errors());
            assertFalse(result.errors().contains(FIRST));
        }
        assertEquals(before, folder());
        assertEquals(List.of(), person.asked);
    }

    private String noOwner() {
        return file + ": there is no owner account here. Check the settings kiblet.access-file and kiblet.database, "
                + "or make the account with make-owner.";
    }

    private void assertRefused(String message, String... args) throws IOException {
        var before = folder();
        assertRefusal(message, args);
        assertEquals(before, folder());
    }

    /** An empty lock file may be new. */
    private void assertRefusedWhenOpened(String message, String... args) throws IOException {
        var before = folder();
        assertRefusal(message, args);
        var after = folder();
        after.entrySet().removeIf(entry -> entry.getKey().endsWith(".lock") && entry.getValue().isEmpty()
                && !before.containsKey(entry.getKey()));
        assertEquals(before, after);
    }

    private void assertRefusal(String message, String... args) {
        person.asked.clear();
        var result = run(args);
        assertEquals(List.of(message), result.errors().lines().toList());
        assertEquals(1, result.code());
        if (person.asked.contains("shown")) {
            assertTrue(result.out().matches("Access file: .*\\R"), result.out());
        } else {
            assertEquals("", result.out());
        }
    }

    /** Every file with its bytes: the hash, the sign-ins and the keys are in them. */
    private Map<String, String> folder() throws IOException {
        var files = new TreeMap<String, String>();
        try (var all = Files.list(temp)) {
            for (var path : all.toList()) {
                files.put(path.getFileName().toString(), HexFormat.of().formatHex(Files.readAllBytes(path)));
            }
        }
        return files;
    }

    private void ownerWithSignInAndKey() {
        person.types(NAME, FIRST, FIRST);
        assertEquals(0, run("make-owner").code());
        person.asked.clear();
        var store = SqliteAccessStore.open(file);
        assertTrue(store.newPassword(store.owner().orElseThrow().passwordHash(), BEGIN));
        assertTrue(store.addSignIn(new SignIn(new UUID(0, 1), new Fingerprint("a".repeat(64)), "Test app", BEGIN,
                BEGIN.plusSeconds(60), Optional.empty()), store.owner().orElseThrow().passwordHash()));
        Keys.add(store, new AgentKey(new UUID(0, 2), new Fingerprint("b".repeat(64)), new ProjectId("demo"), "Test key",
                BEGIN, BEGIN.plusSeconds(60), Optional.empty()));
        assertNotEquals(List.of(), store.signIns());
    }

    private static long accountOf(Path path) throws IOException {
        return Integer.toUnsignedLong((int) Files.getAttribute(path, "unix:uid"));
    }

    private record Result(int code, String out, String errors) {}

    /** With the database of this test, so that the default names the access file. */
    private Result run(String... args) {
        var all = new ArrayList<>(List.of(args));
        all.add(1, "--kiblet.database=" + temp.resolve("kiblet.db"));
        return runExactly(all.toArray(String[]::new));
    }

    private Result runExactly(String... args) {
        var out = new ByteArrayOutputStream();
        var err = new ByteArrayOutputStream();
        var code = new Commands(person, () -> account, passwords).run(args,
                new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8));
        return new Result(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    /** Types prepared answers. */
    private static final class Person implements Terminal {

        private final Deque<String> answers = new ArrayDeque<>();
        private final List<String> asked = new ArrayList<>();
        private boolean isThere = true;
        private Runnable meanwhile = () -> {};

        private void types(String... given) {
            types(List.of(given));
        }

        private void types(List<String> given) {
            answers.clear();
            answers.addAll(given);
        }

        @Override
        public boolean isThere() {
            return isThere;
        }

        @Override
        public String ask(String question) {
            asked.add("shown");
            meanwhile.run();
            return answers.remove();
        }

        @Override
        public Secret askHidden(String question) {
            asked.add("hidden");
            return new Secret(answers.remove());
        }
    }
}
