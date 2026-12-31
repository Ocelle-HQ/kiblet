// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static java.util.stream.Collectors.toSet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.Link;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Proposal;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.WorkKind;
import dev.ocelle.kiblet.core.source.SourceKey;
import dev.ocelle.kiblet.server.agents.AskedRules;
import dev.ocelle.kiblet.server.charter.CharterLimits;
import dev.ocelle.kiblet.server.charter.CharterReason;
import dev.ocelle.kiblet.server.charter.Charters.State;
import dev.ocelle.kiblet.server.charter.StandIn;
import dev.ocelle.kiblet.server.charter.StandIn.Pack;
import dev.ocelle.kiblet.server.charter.StandIn.Request;
import dev.ocelle.kiblet.server.follow.Follower.Times;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;

/** The charters beside the store and the sources, as a start makes them, without the addresses. */
@Execution(ExecutionMode.CONCURRENT)
class CharterWiringTest {

    private static final ProjectId ORCHARD = new ProjectId("orchard");
    private static final ProjectId HARBOUR = new ProjectId("harbour");
    private static final ProjectId LANTERN = new ProjectId("lantern");
    private static final ProjectId MEADOW = new ProjectId("meadow");
    private static final Duration LONG = Duration.ofSeconds(30);
    private static final Duration MOMENT = Duration.ofMillis(1);
    private static final Duration HOUR = Duration.ofHours(1);
    private static final Identity AGENT = new Identity("Example agent", Identity.Kind.AGENT);

    @TempDir
    private Path temp;
    private final StandIn service = StandIn.start();
    private StoreConfiguration server;
    private Kiblet kiblet;
    private OwnerDesk owner;

    @AfterEach
    void stop() {
        service.close();
    }

    /** Then only a start and a change that is heard lead to a publication. */
    private void make(ProjectId... named) throws IOException {
        var settings = new MockEnvironment()
                .withProperty("kiblet.database", temp.resolve("kiblet.db").toString())
                .withProperty("kiblet.source-copies", temp.resolve("copies").toString())
                .withProperty("kiblet.charter.address", service.address().toString())
                .withProperty("kiblet.charter.token-file",
                        Files.writeString(temp.resolve("token"), StandIn.TOKEN).toString())
                .withProperty("kiblet.charter.projects",
                        String.join(",", Stream.of(named).map(ProjectId::value).toList()));
        server = new StoreConfiguration(settings,
                Optional.of(new CharterLimits(LONG, LONG, LONG, MOMENT, MOMENT)),
                Optional.of(new Times(HOUR, HOUR, HOUR)));
        kiblet = server.kiblet();
        owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
    }

    private static Content content(ProjectId project, String text, Link... links) {
        return new Content(text, "Mistakes show early.", Priority.P2,
                project == null ? new Reach.AllProjects() : new Reach.OneProject(project), Set.of(), Set.of(),
                List.of(links));
    }

    private Proposal approved(ProjectId project, String text) {
        var proposal = owner.proposeRule(content(project, text));
        owner.yes(proposal.version());
        return proposal;
    }

    private Optional<CharterReason> reason(ProjectId project) {
        return server.charters.states().stream().filter(state -> state.project().equals(project)).map(State::reason)
                .findFirst().orElseThrow();
    }

    private static void waitUntil(Callable<Boolean> isSo) {
        await().pollInterval(MOMENT).atMost(LONG).until(isSo);
    }

    private long uploads(ProjectId project) {
        return service.requests().stream()
                .filter(request -> request.call().equals("PUT /api/v1/packs/kiblet-" + project.value())).count();
    }

    // Every change follows: issue 24, criteria 2 and 5

