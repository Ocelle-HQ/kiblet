// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.source.tests.SourceContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;

/** Runs the contract over HTTPS. All readings of one test use the same copies. */
class HttpsSourceContractTest extends SourceContract {

    @TempDir
    Path temp;

    private TestRepository repository;
    private TestServer server;

    @Override
    protected Repository newRepository() {
        try {
            repository = TestRepository.bare(temp.resolve("rules.git"));
            server = new TestServer(repository.repository());
            return new Remote();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    protected Limits limits() {
        return LocalSourceContractTest.SMALL;
    }

    @AfterEach
    void close() {
        server.close();
        repository.close();
    }

    private final class Remote extends LocalSourceContractTest.Written {

        Remote() {
            super(repository);
        }

        @Override
        public SourceFolder source(String branch, String folder) {
            SourceKey key = Sources.key(server.address(), branch, folder);
            return known -> {
                try (var sources = Sources.open(temp.resolve("copies"),
                        LocalSourceContractTest.limitsOf(limits()), key)) {
                    return sources.source(key, Optional.empty()).newest(known);
                }
            };
        }

        @Override
        public void takeAway() {
            server.answer((exchange, request) -> TestServer.send(exchange, 404, new byte[0]));
        }

        @Override
        public void bringBack() {
            server.answerRight();
        }
    }
}
