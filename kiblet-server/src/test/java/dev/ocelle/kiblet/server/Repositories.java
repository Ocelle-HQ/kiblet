// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;

/** Made-up records, and local repositories that hold them. */
final class Repositories {

    private Repositories() {}

    static String record(int number, String docStatus, String decision) {
        return """
                ---
                title: "ADR-%04d: Logs"
                doc_status: %s
                kind: ADR
                ---

                ## Status

                Accepted.

                ## Decision

                1. %s
                """.formatted(number, docStatus, decision);
    }

    /** Writes a file under docs/adr and commits it. Gives the name of the new revision. */
    static String commit(Path repository, String file, String text) throws IOException, GitAPIException {
        try (var git = Files.exists(repository.resolve(".git"))
                ? Git.open(repository.toFile())
                : Git.init().setDirectory(repository.toFile()).setInitialBranch("main").call()) {
            var path = Files.createDirectories(repository.resolve("docs/adr")).resolve(file);
            Files.writeString(path, text);
            git.add().addFilepattern(".").call();
            return git.commit().setMessage("Record").setAuthor("Robin Example", "robin@example.org")
                    .setCommitter("Robin Example", "robin@example.org").setSign(false).call().name();
        }
    }
}
