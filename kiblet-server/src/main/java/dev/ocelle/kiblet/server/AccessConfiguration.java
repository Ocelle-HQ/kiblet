// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.server.access.BadSetting;
import dev.ocelle.kiblet.server.access.Passwords;
import dev.ocelle.kiblet.server.access.Waits;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import java.nio.file.Path;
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
        if (store.owner().isEmpty()) {
            LOG.warn("{}: there is no owner account yet, so nobody can sign in. Make it on this computer, with the "
                    + "same settings as the server: java -jar kiblet-server.jar make-owner", file);
        }
        return store;
    }

    private static Path file(Environment settings) {
        try {
            return AccessFile.path(settings);
        } catch (PlaceholderResolutionException e) {
            throw BadSetting.unresolved("One of the settings kiblet.access-file and kiblet.database");
        }
    }
}
