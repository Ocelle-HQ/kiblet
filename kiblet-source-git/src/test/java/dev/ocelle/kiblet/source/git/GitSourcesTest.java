// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.source.git;

import static dev.ocelle.kiblet.source.git.Sources.assertFails;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceKey;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The way in: which sources it takes, and what closing does. */
@Timeout(value = 60, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
class GitSourcesTest {

    private static final SourceKey REMOTE = Sources.key("https://localhost:1/rules");

    @TempDir
    Path temp;

    @ParameterizedTest
    @ValueSource(strings = {"https://alice@example.org/r", "https://alice:made-up-key@example.org/r",
            "https://example.org/r?made-up-key", "https://example.org/r#made-up-key", "https://example.org/r?",
            "https://example.org/r#", "https://example.org", "https://example.org/", "https:///r", "https://a b/r",
            "http://example.org/made-up-key", "ssh://example.org/r", "git://example.org/r", "file:///r",
            "HTTPS://example.org/r", "ext::sh -c made-up-key", "alice@example.org:r", "folder/r", "", "/r\0"})
    void anotherAddressIsRefusedAndNotShown(String address) {
        var refused = assertThrows(SourcesRefused.class, () -> open(Sources.key(address)));

        assertEquals("Source rules: the address must be https://host/path without user, key, ? and #, or the full"
                + " path of a repository on this computer.", refused.getMessage());
        assertFalse(Files.exists(temp.resolve("copies")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.org/r", "https://example.org:8443/a%20b/r.git/", "https://[::1]/r"})
    void anAddressOverHttpsIsTaken(String address) {
        open(Sources.key(address)).close();

        assertTrue(Files.exists(temp.resolve("copies/lock")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/docs", "docs/", "a//b", "..", "../docs", "docs/./a", "docs/../a"})
    void anotherFolderIsRefused(String folder) {
        assertThrows(SourcesRefused.class, () -> open(Sources.key("/rules", "main", folder)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "*", "a..b", "a b", "main:other", "a.lock"})
    void anotherBranchIsRefused(String branch) {
        assertThrows(SourcesRefused.class, () -> open(Sources.key("/rules", branch, "docs/docs")));
    }

    @Test
    void theFolderHasOneServerAtATime() {
        try (var first = open(REMOTE)) {
            var refused = assertThrows(SourcesRefused.class, () -> open(REMOTE));
            assertEquals(temp.resolve("copies/lock") + ": another Kiblet uses this folder. Stop it, or set another"
                    + " folder with kiblet.source-copies.", refused.getMessage());
        }
        open(REMOTE).close();
    }

    @Test
    void aFolderThatCannotBeMadeIsRefused() throws Exception {
        Files.createFile(temp.resolve("copies"));

        var refused = assertThrows(SourcesRefused.class, () -> open(REMOTE));
        assertTrue(refused.getMessage().startsWith(temp.resolve("copies") + ": FileAlreadyExists"),
                refused.getMessage());
    }

    @Test
    void aFolderThatCannotBeCleanedIsRefusedAndTheLockIsReleased() throws Exception {
        var copies = Files.createDirectory(temp.resolve("copies"));
        // The mark of a change must be a file.
        var other = Files.createDirectories(copies.resolve("0".repeat(64)));
        Files.createDirectories(other.resolve("fetching"));

        assertThrows(SourcesRefused.class, () -> open(REMOTE));
        open(REMOTE).close();
    }

    @Test
    void onlyAConfiguredSourceIsGivenAndOnlyOnce() {
        try (var sources = open(REMOTE)) {
            sources.source(REMOTE, Optional.empty());

            assertThrows(IllegalArgumentException.class, () -> sources.source(REMOTE, Optional.empty()));
            assertThrows(IllegalArgumentException.class,
                    () -> sources.source(Sources.key("/rules"), Optional.empty()));
        }
    }

    @Test
    void closingEndsARunningReadingAndReleasesTheLock() throws Exception {
        var sources = open(REMOTE);
        var running = new CountDownLatch(1);
        var source = sources.source(REMOTE, Optional.of(() -> waitForever(running)));
        var reading = new FutureTask<>(() -> assertFails(Failure.TOO_SLOW, source));
        Thread.ofPlatform().start(reading);
        running.await();

        sources.close();

        reading.get();
        assertFails(Failure.TOO_SLOW, source);
        open(REMOTE).close();
    }

    @Test
    void aCallerThatIsInterruptedEndsItsReadingAndStaysInterrupted() throws Exception {
        try (var sources = open(REMOTE)) {
            var running = new CountDownLatch(1);
            var source = sources.source(REMOTE, Optional.of(() -> waitForever(running)));
            var reading = new FutureTask<>(() -> {
                assertFails(Failure.TOO_SLOW, source);
                return Thread.interrupted();
            });
            var caller = Thread.ofPlatform().start(reading);
            running.await();

            caller.interrupt();

            assertTrue(reading.get());
        }
    }

    @Test
    void closingNeverFindsAReadingWithoutAThread() throws Throwable {
        try (var sources = open(REMOTE)) {
            var reading = new Reading(Thread.ofVirtual(), running -> Optional.empty()) {
                private boolean isLocked;

                @Override
                void start(Duration limit) {
                    isLocked = Thread.holdsLock(sources);
                    super.start(limit);
                }
            };
            sources.run(reading);
            assertTrue(reading.isLocked);
        }
    }

    @Test
    void theLockIsReleasedAlsoIfWaitingFails() throws Exception {
        var sources = open(REMOTE);
        var goOn = new CountDownLatch(1);
        var running = new CountDownLatch(1);
        var reading = new Reading(Thread.ofVirtual(), self -> {
            running.countDown();
            goOn.await();
            return Optional.empty();
        }) {
            @Override
            boolean waitForEnd(Duration most) {
                throw new IllegalStateException("made up");
            }
        };
        Thread.ofPlatform().start(new FutureTask<>(() -> {
            try {
                return sources.run(reading);
            } catch (Throwable e) {
                return e;
            }
        }));
        running.await();

        assertThrows(IllegalStateException.class, sources::close);
        open(REMOTE).close();
    }

    @Test
    void oneSourceIsReadOnceAtATimeAndClosingWaitsForIt() throws Exception {
        var sources = open(REMOTE);
        var running = new CountDownLatch(1);
        var now = new AtomicInteger();
        var most = new AtomicInteger();
        var source = sources.source(REMOTE, Optional.of(() -> {
            most.accumulateAndGet(now.incrementAndGet(), Math::max);
            running.countDown();
            // Goes on for a moment also when it is told to end.
            for (var end = System.nanoTime() + Duration.ofMillis(300).toNanos(); System.nanoTime() < end; ) {
                Thread.onSpinWait();
            }
            now.decrementAndGet();
            return "made-up-key";
        }));
        var readings = List.of(new FutureTask<>(() -> assertThrows(SourceFailed.class, () -> source.newest(
                Optional.empty()))), new FutureTask<>(() -> assertThrows(SourceFailed.class,
                        () -> source.newest(Optional.empty()))));
        readings.forEach(reading -> Thread.ofPlatform().start(reading));
        running.await();
        // Time for the second one to come in, if nothing holds it back.
        Thread.sleep(100);

        sources.close();

        assertEquals(0, now.get(), "a reading goes on after the lock was released");
        for (var reading : readings) {
            reading.get();
        }
        assertEquals(1, most.get(), "two readings of one source at once");
    }

    /** Work that does not end when it is told to: closing waits for a while, and no longer. */
    @Test
    void closingWaitsOnlyForAWhile() throws Exception {
        var sources = open(REMOTE);
        var running = new CountDownLatch(1);
        var goOn = new CountDownLatch(1);
        var source = sources.source(REMOTE, Optional.of(() -> {
            running.countDown();
            while (true) {
                try {
                    goOn.await();
                    return "made-up-key";
                } catch (InterruptedException e) {
                    // Goes on.
                }
            }
        }));
        var reading = new FutureTask<>(() -> assertFails(Failure.TOO_SLOW, source));
        Thread.ofPlatform().start(reading);
        running.await();

        // An interrupted caller does not wait at all, so that this test is short.
        Thread.currentThread().interrupt();
        sources.close();
        assertTrue(Thread.interrupted());

        assertFalse(reading.isDone());
        open(REMOTE).close();
        goOn.countDown();
        reading.get();
    }

    private static String waitForever(CountDownLatch running) {
        running.countDown();
        try {
            new CountDownLatch(1).await();
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
        return "";
    }

    private GitSources open(SourceKey source) {
        return GitSources.open(temp.resolve("copies"), 1 << 20, Duration.ofMinutes(5), Set.of(source));
    }
}
