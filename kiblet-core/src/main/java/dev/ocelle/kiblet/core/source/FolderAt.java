// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.source;

import java.util.List;
import java.util.Objects;

/** The files of a folder at one revision. */
public record FolderAt(String revision, List<FileAt> files) {

    public FolderAt {
        Objects.requireNonNull(revision, "revision");
        files = List.copyOf(files);
    }
}
