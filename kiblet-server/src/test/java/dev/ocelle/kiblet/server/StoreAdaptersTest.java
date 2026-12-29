// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static dev.ocelle.kiblet.server.AdapterJar.OPENS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import dev.ocelle.kiblet.store.sqlite.DatabaseRefused;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;

/** Which adapter is used, and every refusal. {@link AdapterJarTest} does the same with the packaged server. */
class StoreAdaptersTest {

    private static final String ACME = "com.example.acme.AcmeAdapter";
    private static final String OTHER = "com.example.other.OtherAdapter";
    private static final String NAMED_ACME = "return \"acme\";";

    @TempDir
    private Path temp;

    private Path folder;
    private Path database;
    private Path marks;
    private final Map<String, String> settings = new HashMap<>();
    /** The context class loader of the last question for a setting of an adapter. */
    private ClassLoader inOpen;

    @BeforeEach
    void useAnEmptyFolder() throws IOException {
        folder = Files.createDirectory(temp.resolve("adapters"));
        database = temp.resolve("kiblet.db");
        marks = temp.resolve("marks.txt");
        settings.put("kiblet.adapters", folder.toString());
        settings.put("kiblet.database", database.toString());
        settings.put("acme.marks", marks.toString());
    }

    @Test
    void withoutASettingItIsSqlite() throws Exception {
        settings.remove("kiblet.adapters");

        assertUses("sqlite");

        assertTrue(Files.exists(database));
    }

    @Test
    void anAdapterInTheFolderIsNotUsedUntilItIsNamed() throws Exception {
        acme().writeTo(folder.resolve("acme.jar"));

        assertUses("sqlite");
        assertFalse(Files.exists(marks));
        Files.delete(database);

        settings.put("kiblet.store", "acme");
        settings.put("acme.password", "made-up");
        assertUses("acme");
        assertEquals(List.of("opened with made-up", "closed"), Files.readAllLines(marks));
        assertFalse(Files.exists(database));
    }

