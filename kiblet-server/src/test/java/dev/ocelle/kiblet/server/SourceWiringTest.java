// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.core.store.Store;
import dev.ocelle.kiblet.server.SourceRunner.Watched;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.IOException;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.env.MockEnvironment;
import org.yaml.snakeyaml.error.YAMLException;

@ExtendWith(OutputCaptureExtension.class)
class SourceWiringTest {

    @TempDir
    private Path temp;

    @Test
    void withoutASourceNoThreadStartsAndNoFolderIsMade() {
        var before = sourceThreads();

        try (var context = start()) {
            assertThat(sourceThreads()).isEqualTo(before);
        }

        assertThat(temp.resolve("copies")).doesNotExist();
    }

    @Test
    void aSourceIsReadAtTheStart(CapturedOutput output) throws Exception {
        var repository = temp.resolve("team");
        var revision = Repositories.commit(repository, "0001.md",
                Repositories.record(1, "active", "Logs are plain text."));
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"))) {
            new Kiblet(store, InstantSource.system(), UUID::randomUUID)
                    .forOwner(new Identity("Robin Example", Identity.Kind.PERSON))
                    .makeProject(new ProjectId("there"), "Demo", Set.of());
        }
        var arguments = new ArrayList<>(List.of(source(0, "here", repository.toString(), "there")));
        arguments.addAll(List.of(source(1, "gone", repository.toString(), "not-there")));

