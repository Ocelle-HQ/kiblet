// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.server.access.Secret;
import dev.ocelle.kiblet.server.access.Secrets;
import dev.ocelle.kiblet.server.charter.StandIn;
import dev.ocelle.kiblet.server.charter.StandIn.Request;
import dev.ocelle.kiblet.store.sqlite.SqliteAccessStore;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import dev.ocelle.kiblet.store.tests.Keys;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

/** The packaged server with a charter service, as a process of its own and with the real times and limits. */
@Execution(ExecutionMode.CONCURRENT)
class PackagedCharterTest {

    /** An option of Java: every class that is loaded, into a file of the folder. */
    static final String LOG_CLASSES = "-Xlog:class+load:file=classes.txt";

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final Duration MOMENT = Duration.ofMillis(20);
    /** Containers are killed after it, and a call to the service can take three times as long. */
    private static final Duration TEN_SECONDS = Duration.ofSeconds(10);
    private static final Predicate<Request> EVERY_CALL = _ -> true;

    @TempDir
    private Path temp;
    private final StandIn service = StandIn.start();
    private final Secret signIn = Secrets.newSignIn();
    private final Secret key = Secrets.newKey();
    private Path folder;
    private List<String> arguments;

    @BeforeEach
    void prepare() throws IOException {
        folder = Files.createDirectory(temp.resolve("data")).toRealPath();
        Files.writeString(folder.resolve("token"), StandIn.TOKEN + "\n");
        arguments = List.of("--kiblet.charter.address=" + service.address(), "--kiblet.charter.token-file=token",
                "--kiblet.charter.projects=shop");

        var now = Instant.now();
        var end = now.plus(Duration.ofDays(1));
        var access = SqliteAccessStore.open(folder.resolve("kiblet-access.db"));
        assertThat(access.makeOwner(new OwnerAccount("Robin Example", "made-up hash", now))).isTrue();
        assertThat(access.addSignIn(new SignIn(UUID.randomUUID(), Secrets.fingerprint(signIn), "Test app", now, end,
                Optional.of(now)), "made-up hash")).isTrue();
        Keys.add(access, new AgentKey(UUID.randomUUID(), Secrets.fingerprint(key), SHOP, "Agent", now, end,
                Optional.empty()));
    }

    @AfterEach
    void stop() {
        service.close();
    }

    /** SC-004, NFR-001 and NFR-005 of the specification. */
    @Test
    void aServiceThatHangsHoldsUpNothingAndNoStop() throws Exception {
        var proposals = proposals(100, 3);
        var goOn = new CountDownLatch(1);
        service.fault(EVERY_CALL, call -> {
            goOn.await();
            call.send(call.real());
        });

        new PackagedServer(temp).withProcess(folder, Map.of("JAVA_TOOL_OPTIONS", LOG_CLASSES), arguments,
                (port, server) -> {
            await().atMost(TEN_SECONDS).until(() -> !service.requests().isEmpty());
            approve(port, proposals.get(0));
            assertThat(call(port, "POST /agents/shop/mcp", key, """
                    {"jsonrpc":"2.0","id":1,"method":"tools/call",\
                    "params":{"name":"get_rules","arguments":{"kinds":[]}}}""")).contains("Rule: Proposal 0.");
            call(port, "POST /owner/charters/shop/attempts", signIn, null);
            assertThat(charter(port)).contains("\"reason\":\"pending\"");
            assertThat(service.requests()).as("the first call is still held").hasSize(1);
            assertThat(hasFollower(server)).isTrue();
            assertThat(hasHttpClient(folder)).isTrue();

            goOn.countDown();
            waitUntilStored("Proposal 0.");
            await().pollInterval(MOMENT).atMost(TEN_SECONDS)
                    .until(() -> charter(port).contains("\"upToDate\":true"));
            var from = System.nanoTime();
            approve(port, proposals.get(1));
            waitUntilStored("Proposal 1.");
            assertThat(Duration.ofNanos(System.nanoTime() - from)).isLessThan(Duration.ofSeconds(5));
            assertThat(service.packs().get("kiblet-shop").files().keySet().stream()
                    .filter(file -> file.contains("/directives/"))).hasSize(102);

            var isHeld = new CountDownLatch(1);
            service.heal();
            service.fault(EVERY_CALL, call -> {
                isHeld.countDown();
                service.hangs().handle(call);
            });
            approve(port, proposals.get(2));
            assertThat(isHeld.await(10, TimeUnit.SECONDS)).isTrue();
            // Here and not by the helper, which kills what does not end and says nothing.
            server.destroy();
            assertThat(server.waitFor(10, TimeUnit.SECONDS)).as("it ends while a call is held").isTrue();
        });
    }

