// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Owner;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.ReadingDesk;
import dev.ocelle.kiblet.core.SourceView;
import dev.ocelle.kiblet.core.source.Failure;
import dev.ocelle.kiblet.core.source.FileFault;
import dev.ocelle.kiblet.core.source.FolderAt;
import dev.ocelle.kiblet.core.source.Source;
import dev.ocelle.kiblet.core.source.SourceFailed;
import dev.ocelle.kiblet.core.source.SourceFolder;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.OwnerChanges;
import dev.ocelle.kiblet.core.store.OwnerView;
import dev.ocelle.kiblet.core.store.ProjectChanges;
import dev.ocelle.kiblet.core.store.ProjectView;
import dev.ocelle.kiblet.core.store.SourceChanges;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.SourceRunner.Watched;
import dev.ocelle.kiblet.source.tests.MemorySource;
import dev.ocelle.kiblet.source.tests.SourceContract.Given;
import dev.ocelle.kiblet.source.tests.SourceContract.Limits;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Delayed;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class SourceRunnerTest {

    private static final Duration SOON = Duration.ofMillis(10);

    @TempDir
    private Path temp;

    private final MemorySource repository = new MemorySource(new Limits(100, 10_000, 100_000));
    private Failing store;
    private Kiblet kiblet;
    private SourceRunner runner;

    @BeforeEach
    void open() {
        store = new Failing(SqliteStore.open(temp.resolve("kiblet.db")));
        kiblet = new Kiblet(store, InstantSource.system(), UUID::randomUUID,
                List.of(source("team"), source("other")));
    }

    @AfterEach
    void close() {
        if (runner != null) {
            runner.close();
        }
        store.close();
    }

    @Test
    void aReadingIsSaidOnceAndAKnownRevisionIsNotReadAgain(CapturedOutput output) {
        var revision = write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        var folder = new Counted(main());

        run(watched("team", folder));
        folder.awaitReadings(4);

        assertThat(lines(output, "team")).containsExactly(
                "Source team: read revision " + revision + ", 1 reports, 0 questions");
        assertThat(List.copyOf(folder.known).subList(0, 3))
                .containsExactly(Optional.empty(), Optional.of(revision), Optional.of(revision));
    }

    @Test
    void aFailureIsSaidAtItsStartAndAtItsEndAndTheFolderIsReadAgain(CapturedOutput output) {
        var revision = write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        var folder = new Counted(main());
        run(watched("team", folder));
        folder.awaitReadings(2);

        repository.takeAway();
        folder.awaitReadings(4);
        assertThat(view("team").failure()).contains(Failure.NOT_REACHED);
        repository.bringBack();
        folder.awaitReadings(4);

        assertThat(lines(output, "team")).hasSize(4).satisfiesExactly(
                first -> assertThat(first).startsWith("Source team: read revision " + revision),
                began -> assertThat(began).startsWith("Source team: cannot be read: NOT_REACHED, "),
                ended -> assertThat(ended).isEqualTo("Source team: can be read again"),
                again -> assertThat(again).isEqualTo(
                        "Source team: read revision " + revision + ", 0 reports, 0 questions"));
        assertThat(view("team").failure()).isEmpty();
    }

    @Test
    void aNewMessageIsSaidOnceWithTheTextFromOutsideEscaped(CapturedOutput output) {
        write("a\u202Eb\u2028c.md", "no fields");
        var folder = new Counted(main());

        run(watched("team", folder));
        folder.awaitReadings(3);

        assertThat(lines(output, "team")).filteredOn(line -> line.contains("file"))
                .containsExactly("Source team: file docs/a\\u{202e}b\\u{2028}c.md: it has no fields at the start");
        assertThat(output.getAll()).doesNotContain("\u202E", "\u2028");
    }

    @Test
    void theWordsOfAFailedReadingAreEscaped(CapturedOutput output) {
        SourceFolder folder = known -> {
            throw new SourceFailed(Failure.OTHER, "odd\u202E\n\u001B words", null);
        };

        run(watched("team", folder));

        await().untilAsserted(() -> assertThat(lines(output, "team"))
                .containsExactly("Source team: cannot be read: OTHER, odd\\u{202e}\\u{a}\\u{1b} words"));
    }

    @Test
    void aFailureWhoseReasonChangesIsSaidAgain(CapturedOutput output) {
        var reason = new AtomicReference<>(Failure.REFUSED);
        var folder = new Counted(known -> {
            throw new SourceFailed(reason.get(), "made up", null);
        });
        run(watched("team", folder));
        folder.awaitReadings(3);

        reason.set(Failure.OTHER);
        folder.awaitReadings(4);

        assertThat(lines(output, "team")).containsExactly("Source team: cannot be read: REFUSED, made up",
                "Source team: cannot be read: OTHER, made up");
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 21, 25})
    void atMostTwentyFilesOfOneReadingHaveALineOfTheirOwn(int files, CapturedOutput output) {
        repository.write("main", IntStream.range(0, files)
                .<Given>mapToObj(file -> new Given.File("docs/" + file + ".md", "no fields".getBytes(UTF_8))).toList());
        var folder = new Counted(main());

        run(watched("team", folder));
        folder.awaitReadings(3);

        assertThat(lines(output, "team")).filteredOn(line -> line.startsWith("Source team: file ")).hasSize(20);
        assertThat(lines(output, "team")).filteredOn(line -> line.contains(" more files "))
                .isEqualTo(files == 20
                        ? List.of()
                        : List.of("Source team: " + (files - 20) + " more files have a message"));
    }

    @Test
    void aFailureThatLastsOverARestartIsSaidOnceMore(CapturedOutput output) {
        repository.takeAway();
        var before = new Counted(main());
        run(watched("team", before));
        before.awaitReadings(2);
        runner.close();

        var after = new Counted(main());
        run(watched("team", after));
        after.awaitReadings(4);

        assertThat(lines(output, "team")).hasSize(2)
                .allSatisfy(line -> assertThat(line).startsWith("Source team: cannot be read: NOT_REACHED, "));
    }

    @Test
    void anythingThrownIsStoredAsOtherWithoutItsWordsAndTriedAgain(CapturedOutput output) {
        var folder = new Counted(known -> {
            throw new AssertionError("made-up-secret");
        });

        run(watched("team", folder));
        folder.awaitReadings(4);

        assertThat(view("team").failure()).contains(Failure.OTHER);
        assertThat(lines(output, "team")).containsExactly("Source team: cannot be read: OTHER, AssertionError");
        assertThat(output.getAll()).doesNotContain("made-up-secret");
    }

    @Test
    void afterAStoreFailureTheSameRevisionIsReadAgain(CapturedOutput output) {
        var revision = write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        var broken = new AtomicBoolean(true);
        // The store breaks and recovers between two readings, never within one.
        var folder = new Counted(known -> {
            store.broken.set(broken.get());
            return main().newest(known);
        });

        run(watched("team", folder));
        folder.awaitReadings(4);
        assertThat(lines(output, "team")).singleElement().asString()
                .startsWith("Source team: the result of a reading cannot be stored: ")
                .contains("made-up disk");
        assertThat(folder.known).containsOnly(Optional.empty());
        broken.set(false);
        folder.awaitReadings(3);

        assertThat(lines(output, "team")).hasSize(2).last()
                .isEqualTo("Source team: read revision " + revision + ", 1 reports, 0 questions");
    }

    @Test
    void aResultThatCannotBeStoredIsNoFaultOfTheSource(CapturedOutput output) {
        var revision = write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        store.breaks.set(1);
        var folder = new Counted(main());

        run(watched("team", folder));
        folder.awaitReadings(4);

        assertThat(lines(output, "team")).containsExactly(
                "Source team: the result of a reading cannot be stored: " + new StoreFailed("made-up disk", false, null),
                "Source team: read revision " + revision + ", 1 reports, 0 questions");
    }

    @ParameterizedTest
    @CsvSource({"TOO_MUCH, 5, 60", "TOO_SLOW, 5, 60", "TOO_MUCH, 90, 90", "NOT_REACHED, 5, 5"})
    void afterAReadingOverALimitTheNextOneWaitsAnHourOrLonger(Failure failure, int every, int minutes) {
        run(new Watched("team", Duration.ofMinutes(every), Optional.empty(), known -> {
            throw new SourceFailed(failure, "made up", null);
        }, desk("team")));

        await().untilAsserted(() -> {
            assertThat(store.changes).hasValue(1);
            assertThat(runner.threads.getQueue()).singleElement().satisfies(next -> assertThat(
                    ((Delayed) next).getDelay(TimeUnit.SECONDS)).isBetween(minutes * 60L - 50, minutes * 60L));
        });
    }

    /** The memory is not used up here: the test only throws what Java would throw. */
    @Test
    void tooLittleMemoryCountsAsOverALimit(CapturedOutput output) {
        run(watched("team", known -> {
            throw new OutOfMemoryError("made-up-secret");
        }));

        await().untilAsserted(() -> {
            assertThat(lines(output, "team")).containsExactly("Source team: cannot be read: TOO_MUCH, "
                    + "Java does not have enough memory to compare this folder.");
            assertThat(runner.threads.getQueue()).singleElement().satisfies(next -> assertThat(
                    ((Delayed) next).getDelay(TimeUnit.MINUTES)).isBetween(58L, 60L));
        });
        assertThat(view("team").failure()).contains(Failure.TOO_MUCH);
    }

    /** The store wraps whatever ends its work. */
    @Test
    void tooLittleMemoryInsideTheStoreCountsAsOverALimit(CapturedOutput output) {
        write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        store.cause = new IllegalStateException(new OutOfMemoryError("made-up-secret"));
        store.breaks.set(1);

        run(watched("team", main()));

        await().untilAsserted(() -> {
            assertThat(lines(output, "team")).containsExactly("Source team: cannot be read: TOO_MUCH, "
                    + "Java does not have enough memory to compare this folder.");
            assertThat(runner.threads.getQueue()).singleElement().satisfies(next -> assertThat(
                    ((Delayed) next).getDelay(TimeUnit.MINUTES)).isBetween(58L, 60L));
        });
    }

    @Test
    void aSourceThatHangsHoldsUpNoOther(CapturedOutput output) {
        write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        var release = new CountDownLatch(1);
        var hanging = new Counted(known -> {
            awaitUninterrupted(release);
            return Optional.empty();
        });
        var other = new Counted(main());

        run(watched("team", hanging), watched("other", other));
        other.awaitReadings(5);

        hanging.awaitFirstReading();
        assertThat(hanging.known).hasSize(1);
        assertThat(lines(output, "other")).singleElement().asString().contains("1 reports");
        release.countDown();
    }

    @Test
    void theTimeBetweenTwoReadingsCountsFromTheEndOfOne() {
        var spans = new CopyOnWriteArrayList<long[]>();
        var folder = new Counted(known -> {
            var from = System.nanoTime();
            sleep(Duration.ofMillis(60));
            spans.add(new long[] {from, System.nanoTime()});
            return Optional.empty();
        });

        run(new Watched("team", Duration.ofMillis(40), Optional.empty(), folder, desk("team")));
        await().until(() -> spans.size() >= 3);

        for (int i = 1; i < 3; i++) {
            assertThat(spans.get(i)[0] - spans.get(i - 1)[1]).isGreaterThanOrEqualTo(Duration.ofMillis(39).toNanos());
        }
    }

    @Test
    void aReadingThatEndsBecauseTheServerStopsIsNoFailure(CapturedOutput output) {
        var ended = new CountDownLatch(1);
        var folder = new Counted(known -> {
            awaitUninterrupted(ended);
            throw new SourceFailed(Failure.TOO_SLOW, "Kiblet is stopping.", null);
        });
        runner = new SourceRunner(List.of(watched("team", folder)), ended::countDown);
        runner.start();
        folder.awaitFirstReading();

        runner.close();

        assertThat(store.changes).hasValue(0);
        assertThat(lines(output, "team")).isEmpty();
        assertThat(folder.known).hasSize(1);
    }

    @Test
    void closingWaitsOnlySecondsAndStoresNothingAfterwards(CapturedOutput output) {
        write("0001.md", Repositories.record(1, "active", "Logs are plain text."));
        var release = new CountDownLatch(1);
        var returned = new AtomicBoolean();
        var folder = new Counted(known -> {
            awaitUninterrupted(release);
            var found = main().newest(known);
            returned.set(true);
            return found;
        });
        run(watched("team", folder));
        folder.awaitFirstReading();

        var from = System.nanoTime();
        runner.close();
        assertThat(Duration.ofNanos(System.nanoTime() - from)).isLessThan(Duration.ofSeconds(8));
        release.countDown();
        await().untilTrue(returned);
        sleep(Duration.ofMillis(100));

        assertThat(store.changes).hasValue(0);
        assertThat(lines(output, "team")).isEmpty();
    }

    @Test
    void aProjectThatDoesNotExistIsSaidOnce(CapturedOutput output) {
        var folder = new Counted(known -> Optional.empty());

        run(new Watched("team", SOON, Optional.of(new ProjectId("demo")), folder, desk("team")));
        folder.awaitReadings(3);

        assertThat(lines(output, "team")).containsExactly("Source team: the project demo does not exist yet");
    }

    @ParameterizedTest
    @EnumSource
    void eachFaultOfAFileHasWords(FileFault fault) {
        assertThat(SourceRunner.reason(fault)).contains(" ");
    }

    private static Source source(String name) {
        return new Source(key(name), false, Optional.empty());
    }

    private static SourceKey key(String name) {
        return new SourceKey(name, "/srv/" + name, "main", "docs", Optional.empty());
    }

    private ReadingDesk desk(String name) {
        return kiblet.forSource(key(name));
    }

    private Watched watched(String name, SourceFolder folder) {
        return new Watched(name, SOON, Optional.empty(), folder, desk(name));
    }

    private void run(Watched... watched) {
        runner = new SourceRunner(Arrays.asList(watched), () -> {});
        runner.start();
    }

    private SourceFolder main() {
        return repository.source("main", "docs");
    }

    private String write(String file, String text) {
        return repository.write("main", List.of(new Given.File("docs/" + file, text.getBytes(UTF_8))));
    }

    private SourceView view(String name) {
        return kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON)).sources().stream()
                .filter(each -> each.name().equals(name)).findFirst().orElseThrow();
    }

    /** The log lines of one source, from the message on. */
    private static List<String> lines(CapturedOutput output, String source) {
        var start = "Source " + source + ": ";
        return Arrays.stream(output.getAll().split("\n")).filter(line -> line.contains(start))
                .map(line -> line.substring(line.indexOf(start)).stripTrailing()).toList();
    }

    private static void awaitUninterrupted(CountDownLatch latch) {
        var end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (System.nanoTime() < end) {
            try {
                if (latch.await(1, TimeUnit.SECONDS)) {
                    return;
                }
            } catch (InterruptedException e) {
                // As a reading that does not mind interrupts.
            }
        }
    }

    private static void sleep(Duration time) {
        try {
            Thread.sleep(time);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Notes what was known at each reading. */
    private static final class Counted implements SourceFolder {

        final List<Optional<String>> known = new CopyOnWriteArrayList<>();
        private final SourceFolder folder;

        Counted(SourceFolder folder) {
            this.folder = folder;
        }

        @Override
        public Optional<FolderAt> newest(Optional<String> revision) throws SourceFailed {
            known.add(revision);
            return folder.newest(revision);
        }

        void awaitFirstReading() {
            await().until(() -> !known.isEmpty());
        }

        /** Waits for this many more readings to begin. */
        void awaitReadings(int more) {
            var until = known.size() + more;
            await().until(() -> known.size() >= until);
        }
    }

    /** A store whose readings can be made to fail. */
    private static final class Failing implements Store {

        final AtomicBoolean broken = new AtomicBoolean();
        /** So many of the next changes fail. */
        final AtomicInteger breaks = new AtomicInteger();
        final AtomicInteger changes = new AtomicInteger();
        volatile Throwable cause;
        private final Store store;

        Failing(Store store) {
            this.store = store;
        }

        @Override
        public <T> T ask(ProjectId asker, Function<ProjectView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T ask(Owner asker, Function<OwnerView, T> question) {
            return store.ask(asker, question);
        }

        @Override
        public <T> T change(ProjectId asker, Function<ProjectChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(Owner asker, Function<OwnerChanges, T> change) {
            return store.change(asker, change);
        }

        @Override
        public <T> T change(SourceKey reader, Function<SourceChanges, T> change) {
            changes.incrementAndGet();
            if (broken.get() || breaks.getAndDecrement() > 0) {
                throw new StoreFailed("made-up disk", false, cause);
            }
            return store.change(reader, change);
        }

        @Override
        public void close() {
            store.close();
        }
    }
}
