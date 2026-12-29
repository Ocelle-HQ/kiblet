// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.store.sqlite.BadFileName;
import java.nio.file.Path;
import org.springframework.core.env.PropertyResolver;

/** Where the access file is. The server and the commands ask here, so that they mean the same file. */
final class AccessFile {

    private AccessFile() {}

    /** For the operator. */
    static String explained(StoreFailed failed) {
        return failed.getMessage() + ". The cause: " + failed.getCause() + ". If the file is damaged, move it away and "
                + "start the server. Then make the owner account and new keys again.";
    }

    /** The message is finished, for the operator. */
    static final class Failed extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Failed(StoreFailed failed) {
            super(explained(failed), failed);
        }
    }

    /** The full path from the settings. By default it is made from the name of the database, in the same folder. */
    static Path path(PropertyResolver settings) {
        var name = settings.getProperty("kiblet.access-file", "");
        if (name.isEmpty()) {
            var database = BadFileName.path(settings.getRequiredProperty("kiblet.database")).toString();
            name = (database.endsWith(".db") ? database.substring(0, database.length() - 3) : database)
                    + "-access.db";
        }
        return BadFileName.path(name).toAbsolutePath();
    }
}
