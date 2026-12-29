// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.source.tests.SourceContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.eclipse.jgit.lib.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

/** Runs the contract on a repository on this computer. */
class LocalSourceContractTest extends SourceContract {

    static final Limits SMALL = new Limits(10, Walk.LARGEST_FILE, Walk.LARGEST_FILE + 1_000);

    @TempDir
    Path temp;

    private TestRepository repository;

    @Override
    protected Repository newRepository() {
        try {
            repository = TestRepository.bare(temp.resolve("rules.git"));
            return new Local();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    protected Limits limits() {
        return SMALL;
    }

    @AfterEach
    void close() {
        repository.close();
    }

    private final class Local extends Written {

        Local() {
            super(repository);
        }

        @Override
        public SourceFolder source(String branch, String folder) {
            var key = Sources.key(temp.resolve("rules.git").toString(), branch, folder);
            // Without a source over HTTPS there is nothing to close.
            return Sources.open(temp.resolve("copies"), limitsOf(SMALL), key).source(key, Optional.empty());
        }

        @Override
        public void takeAway() {
            move("rules.git", "away");
        }

        @Override
        public void bringBack() {
            move("away", "rules.git");
        }

        private void move(String from, String to) {
            try {
                Files.move(temp.resolve(from), temp.resolve(to));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    static dev.ocelle.kiblet.source.git.Limits limitsOf(Limits limits) {
        return new dev.ocelle.kiblet.source.git.Limits(50L << 20, Duration.ofSeconds(40), limits.files(),
                limits.text(), 1_000);
    }

    /** What is the same for every way to reach the repository. */
    abstract static class Written implements Repository {

        private final TestRepository repository;

        Written(TestRepository repository) {
            this.repository = repository;
        }

        @Override
        public String write(String branch, List<Given> files) {
            return repository.write("refs/heads/" + branch, files);
        }

        @Override
        public void moveBack(String branch, String revision) {
            try {
                repository.point("refs/heads/" + branch, ObjectId.fromString(revision));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }

        @Override
        public void removeBranch(String branch) {
            try {
                repository.remove("refs/heads/" + branch);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
