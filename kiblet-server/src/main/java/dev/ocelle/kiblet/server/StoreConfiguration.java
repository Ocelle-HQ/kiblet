// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.server.SourceRunner.Watched;
import dev.ocelle.kiblet.server.SourceSettings.Configured;
import dev.ocelle.kiblet.source.git.GitSources;
import jakarta.annotation.PreDestroy;
import java.time.InstantSource;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;

/**
 * Opens the store and the sources when the server starts. Only {@link Kiblet} is a bean, so nothing goes past its
 * desks.
 */
@Configuration(proxyBeanMethods = false)
class StoreConfiguration {

    Store store;
    private final Kiblet kiblet;
    final SourceRunner runner;

    StoreConfiguration(Environment settings) {
        QuietJGit.install();
        // Before the store: a wrong source leaves no new database behind.
        var sources = SourceSettings.read(settings);
        var git = GitSources.open(sources.copies(), sources.fetchSize(), sources.fetchTime(),
                sources.sources().stream().map(each -> each.source().key()).collect(Collectors.toSet()));
        var opened = StoreAdapters.open(name -> Optional.ofNullable(settings.getProperty(name)));
        store = opened.store();
        LoggerFactory.getLogger(StoreConfiguration.class).info("Storage adapter in use: {}", opened.name());
        kiblet = new Kiblet(store, InstantSource.system(), UUID::randomUUID,
                sources.sources().stream().map(Configured::source).toList());
        runner = new SourceRunner(sources.sources().stream().map(each -> watched(each, git)).toList(), git::close);
    }

    private Watched watched(Configured configured, GitSources git) {
        var key = configured.source().key();
        return new Watched(key.name(), configured.every(), key.project().filter(project -> !exists(project)),
                git.source(key, configured.secret()), kiblet.forSource(key));
    }

    private boolean exists(ProjectId project) {
        try {
            kiblet.forProject(project, new Identity("kiblet", Identity.Kind.AGENT)).project();
            return true;
        } catch (Refused e) {
            // Nothing else is refused here: the identity is ours.
            return false;
        }
    }

    @Bean
    Kiblet kiblet() {
        return kiblet;
    }

    @EventListener(ApplicationReadyEvent.class)
    void readSources() {
        runner.start();
    }

    @PreDestroy
    void close() {
        try {
            runner.close();
        } finally {
            store.close();
        }
    }
}
