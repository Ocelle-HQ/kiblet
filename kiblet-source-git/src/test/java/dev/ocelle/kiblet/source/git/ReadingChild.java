// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import dev.ocelle.kiblet.core.source.SourceKey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Reads a source once in a process of its own. Over HTTPS it ends as if killed when a fetch is complete but not
 * marked so.
 */
final class ReadingChild {

    static final int HALTED = 9;

    private ReadingChild() {}

    static Process start(Object... arguments) throws IOException {
        return start(ReadingChild.class, arguments);
    }

    static Process start(Class<?> main, Object... arguments) throws IOException {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-cp", System.getProperty("java.class.path"),
                main.getName()));
        for (var argument : arguments) {
            command.add(argument.toString());
        }
        return new ProcessBuilder(command).redirectErrorStream(true).start();
    }

    /** Arguments: the folder for copies, the address, and for HTTPS the file with the certificate to trust. */
    public static void main(String[] arguments) throws Exception {
        var copies = Path.of(arguments[0]);
        SourceKey key = Sources.key(arguments[1]);
        if (arguments.length == 2) {
            try (var sources = GitSources.open(copies, 1, Duration.ofSeconds(40), Set.of(key))) {
                System.out.println(sources.source(key, Optional.empty()).newest(Optional.empty()));
            }
            return;
        }
        var trust = Optional.of(TestCertificate.trust(Path.of(arguments[2])));
        var halting = new Copies(copies, Sources.LIMITS.fetch(), Set.of(key)) {
            @Override
            void done(Path copy) throws IOException {
                try (var packs = Files.newDirectoryStream(copy.resolve("objects/pack"), "*.pack")) {
                    if (packs.iterator().hasNext()) {
                        Runtime.getRuntime().halt(HALTED);
                    }
                }
                super.done(copy);
            }
        };
        try (var sources = new GitSources(Sources.LIMITS, Set.of(key), trust, Optional.of(halting))) {
            sources.source(key, Optional.empty()).newest(Optional.empty());
        }
    }
}
