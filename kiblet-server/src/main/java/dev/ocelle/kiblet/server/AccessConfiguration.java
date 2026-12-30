// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.BadSetting;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Waits;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.InstantSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.PlaceholderResolutionException;

/** Opens the access file when the server starts, and makes what the server's own code needs beside it. */
@Configuration(proxyBeanMethods = false)
class AccessConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(AccessConfiguration.class);

    @Bean
    InstantSource clock() {
        return InstantSource.system();
    }

    @Bean
    Passwords passwords() {
        return new Passwords(Passwords.STRENGTH);
    }

    @Bean
    Waits waits(InstantSource clock) {
        return new Waits(clock);
    }

    /** @param opened asked for so that the rules store opens first: if it is refused, no access file is made */
    @Bean
    AccessStore accessStore(Kiblet opened, Environment settings) {
        var file = file(settings);
        var store = SqliteAccessStore.open(file);
        LOG.info("Access file in use: {}", file);
        if (!hasOwner(store)) {
            LOG.warn("{}: there is no owner account yet, so nobody can sign in. Make it on this computer, with the "
                    + "same settings as the server: java -jar kiblet-server.jar make-owner. If you had one before, "
                    + "name the file that you used so far in kiblet.access-file instead.", file);
        }
        if (canEveryoneRead(file)) {
            LOG.warn("{}: every account of this computer can read this file. Run: chmod 600 '{}'", file, file);
        }
        return store;
    }

    private static boolean hasOwner(AccessStore store) {
        try {
            return store.owner().isPresent();
        } catch (StoreFailed e) {
            throw new AccessFile.Failed(e);
        }
    }

    /** False on a system without such rights. */
    private static boolean canEveryoneRead(Path file) {
        try {
            return Files.getPosixFilePermissions(file).contains(PosixFilePermission.OTHERS_READ);
        } catch (IOException | UnsupportedOperationException e) {
            return false;
        }
    }

    private static Path file(Environment settings) {
        try {
            return AccessFile.path(settings);
        } catch (PlaceholderResolutionException e) {
            throw BadSetting.unresolved("One of the settings kiblet.access-file and kiblet.database");
        }
    }
}