    @Test
    void anEmptyFolderAddsNothing() throws Exception {
        assertUses("sqlite");
        Files.delete(database);

        settings.put("kiblet.store", "acme");
        assertEquals("kiblet.store names the storage adapter 'acme', but there is none with this name. There is: "
                + "sqlite. kiblet.adapters gives the folder with adapter jars; it is '" + folder + "'.", refusal());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "SQLite", "sqlite ", "Acme"})
    void namesAreComparedExactly(String name) throws Exception {
        acme().writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", name);

        assertEquals("kiblet.store names the storage adapter '" + name + "', but there is none with this name. "
                + "There is: acme, sqlite. kiblet.adapters gives the folder with adapter jars; it is '" + folder
                + "'.", refusal());
    }

    @Test
    void withoutAFolderTheRefusalSaysSo() {
        settings.remove("kiblet.adapters");
        settings.put("kiblet.store", "acme");

        assertEquals("kiblet.store names the storage adapter 'acme', but there is none with this name. There is: "
                + "sqlite. kiblet.adapters gives the folder with adapter jars; it is not set.", refusal());
    }

    @Test
    void aFolderThatCannotBeReadIsRefused() throws Exception {
        settings.put("kiblet.adapters", "no-such-folder");
        assertEquals("kiblet.adapters names no folder that can be read: 'no-such-folder' ("
                + Path.of("no-such-folder").toAbsolutePath() + ").", refusal());

        var file = Files.createFile(temp.resolve("file"));
        settings.put("kiblet.adapters", file.toString());
        assertEquals("kiblet.adapters names no folder that can be read: '" + file + "' (" + file + ").", refusal());
    }

    @Test
    void anEmptyValueIsNotTheWorkingFolder() {
        settings.put("kiblet.adapters", "");

        assertEquals("kiblet.adapters names no folder that can be read: ''.", refusal());
    }

    @Test
    void aFolderNameThatThisComputerCannotUseIsRefused() {
        settings.put("kiblet.adapters", "adap\0ters");

        var message = refusal();

        assertTrue(message.startsWith("kiblet.adapters: adap\0ters: this computer cannot use this file name."), message);
    }

    @Test
    void aDamagedJarIsRefused() throws Exception {
        var jar = acme().writeTo(folder.resolve("acme.jar"));
        var whole = Files.readAllBytes(jar);
        Files.write(jar, Arrays.copyOf(whole, whole.length / 2));

        var message = refusal();

        assertTrue(message.startsWith(jar + " cannot be read: java.util.zip.ZipException: "), message);
    }

    @Test
    void onlyJarsDirectlyInTheFolderCount() throws Exception {
        Files.writeString(folder.resolve("notes.txt"), "not a jar");
        Files.writeString(folder.resolve("acme.jar.part"), "half a jar");
        acme().writeTo(Files.createDirectory(folder.resolve("old.jar")).resolve("acme.jar"));
        settings.put("kiblet.store", "acme");

        assertTrue(refusal().contains("There is: sqlite."));
    }

    @Test
    void aMissingClassIsRefused() throws Exception {
        var jar = new AdapterJar(temp).announce(ACME).writeTo(folder.resolve("acme.jar"));

        assertEquals("The storage adapter " + ACME + " in " + jar + " cannot be used: java.lang.ClassNotFoundException: "
                + ACME, refusal());
    }

    @Test
    void anAdapterThatCannotBeMadeIsRefusedWithTheRealCause() throws Exception {
        var jar = new AdapterJar(temp).source(ACME, """
                public class AcmeAdapter implements StoreAdapter {
                    public AcmeAdapter() { throw new IllegalStateException("no luck"); }
                    public String name() { return "acme"; }
                    public Store open(Function<String, Optional<String>> settings) { return null; }
                }
                """).announce(ACME).writeTo(folder.resolve("acme.jar"));
        assertEquals("The storage adapter " + ACME + " in " + jar + " cannot be used: java.lang.IllegalStateException: "
                + "no luck", refusal());

        new AdapterJar(temp).source(ACME, """
                public class AcmeAdapter implements StoreAdapter {
                    static final int NUMBER = Integer.parseInt("seven");
                    public String name() { return "acme"; }
                    public Store open(Function<String, Optional<String>> settings) { return null; }
                }
                """).announce(ACME).writeTo(jar);
        assertEquals("The storage adapter " + ACME + " in " + jar + " cannot be used: java.lang.NumberFormatException: "
                + "For input string: \"seven\"", refusal());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "\"\"", "\"Acme\"", "\"-acme\"", "\"acme\\n\"",
            "\"a23456789-123456789-123456789-123456789-123456789-123456789-1234\""})
    void anImproperNameIsRefused(String name) throws Exception {
        var jar = new AdapterJar(temp).adapter(ACME, "return " + name + ";", OPENS)
                .writeTo(folder.resolve("acme.jar"));

        assertEquals("The storage adapter " + ACME + " in " + jar + " cannot be used: its name must have 1 to 63 "
                + "characters, only a-z, 0-9 and hyphens, with a letter or digit first and last.", refusal());
    }

    @Test
    void twoAdaptersWithOneNameAreRefused() throws Exception {
        var first = acme().writeTo(folder.resolve("a.jar"));
        var second = new AdapterJar(temp).adapter(OTHER, NAMED_ACME, OPENS).writeTo(folder.resolve("b.jar"));

        assertEquals("More than one storage adapter has the name 'acme': " + ACME + " in " + first + " and " + OTHER
                + " in " + second + ".", refusal());
    }

    @Test
    void oneAdapterInTwoJarsIsRefused() throws Exception {
        var first = acme().writeTo(folder.resolve("acme-1.jar"));
        var second = Files.copy(first, folder.resolve("acme-2.jar"));

        assertEquals("More than one storage adapter has the name 'acme': " + ACME + " in " + first + " and " + ACME
                + " in " + second + ".", refusal());
    }

    @Test
    void anOutsideAdapterCannotBeSqlite() throws Exception {
        var jar = new AdapterJar(temp).adapter(ACME, "return \"sqlite\";", OPENS).writeTo(folder.resolve("acme.jar"));

        assertEquals("More than one storage adapter has the name 'sqlite': "
                + "dev.ocelle.kiblet.store.sqlite.SqliteAdapter in the server file and " + ACME + " in " + jar + ".",
                refusal());
    }

    @Test
    void aServiceEntryIsReadLikeJavaDoes() throws Exception {
        acme().announce("# a comment").announce("").announce("  " + ACME + "  # again")
                .writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");

        assertUses("acme");
    }

    /** Each mistake hides the ones after it. */
    @Test
    void theChecksHaveAFixedOrder() throws Exception {
        var damaged = Files.writeString(folder.resolve("z.jar"), "not a jar");
        var missing = new AdapterJar(temp).announce(ACME).writeTo(folder.resolve("y.jar"));
        var twice = new AdapterJar(temp).adapter(OTHER, "return \"sqlite\";", OPENS).writeTo(folder.resolve("x.jar"));
        settings.put("kiblet.store", "unknown");

        assertTrue(refusal().startsWith(damaged + " cannot be read"));
        Files.delete(damaged);
        assertTrue(refusal().startsWith("The storage adapter " + ACME));
        Files.delete(missing);
        assertTrue(refusal().startsWith("More than one storage adapter"));
        Files.delete(twice);
        assertTrue(refusal().startsWith("kiblet.store names the storage adapter 'unknown'"));
    }

    @Test
    void aStoreThatDoesNotOpenIsRefused() throws Exception {
        assertDoesNotOpen("throw new IllegalStateException(\"no connection\");",
                "java.lang.IllegalStateException: no connection");
        assertDoesNotOpen("return null;", "it gave none.");
        // Libraries also throw this one with a text only, without a cause.
        assertDoesNotOpen("throw new ExceptionInInitializerError(\"no driver\");",
                "java.lang.ExceptionInInitializerError: no driver");
    }

    @Test
    void aMissingLibraryIsRefused() throws Exception {
        usesALibrary();

        assertEquals("The storage adapter 'acme' cannot open its store: java.lang.NoClassDefFoundError: "
                + "com/example/library/Greeting", refusal());
    }

    @Test
    void anAdapterUsesALibraryBesideIt() throws Exception {
        Files.copy(usesALibrary(), folder.resolve("library.jar"));

        assertUses("acme");
    }

    @Test
    void anAdapterFindsAServiceOfItsOwnInOpen() throws Exception {
        new AdapterJar(temp)
                .adapter(ACME, NAMED_ACME, "ServiceLoader.load(Greeting.class).findFirst().orElseThrow();" + OPENS)
                .source("com.example.acme.Greeting", "public class Greeting {}")
                .file("META-INF/services/com.example.acme.Greeting", "com.example.acme.Greeting")
                .writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");

        assertUses("acme");
    }

    /** The adapter asks the folder's class loader for this class, and gets the server's. */
    @Test
    void aJarCannotReplaceAClassOfTheServer() throws Exception {
        withAChangedProjectId(new AdapterJar(temp)).writeTo(folder.resolve("acme.jar"));

        assertUses("sqlite");
        settings.put("kiblet.store", "acme");
        assertUses("acme");
    }

    /** An adapter that uses {@link ProjectId} in {@code name()}, with a copy that fails when it is loaded. */
    static AdapterJar withAChangedProjectId(AdapterJar jar) {
        return jar.adapter(ACME, "return new ProjectId(\"acme\").value();", OPENS)
                .source("dev.ocelle.kiblet.core.ProjectId", """
                        public record ProjectId(String value) {
                            static final int NUMBER = Integer.parseInt("the changed class");
                        }
                        """);
    }

    @Test
    void theRefusalsOfSqliteStayAsTheyAre() throws Exception {
        settings.put("kiblet.database", Files.writeString(temp.resolve("notes.txt"), "not a database").toString());
        assertThrows(DatabaseRefused.class, this::open);

        settings.put("kiblet.database", "kib\0let.db");
        assertThrows(BadFileName.class, this::open);
    }

    @Test
    void aRefusalClosesTheJars() throws Exception {
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, "settings.apply(\"acme.url\"); return null;")
                .writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");

        refusal();

        assertNotNull(inOpen);
        assertThrows(ClassNotFoundException.class, () -> inOpen.loadClass("com.example.marked.MarkedStore"));
    }

    @Test
    void theEndClosesTheStoreAndThenTheJars() throws Exception {
        // Its close needs a class that was not loaded before, and then fails.
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, """
                return new com.example.marked.MarkedStore(settings) {
                    public void close() { super.close(); Late.fail(); }
                };
                """)
                .source("com.example.acme.Late", """
                        class Late {
                            static void fail() { throw new IllegalStateException("close failed"); }
                        }
                        """)
                .source("com.example.acme.Unused", "class Unused {}")
                .writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");
        var environment = new MockEnvironment() {
            @Override
            public String getProperty(String name) {
                return get(name).orElse(null);
            }
        };
        var configuration = new StoreConfiguration(environment);

        var failure = assertThrows(IllegalStateException.class, configuration::close);

        assertEquals("close failed", failure.getMessage());
        assertEquals(List.of("opened with no password", "closed"), Files.readAllLines(marks));
        assertThrows(ClassNotFoundException.class, () -> inOpen.loadClass("com.example.acme.Unused"));
    }

    private AdapterJar acme() throws IOException {
        return new AdapterJar(temp).adapter(ACME, NAMED_ACME, OPENS);
    }

    /** Puts an adapter into the folder that needs a library, names it, and returns the library. */
    private Path usesALibrary() throws IOException {
        var library = new AdapterJar(temp)
                .source("com.example.library.Greeting", "public class Greeting { public static void say() {} }")
                .writeTo(temp.resolve("library.jar"));
        new AdapterJar(temp).with(library).adapter(ACME, NAMED_ACME, "com.example.library.Greeting.say();" + OPENS)
                .writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");
        return library;
    }

    private void assertDoesNotOpen(String open, String cause) throws IOException {
        new AdapterJar(temp).adapter(ACME, NAMED_ACME, open).writeTo(folder.resolve("acme.jar"));
        settings.put("kiblet.store", "acme");

        assertEquals("The storage adapter 'acme' cannot open its store: " + cause, refusal());
    }

    private void assertUses(String name) throws IOException {
        var opened = open();
        try (var jars = opened.jars(); var store = opened.store()) {
            assertEquals(name, opened.name());
            assertEquals(Optional.empty(), store.ask(new ProjectId("apple"), view -> view.project()));
            assertEquals(name.equals("sqlite"), store instanceof SqliteStore);
        }
    }

    /** The message of a start that is refused before anything is opened. */
    private String refusal() {
        var refused = assertThrows(AdapterRefused.class, this::open);
        assertFalse(Files.exists(database), "a rules database");
        assertFalse(Files.exists(marks), "a store was opened");
        return refused.getMessage();
    }

    private StoreAdapters.Opened open() {
        var before = Thread.currentThread().getContextClassLoader();
        try {
            return StoreAdapters.open(this::get);
        } finally {
            assertSame(before, Thread.currentThread().getContextClassLoader());
        }
    }

    private Optional<String> get(String name) {
        if (name.startsWith("acme.")) {
            inOpen = Thread.currentThread().getContextClassLoader();
        }
        return Optional.ofNullable(settings.get(name));
    }
}
