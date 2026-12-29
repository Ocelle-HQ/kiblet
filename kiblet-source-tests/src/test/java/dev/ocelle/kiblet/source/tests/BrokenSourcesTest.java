// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.tests;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestExecutionResult;
import org.junit.platform.engine.support.descriptor.MethodSource;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Event;

/** The contract notices each broken source, and says what is wrong with it. */
class BrokenSourcesTest {

    /** The broken source that the contract runs against. */
    private static Supplier<SourceContract.Repository> mistake;

    /** Gradle leaves this class out; see build.gradle. */
    static class AgainstABrokenSource extends SourceContract {

        @Override
        protected Repository newRepository() {
            return mistake.get();
        }

        @Override
        protected Limits limits() {
            return MemorySourceTest.LIMITS;
        }
    }

    /** Passes everything on. Each broken source changes one thing. */
    private static class Wrapper implements SourceContract.Repository {

        final MemorySource memory = new MemorySource(MemorySourceTest.LIMITS);

        @Override
        public SourceFolder source(String branch, String folder) {
            return memory.source(branch, folder);
        }

        @Override
        public String write(String branch, List<SourceContract.Given> files) {
            return memory.write(branch, files);
        }

        @Override
        public void moveBack(String branch, String revision) {
            memory.moveBack(branch, revision);
        }

        @Override
        public void removeBranch(String branch) {
            memory.removeBranch(branch);
        }

        @Override
        public void takeAway() {
            memory.takeAway();
        }

        @Override
        public void bringBack() {
            memory.bringBack();
        }
    }

    private static final class LeavesOutSubfolders extends Wrapper {
        @Override
        public SourceFolder source(String branch, String folder) {
            var start = folder.equals(".") ? "" : folder + "/";
            return known -> memory.source(branch, folder).newest(known).map(all -> new FolderAt(all.revision(),
                    all.files().stream().filter(file -> file.path().indexOf('/', start.length()) < 0).toList()));
        }
    }

    private static final class GivesTheBranchThatWasWrittenLast extends Wrapper {
        private String last;

        @Override
        public String write(String branch, List<SourceContract.Given> files) {
            last = branch;
            return super.write(branch, files);
        }

        @Override
        public SourceFolder source(String branch, String folder) {
            return memory.source(last, folder);
        }
    }

    private static final class FollowsSymbolicLinks extends Wrapper {
        @Override
        public String write(String branch, List<SourceContract.Given> files) {
            var followed = new ArrayList<SourceContract.Given>();
            for (var file : files) {
                followed.add(file instanceof SourceContract.Given.SymbolicLink link && link.path().endsWith(".md")
                        ? new SourceContract.Given.File(link.path(), "good".getBytes(UTF_8)) : file);
            }
            return super.write(branch, followed);
        }
    }

    private static final class SaysEmptyWhenTheBranchIsGone extends Wrapper {
        @Override
        public SourceFolder source(String branch, String folder) {
            return known -> {
                try {
                    return memory.source(branch, folder).newest(known);
                } catch (SourceFailed e) {
                    if (e.failure() == Failure.NO_BRANCH) {
                        return Optional.of(new FolderAt("none", List.of()));
                    }
                    throw e;
                }
            };
        }
    }

    private static final class SaysNothingChangedWhenItCannotRead extends Wrapper {
        @Override
        public SourceFolder source(String branch, String folder) {
            return known -> {
                try {
                    return memory.source(branch, folder).newest(known);
                } catch (SourceFailed e) {
                    if (known.isPresent()) {
                        return Optional.empty();
                    }
                    throw e;
                }
            };
        }
    }

    private static final class GivesOldFilesWithTheNewName extends Wrapper {
        private List<FileAt> first;

        @Override
        public SourceFolder source(String branch, String folder) {
            return known -> memory.source(branch, folder).newest(known).map(all -> {
                first = first == null ? all.files() : first;
                return new FolderAt(all.revision(), first);
            });
        }
    }

    @Test
    void noticesASourceThatLeavesOutSubfolders() {
        assertFailures(LeavesOutSubfolders::new, Map.of(
                "everyMarkdownFileOfTheFolderAndItsSubfoldersIsGivenAndNothingElse", "the files differ",
                "aDotMeansTheWholeRepository", "the files differ"));
    }

    @Test
    void noticesASourceThatGivesAnotherBranch() {
        assertFailures(GivesTheBranchThatWasWrittenLast::new, Map.of(
                "anotherBranchChangesNothing", "not the newest revision of the branch",
                "aMissingBranchIsAFailureUntilItIsThere", "expected NO_BRANCH"));
    }

    @Test
    void noticesASourceThatFollowsASymbolicLink() {
        assertFailures(FollowsSymbolicLinks::new, Map.of(
                "aFileThatCannotBeReadIsGivenWithItsPathAndTheOthersAsUsual", "the files differ"));
    }

    @Test
    void noticesASourceThatSaysEmptyFolderWhenTheBranchIsGone() {
        assertFailures(SaysEmptyWhenTheBranchIsGone::new, Map.of(
                "aMissingBranchIsAFailureUntilItIsThere", "expected NO_BRANCH"));
    }

    @Test
    void noticesASourceThatSaysNothingChangedWhenItCannotRead() {
        assertFailures(SaysNothingChangedWhenItCannotRead::new, Map.of(
                "aMissingBranchIsAFailureUntilItIsThere", "expected NO_BRANCH also with a known revision",
                "aMissingFolderIsAFailureUntilItIsThere", "expected NO_FOLDER also with a known revision",
                "aRepositoryThatCannotBeReachedIsAFailureUntilItIsBack",
                "expected NOT_REACHED also with a known revision"));
    }

    @Test
    void noticesASourceThatGivesOldFilesWithTheNewName() {
        assertFailures(GivesOldFilesWithTheNewName::new, Map.of(
                "theFilesAreThoseOfTheNewestRevisionOfTheBranch", "the files differ",
                "everyMarkdownFileOfTheFolderAndItsSubfoldersIsGivenAndNothingElse", "the files differ",
                "afterARewrittenHistoryTheNewestRevisionIsGiven", "the files differ"));
    }

    /**
     * Runs the contract against the source. Exactly the expected tests must fail, each with a message that holds
     * the expected words.
     */
    private static void assertFailures(Supplier<SourceContract.Repository> source, Map<String, String> expected) {
        mistake = source;
        try {
            var failures = EngineTestKit.engine("junit-jupiter")
                    .selectors(selectClass(AgainstABrokenSource.class))
                    .execute()
                    .testEvents()
                    .failed()
                    .stream()
                    .collect(Collectors.toMap(BrokenSourcesTest::test, BrokenSourcesTest::message));

            assertEquals(expected.keySet(), failures.keySet(), () -> "other tests failed: " + failures);
            expected.forEach((test, words) -> assertTrue(failures.get(test).contains(words),
                    () -> test + " failed for another reason: " + failures.get(test)));
        } finally {
            mistake = null;
        }
    }

    private static String test(Event event) {
        return ((MethodSource) event.getTestDescriptor().getSource().orElseThrow()).getMethodName();
    }

    private static String message(Event event) {
        return event.getRequiredPayload(TestExecutionResult.class).getThrowable().orElseThrow().getMessage();
    }
}
