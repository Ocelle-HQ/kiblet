// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.ocelle.kiblet.core.ProjectId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SourceValuesTest {

    @Test
    void aFailureKeepsItsReasonTextAndCause() {
        var cause = new IllegalStateException("below");

        var failed = new SourceFailed(Failure.MOVED, "the source has moved", cause);

        assertEquals(Failure.MOVED, failed.failure());
        assertEquals("the source has moved", failed.getMessage());
        assertSame(cause, failed.getCause());
        assertNull(new SourceFailed(Failure.OTHER, "no cause", null).getCause());
    }

    @Test
    void theFilesOfAFolderAreCopied() {
        var files = new ArrayList<FileAt>();
        var folder = new FolderAt("rev", files);

        files.add(new FileAt.TextFile("docs/a.md", "text"));

        assertEquals(List.of(), folder.files());
    }

    @Test
    void aFileOfEitherKindHasItsPath() {
        assertEquals("docs/a.md", new FileAt.TextFile("docs/a.md", "text").path());
        assertEquals("docs/b.md", new FileAt.UnreadableFile("docs/b.md", FileAt.Why.NOT_UTF8).path());
    }

    @Test
    void nothingMayBeMissing() {
        Optional<ProjectId> all = Optional.empty();
        List<Runnable> constructors = List.of(
                () -> new FolderAt(null, List.of()), () -> new FolderAt("rev", null),
                () -> new FileAt.TextFile(null, "t"), () -> new FileAt.TextFile("p", null),
                () -> new FileAt.UnreadableFile(null, FileAt.Why.TOO_LARGE),
                () -> new FileAt.UnreadableFile("p", null),
                () -> new SourceFailed(null, "m", null), () -> new SourceFailed(Failure.OTHER, null, null),
                () -> new SourceKey(null, "a", "b", "f", all), () -> new SourceKey("n", null, "b", "f", all),
                () -> new SourceKey("n", "a", null, "f", all), () -> new SourceKey("n", "a", "b", null, all),
                () -> new SourceKey("n", "a", "b", "f", null),
                () -> new EntryId(null), () -> new QuestionId(null));

        for (var i = 0; i < constructors.size(); i++) {
            var constructor = constructors.get(i);
            assertThrows(NullPointerException.class, constructor::run, "constructor " + i);
        }
    }
}
