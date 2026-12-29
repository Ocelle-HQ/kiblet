// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import jakarta.annotation.PreDestroy;
import java.time.InstantSource;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Opens the database when the server starts. Only {@link Kiblet} is a bean, so nothing goes past its desks. */
@Configuration(proxyBeanMethods = false)
class StoreConfiguration {

    private final SqliteStore store;

    StoreConfiguration(@Value("${kiblet.database}") String database) {
        store = SqliteStore.open(BadFileName.path(database));
    }

    @Bean
    Kiblet kiblet() {
        return new Kiblet(store, InstantSource.system(), UUID::randomUUID);
    }

    @PreDestroy
    void close() {
        store.close();
    }
}