        try (var context = start(arguments.toArray(String[]::new))) {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(output.getAll()).contains(
                    "Source here: read revision " + revision + ", 1 reports, 0 questions",
                    "Source gone: read revision " + revision + ", 1 reports, 0 questions"));
        }

        assertThat(output.getAll()).contains("Source gone: the project not-there does not exist yet")
                .doesNotContain("the project there does not exist");
    }

    @Test
    void theCopyOfARemovedSourceIsGoneAfterTheNextStart(CapturedOutput output) throws Exception {
        var copies = temp.resolve("copies");

        try (var context = start(source(0, "far", "https://localhost:1/team.git", "all"))) {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(output.getAll()).contains("Source far: cannot be read: "));
        }
        assertThat(folders(copies)).hasSize(1);
        try (var context = start()) {
            assertThat(folders(copies)).isEmpty();
        }
    }

    @Test
    void jgitWritesNothingIntoTheLogWhateverTheSettingsSay() {
        var named = "org.eclipse.jgit.transport.PacketLineIn";

        try (var context = start("--logging.level.root=trace", "--logging.level." + named + "=trace")) {
            var logger = LoggerFactory.getLogger(named);
            assertThat(logger.isTraceEnabled()).isFalse();
            assertThat(logger.isDebugEnabled()).isFalse();
            assertThat(logger.isInfoEnabled()).isFalse();
            assertThat(logger.isWarnEnabled()).isFalse();
            assertThat(logger.isErrorEnabled()).isFalse();
        }
        // Puts the levels back for the tests that follow.
        start().close();
    }

    @Test
    void aSourceThatTheGitModuleRefusesEndsTheStartBeforeADatabaseIsMade(CapturedOutput output) {
        assertThatThrownBy(() -> start(source(0, "team", "relative/path", "all")))
                .isInstanceOf(RuntimeException.class);

        assertThat(output.getAll()).contains("APPLICATION FAILED TO START", "Source team: the address must be");
        assertThat(temp.resolve("kiblet.db")).doesNotExist();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "key: \"made-up-key-4f81c0d2",
        "\tkey: made-up-key-4f81c0d2",
        "key: @made-up-key-4f81c0d2",
        "key: made-up-key-4f81c0d2\n      key: made-up-key-4f81c0d2",
        "key: \"made-up-key-4f81c0d2\u0007\""})
    void aMistakeInAYamlFileShowsTheLineAndNeverItsText(String slip, CapturedOutput output) throws Exception {
        var file = Files.writeString(temp.resolve("wrong.yml"), """
                kiblet:
                  sources:
                    - name: team
                      %s
                """.formatted(slip));

        assertThatThrownBy(() -> start("--debug", "--spring.config.additional-location=" + file))
                .isInstanceOf(RuntimeException.class);

        assertThat(output.getAll()).contains("APPLICATION FAILED TO START", "A settings file is not valid YAML")
                .doesNotContain("made-up-key");
        // A character that may not be in the file at all has no line.
        if (!slip.contains("\u0007")) {
            assertThat(output.getAll()).contains(", at line " + (slip.contains("\n") ? 5 : 4) + ".");
        }
        start().close();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "--spring.application.json={\"kiblet.sources[0].key\": made-up-key-4f81c0d2}",
        "int",
        "float"})
    void aMistakeThatOtherParsersFindNeverShowsItsText(String slip, CapturedOutput output) throws Exception {
        // A number that YAML is told to read, and cannot.
        var argument = slip.startsWith("--") ? slip : "--spring.config.additional-location="
                + Files.writeString(temp.resolve("wrong.yml"), "key: !!" + slip + " made-up-key-4f81c0d2\n");

        assertThatThrownBy(() -> start("--debug", argument)).isInstanceOf(RuntimeException.class);

        assertThat(output.getAll()).contains("APPLICATION FAILED TO START", "Its text is not shown")
                .doesNotContain("made-up-key");
        start().close();
    }

    /** Spring logs the cause of an analysis at debug. */
    @Test
    void theRefusalOfAYamlFileKeepsNothingOfTheParser() {
        var analysis = new RefusedStartAnalyzer()
                .analyze(new IllegalStateException(new YAMLException("made-up-key-4f81c0d2")));

        assertThat(analysis.getCause()).isNull();
        assertThat(analysis.getDescription()).startsWith("A settings file is not valid YAML. ")
                .doesNotContain("made-up-key");
    }

    @Test
    void theLineOfAFailedReadingNamesAKeyFileThatCannotBeRead(CapturedOutput output) {
        try (var context = start(source(0, "far", "https://localhost:1/team.git", "all", "key-file",
                temp.resolve("no-such-key").toString()))) {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(() -> assertThat(output.getAll())
                    .contains("Source far: cannot be read: OTHER, The repository cannot be read (KeyFileNotReadable)."));
        }
    }

    @Test
    void theTimeBetweenTwoReadingsIsThatOfTheSetting() throws Exception {
        try (var context = start(source(0, "team", temp.toString(), "all", "every", "7m"))) {
            assertThat(context.getBean(StoreConfiguration.class).runner.sources).extracting(Watched::every)
                    .containsExactly(Duration.ofMinutes(7));
        }
    }

    @Test
    void nothingIsReadBeforeTheServerIsReady() {
        var settings = new MockEnvironment()
                .withProperty("kiblet.database", temp.resolve("kiblet.db").toString())
                .withProperty("kiblet.sources[0].name", "team")
                .withProperty("kiblet.sources[0].address", temp.toString())
                .withProperty("kiblet.sources[0].branch", "main")
                .withProperty("kiblet.sources[0].folder", ".")
                .withProperty("kiblet.sources[0].project", "all");
        var configuration = new StoreConfiguration(settings, Optional.empty(), Optional.empty());
        try {
            assertThat(configuration.runner.threads.getTaskCount()).isZero();
        } finally {
            configuration.close();
        }
    }

    @Test
    void theReadingsEndBeforeTheStoreCloses() {
        var context = start();
        var configuration = context.getBean(StoreConfiguration.class);
        var store = configuration.store;
        var stopping = new ArrayList<Boolean>();
        configuration.store = (Store) Proxy.newProxyInstance(Store.class.getClassLoader(), new Class<?>[] {Store.class},
                (proxy, method, arguments) -> {
                    stopping.add(configuration.runner.stopping);
                    return method.invoke(store, arguments);
                });

        context.close();

        assertThat(stopping).containsExactly(true);
    }

    /** A full folder is compared for up to 20 seconds, and containers are killed after 10. */
    @Test
    void aReadingThatHoldsTheStoreDoesNotHoldUpTheEnd() throws Exception {
        var context = start();
        var configuration = context.getBean(StoreConfiguration.class);
        var held = new CountDownLatch(1);
        var goOn = new AtomicBoolean();
        var reading = configuration.runner.threads.submit(() -> configuration.store.change(
                new SourceKey("team", "/team", "main", ".", Optional.empty()), changes -> {
                    held.countDown();
                    // As a comparison, it does not look whether it is interrupted.
                    var end = System.nanoTime() + Duration.ofSeconds(30).toNanos();
                    while (!goOn.get() && System.nanoTime() < end) {
                        Thread.onSpinWait();
                    }
                    return null;
                }));
        try {
            held.await();
            context.close();
            assertThat(reading.isDone()).isFalse();
        } finally {
            goOn.set(true);
        }
        // Refused while the store is open.
        await().atMost(Duration.ofSeconds(30)).ignoreExceptions()
                .untilAsserted(() -> SqliteStore.open(temp.resolve("kiblet.db")).close());
    }

    @Test
    void theTimeOfAReadingIsThatOfTheSetting(CapturedOutput output) throws Exception {
        try (var host = new ServerSocket(0, 1, InetAddress.getByName("localhost"));
                var context = start("--kiblet.source-fetch.time=1s", "--kiblet.sources[0].name=far",
                        "--kiblet.sources[0].address=https://localhost:" + host.getLocalPort() + "/team.git",
                        "--kiblet.sources[0].branch=main", "--kiblet.sources[0].folder=.",
                        "--kiblet.sources[0].project=all")) {
            await().atMost(Duration.ofSeconds(30)).untilAsserted(
                    () -> assertThat(output.getAll()).contains("Source far: cannot be read: TOO_SLOW, "));
        }
    }

    /** A host that takes the connection and never answers. */
    @Test
    void theEndOfTheServerEndsAReadingThatHangs(CapturedOutput output) throws Exception {
        try (var host = new ServerSocket(0, 1, InetAddress.getByName("localhost"))) {
            host.setSoTimeout(30_000);
            var context = start(source(0, "far", "https://localhost:" + host.getLocalPort() + "/team.git", "all"));
            try (var connection = host.accept()) {
                var from = System.nanoTime();
                context.close();
                assertThat(Duration.ofNanos(System.nanoTime() - from)).isLessThan(Duration.ofSeconds(10));
                // The connection ends, so the reading did not go on.
                connection.setSoTimeout(5_000);
                connection.getInputStream().readAllBytes();
            }
        }
        assertThat(output.getAll()).doesNotContain("Source far: cannot");
    }

    private static long sourceThreads() {
        return Thread.getAllStackTraces().keySet().stream().filter(thread -> thread.getName().startsWith("source-"))
                .filter(Thread::isAlive).count();
    }

    private static List<Path> folders(Path copies) throws IOException {
        try (var entries = Files.list(copies)) {
            return entries.filter(Files::isDirectory).toList();
        }
    }

    private static String[] source(int number, String name, String address, String project) {
        var at = "--kiblet.sources[" + number + "].";
        return new String[] {at + "name=" + name, at + "address=" + address, at + "branch=main",
                at + "folder=docs/adr", at + "project=" + project};
    }

    /** A source with one setting more. */
    private static String[] source(int number, String name, String address, String project, String more,
            String value) {
        var all = new ArrayList<>(List.of(source(number, name, address, project)));
        all.add("--kiblet.sources[" + number + "]." + more + "=" + value);
        return all.toArray(String[]::new);
    }

    private ConfigurableApplicationContext start(String... arguments) {
        var all = new ArrayList<>(List.of("--kiblet.source-copies=" + temp.resolve("copies"),
                "--kiblet.database=" + temp.resolve("kiblet.db")));
        all.addAll(List.of(arguments));
        return new SpringApplicationBuilder(KibletServer.class)
                .web(WebApplicationType.NONE)
                .run(all.toArray(String[]::new));
    }
}