    @Test
    void everyChangeOfTheOwnerFollowsByItself() throws Exception {
        make(ORCHARD, HARBOUR, LANTERN);
        for (var project : List.of(ORCHARD, HARBOUR, MEADOW)) {
            owner.makeProject(project, "Made up", Set.of(new WorkKind("code")));
        }
        owner.setPublic(HARBOUR, true);
        server.start();
        try {
            waitUntil(() -> reason(ORCHARD).isEmpty() && reason(HARBOUR).isEmpty()
                    && reason(LANTERN).equals(Optional.of(CharterReason.NO_PROJECT)));
            assertThat(service.packs().keySet()).containsExactlyInAnyOrder("kiblet-orchard", "kiblet-harbour");

            var apples = approved(ORCHARD, "Count the apples.");
            follows("approved", ORCHARD, "Count the apples.");
            var boats = approved(HARBOUR, "Tie up the boats.");
            follows("hidden from the public project itself", HARBOUR);
            owner.allowInPublic(boats.version());
            follows("a public permission", HARBOUR, "Tie up the boats.");

            owner.yes(owner.proposeVersion(apples.rule(), content(ORCHARD, "Count the pears.")).version());
            follows("a new version", ORCHARD, "Count the pears.");

            owner.makeProject(LANTERN, "Made up", Set.of());
            approved(LANTERN, "Light it at dusk.");
            follows("a named project is made", LANTERN, "Light it at dusk.");

            var uploads = uploads(HARBOUR);
            var everywhere = approved(null, "Greet everybody.");
            follows("for all projects", ORCHARD, "Count the pears.", "Greet everybody.");
            // It may not see it, and it replaces nothing there.
            assertThat(uploads(HARBOUR)).isEqualTo(uploads);
            owner.allowInPublic(everywhere.version());
            follows("for all projects, also public ones", HARBOUR, "Tie up the boats.", "Greet everybody.");

            owner.changeProject(ORCHARD, "Made up", Set.of(new WorkKind("code"), new WorkKind("docs")));
            follows("kinds", ORCHARD, "Count the pears.", "Greet everybody.");

            owner.setPublic(ORCHARD, true);
            follows("public", ORCHARD, "Greet everybody.");
            owner.setPublic(ORCHARD, false);
            follows("private", ORCHARD, "Count the pears.", "Greet everybody.");

            owner.withdraw(everywhere.version());
            follows("withdrawn", ORCHARD, "Count the pears.");
            // Story 1.5: the last rule of a project.
            owner.withdraw(boats.version());
            follows("withdrawn, the last one", HARBOUR);

            approved(MEADOW, "Mow with a zither.");
            follows("a rule of a project that is not named", ORCHARD, "Count the pears.");
        } finally {
            closesWithin(10);
        }

        assertThat(sentWith("apples")).isNotEmpty();
        assertThat(sentWith("dusk")).isNotEmpty();
        assertThat(sentWith("meadow")).isEmpty();
        assertThat(sentWith("zither")).isEmpty();
    }

    /** Then every named project that is there has the rules of {@code get_rules}, and this one has these. */
    private void follows(String change, ProjectId project, String... texts) {
        await(change).pollInterval(MOMENT).atMost(LONG).until(() -> server.charters.states().stream()
                .allMatch(state -> state.reason().isEmpty()
                        || state.reason().equals(Optional.of(CharterReason.NO_PROJECT))));
        for (var there : owner.projects()) {
            var pack = service.packs().get("kiblet-" + there.id().value());
            if (there.id().equals(MEADOW)) {
                assertThat(pack).as(change).isNull();
                continue;
            }
            assertThat(rules(pack)).as(change + ": " + there.id()).isEqualTo(
                    AskedRules.of(kiblet.forProject(there.id(), AGENT), List.of()).stream()
                            .map(rule -> rule + "\nTo ask for an exception, use Kiblet.").collect(toSet()));
            assertThat(kinds(pack)).as(change + ": " + there.id()).isEqualTo(
                    there.kinds().stream().map(WorkKind::value).collect(toSet()));
        }
        // So that the comparison above is one with the right rules.
        var stored = rules(service.packs().get("kiblet-" + project.value()));
        assertThat(stored).as(change).hasSize(texts.length);
        assertThat(texts).as(change).allMatch(text ->
                stored.stream().anyMatch(rule -> rule.contains("\nRule: " + text + "\n")));
    }

    private static Set<String> rules(Pack pack) {
        return pack.files().entrySet().stream().filter(file -> file.getKey().contains("/directives/"))
                .map(file -> JsonMapper.shared().readTree(file.getValue()).get("intent").asString()).collect(toSet());
    }

