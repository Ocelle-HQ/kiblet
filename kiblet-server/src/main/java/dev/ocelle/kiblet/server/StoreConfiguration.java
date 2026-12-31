// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.server.SourceRunner.Watched;
import dev.ocelle.kiblet.server.SourceSettings.Configured;
import dev.ocelle.kiblet.server.charter.CharterLimits;
import dev.ocelle.kiblet.server.charter.CharterSettings;
import dev.ocelle.kiblet.server.charter.Charters;
import dev.ocelle.kiblet.server.follow.Follower;
import dev.ocelle.kiblet.server.follow.HeardStore;
import dev.ocelle.kiblet.source.git.GitSources;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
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
 * Opens the store, the sources and the charters when the server starts. The store is no bean, so nothing goes past
 * the desks of {@link Kiblet}.
 */
@Configuration(proxyBeanMethods = false)
class StoreConfiguration {

    /** With the 5 seconds for requests and the 2 for readings, the server stops within 10. */
    private static final Duration PATIENCE = Duration.ofSeconds(1);

    Store store;
    private final Kiblet kiblet;
    final SourceRunner runner;
    final Charters charters;

    /**
     * @param limits only a test gives other ones than {@link CharterLimits#REAL}
     * @param times only a test gives other ones than {@link Follower.Times#REAL}
     */
    StoreConfiguration(Environment settings, Optional<CharterLimits> limits, Optional<Follower.Times> times) {
        QuietJGit.install();
        // Before the store: a wrong setting leaves no new database behind.
        var sources = SourceSettings.read(settings);
        var named = CharterSettings.read(settings);
        var git = GitSources.open(sources.copies(), sources.fetchSize(), sources.fetchTime(),
                sources.sources().stream().map(each -> each.source().key()).collect(Collectors.toSet()));
        var opened = StoreAdapters.open(name -> Optional.ofNullable(settings.getProperty(name)));
        charters = new Charters(named, limits.orElse(CharterLimits.REAL), times.orElse(Follower.Times.REAL),
                InstantSource.system(), this::desk);
        store = charters.isOn() ? new HeardStore(opened.store(), this::heard) : opened.store();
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

    private void heard(HeardStore.Writer writer) {
        // Nobody else can change what a project gets.
        if (writer == HeardStore.Writer.OWNER) {
            charters.changed();
        }
    }

    private ProjectDesk desk(ProjectId project) {
        return kiblet.forProject(project, new Identity("kiblet", Identity.Kind.AGENT));
    }

    private boolean exists(ProjectId project) {
        try {
            desk(project).project();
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

    /** Closed below, before the store. */
    @Bean(destroyMethod = "")
    Charters charters() {
        return charters;
    }

    @EventListener(ApplicationReadyEvent.class)
    void start() {
        runner.start();
        charters.start();
    }

    @PreDestroy
    void close() {
        try {
            charters.close();
            runner.close();
        } finally {
            closeStore();
        }
    }

    /**
     * A reading or a publication that still runs may hold the store for many seconds. Then the end of the process ends
     * it: nothing of a reading is stored, and the next start reads the source again and publishes again.
     */
    private void closeStore() {
        if (runner.threads.isTerminated() && charters.ended()) {
            store.close();
            return;
        }
        try {
            Thread.ofPlatform().daemon().name("close-store").start(store::close).join(PATIENCE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