    /** Story 1.4 of the specification: the service accepted the rules, but it never stored them. */
    @Test
    void aStartAfterAKillPublishesWhatWasNotStored() throws Exception {
        var proposals = proposals(1, 1);
        new PackagedServer(temp).withProcess(folder, Map.of(), arguments, (port, server) -> {
            waitUntilStored("Rule 0.");
            await().pollInterval(MOMENT).atMost(TEN_SECONDS)
                    .until(() -> charter(port).contains("\"upToDate\":true"));
            service.hold();
            approve(port, proposals.getFirst());
            await().pollInterval(MOMENT).atMost(TEN_SECONDS).until(() -> uploads() == 2);
            server.destroyForcibly().waitFor();
        });
        assertThat(isStored("Proposal 0.")).isFalse();

        service.heal();
        new PackagedServer(temp).whileRunning(folder, Map.of(), arguments, _ -> waitUntilStored("Proposal 0."));
    }

    private long uploads() {
        return service.requests().stream().filter(request -> request.call().startsWith("PUT /api/v1/packs/")).count();
    }

    private boolean isStored(String text) {
        var pack = service.packs().get("kiblet-shop");
        return pack != null && pack.files().values().stream().anyMatch(file -> file.contains("Rule: " + text));
    }

    private void waitUntilStored(String text) {
        await().alias(text).pollInterval(MOMENT).atMost(TEN_SECONDS).until(() -> isStored(text));
    }

    /** Makes the database, with rules in force too. */
    private List<VersionId> proposals(int rules, int proposals) {
        try (var store = SqliteStore.open(folder.resolve("kiblet.db"))) {
            var owner = new Kiblet(store, InstantSource.system(), UUID::randomUUID)
                    .forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
            owner.makeProject(SHOP, "Shop", Set.of());
            for (var number = 0; number < rules; number++) {
                owner.yes(propose(owner, "Rule " + number + "."));
            }
            var open = new ArrayList<VersionId>();
            for (var number = 0; number < proposals; number++) {
                open.add(propose(owner, "Proposal " + number + "."));
            }
            return open;
        }
    }

    private static VersionId propose(OwnerDesk owner, String text) {
        return owner.proposeRule(new Content(text, "Mistakes show early.", Priority.P2, new Reach.OneProject(SHOP),
                Set.of(), Set.of(), List.of())).version();
    }

    private void approve(int port, VersionId version) throws Exception {
        call(port, "PUT /owner/versions/" + version.value() + "/approval", signIn, null);
    }

    private String charter(int port) throws Exception {
        return call(port, "GET /owner/charters", signIn, null);
    }

    /** @param content may be null */
    private static String call(int port, String request, Secret secret, String content) throws Exception {
        var parts = request.split(" ");
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + parts[1])).timeout(TEN_SECONDS)
                .header("Authorization", "Bearer " + secret.text()).header("Content-Type", "application/json")
                .method(parts[0], content == null ? BodyPublishers.noBody() : BodyPublishers.ofString(content));
        try (var client = HttpClient.newBuilder().proxy(HttpClient.Builder.NO_PROXY).build()) {
            HttpResponse<String> answer = client.send(builder.build(), BodyHandlers.ofString());
            assertThat(answer.statusCode()).as(request + ": " + answer.body()).isBetween(200, 204);
            return answer.body();
        }
    }

    // What the test of a start without the settings must not find

    static boolean hasFollower(Process server) throws Exception {
        var jcmd = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "jcmd").toString(),
                Long.toString(server.pid()), "Thread.print").redirectErrorStream(true).start();
        var threads = new String(jcmd.getInputStream().readAllBytes());
        assertThat(threads).contains("\"VM Thread\"");
        return threads.contains("\"follower\"");
    }

    /** @param folder that of the server, which runs with {@link #LOG_CLASSES} */
    static boolean hasHttpClient(Path folder) throws IOException {
        var classes = Files.readString(folder.resolve("classes.txt"));
        assertThat(classes).contains(" java.lang.Object ");
        return classes.contains(" java.net.http.");
    }
}
