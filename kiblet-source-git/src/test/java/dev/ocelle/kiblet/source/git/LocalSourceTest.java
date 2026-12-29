// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.Sources.assertFails;
import static dev.ocelle.kiblet.source.git.Sources.files;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.FileAt.UnreadableFile;
import dev.ocelle.kiblet.core.source.FileAt.Why;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.source.git.TestRepository.Node;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.util.SystemReader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** A repository on this computer, and the walk through its folders. */
class LocalSourceTest {

    @TempDir
    Path temp;

    private Path folder;
    private TestRepository repository;

    @BeforeEach
    void makeRepository() throws IOException {
        folder = temp.resolve("rules.git");
        repository = TestRepository.bare(folder);
    }

    @AfterEach
    void close() {
        repository.close();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void theSourceIsOnlyRead(boolean bare) throws Exception {
        var place = temp.resolve("place");
        try (var other = bare ? TestRepository.bare(place) : TestRepository.withWorkingFolder(place)) {
            other.write("docs/a.md", "a");
            var before = everything(place);

            assertEquals(List.of(new TextFile("docs/a.md", "a")), files(source(place, "main", "docs")));

            // Also the times of the folders: a file that was there for a moment changes them.
            assertEquals(before, everything(place));
            assertFalse(Files.exists(temp.resolve("copies")));
        }
    }

    /** JGit would measure a file system once in a process, with files that it writes next to those it reads. */
    @Test
    void alsoTheFirstReadingOfAProcessWritesNothing() throws Exception {
        repository.write("docs/a.md", "a");
        var before = everything(folder);

        var child = ReadingChild.start(temp.resolve("copies"), folder);
        var output = new String(child.getInputStream().readAllBytes(), UTF_8);
        assertEquals(0, child.waitFor(), output);

        assertTrue(output.contains("docs/a.md"), output);
        assertEquals(before, everything(folder));
    }

    @Test
    void theSettingsOfThisComputerAreNotRead() throws Exception {
        source(folder, "main", "docs");
        var system = SystemReader.getInstance();

        assertEquals(Set.of(), system.getUserConfig().getSections());
        assertEquals(Set.of(), system.getSystemConfig().getSections());
        assertEquals(Set.of(), system.getJGitConfig().getSections());
        assertEquals(null, system.getenv("PATH"));
    }

    @Test
    void aBranchMayLookLikeAnOptionOrHaveTheNameOfATag() throws Exception {
        repository.write("refs/heads/--upload-pack=x", List.of());
        var option = repository.commit("refs/heads/--upload-pack=x", docs(blob("a.md", "option")));
        repository.commit("refs/tags/main", docs(blob("a.md", "tag")));
        var main = repository.commit(TestRepository.MAIN, docs(blob("a.md", "main")));

        assertEquals(option.name(), revision("--upload-pack=x"));
        assertEquals(main.name(), revision("main"));
        assertFails(Failure.NO_BRANCH, source(folder, "refs/heads/main", "docs"));
    }

    @Test
    void aNameThatCannotBeUsedIsShownWithPercentSigns() throws Exception {
        var file = blob("x", "text").getValue();
        var tree = new Node(FileMode.TREE, repository.tree(List.of(Map.entry("a.md", file))));
        repository.commit(TestRepository.MAIN, docs(
                Map.entry("\u00C3(\u00E4\u00C3\u00A4.md", file),
                Map.entry("\u00C2\u0085\u007F\n.md", file),
                Map.entry("cut\u00F0\u009F.md", file),
                Map.entry(".", tree), Map.entry("..", tree), Map.entry("...", tree), Map.entry(".md", file)));

        assertEquals(Set.of(bad("docs/%C3(%E4\u00E4.md"), bad("docs/%C2%85%7F%0A.md"), bad("docs/cut%F0%9F.md"),
                bad("docs/%2E/a.md"), bad("docs/%2E%2E/a.md"),
                new TextFile("docs/.../a.md", "text"), new TextFile("docs/.md", "text")),
                Set.copyOf(files(source(folder, "main", "docs"))));
    }

    @Test
    void theSamePathTwiceEndsTheReading() throws Exception {
        repository.commit(TestRepository.MAIN, docs(blob("a.md", "one"), blob("a.md", "two")));

        assertFails(Failure.OTHER, source(folder, "main", "docs"));
    }

    @Test
    void anEntryOfAnUnknownKindIsPassedOver() throws Exception {
        var file = blob("x", "text").getValue();
        repository.commit(TestRepository.MAIN, docs(
                Map.entry("a.md", new Node(FileMode.EXECUTABLE_FILE, file.id())),
                Map.entry("b.md", new Node(FileMode.fromBits(0160001), file.id()))));

        assertEquals(List.of(new TextFile("docs/a.md", "text")), files(source(folder, "main", "docs")));
    }

    /** Ten folders in each folder, all the same one: few bytes, and 10^9 paths. */
    @Test
    void aTreeWithEndlessPathsEndsAtTheLimit() throws Exception {
        var tree = repository.tree(List.of(blob("a.md", "text")));
        for (var level = 0; level < 9; level++) {
            var same = new Node(FileMode.TREE, tree);
            tree = repository.tree(Stream.of("0123456789".split("")).map(name -> Map.entry(name, same)).toList());
        }
        repository.commit(TestRepository.MAIN, docs(Map.entry("many", new Node(FileMode.TREE, tree))));

        var limits = new Limits(1, Duration.ofSeconds(40), Integer.MAX_VALUE, Long.MAX_VALUE, 10_000);
        assertFails(Failure.TOO_MUCH, source(limits, folder, "main", "docs"));
        assertEquals(1_000_000, Limits.of(1, Duration.ZERO).entries());
    }

    @Test
    void aTreeHasAtMostFiftyLevels() throws Exception {
        commitDeep("d", Walk.MOST_LEVELS);
        assertEquals(1, files(source(folder, "main", ".")).size());

        commitDeep("d", Walk.MOST_LEVELS + 1);
        assertFails(Failure.TOO_MUCH, source(folder, "main", "."));
    }

    @Test
    void aPathIsAtMostFourKibibytesLong() throws Exception {
        commitDeep("d".repeat(1000), 5);
        assertEquals(1, files(source(folder, "main", ".")).size());

        commitDeep("d".repeat(1100), 5);
        assertFails(Failure.TOO_MUCH, source(folder, "main", "."));
    }

    @Test
    void aBrokenRepositoryIsAFailure() throws Exception {
        var gone = ObjectId.fromString("1234567890123456789012345678901234567890");
        repository.commit(TestRepository.MAIN, docs(Map.entry("a.md", new Node(FileMode.REGULAR_FILE, gone))));

        var failed = assertFails(Failure.OTHER, source(folder, "main", "docs"));
        assertEquals("The repository cannot be read (MissingObjectException).", failed.getMessage());
    }

    /** Git refuses such a branch. JGit would pass over the file and give the older entry of "packed-refs". */
    @ParameterizedTest
    @ValueSource(strings = {"", "garbage"})
    void aDamagedBranchFileIsAFailureAndNotTheOlderEntry(String damaged) throws Exception {
        var old = repository.write("docs/a.md", "old");
        var file = folder.resolve("refs/heads/main");
        Files.writeString(folder.resolve("packed-refs"), "# pack-refs with: peeled fully-peeled sorted \n" + old
                + " refs/heads/main\n");
        Files.delete(file);
        assertEquals(old, revision("main"));

        Files.writeString(file, damaged);
        assertFails(Failure.OTHER, source(folder, "main", "docs"));
        Files.delete(folder.resolve("packed-refs"));
        assertFails(Failure.OTHER, source(folder, "main", "docs"));
    }

    /** Opening a pipe waits for ever, and no interrupt ends that. */
    @ParameterizedTest
    @ValueSource(strings = {"config", "packed-refs", "refs/heads/main"})
    void aPipeInPlaceOfAFileIsAFailure(String name) throws Exception {
        repository.write("docs/a.md", "a");
        Files.deleteIfExists(folder.resolve(name));
        assertEquals(0, new ProcessBuilder("mkfifo", folder.resolve(name).toString()).start().waitFor());

        var reading = new FutureTask<>(() -> assertFails(Failure.OTHER, source(folder, "main", "docs")));
        Thread.ofPlatform().daemon().start(reading);
        reading.get(15, TimeUnit.SECONDS);
    }

    /** A file that hangs when it is opened keeps the thread, also a virtual one, and there may be only one of those. */
    @Test
    void aReadingThatHangsStopsNoOtherAlsoWithOneProcessor() throws Exception {
        var pipe = temp.resolve("pipe");
        assertEquals(0, new ProcessBuilder("mkfifo", pipe.toString()).start().waitFor());
        repository.write("docs/a.md", "a");
        var hanging = temp.resolve("hanging.git");
        TestRepository.bare(hanging).close();
        Files.writeString(hanging.resolve("config"), "[include]\n\tpath = " + pipe + "\n");

        var child = ReadingChild.start(HangingChild.class, temp.resolve("copies"), hanging, folder, pipe);
        try {
            assertTrue(child.waitFor(30, TimeUnit.SECONDS), "the other source was not read");
            var output = new String(child.getInputStream().readAllBytes(), UTF_8);
            assertTrue(output.contains("docs/a.md"), output);
        } finally {
            child.destroyForcibly();
        }
    }

    /** Arguments: the folder for copies, the source that hangs, the other one, and the pipe where it hangs. */
    static final class HangingChild {

        public static void main(String[] arguments) throws Exception {
            System.setProperty("jdk.virtualThreadScheduler.parallelism", "1");
            var hanging = Sources.key(arguments[1]);
            var other = Sources.key(arguments[2]);
            var sources = Sources.open(Path.of(arguments[0]), Sources.LIMITS, hanging, other);
            var folder = sources.source(hanging, Optional.empty());
            Thread.ofPlatform().daemon().start(() -> assertFails(Failure.TOO_SLOW, folder));
            // This opens when the reading has opened the other end, and that then waits for the first byte.
            try (var held = Files.newOutputStream(Path.of(arguments[3]))) {
                System.out.println(files(sources.source(other, Optional.empty())));
                Runtime.getRuntime().halt(0);
            }
        }
    }

    @Test
    void theMessageAboutAMissingRepositoryAlsoNamesTheRights() {
        assertEquals("There is no repository at this path, or Kiblet may not read it.",
                assertFails(Failure.NOT_REACHED, source(temp.resolve("gone"), "main", "docs")).getMessage());
    }

    private void commitDeep(String name, int levels) throws IOException {
        var node = blob("a.md", "text");
        for (var level = 1; level < levels; level++) {
            node = Map.entry(name, new Node(FileMode.TREE, repository.tree(List.of(node))));
        }
        repository.commit(TestRepository.MAIN, repository.tree(List.of(node)));
    }

    private Map.Entry<String, Node> blob(String name, String text) throws IOException {
        return Map.entry(name, new Node(FileMode.REGULAR_FILE, repository.blob(text)));
    }

    /** A root with the folder "docs" that holds these. */
    @SafeVarargs
    private ObjectId docs(Map.Entry<String, Node>... entries) throws IOException {
        return repository.tree(List.of(
                Map.entry("docs", new Node(FileMode.TREE, repository.tree(List.of(entries))))));
    }

    private String revision(String branch) throws Exception {
        return source(folder, branch, "docs").newest(Optional.empty()).orElseThrow().revision();
    }

    private SourceFolder source(Path place, String branch, String inside) {
        return source(Sources.LIMITS, place, branch, inside);
    }

    private SourceFolder source(Limits limits, Path place, String branch, String inside) {
        var key = Sources.key(place.toString(), branch, inside);
        return Sources.open(temp.resolve("copies"), limits, key).source(key, Optional.empty());
    }

    private static FileAt bad(String path) {
        return new UnreadableFile(path, Why.BAD_NAME);
    }

    /** Each file with its time and content, each folder with its time. */
    private static Map<String, String> everything(Path place) throws IOException {
        try (var paths = Files.walk(place)) {
            return paths.collect(Collectors.toMap(Path::toString, LocalSourceTest::state, (a, b) -> a,
                    TreeMap::new));
        }
    }

    private static String state(Path path) {
        try {
            return Files.getLastModifiedTime(path) + " " + (Files.isDirectory(path) ? "folder"
                    : HexFormat.of().formatHex(Files.readAllBytes(path)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
