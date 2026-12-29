// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.Sources.assertFails;
import static dev.ocelle.kiblet.source.git.Sources.files;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The copies of sources over HTTPS: how they look, and when one is thrown away. */
class CopiesTest {

    @TempDir
    Path temp;

    private Path copies;
    private TestRepository repository;
    private TestServer server;
    private SourceKey key;

    @BeforeEach
    void start() throws IOException {
        copies = temp.resolve("copies");
        repository = TestRepository.bare(temp.resolve("rules.git"));
        repository.write("docs/a.md", "one");
        server = new TestServer(repository.repository());
        key = Sources.key(server.address());
    }

    @AfterEach
    void close() {
        server.close();
        repository.close();
    }

    @Test
    void aCopyIsPrivateAndHasTheNameOfItsSource() throws Exception {
        read(Sources.LIMITS);

        assertTrue(Copies.name(key).matches("[0-9a-f]{64}"));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(copy())));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(copies)));
        assertFalse(Files.exists(copy().resolve("fetching")));
    }

    @Test
    void everyPartOfASourceChangesTheName() {
        var names = Stream.of(new SourceKey("a", "b", "c", "d", Optional.empty()),
                new SourceKey("x", "b", "c", "d", Optional.empty()),
                new SourceKey("a", "x", "c", "d", Optional.empty()),
                new SourceKey("a", "b", "x", "d", Optional.empty()),
                new SourceKey("a", "b", "c", "x", Optional.empty()),
                new SourceKey("a", "b", "c", "d", Optional.of(new ProjectId("all"))),
                new SourceKey("ab", "", "c", "d", Optional.empty()),
                new SourceKey("", "ab", "c", "d", Optional.empty()));

        assertEquals(8, names.map(Copies::name).collect(Collectors.toSet()).size());
    }

    @Test
    void copiesOfOtherSourcesAreDeletedAndNothingElse() throws Exception {
        read(Sources.LIMITS);
        var outside = Files.createDirectory(temp.resolve("outside"));
        Files.writeString(outside.resolve("kept"), "kept");
        var kept = List.of(
                Files.createDirectory(copies.resolve("0".repeat(63))),
                Files.createDirectory(copies.resolve("G" + "0".repeat(63))),
                Files.writeString(copies.resolve("1".repeat(64)), "a file"),
                Files.createSymbolicLink(copies.resolve("2".repeat(64)), outside));
        var other = Files.createDirectories(copies.resolve("3".repeat(64)));
        Files.createDirectory(other.resolve("folder"));
        Files.createSymbolicLink(other.resolve("folder/link"), outside);

        // Without a source over HTTPS the folder is cleaned too, because it is there.
        Sources.open(copies, Sources.LIMITS, Sources.key(temp.toString())).close();

        assertFalse(Files.exists(copy()));
        assertFalse(Files.exists(other));
        kept.forEach(path -> assertTrue(Files.exists(path), path::toString));
        assertEquals("kept", Files.readString(outside.resolve("kept")));
    }

    @Test
    void aCopyThatIsALinkIsReplacedAndItsTargetIsLeftAlone() throws Exception {
        // With the rights of a copy, so that only the link is wrong.
        var outside = Files.createDirectory(temp.resolve("outside"),
                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
        Files.writeString(outside.resolve("HEAD"), "kept");
        Files.createDirectory(copies);
        Files.createSymbolicLink(copy(), outside);

        assertEquals(text("one"), read(Sources.LIMITS));
        assertFalse(Files.isSymbolicLink(copy()));
        assertEquals("kept", Files.readString(outside.resolve("HEAD")));
    }

    /** What a killed fetch can leave: the file "fetching", and locks of git that nobody will ever release. */
    @Test
    void aCopyInTheMiddleOfAFetchIsMadeAgain() throws Exception {
        read(Sources.LIMITS);
        repository.write("docs/a.md", "two");
        Files.createFile(copy().resolve("fetching"));
        Files.createFile(copy().resolve("shallow.lock"));
        Files.createFile(copy().resolve("refs/kiblet/head.lock"));

        assertEquals(text("two"), read(Sources.LIMITS));
        assertFalse(Files.exists(copy().resolve("shallow.lock")));
    }

    @Test
    void aCopyWithALockOrWithoutAFileIsMadeAgainAfterOneFailure() throws Exception {
        for (var lock : List.of("shallow.lock", "refs/kiblet/head.lock")) {
            var source = open(Sources.LIMITS);
            files(source.folder());
            repository.write("docs/a.md", lock);
            Files.createFile(copy().resolve(lock));
            assertFails(Failure.OTHER, source.folder());
            assertEquals(text(lock), files(source.folder()));
            source.sources().close();
        }

        var source = open(Sources.LIMITS);
        try (var packs = Files.newDirectoryStream(copy().resolve("objects/pack"), "*.pack")) {
            for (var pack : packs) {
                try (var file = new RandomAccessFile(makeWritable(pack), "rw")) {
                    file.setLength(20);
                }
            }
        }
        assertFails(Failure.OTHER, source.folder());
        assertEquals(text("refs/kiblet/head.lock"), files(source.folder()));
        source.sources().close();
    }

    @Test
    void aCopyThatOthersMayReadIsMadeAgain() throws Exception {
        read(Sources.LIMITS);
        var filler = Files.createFile(copy().resolve("filler"));
        read(Sources.LIMITS);
        assertTrue(Files.exists(filler));

        Files.setPosixFilePermissions(copy(), PosixFilePermissions.fromString("rwxr-xr-x"));
        assertEquals(text("one"), read(Sources.LIMITS));
        assertFalse(Files.exists(filler));
        assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(copy())));
    }

    @Test
    void anErrorThatTheServerSendsLeavesTheCopyAsItIs() throws Exception {
        var source = open(Sources.LIMITS);
        files(source.folder());
        for (var atFirst : List.of(true, false)) {
            var answer = (atFirst ? "001e# service=git-upload-pack\n0000" : "") + "000cERR busy";
            server.answer((exchange, request) -> TestServer.isQuestion(exchange) == atFirst
                    && TestServer.send(exchange, 200, answer.getBytes(UTF_8), "Content-Type",
                            TestServer.type(exchange)));
            assertFails(Failure.OTHER, source.folder());
            assertFalse(Files.exists(copy().resolve("fetching")), answer);
        }
        source.sources().close();
    }

    @Test
    void aFolderThatWasOnlyMadeOrHalfDeletedIsNoCopy() throws Exception {
        Files.createDirectories(copy());
        assertEquals(text("one"), read(Sources.LIMITS));

        Files.delete(copy().resolve("HEAD"));
        assertEquals(text("one"), read(Sources.LIMITS));
    }

    @Test
    void aCopyWithMoreThanFiftyPacksIsMadeAgain() throws Exception {
        read(Sources.LIMITS);
        addPacks(1, 50);
        read(Sources.LIMITS);
        assertTrue(Files.exists(copy().resolve("objects/pack/made-up-49.pack")), "50 packs are fine");

        addPacks(50, 51);
        assertEquals(text("one"), read(Sources.LIMITS));
        assertFalse(Files.exists(copy().resolve("objects/pack/made-up-49.pack")));
    }

    @Test
    void aCopyLargerThanTwoFetchesIsMadeAgain() throws Exception {
        var small = new Limits(50_000, Duration.ofSeconds(40), 10, 100_000, 100);
        read(small);
        var filler = copy().resolve("filler");
        Files.write(filler, new byte[90_000]);
        read(small);
        assertTrue(Files.exists(filler));

        Files.write(filler, new byte[100_000]);
        assertEquals(text("one"), read(small));
        assertFalse(Files.exists(filler));
    }

    @Test
    void afterARewrittenHistoryTheNewFilesAreGiven() throws Exception {
        var source = open(Sources.LIMITS);
        var first = repository.repository().exactRef(TestRepository.MAIN).getObjectId();
        repository.write("docs/a.md", "two");
        assertEquals(text("two"), files(source.folder()));

        repository.point(TestRepository.MAIN, first);
        var rewritten = repository.write("docs/a.md", "three");
        var given = source.folder().newest(Optional.empty()).orElseThrow();
        assertEquals(rewritten, given.revision());
        assertEquals(text("three"), given.files());
        assertNotEquals(first.name(), rewritten);
        source.sources().close();
    }

    private record Opened(GitSources sources, SourceFolder folder) {}

    private Opened open(Limits limits) {
        var sources = Sources.open(copies, limits, key);
        return new Opened(sources, sources.source(key, Optional.empty()));
    }

    private List<FileAt> read(Limits limits) throws Exception {
        var source = open(limits);
        try (var closed = source.sources()) {
            return files(source.folder());
        }
    }

    private Path copy() {
        return copies.resolve(Copies.name(key));
    }

    private void addPacks(int from, int to) throws IOException {
        for (var i = from; i < to; i++) {
            Files.createFile(copy().resolve("objects/pack/made-up-" + i + ".pack"));
        }
    }

    private static File makeWritable(Path file) throws IOException {
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        return file.toFile();
    }

    private static List<FileAt> text(String text) {
        return List.of(new TextFile("docs/a.md", text));
    }
}
