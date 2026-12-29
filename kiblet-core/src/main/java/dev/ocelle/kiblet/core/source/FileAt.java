// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.Objects;

/** One file of a folder. The path starts at the root of the repository and uses "/". */
public sealed interface FileAt {

    String path();

    /** Why the text of a file cannot be given. */
    enum Why { NOT_UTF8, TOO_LARGE, SYMBOLIC_LINK, BAD_NAME }

    record TextFile(String path, String text) implements FileAt {
        public TextFile {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(text, "text");
        }
    }

    record UnreadableFile(String path, Why why) implements FileAt {
        public UnreadableFile {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(why, "why");
        }
    }
}
