// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.charter;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.core.store.StoreFailed;
import dev.ocelle.kiblet.server.charter.StandIn.Fault;
import dev.ocelle.kiblet.server.charter.StandIn.Request;
import dev.ocelle.kiblet.server.follow.Follower.Times;
import dev.ocelle.kiblet.server.follow.HeardStore;
import dev.ocelle.kiblet.server.follow.HeardStore.Writer;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Each row of the table in {@code kitty-specs/kiblet-charter-01MB4SAF/data-model.md}. Most tests run the publications
 * themselves, one by one, so that nothing has to be waited for.
 */
@ExtendWith(OutputCaptureExtension.class)
class ChartersTest {

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final ProjectId DOCS = new ProjectId("docs");
    private static final Duration LONG = Duration.ofSeconds(20);
    private static final Duration MOMENT = Duration.ofMillis(1);
    private static final CharterLimits PATIENT = new CharterLimits(LONG, LONG, LONG, MOMENT, MOMENT);
    private static final Duration NEVER = Duration.ofHours(1);
    /** Then only a start, a change and a request of the owner lead to a publication. */
    private static final Times WHEN_ASKED = new Times(NEVER, NEVER, NEVER);

    @TempDir
    private Path folder;
    private final StandIn service = StandIn.start();
    /** Also the time of the start. */
    private long now = 1_000;
    private Charters charters;
    private final Kiblet kiblet = new Kiblet(new HeardStore(new MemoryStore(), writer -> {
        if (writer == Writer.OWNER && charters != null) {
            charters.changed();
        }
    }), () -> Instant.EPOCH, UUID::randomUUID);
    private final OwnerDesk owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
    /** What the store does before it gives a publication the rules. */
    private Runnable reading = () -> { };
    private Runnable askedForTime = () -> { };

    @BeforeEach
    void makeProjects() throws IOException {
        Files.writeString(folder.resolve("token"), StandIn.TOKEN);
        owner.makeProject(SHOP, "Shop", Set.of());
        owner.makeProject(DOCS, "Docs", Set.of());
        restart();
    }

    @AfterEach
    void stop() {
        charters.close();
        service.close();
    }

    /** Everything that was only in memory is gone. */
    private void restart() {
        var settings = new CharterSettings(service.address(), folder.resolve("token"), List.of(SHOP, DOCS));
        charters = new Charters(Optional.of(settings), PATIENT, WHEN_ASKED, () -> {
            askedForTime.run();
            return Instant.ofEpochMilli(now);
        }, project -> {
            reading.run();
            return kiblet.forProject(project, new Identity("kiblet", Identity.Kind.AGENT));
        });
    }

    private void publishAt(long time) {
        now = time;
        charters.publish(SHOP);
    }

    private void changeAt(long time) {
        now = time;
        // Nothing for a charter, so what is written shows what else was wrong.
        owner.makeProject(new ProjectId("p-" + UUID.randomUUID()), "Another", Set.of());
    }

    private VersionId approveAt(long time, String text) {
        now = time;
        var version = owner.proposeRule(new Content(text, "Because.", Priority.P0, new Reach.OneProject(SHOP),
                Set.of(), Set.of(), List.of())).version();
        owner.yes(version);
        return version;
    }

    /** For example {@code pending since 1000 at least}. */
    private void is(String expected) {
        assertEquals(expected, shown(SHOP));
    }

    private String shown(ProjectId project) {
        var state = charters.states().stream().filter(each -> each.project().equals(project)).findFirst().orElseThrow();
        return state.reason().map(CharterReason::word).orElse("up to date") + " since " + state.since().toEpochMilli()
                + (state.atLeast() ? " at least" : "");
    }

    private static Predicate<Request> to(String call) {
        return request -> request.call().startsWith(call);
    }

    private void during(String call, Runnable change) {
        service.fault(1, to(call), Fault.after(change));
    }

    private void fails(int status) {
        service.fault(1, to("GET /api/v1/info"), Fault.answers(StandIn.Answer.of(status, "{}")));
    }

    private boolean isStored(String text) {
        return service.packs().get("kiblet-shop").files().values().stream().anyMatch(file -> file.contains(text));
    }

    // The rows

    @Test
    void aStartIsPendingSinceItAtLeast() {
        assertEquals(List.of("shop kiblet-shop", "docs kiblet-docs"), charters.states().stream()
                .map(state -> state.project().value() + " " + state.charter()).toList());
        is("pending since 1000 at least");
        changeAt(1_100);
        is("pending since 1000 at least");
        publishAt(1_200);
        is("up to date since 1200");
    }

