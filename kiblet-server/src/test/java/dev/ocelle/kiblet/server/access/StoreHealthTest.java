// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.access;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.access.TestAddresses.TestClock;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class StoreHealthTest extends RealPort {

    private static final String UP = "{\"status\":\"UP\"}";
    private static final String DOWN = "{\"status\":\"DOWN\"}";

    private final TestClock time = new TestClock();
    private int asked;
    private Runnable store = () -> {};

    @Autowired
    private HealthContributorRegistry all;

    private StoreHealth health() {
        return new StoreHealth(() -> {
            asked++;
            store.run();
        }, time, Duration.ofMinutes(1));
    }

    private void passes(Duration duration) {
        time.set(time.instant().plus(duration));
    }

    @Test
    void theAnswerIsOnlyUpOrDown() throws Exception {
        var refusal = send("GET /unknown");

        assertEquals(UP, send("GET /actuator/health").content());
        for (var address : List.of("/liveness", "/readiness", "/storeHealth", "/", "?show-details=always/")) {
            var answer = send("GET /actuator/health" + address, bearer(signIn()));
            assertEquals(address.startsWith("?") ? UP : refusal.content(), answer.content());
        }
        assertEquals(List.of("storeHealth"), all.stream().map(HealthContributorRegistry.Entry::name).toList());
    }

    @Test
    void withoutTheAccessFileItIsDown(CapturedOutput output) throws Exception {
        assertEquals(UP, send("GET /actuator/health").content());
        var away = Files.move(accessFile(), accessFile().resolveSibling("away.db"));
        try {
            clock.set(NOW.plusSeconds(20));
            // On a busy computer the first one can get the last answer.
            var answer = await().atMost(Duration.ofMinutes(1))
                    .until(() -> send("GET /actuator/health"), health -> health.status() == 503);

            assertEquals(DOWN, answer.content());
            assertTrue(output.getAll().contains("Health is DOWN: "), output.getAll());
        } finally {
            Files.move(away, accessFile());
        }
        clock.set(NOW.plusSeconds(40));
        await().atMost(Duration.ofMinutes(1)).until(() -> send("GET /actuator/health").content().equals(UP));
    }

    @Test
    void aRulesStoreThatFailsMakesItDown(@TempDir Path folder) {
        var rules = SqliteStore.open(folder.resolve("kiblet.db"));
        var health = new StoreHealth(new Kiblet(rules, InstantSource.system(), UUID::randomUUID), access, time);
        assertEquals(Status.UP, health.health().getStatus());

        rules.close();
        passes(Duration.ofSeconds(10));

        assertEquals(Status.DOWN, health.health().getStatus());
    }

    @Test
    void itAsksOnceWhenItIsMadeAndThenOnceInTenSeconds() {
        var health = health();
        assertEquals(1, asked);

        for (var request = 0; request < 1_000; request++) {
            health.health();
        }
        passes(Duration.ofMillis(9_999));
        health.health();
        assertEquals(1, asked);

        passes(Duration.ofMillis(1));
        health.health();
        health.health();
        assertEquals(2, asked);
    }

    @Test
    void aClockThatWasSetBackDoesNotKeepAnOldAnswer() {
        var health = health();

        passes(Duration.ofHours(-1));
        health.health();

        assertEquals(2, asked);
    }

    @Test
    void itRecoversAndLogsOnlyTheChanges(CapturedOutput output) {
        store = () -> {
            throw new StoreFailed("made to fail", false, new IllegalStateException("made-up cause"));
        };
        var health = health();
        assertEquals(Status.DOWN, health.health().getStatus());
        passes(Duration.ofSeconds(10));
        assertEquals(Status.DOWN, health.health().getStatus());

        store = () -> {};
        assertEquals(Status.DOWN, health.health().getStatus());
        passes(Duration.ofSeconds(10));
        assertEquals(Status.UP, health.health().getStatus());

        var lines = output.getAll().lines().filter(line -> line.contains("Health is ")).toList();
        assertEquals(2, lines.size(), lines.toString());
        assertTrue(lines.getFirst().contains("DOWN") && lines.getFirst().contains("made to fail")
                && lines.getFirst().contains("made-up cause"), lines.getFirst());
        assertTrue(lines.getLast().endsWith("UP again"), lines.getLast());
    }

    /** As with an adapter whose storage does not answer: the port must open, and a stop must be possible. */
    @Test
    void aFirstCheckThatHangsDoesNotHoldUpTheStart(CapturedOutput output) {
        var goOn = new CountDownLatch(1);
        var health = new StoreHealth(() -> {
            try {
                goOn.await(10, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }, time, Duration.ofMillis(100));
        try {
            assertEquals(Status.DOWN, health.health().getStatus());
            var warnings = output.getAll().lines().filter(line -> line.contains("have not answered")).toList();
            assertEquals(1, warnings.size(), output.getAll());
            assertTrue(warnings.getFirst().contains(" WARN "), warnings.getFirst());
        } finally {
            goOn.countDown();
        }
        await().atMost(Duration.ofMinutes(1)).until(() -> health.health().getStatus() == Status.UP);
        assertFalse(output.getAll().contains("UP again"), "it was never said to be down");
    }

    @Test
    void aCheckThatEndsWithAnErrorLeavesItDownAndTheNextOneAsks(CapturedOutput output) {
        var health = health();
        store = () -> {
            throw new StackOverflowError("made up");
        };
        passes(Duration.ofSeconds(10));
        assertEquals(Status.DOWN, health.health().getStatus());
        assertEquals(2, asked);
        assertTrue(output.getAll().contains("Health is DOWN: java.lang.StackOverflowError: made up"), output.getAll());

        store = () -> {};
        passes(Duration.ofSeconds(10));
        assertEquals(Status.UP, health.health().getStatus());
    }

    @Test
    void whileACheckRunsTheOthersGetTheLastAnswerAndDownWhenItTakesTooLong() throws Exception {
        var health = health();
        var running = new CountDownLatch(1);
        var goOn = new CountDownLatch(1);
        store = () -> {
            running.countDown();
            try {
                goOn.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        };
        passes(Duration.ofSeconds(10));
        try (var threads = Executors.newSingleThreadExecutor()) {
            try {
                var slow = threads.submit(() -> health.health().getStatus());
                running.await();

                passes(Duration.ofSeconds(60));
                assertEquals(Status.UP, health.health().getStatus());
                passes(Duration.ofMillis(1));
                assertEquals(Status.DOWN, health.health().getStatus());
                assertEquals(2, asked);

                goOn.countDown();
                assertEquals(Status.UP, slow.get());
            } finally {
                goOn.countDown();
            }
        }
        store = () -> {};
        assertEquals(Status.UP, health.health().getStatus());
    }

    /** As while a large source is read. Nobody waits until that ends, also not the request that asks the store. */
    @Test
    void aRulesStoreThatIsHeldIsNotDownForAMinute(@TempDir Path folder) throws Exception {
        try (var rules = SqliteStore.open(folder.resolve("kiblet.db"));
                var threads = Executors.newSingleThreadExecutor()) {
            var kiblet = new Kiblet(rules, InstantSource.system(), UUID::randomUUID);
            var asking = new AtomicInteger();
            var health = new StoreHealth(() -> {
                asking.incrementAndGet();
                kiblet.checkStore();
                asking.decrementAndGet();
            }, time, Duration.ofMillis(100));
            var held = new CountDownLatch(1);
            var goOn = new CountDownLatch(1);
            var source = new SourceKey("team", "/team", "main", ".", Optional.empty());
            var reading = threads.submit(() -> rules.change(source, changes -> {
                held.countDown();
                try {
                    return goOn.await(1, TimeUnit.MINUTES);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }));
            try {
                held.await();
                for (var asked = 0; asked < 6; asked++) {
                    passes(Duration.ofSeconds(10));
                    assertEquals(Status.UP, health.health().getStatus());
                }
                assertEquals(1, asking.get());
                passes(Duration.ofSeconds(10));
                assertEquals(Status.UP, health.health().getStatus());
                passes(Duration.ofMillis(1));
                assertEquals(Status.DOWN, health.health().getStatus());
                assertFalse(reading.isDone());
            } finally {
                goOn.countDown();
            }
            assertTrue(reading.get());
            await().atMost(Duration.ofMinutes(1)).until(() -> health.health().getStatus() == Status.UP);
        }
    }
}
