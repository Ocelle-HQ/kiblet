// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.store.Store;
import jakarta.annotation.PreDestroy;
import java.io.Closeable;
import java.io.IOException;
import java.time.InstantSource;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/** Opens the store when the server starts. Only {@link Kiblet} is a bean, so nothing goes past its desks. */
@Configuration(proxyBeanMethods = false)
class StoreConfiguration {

    private final Store store;
    private final Closeable adapterJars;

    StoreConfiguration(Environment settings) {
        var opened = StoreAdapters.open(name -> Optional.ofNullable(settings.getProperty(name)));
        store = opened.store();
        adapterJars = opened.jars();
        LoggerFactory.getLogger(StoreConfiguration.class).info("Storage adapter in use: {}", opened.name());
    }

    @Bean
    Kiblet kiblet() {
        return new Kiblet(store, InstantSource.system(), UUID::randomUUID);
    }

    /** The store first, because it still needs its classes. */
    @PreDestroy
    void close() throws IOException {
        try (adapterJars) {
            store.close();
        }
    }
}