    @Test
    void afterAStartWithNothingWrittenItIsUpToDateSinceItAtLeast() {
        publishAt(1_100);
        now = 2_000;
        restart();
        publishAt(2_100);
        is("up to date since 2000 at least");
        publishAt(2_200);
        is("up to date since 2000 at least");

        changeAt(2_300);
        is("pending since 2300");
        publishAt(2_400);
        is("up to date since 2000 at least");
    }

    @Test
    void whatIsUpToDateStaysSoSinceTheSameTimeIfNothingWasWritten() {
        publishAt(1_100);
        publishAt(1_200);
        is("up to date since 1100");

        service.activation("kiblet-shop", null);
        publishAt(1_300);
        is("up to date since 1300");
    }

    @Test
    void aChangeMakesItPendingUntilAPublicationEnds() {
        publishAt(1_100);
        changeAt(1_200);
        is("pending since 1200");
        changeAt(1_300);
        is("pending since 1200");
        publishAt(1_400);
        is("up to date since 1100");

        approveAt(1_500, "One.");
        publishAt(1_600);
        is("up to date since 1600");
    }

    @Test
    void theFirstFailureAfterAStartIsSinceItAtLeast() {
        fails(401);
        publishAt(1_100);
        is("token-refused since 1000 at least");
        fails(401);
        publishAt(1_200);
        is("token-refused since 1000 at least");
        fails(403);
        publishAt(1_300);
        is("may-not-read since 1300");
        publishAt(1_400);
        is("up to date since 1400");
    }

    @Test
    void aFailureStaysTheReasonUntilAnotherEnd() {
        publishAt(1_100);
        fails(401);
        publishAt(1_200);
        is("token-refused since 1200");
        changeAt(1_300);
        is("token-refused since 1200");
        fails(401);
        publishAt(1_400);
        is("token-refused since 1200");
        // Nothing is written, but Kiblet did not know that it was right.
        publishAt(1_500);
        is("up to date since 1500");

        changeAt(1_600);
        fails(401);
        publishAt(1_700);
        is("token-refused since 1700");
    }

    /** The row that goes before the others, from each state. */
    @Test
    void aChangeAfterAPublicationBeganMakesItPendingAlsoIfItEndsRight() {
        during("GET /api/v1/info", () -> {
            changeAt(1_100);
            changeAt(1_200);
        });
        publishAt(1_050);
        is("pending since 1100");
        publishAt(1_300);
        is("up to date since 1200");

        during("GET /api/v1/activations", () -> changeAt(1_400));
        publishAt(1_350);
        is("pending since 1400");
        publishAt(1_500);
        is("up to date since 1200");

        changeAt(1_600);
        during("GET /api/v1/activations", () -> changeAt(1_700));
        publishAt(1_650);
        is("pending since 1700");
        publishAt(1_800);
        is("up to date since 1200");

        fails(401);
        publishAt(1_900);
        during("GET /api/v1/activations", () -> changeAt(2_000));
        publishAt(1_950);
        is("pending since 2000");
        publishAt(2_100);
        is("up to date since 2000");

        during("GET /api/v1/info", () -> changeAt(2_200));
        service.fault(1, to("GET /api/v1/activations"), Fault.answers(StandIn.Answer.of(401, "{}")));
        publishAt(2_150);
        is("token-refused since 2200");
    }

    @Test
    void afterAStartAChangeDuringTheFirstPublicationKeepsTheStart() {
        publishAt(1_100);
        now = 2_000;
        restart();
        during("GET /api/v1/activations", () -> changeAt(2_100));
        publishAt(2_050);
        is("pending since 2100");
        publishAt(2_200);
        is("up to date since 2000 at least");
    }

    @Test
    void aRequestOfTheOwnerChangesNoState() {
        assertTrue(charters.ask("shop"));
        is("pending since 1000 at least");
        publishAt(1_100);
        charters.ask("shop");
        is("up to date since 1100");
        fails(401);
        publishAt(1_200);
        charters.ask("shop");
        is("token-refused since 1200");
        assertFalse(charters.ask("elsewhere"));
        assertFalse(charters.ask("Shop"));
    }

    // Races

