// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.server.access.RealPort;
import dev.ocelle.kiblet.server.charter.CharterLimits;
import dev.ocelle.kiblet.server.charter.CharterReason;
import dev.ocelle.kiblet.server.charter.Charters;
import dev.ocelle.kiblet.server.charter.StandIn;
import dev.ocelle.kiblet.server.charter.StandIn.Answer;
import dev.ocelle.kiblet.server.charter.StandIn.Fault;
import dev.ocelle.kiblet.server.charter.StandIn.Pack;
import dev.ocelle.kiblet.server.follow.Follower.Times;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.logging.LogLevel;
import org.springframework.boot.logging.LoggingSystem;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Every failure at the addresses of the owner, with short waits. The server is closed after the class, because it would
 * go on trying.
 */
@ExtendWith(OutputCaptureExtension.class)
@DirtiesContext
class CharterInServerTest extends RealPort {

    private static final StandIn SERVICE = StandIn.start();
    private static final String NAME = "kiblet-test";
    private static final String INFO = "GET /api/v1/info";
    private static final String PUT_PACK = "PUT /api/v1/packs/";
    /** What the service says and Kiblet does not need. */
    private static final String SAID = "zanzibar";
    /** Of a rule. */
    private static final String RULE = "quokka";
    /** A search word, which stands nowhere else. */
    private static final String SEARCHED_BY = "xylograaf";
    private static Path tokenFile;

    @Autowired
    private Charters charters;
    @TempDir
    private Path temp;
    private final StringBuilder answers = new StringBuilder();
    private int rules;