    private static Set<String> kinds(Pack pack) {
        return pack.files().entrySet().stream().filter(file -> file.getKey().endsWith("/facets.yaml"))
                .flatMap(file -> JsonMapper.shared().readTree(file.getValue()).at("/facets/0/values").valueStream())
                .map(kind -> kind.get("id").asString()).collect(toSet());
    }

    /** The calls with this word anywhere, also in a packed file. */
    private List<String> sentWith(String word) {
        return service.requests().stream().filter(request -> (request + request.text() + unpacked(request))
                .toLowerCase(Locale.ROOT).contains(word)).map(Request::call).toList();
    }

    private static String unpacked(Request request) {
        return request.call().startsWith("PUT /api/v1/packs/") ? request.unpacked().toString() : "";
    }

    // Who is heard

    @Test
    void aProposalOfAnAgentLeavesItUpToDate() throws Exception {
        make(ORCHARD);
        owner.makeProject(ORCHARD, "Made up", Set.of());
        server.start();
        try {
            waitUntil(() -> reason(ORCHARD).isEmpty());
            var calls = service.requests().size();
            service.fault(request -> true, service.hangs());
            var agent = kiblet.forProject(ORCHARD, AGENT);

            var version = agent.proposeRule(content(ORCHARD, "Count the apples.")).version();

            assertThat(reason(ORCHARD)).isEmpty();
            assertThat(service.requests()).hasSize(calls);
            owner.yes(version);
            assertThat(reason(ORCHARD)).contains(CharterReason.PENDING);
        } finally {
            closesWithin(10);
        }
    }

    // The stop: containers are killed after 10 seconds

    @Test
    void aCallThatHangsDoesNotHoldUpTheEnd() throws Exception {
        make(ORCHARD);
        var isHeld = new CountDownLatch(1);
        service.fault(request -> true, call -> {
            isHeld.countDown();
            service.hangs().handle(call);
        });
        server.start();
        assertThat(isHeld.await(10, TimeUnit.SECONDS)).isTrue();

        closesWithin(3);
        await().pollInterval(MOMENT).atMost(LONG).until(server.charters::ended);
        // Refused while the store is open.
        await().atMost(LONG).ignoreExceptions().untilAsserted(() -> SqliteStore.open(temp.resolve("kiblet.db")).close());
    }

    /**
     * The publication then waits for the store, and nothing can interrupt that. Once behind a reading, and once behind
     * something that the stop does not wait for, so that only the publication shows that the store is in use.
     */
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void aPublicationThatWaitsForTheStoreDoesNotHoldUpTheEndEither(boolean isReading) throws Exception {
        make(ORCHARD);
        var holds = new CountDownLatch(1);
        var goOn = new CountDownLatch(1);
        Runnable change = () -> server.store.change(
                new SourceKey("team", "/team", "main", ".", Optional.empty()), changes -> {
                    holds.countDown();
                    // As a comparison, it does not end when it is interrupted.
                    while (goOn.getCount() > 0) {
                        try {
                            goOn.await();
                        } catch (InterruptedException _) {
                            // It goes on.
                        }
                    }
                    return null;
                });
        if (isReading) {
            server.runner.threads.submit(change);
        } else {
            Thread.startVirtualThread(change);
        }
        assertThat(holds.await(10, TimeUnit.SECONDS)).isTrue();
        try {
            // Its thread is then in this group, and not mistaken for that of another test.
            var group = new ThreadGroup("charter-wiring-test");
            new Thread(group, server::start).start();
            waitUntil(() -> Thread.getAllStackTraces().entrySet().stream()
                    .filter(thread -> thread.getKey().getThreadGroup() == group)
                    .anyMatch(thread -> Stream.of(thread.getValue())
                            .anyMatch(at -> at.getClassName().equals(SqliteStore.class.getName()))));

            closesWithin(8);
            assertThat(server.charters.ended()).isFalse();
        } finally {
            goOn.countDown();
        }
        await().atMost(LONG).ignoreExceptions().untilAsserted(() -> SqliteStore.open(temp.resolve("kiblet.db")).close());
    }

    private void closesWithin(int seconds) throws Exception {
        // Not here: without its limit the end would wait for this test.
        CompletableFuture.runAsync(server::close).get(seconds, TimeUnit.SECONDS);
    }
}