    /** Whoever sees that a charter is up to date after a change finds the change in it. */
    @Test
    void upToDateIsNeverSaidTooEarly() {
        charters.start();
        for (var round = 0; round < 60; round++) {
            var text = "Round " + round + ".";
            // The publication of this one still runs, or ends, when the next one comes.
            changeAt(now + 1);
            var end = System.nanoTime() + round * 100_000L;
            while (System.nanoTime() < end) {
                Thread.onSpinWait();
            }
            var version = approveAt(now + 1, text);
            await().pollInterval(MOMENT).atMost(LONG).until(() -> shown(SHOP).startsWith("up to date"));
            assertTrue(isStored(text), text);
            owner.withdraw(version);
        }
    }

    /** The other way round, a publication could end before the change is noted, and none would come for it. */
    @Test
    void aChangeIsNotedBeforeAPublicationIsDue() {
        charters.start();
        await().pollInterval(MOMENT).atMost(LONG).until(this::areAllUpToDate);
        var test = Thread.currentThread();
        var hasEnded = new CountDownLatch(2);
        askedForTime = () -> {
            if (Thread.currentThread() == test) {
                // Gives the publications their time, if they are due already.
                waitAMoment(hasEnded);
            } else {
                hasEnded.countDown();
            }
        };

        charters.changed();

        await().pollInterval(MOMENT).atMost(Duration.ofSeconds(5)).until(this::areAllUpToDate);
    }

    private boolean areAllUpToDate() {
        return charters.states().stream().allMatch(state -> state.reason().isEmpty());
    }

