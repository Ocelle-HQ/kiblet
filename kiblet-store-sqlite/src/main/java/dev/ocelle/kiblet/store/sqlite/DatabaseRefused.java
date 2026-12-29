// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import java.nio.file.Path;

/** A database, a backup or a restore is refused. The message is finished, for the operator. */
public final class DatabaseRefused extends RuntimeException {

    private static final long serialVersionUID = 1L;

    DatabaseRefused(String message) {
        super(message);
    }

    /** Any other failure of a file or of SQLite. */
    DatabaseRefused(Path file, Exception cause) {
        // The message of a file exception is often only the path, so the kind of exception is named too.
        super(file + ": " + cause.getClass().getSimpleName() + ": " + cause.getMessage(), cause);
    }
}
