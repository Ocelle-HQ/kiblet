// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileAt;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Short words for what most tests do. */
final class Sources {

    /** Long enough for a slow machine, short enough for a test that hangs. */
    static final Limits LIMITS = Limits.of(50L << 20, Duration.ofSeconds(40));

    private Sources() {}

    static Limits within(Duration time) {
        return new Limits(LIMITS.fetch(), time, LIMITS.files(), LIMITS.text(), LIMITS.entries());
    }

    static SourceKey key(String address) {
        return key(address, "main", "docs");
    }

    static SourceKey key(String address, String branch, String folder) {
        return new SourceKey("rules", address, branch, folder, Optional.empty());
    }

    static GitSources open(Path copies, Limits limits, SourceKey... sources) {
        return GitSources.open(copies, limits, Set.of(sources), Optional.of(TestCertificate.trust()));
    }

    static List<FileAt> files(SourceFolder source) throws SourceFailed {
        return source.newest(Optional.empty()).orElseThrow().files();
    }

    static SourceFailed assertFails(Failure failure, SourceFolder source) {
        var failed = assertThrows(SourceFailed.class, () -> source.newest(Optional.empty()));
        assertEquals(failure, failed.failure(), failed::getMessage);
        return failed;
    }
}