    private static void waitAMoment(CountDownLatch end) {
        try {
            end.await(300, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void theProjectsTakeTurnsAndTheLastRulesWin() throws Exception {
        var reads = Collections.synchronizedList(new ArrayList<String>());
        var isHeld = new CountDownLatch(1);
        var goOn = new CountDownLatch(1);
        service.fault(1, to("GET /api/v1/packs/kiblet-shop"), call -> {
            isHeld.countDown();
            goOn.await();
            call.send(call.real());
        });
        service.fault(to("GET /api/v1/packs/"), call -> {
            reads.add(call.request.path().substring(call.request.path().lastIndexOf('-') + 1));
            call.send(call.real());
        });
        charters.start();
        assertTrue(isHeld.await(10, TimeUnit.SECONDS));
        var gone = approveAt(1_100, "One.");
        approveAt(1_200, "Two.");
        owner.withdraw(gone);
        goOn.countDown();

        await().pollInterval(MOMENT).atMost(LONG).until(() -> shown(SHOP).startsWith("up to date")
                && shown(DOCS).startsWith("up to date"));

        assertTrue(isStored("Two."));
        assertFalse(isStored("One."));
        // The first is without its first read, which was held. The three changes share one more publication.
        assertEquals(List.of("shop", "docs", "docs", "shop", "shop"), reads);
    }

    // The mark of an upload

    /** The rules A are published, the upload of B is lost, the rules are A again, and then B arrives. */
    @Test
    void anUploadThatArrivesLateDoesNotWin() {
        approveAt(1_100, "A.");
        publishAt(1_200);
        charters.publish(DOCS);
        var other = approveAt(1_300, "B.");
        service.hold();
        service.fault(1, to("PUT /api/v1/packs/"), Fault.LOST);
        publishAt(1_400);
        is("unreachable since 1400");

        owner.withdraw(other);
        service.heal();
        var before = service.requests().size();
        // The mark is that of the other project.
        charters.publish(DOCS);
        assertEquals(before + 3, service.requests().size());
        publishAt(1_500);
        service.release();

        is("up to date since 1500");
        assertTrue(isStored("A."));
        assertFalse(isStored("B."));
        // And it is gone with the success.
        publishAt(1_600);
        is("up to date since 1500");
    }

    // Too little memory

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void afterTooLittleMemoryTheNextPublicationHasANewClient(boolean isCause) throws Exception {
        var clients = Collections.synchronizedList(new ArrayList<Thread>());
        // Java puts the thread of a client into the group of the thread that makes it.
        var group = new ThreadGroup("charters-test");
        Runnable note = () -> clients.addAll(clientsIn(group));
        reading = () -> {
            note.run();
            var tooLittle = new OutOfMemoryError("made up");
            if (isCause) {
                throw new StoreFailed("made up", false, tooLittle);
            }
            throw tooLittle;
        };
        inGroup(group, () -> publishAt(1_100));
        is("too-large since 1000 at least");
        assertEquals(1, clients.size());
        assertTrue(clients.getFirst().join(Duration.ofSeconds(5)), "the client is not ended");

        reading = note;
        inGroup(group, () -> publishAt(1_200));

        is("up to date since 1200");
        assertEquals(2, clients.size());
        assertNotEquals(clients.getFirst(), clients.getLast());
    }

    private static List<Thread> clientsIn(ThreadGroup group) {
        return Thread.getAllStackTraces().keySet().stream()
                .filter(thread -> thread.getThreadGroup() == group && thread.getName().startsWith("HttpClient-"))
                .filter(thread -> thread.getName().endsWith("-SelectorManager")).toList();
    }

    private static void inGroup(ThreadGroup group, Runnable work) throws InterruptedException {
        var thread = new Thread(group, work);
        thread.start();
        thread.join();
    }

    // The log

    @Test
    void theLogSaysWhenAFailureBeginsChangesAndEnds(CapturedOutput output) {
        publishAt(1_050);
        assertEquals(List.of(), said(output));
        fails(401);
        publishAt(1_100);
        fails(401);
        publishAt(1_200);
        changeAt(1_300);
        fails(401);
        publishAt(1_400);
        fails(403);
        publishAt(1_500);
        publishAt(1_600);
        publishAt(1_700);

        assertEquals(List.of("Charter of shop: not up to date: token-refused",
                "Charter of shop: still not up to date, now: may-not-read",
                "Charter of shop: published again, after may-not-read"), said(output));
    }

    private static List<String> said(CapturedOutput output) {
        return output.getAll().lines().filter(line -> line.contains("Charter of shop: "))
                .map(line -> line.substring(line.indexOf("Charter of shop: "))).toList();
    }

    @Test
    void aFailureOfTheStoreIsSaidWithoutItsText(CapturedOutput output) {
        reading = () -> {
            throw new StoreFailed("made-up-text-of-the-store", false, null);
        };
        publishAt(1_100);
        is("own-store since 1000 at least");
        assertEquals(List.of("Charter of shop: not up to date: own-store"), said(output));
        assertFalse(output.getAll().contains("made-up-text"), output.getAll());
    }

    /** Nothing else would show where to look. */
    @Test
    void theLogNamesTheClassOfAnotherFailureAndNotItsText(CapturedOutput output) {
        reading = () -> {
            throw new IllegalStateException("made-up-text-of-a-mistake");
        };
        publishAt(1_100);
        is("other since 1000 at least");
        fails(401);
        publishAt(1_200);
        publishAt(1_300);
        reading = () -> { };
        publishAt(1_400);
        assertEquals(List.of("Charter of shop: not up to date: other (IllegalStateException)",
                "Charter of shop: still not up to date, now: token-refused",
                "Charter of shop: still not up to date, now: other (IllegalStateException)",
                "Charter of shop: published again, after other"), said(output));
        assertFalse(output.getAll().contains("made-up-text"), output.getAll());
    }

    // Start and stop

    @Test
    void whatEndsAfterTheStopChangesNothingAndIsNotSaid(CapturedOutput output) {
        during("GET /api/v1/info", charters::close);
        publishAt(1_100);
        is("pending since 1000 at least");

        restart();
        during("GET /api/v1/info", charters::close);
        service.fault(1, to("GET /api/v1/packs"), Fault.answers(StandIn.Answer.of(401, "{}")));
        assertFalse(charters.publish(SHOP));
        is("pending since 1100 at least");
        assertEquals(List.of(), said(output));
    }

    @Test
    void theStopInterruptsACallAndWaitsForNothing() throws Exception {
        var isHeld = new CountDownLatch(1);
        service.fault(call -> true, call -> {
            isHeld.countDown();
            service.hangs().handle(call);
        });
        charters.start();
        assertTrue(isHeld.await(10, TimeUnit.SECONDS));
        assertFalse(charters.ended());

        charters.close();

        await().pollInterval(MOMENT).atMost(Duration.ofSeconds(5)).until(charters::ended);
        is("pending since 1000 at least");
    }

    @Test
    void withoutAThreadKibletStartsAndTheLogSaysIt(CapturedOutput output) {
        Charters.start(() -> {
            throw new OutOfMemoryError("unable to create native thread");
        });
        assertTrue(output.getAll().contains("No charter is published until the next start of Kiblet, because no thread"
                + " can be made: OutOfMemoryError"), output.getAll());
    }

    @Test
    void withoutSettingsThereIsNothing() {
        var off = new Charters(Optional.empty(), PATIENT, WHEN_ASKED, () -> Instant.EPOCH, _ -> null);
        off.start();
        assertTrue(off.ended());
        off.changed();
        assertFalse(off.isOn());
        assertFalse(off.ask("shop"));
        assertEquals(List.of(), off.states());
        assertTrue(charters.isOn());
        off.close();
    }
}
