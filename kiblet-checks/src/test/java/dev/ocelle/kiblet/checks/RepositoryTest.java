// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.checks;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Applies the rules to this repository: committed files and new ones. */
class RepositoryTest {

    @TempDir
    Path temp;

    @Test
    void theRepositoryFollowsItsRules() throws Exception {
        var root = Path.of(System.getProperty("rootDir"));
        var findings = RepositoryRules.findings(root, files(root));
        assertEquals(0, findings.size(), () -> "\n" + String.join("\n", findings) + "\n");
    }

    private List<String> files(Path root) throws IOException, InterruptedException {
        var errors = temp.resolve("errors");
        var git = new ProcessBuilder("git", "ls-files", "-z", "--cached", "--others", "--exclude-standard")
                .directory(root.toFile()).redirectError(errors.toFile()).start();
        var names = git.getInputStream().readAllBytes();
        assertEquals(0, git.waitFor(), () -> "git ls-files failed: " + read(errors));
        // This decoder refuses broken UTF-8. A repaired name would look like a deleted file.
        return List.of(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(names)).toString().split("\0"));
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            return e.toString();
        }
    }
}
