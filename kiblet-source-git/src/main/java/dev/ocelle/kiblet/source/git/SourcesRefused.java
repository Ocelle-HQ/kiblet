// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import java.nio.file.Path;

/** The configured sources or the folder for their copies are refused. The message is finished, for the operator. */
public final class SourcesRefused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    SourcesRefused(String message) {
        super(message);
    }

    /** Any failure of a file. */
    SourcesRefused(Path file, Exception cause) {
        // The message of a file exception is often only the path, so the kind of exception is named too.
        super(file + ": " + cause.getClass().getSimpleName() + ": " + cause.getMessage(), cause);
    }
}
