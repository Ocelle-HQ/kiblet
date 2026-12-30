// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.tests;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FileAt.TextFile;
import dev.ocelle.kiblet.core.source.FileAt.UnreadableFile;
import dev.ocelle.kiblet.core.source.FileAt.Why;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link SourceFolder} must do. To test an adapter, extend this class and give it a repository that the
 * tests can write to.
 *
 * <p>It tests the sentences of the port that are marked "shared". An adapter's own tests prove the others: that
 * nothing is written to the source, where a key goes, and what happens to a fetch that is slow, large or killed.
 */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class SourceContract {

    /** A repository that the tests can write to. */
    public interface Repository {

        SourceFolder source(String branch, String folder);

        /** Adds a revision to the branch that holds exactly these files, and gives its name. Makes a new branch. */
        String write(String branch, List<Given> files);

        /** Makes an earlier revision the newest one of the branch. */
        void moveBack(String branch, String revision);

        void removeBranch(String branch);

        /** From now on the repository cannot be reached. */
        void takeAway();

        void bringBack();
    }

    /** One entry of a revision. The path starts at the root of the repository and uses "/". */
    public sealed interface Given {

        String path();

        /** Two files are equal if their bytes are. */
        record File(String path, byte[] content) implements Given {

            @Override
            public boolean equals(Object other) {
                return other instanceof File file && path.equals(file.path) && Arrays.equals(content, file.content);
            }

            @Override
            public int hashCode() {
                return 31 * path.hashCode() + Arrays.hashCode(content);
            }

            @Override
            public String toString() {
                return "File[path=" + path + ", " + content.length + " bytes]";
            }
        }

        record SymbolicLink(String path, String target) implements Given {}

        /** Another repository that is linked in at this path. */
        record OtherRepository(String path) implements Given {}
    }

    /**
     * The limits of the sources that the adapter's test gives. Small numbers keep the tests short.
     *
     * @param files the most ".md" files in a folder, at least 10
     * @param file  the most bytes of one file, at least 100
     * @param text  the most bytes of all files together, at least 100 more than of one file
     */
    public record Limits(int files, int file, int text) {}

    private static final String MAIN = "main";
    private static final String DOCS = "docs";

    private Repository repository;

    /** A new repository without any revision. */
    protected abstract Repository newRepository();

    protected abstract Limits limits();

    @BeforeEach
    void makeRepository() {
        repository = newRepository();
    }

    @Test
    void theFilesAreThoseOfTheNewestRevisionOfTheBranch() throws SourceFailed {
        var first = repository.write(MAIN, List.of(file("docs/a.md", "one"), file("docs/b.md", "same")));
        assertGiven(first, Set.of(text("docs/a.md", "one"), text("docs/b.md", "same")), DOCS);

        var second = repository.write(MAIN, List.of(file("docs/a.md", "two"), file("docs/b.md", "same")));
        assertGiven(second, Set.of(text("docs/a.md", "two"), text("docs/b.md", "same")), DOCS);
    }

    @Test
    void anotherBranchChangesNothing() throws SourceFailed {
        var main = repository.write(MAIN, List.of(file("docs/a.md", "main")));
        repository.write("other", List.of(file("docs/a.md", "other")));
        repository.write("main2", List.of(file("docs/a.md", "main2")));

        assertGiven(main, Set.of(text("docs/a.md", "main")), DOCS);
    }

    @Test
    void everyMarkdownFileOfTheFolderAndItsSubfoldersIsGivenAndNothingElse() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(
                file("docs/a.md", "a"),
                file("docs/deep/er/b.md", "b"),
                file("docs/deep/c.md", "c"),
                file("docs/folder.md/d.md", "d"),
                file("docs/a.txt", "another kind of file"),
                file("docs/md", "no ending"),
                file("docs-old/a.md", "beside the folder"),
                file("a.md", "above the folder"),
                new Given.OtherRepository("docs/linked"),
                new Given.OtherRepository("docs/linked.md")));

        assertGiven(revision, Set.of(text("docs/a.md", "a"), text("docs/deep/er/b.md", "b"),
                text("docs/deep/c.md", "c"), text("docs/folder.md/d.md", "d")), DOCS);
        assertGiven(revision, Set.of(text("docs/deep/er/b.md", "b")), "docs/deep/er");
    }

    @Test
    void aDotMeansTheWholeRepository() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(file("a.md", "a"), file("docs/b.md", "b")));

        assertGiven(revision, Set.of(text("a.md", "a"), text("docs/b.md", "b")), ".");
    }

    @Test
    void aFolderWithoutMarkdownFilesIsEmpty() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(file("docs/a.txt", "a")));

        assertGiven(revision, Set.of(), DOCS);
    }

    @Test
    void theTextIsExact() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(
                file("docs/ends.md", "\uFEFFone\r\ntwo\rthree \t\n\n"),
                file("docs/empty.md", ""),
                file("docs/Gr\u00F6\u00DFe \uD83E\uDDED.md", "\u00E4 \u6F22 \uD83E\uDDED \u0000")));

        assertGiven(revision, Set.of(
                text("docs/ends.md", "\uFEFFone\r\ntwo\rthree \t\n\n"),
                text("docs/empty.md", ""),
                text("docs/Gr\u00F6\u00DFe \uD83E\uDDED.md", "\u00E4 \u6F22 \uD83E\uDDED \u0000")), DOCS);
    }

    /** A control character in a name is given as "%XX". */
    @Test
    void aFileThatCannotBeReadIsGivenWithItsPathAndTheOthersAsUsual() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(
                file("docs/good.md", "good"),
                new Given.File("docs/bytes.md", new byte[] {'a', (byte) 0xC3, '('}),
                new Given.File("docs/largest.md", letters(limits().file())),
                new Given.File("docs/large.md", letters(limits().file() + 1)),
                new Given.SymbolicLink("docs/link.md", "good.md"),
                file("docs/bad\u0001name.md", "bad name")));

        assertGiven(revision, Set.of(
                text("docs/good.md", "good"),
                text("docs/largest.md", new String(letters(limits().file()), UTF_8)),
                new UnreadableFile("docs/bytes.md", Why.NOT_UTF8),
                new UnreadableFile("docs/large.md", Why.TOO_LARGE),
                new UnreadableFile("docs/link.md", Why.SYMBOLIC_LINK),
                new UnreadableFile("docs/bad%01name.md", Why.BAD_NAME)), DOCS);
    }

    @Test
    void theAnswerIsEmptyIfTheCallerKnowsTheNewestRevision() throws SourceFailed {
        var first = repository.write(MAIN, List.of(file("docs/a.md", "one")));
        assertEquals(Optional.empty(), docs().newest(Optional.of(first)));

        var second = repository.write(MAIN, List.of(file("docs/a.md", "two")));
        assertEquals(second, docs().newest(Optional.of(first)).orElseThrow().revision());
        assertEquals(Optional.empty(), docs().newest(Optional.of(second)));
    }

    @Test
    void afterARewrittenHistoryTheNewestRevisionIsGiven() throws SourceFailed {
        var first = repository.write(MAIN, List.of(file("docs/a.md", "one")));
        var second = repository.write(MAIN, List.of(file("docs/a.md", "two")));
        assertGiven(second, Set.of(text("docs/a.md", "two")), DOCS);

        repository.moveBack(MAIN, first);
        assertEquals(first, docs().newest(Optional.of(second)).orElseThrow().revision());
        assertGiven(first, Set.of(text("docs/a.md", "one")), DOCS);

        var third = repository.write(MAIN, List.of(file("docs/a.md", "three")));
        assertGiven(third, Set.of(text("docs/a.md", "three")), DOCS);
    }

    @Test
    void aMissingBranchIsAFailureUntilItIsThere() throws SourceFailed {
        repository.write("other", List.of(file("docs/a.md", "other")));
        assertFails(Failure.NO_BRANCH, docs());

        var revision = repository.write(MAIN, List.of(file("docs/a.md", "main")));
        assertGiven(revision, Set.of(text("docs/a.md", "main")), DOCS);

        repository.removeBranch(MAIN);
        assertFails(Failure.NO_BRANCH, docs(), revision);
    }

    @Test
    void aMissingFolderIsAFailureUntilItIsThere() throws SourceFailed {
        repository.write(MAIN, List.of(file("a.md", "a")));
        assertFails(Failure.NO_FOLDER, docs());
        repository.write(MAIN, List.of(file(DOCS, "a file")));
        assertFails(Failure.NO_FOLDER, docs());
        repository.write(MAIN, List.of(file("real/a.md", "a"), new Given.SymbolicLink(DOCS, "real")));
        assertFails(Failure.NO_FOLDER, docs());

        var revision = repository.write(MAIN, List.of(file("docs/a.md", "a")));
        assertGiven(revision, Set.of(text("docs/a.md", "a")), DOCS);

        repository.write(MAIN, List.of(file("a.md", "a")));
        assertFails(Failure.NO_FOLDER, docs(), revision);
    }

    @Test
    void aRepositoryThatCannotBeReachedIsAFailureUntilItIsBack() throws SourceFailed {
        var revision = repository.write(MAIN, List.of(file("docs/a.md", "a")));
        assertGiven(revision, Set.of(text("docs/a.md", "a")), DOCS);

        repository.takeAway();
        assertFails(Failure.NOT_REACHED, docs(), revision);

        repository.bringBack();
        assertGiven(revision, Set.of(text("docs/a.md", "a")), DOCS);
    }

    @Test
    void tooManyFilesAreAFailure() throws SourceFailed {
        var files = new ArrayList<Given>();
        for (var i = 0; i < limits().files(); i++) {
            files.add(file("docs/" + i + ".md", "text " + i));
        }
        files.add(file("docs/not-counted.txt", "another kind of file"));
        repository.write(MAIN, files);
        assertEquals(limits().files(), docs().newest(Optional.empty()).orElseThrow().files().size());

        files.add(file("docs/deep/one-more.md", "one more"));
        repository.write(MAIN, files);
        assertFails(Failure.TOO_MUCH, docs());
    }

    @Test
    void tooMuchTextTogetherIsAFailure() throws SourceFailed {
        var files = new ArrayList<Given>();
        for (var left = limits().text(); left > 0; left -= limits().file()) {
            files.add(new Given.File("docs/" + left + ".md", letters(Math.min(left, limits().file()))));
        }
        repository.write(MAIN, files);
        assertEquals(files.size(), docs().newest(Optional.empty()).orElseThrow().files().size());

        files.add(file("docs/one-more.md", "1"));
        repository.write(MAIN, files);
        assertFails(Failure.TOO_MUCH, docs());
    }

    private SourceFolder docs() {
        return repository.source(MAIN, DOCS);
    }

    private void assertGiven(String revision, Set<FileAt> files, String folder) throws SourceFailed {
        var given = repository.source(MAIN, folder).newest(Optional.empty()).orElseThrow();
        assertEquals(revision, given.revision(), "not the newest revision of the branch");
        assertEquals(files, given.files().stream().collect(Collectors.toSet()), "the files differ");
        assertEquals(files.size(), given.files().size(), "a file is given twice");
    }

    private static void assertFails(Failure failure, SourceFolder source) {
        assertFails(failure, source, Optional.empty());
    }

    /** Whether or not the caller knows a revision from before. */
    private static void assertFails(Failure failure, SourceFolder source, String known) {
        assertFails(failure, source, Optional.empty());
        assertFails(failure, source, Optional.of(known));
    }

    private static void assertFails(Failure failure, SourceFolder source, Optional<String> known) {
        var failed = assertThrows(SourceFailed.class, () -> source.newest(known),
                "expected " + failure + (known.isPresent() ? " also with a known revision" : ""));
        assertEquals(failure, failed.failure(), failed.getMessage());
        assertTrue(!failed.getMessage().isBlank(), "a failure without a message");
    }

    private static Given file(String path, String text) {
        return new Given.File(path, text.getBytes(UTF_8));
    }

    private static FileAt text(String path, String text) {
        return new TextFile(path, text);
    }

    private static byte[] letters(int count) {
        var letters = new byte[count];
        Arrays.fill(letters, (byte) 'x');
        return letters;
    }
}