    @DynamicPropertySource
    static void charters(DynamicPropertyRegistry registry) throws IOException {
        tokenFile = Files.createTempDirectory("charter").resolve("token");
        Files.writeString(tokenFile, StandIn.TOKEN);
        registry.add("kiblet.charter.address", SERVICE::address);
        registry.add("kiblet.charter.token-file", tokenFile::toString);
        registry.add("kiblet.charter.projects", () -> "test,later");
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Short {

        @Bean
        Times times() {
            return new Times(Duration.ofMillis(20), Duration.ofMillis(10), Duration.ofMillis(20));
        }

        @Bean
        CharterLimits limits() {
            return new CharterLimits(Duration.ofSeconds(1), Duration.ofMillis(300), Duration.ofSeconds(5),
                    Duration.ofMillis(1), Duration.ofMillis(5));
        }
    }

    @AfterEach
    void heal() {
        SERVICE.heal();
        level(LogLevel.INFO);
    }

    @AfterAll
    static void stop() {
        SERVICE.close();
    }

    private static void level(LogLevel level) {
        LoggingSystem.get(CharterInServerTest.class.getClassLoader()).setLogLevel(LoggingSystem.ROOT_LOGGER_NAME,
                level);
    }

    private OwnerDesk desk() {
        return kiblet.forOwner(new Identity("Test Owner", Identity.Kind.PERSON));
    }

    private VersionId proposed() {
        return desk().proposeRule(new Content("The " + RULE + " comes first, " + ++rules + ".", "A " + RULE + " waits.",
                Priority.P0, new Reach.OneProject(PROJECT), Set.of(), Set.of(), List.of())).version();
    }

    private Received ownerAsks(String request) throws IOException {
        var answer = send(request, bearer(signIn()));
        answers.append(answer.head()).append(answer.content()).append('\n');
        return answer;
    }

    /** What the owner sees: {@code null} if it is up to date. */
    private String seen(String project) throws IOException {
        var content = ownerAsks("GET /owner/charters").content();
        var entry = content.substring(content.indexOf("{\"project\":\"" + project + "\""));
        var reason = entry.substring(entry.indexOf("\"reason\":") + "\"reason\":".length());
        return reason.startsWith("null") ? "" : reason.substring(1, reason.indexOf('"', 1));
    }

    private void waitUntilSeen(String project, String reason) throws Exception {
        until(() -> seen(project).equals(reason), project + " is not seen as: " + reason);
    }

    // Every failure: SC-007 and SC-008 of the specification, issue 24, criterion 10

    private interface Step {
        void run() throws Exception;
    }

    private static String problem(int status, String code) {
        return """
                {"title":"%1$s","detail":"%1$s","instance":"%1$s","status":%2$d,"code":"%3$s",\
                "violations":[{"code":"%1$s","message":"%1$s"}]}""".formatted(SAID, status, code);
    }

    private static Step answers(String call, int status, String code) {
        return () -> SERVICE.fault(request -> request.call().startsWith(call),
                Fault.answers(Answer.of(status, problem(status, code))));
    }

    /** The causes, for the project {@code test}. */
    private Map<CharterReason, Step> causes() {
        var causes = new EnumMap<CharterReason, Step>(CharterReason.class);
        causes.put(CharterReason.OWN_STORE, () -> change("ALTER TABLE project_entry RENAME TO made_up"));
        // With the token in it, twice.
        causes.put(CharterReason.TOKEN_FILE, () -> Files.writeString(tokenFile, StandIn.TOKEN + "\n" + StandIn.TOKEN));
        causes.put(CharterReason.TOKEN_REFUSED, answers(INFO, 401, SAID));
        causes.put(CharterReason.MAY_NOT_READ, answers("GET", 403, "scope_missing"));
        causes.put(CharterReason.MAY_NOT_WRITE, answers(PUT_PACK, 403, "scope_missing"));
        causes.put(CharterReason.REGISTRATION_OFF, answers(PUT_PACK, 503, "pack_source_unavailable"));
        causes.put(CharterReason.UNREACHABLE, () -> SERVICE.fault(request -> true, Fault.CUT));
        causes.put(CharterReason.TOO_SLOW, () -> SERVICE.fault(request -> true, SERVICE.drips()));
        causes.put(CharterReason.VERSION_NOT_SUPPORTED, () -> SERVICE.version("0.3." + SAID));
        causes.put(CharterReason.BAD_ANSWER, answers(INFO, 500, SAID));
        causes.put(CharterReason.NAME_TAKEN, () -> SERVICE.pack(NAME, new Pack(SAID, SAID, "registered", Map.of())));
        causes.put(CharterReason.HELD_BY_A_PACK, answers(PUT_PACK, 409, "artifact_referenced"));
        causes.put(CharterReason.TOO_LARGE, answers(PUT_PACK, 413, SAID));
        causes.put(CharterReason.REFUSED, () -> {
            SERVICE.fault(request -> request.call().startsWith(PUT_PACK), call -> call.send(new Answer(202, "{}",
                    Map.of("Location", "https://" + SAID + ".example/" + SAID + "/01M4P01D5TWB5FKZGNNQG3943Z"))));
            SERVICE.fault(request -> request.path().startsWith("/api/v1/pack-registrations/"), Fault.answers(Answer.of(200,
                    "{\"state\":\"refused\",\"detail\":\"" + SAID + "\",\"problem\":" + problem(422, SAID) + "}")));
        });
        causes.put(CharterReason.OTHER, () -> SERVICE.fault(request -> true, SERVICE.hangs()));
        return causes;
    }

    private void theCauseGoes() throws Exception {
        SERVICE.heal();
        SERVICE.version("0.3.0");
        Files.writeString(tokenFile, StandIn.TOKEN);
        if (SERVICE.packs().get(NAME) != null && SERVICE.packs().get(NAME).packId().equals(SAID)) {
            SERVICE.pack(NAME, null);
        }
    }

    private void change(String sql) throws SQLException {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + database);
                var statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 10000");
            statement.execute(sql);
        }
    }

    @Test
    void theOwnerSeesEveryFailureAndItsEndAndNothingElseGetsOut(CapturedOutput output) throws Exception {
        level(LogLevel.TRACE);
        waitUntilSeen("later", "no-project");
        desk().makeProject(new ProjectId("later"), "Made up", Set.of());
        waitUntilSeen("later", "");
        waitUntilSeen("test", "");
        var causes = causes();
        assertThat(causes.keySet()).as("every reason but the two of a start").containsExactlyInAnyOrder(
                Arrays.stream(CharterReason.values()).filter(reason -> reason != CharterReason.PENDING
                        && reason != CharterReason.NO_PROJECT).toArray(CharterReason[]::new));

        for (var cause : causes.entrySet()) {
            // Something to write, for the failures of a write.
            var version = proposed();
            cause.getValue().run();
            if (cause.getKey() != CharterReason.OWN_STORE) {
                desk().yes(version);
            }
            until(() -> {
                if (cause.getKey() == CharterReason.OTHER) {
                    // Nothing that a service does leads to it.
                    follower().interrupt();
                }
                return seen("test").equals(cause.getKey().word());
            }, "not seen: " + cause.getKey());

            if (cause.getKey() == CharterReason.OWN_STORE) {
                change("ALTER TABLE made_up RENAME TO project_entry");
            }
            theCauseGoes();
            waitUntilSeen("test", "");
        }
        Files.write(tokenFile, (StandIn.TOKEN + "\u00e4").getBytes(StandardCharsets.UTF_8));
        waitUntilSeen("test", "token-file");
        theCauseGoes();
        waitUntilSeen("test", "");
        assertThat(ownerAsks("POST /owner/charters/" + SAID.replace("z", "x") + "/attempts").status()).isEqualTo(404);

        LoggerFactory.getLogger(getClass()).trace("the log is at TRACE");
        assertThat(output.getAll()).contains("the log is at TRACE", "Charter of test: not up to date: other (");
        // The search is for something that was sent.
        assertThat(SERVICE.requests()).anyMatch(request -> request.headers().toString().contains(StandIn.TOKEN));
        assertThat(SERVICE.packs().get(NAME).files().toString()).contains(RULE);
        // Not an assertion that shows the text: it is long.
        for (var word : List.of(SAID, RULE, StandIn.TOKEN)) {
            assertThat(output.getAll().contains(word)).as("in the log: " + word).isFalse();
            assertThat(answers.toString().contains(word)).as("in an answer: " + word).isFalse();
        }
    }

    private Thread follower() {
        return (Thread) ReflectionTestUtils.getField(ReflectionTestUtils.getField(charters, "follower"), "thread");
    }

    // An approval: SC-004 of the specification, issue 24, criterion 6

    @Test
    void anApprovalIsNotSlowerWithAServiceThatIsDeadHangsOrDrips() throws Exception {
        var usual = timeOfAnApproval();
        for (var fault : List.of(Fault.CUT, SERVICE.hangs(), SERVICE.drips())) {
            var began = new CountDownLatch(1);
            SERVICE.fault(request -> true, call -> {
                began.countDown();
                fault.handle(call);
            });
            assertThat(began.await(10, TimeUnit.SECONDS)).isTrue();

            // Again and again, because the computer can be busy for a moment.
            await().atMost(Duration.ofSeconds(20))
                    .until(() -> timeOfAnApproval().compareTo(usual.plusMillis(100)) < 0);
            SERVICE.heal();
        }
    }

    /** In the middle of several: the computer does other things too. */
    private Duration timeOfAnApproval() throws IOException {
        var times = new long[9];
        for (var at = 0; at < times.length; at++) {
            var request = "PUT /owner/versions/" + proposed().value() + "/approval";
            var proven = bearer(signIn(NOW.plus(TWELVE_HOURS), Optional.of(NOW)));
            var from = System.nanoTime();
            var answer = send(request, proven);
            times[at] = System.nanoTime() - from;
            assertThat(answer.status()).as(answer.content()).isEqualTo(200);
        }
        Arrays.sort(times);
        return Duration.ofNanos(times[times.length / 2]);
    }

    /** issue 28: agents do not get search words, so the charter service does not either. */
    @Test
    void nothingThatTheServiceGetsHasASearchWord() throws Exception {
        var agent = kiblet.forProject(PROJECT, new Identity("Example agent", Identity.Kind.AGENT));
        var content = new Content("The " + RULE + " is counted.", "It was asked.", Priority.P0,
                new Reach.OneProject(PROJECT), Set.of(), Set.of(), List.of());

        desk().yes(agent.proposeRule(content, List.of(SEARCHED_BY), (_, _) -> {}).own().version());
        until(() -> SERVICE.requests().stream().anyMatch(request -> received(request).contains(content.text())),
                "the rule was not sent");
        waitUntilSeen(PROJECT.value(), "");

        for (var request : SERVICE.requests()) {
            assertThat(received(request)).as(request.call()).doesNotContain(SEARCHED_BY);
        }
    }

    /** With an archive unpacked. */
    private static String received(StandIn.Request request) {
        var body = request.body();
        var isArchive = body.length > 2 && body[0] == 0x1f && body[1] == (byte) 0x8b;
        return request.call() + request.headers() + (isArchive ? request.unpacked() : request.text());
    }

    // The start: story 5.2 of the specification

    @Test
    void aWrongSettingEndsTheStartBeforeADatabaseIsMadeAndIsNotShown(CapturedOutput output) {
        assertThatThrownBy(() -> new SpringApplicationBuilder(KibletServer.class).web(WebApplicationType.NONE)
                .run("--debug", "--kiblet.database=" + temp.resolve("kiblet.db"),
                        "--kiblet.source-copies=" + temp.resolve("copies"),
                        "--kiblet.charter.address=http://" + SAID + ".example", "--kiblet.charter.token-file=token",
                        "--kiblet.charter.projects=shop"))
                .isInstanceOf(RuntimeException.class);

        assertThat(output.getAll()).contains("APPLICATION FAILED TO START", "kiblet.charter.address must be ")
                .doesNotContain(SAID);
        assertThat(temp.resolve("kiblet.db")).doesNotExist();
    }
}
