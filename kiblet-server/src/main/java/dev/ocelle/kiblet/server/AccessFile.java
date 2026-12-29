// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.store.sqlite.BadFileName;
import java.nio.file.Path;
import org.springframework.core.env.PropertyResolver;

/** Where the access file is. The server and the commands ask here, so that they mean the same file. */
final class AccessFile {

    private AccessFile() {}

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
