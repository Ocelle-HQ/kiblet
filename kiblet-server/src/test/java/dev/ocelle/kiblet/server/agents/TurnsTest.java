// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.server.access.LongText;
import dev.ocelle.kiblet.store.tests.MemoryStore;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

class TurnsTest {

    private static final ProjectId SHOP = new ProjectId("shop");
    private static final ProjectId OTHER = new ProjectId("other");
    private static final Tools.Answer DONE = new Tools.Answer("Done.", false);
    private static final Tools.Answer BUSY = new Tools.Answer("Kiblet is busy with other calls of this project. "
            + "Nothing was done, and no rules were given. Rules that you have still count. Try again in a minute, with "
            + "fewer calls at once.", true);

    private static final Supplier<Tools.Answer> NEVER = () -> {
        throw new AssertionError("it ran");
    };

    private final Turns patient = new Turns(Duration.ofMinutes(1));
    private final Turns hasty = new Turns(Duration.ZERO);

    /** Runs while as many calls of the shop as may run at once have not ended. */
    private static <T> T whileFourRun(Turns turns, Supplier<T> work) {
        return whileRunning(4, turns, work);
    }

    private static <T> T whileRunning(int calls, Turns turns, Supplier<T> work) {
        if (calls == 0) {
            return work.get();
        }
        var result = new AtomicReference<T>();
        assertSame(DONE, turns.take(SHOP, () -> {
            result.set(whileRunning(calls - 1, turns, work));
            return DONE;
        }));
        return result.get();
    }

    private static void awaitOneThatWaits(Turns turns, CompletableFuture<?> call) {
        while (!turns.placesOf(SHOP).hasQueuedThreads()) {
            assertFalse(call.isDone(), "it did not wait");
            Thread.onSpinWait();
        }
    }

    @Test
    void theFifthCallWaitsAndRunsWhenOneEnds() throws Exception {
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var fifth = whileFourRun(patient, () -> {
                var call = CompletableFuture.supplyAsync(() -> patient.take(SHOP, () -> DONE), threads);
                awaitOneThatWaits(patient, call);
                return call;
            });

            assertSame(DONE, fifth.get(1, TimeUnit.MINUTES));
        }
        // A queue that is not fair looks the same in a test: only who comes at the right moment gets in before others.
        assertTrue(patient.placesOf(SHOP).isFair());
        assertEquals(10, Turns.LONGEST_WAIT.toSeconds());
    }

    @Test
    void afterTheWaitItIsAnErrorAndNothingRan() {
        assertEquals(BUSY, whileFourRun(hasty, () -> hasty.take(SHOP, NEVER)));

        assertSame(DONE, hasty.take(SHOP, () -> DONE));
        assertSame(DONE, whileRunning(3, hasty, () -> hasty.take(SHOP, () -> DONE)));
    }

    @Test
    void anotherProjectIsNotHeldUp() {
        assertSame(DONE, whileFourRun(hasty, () -> hasty.take(OTHER, () -> DONE)));
    }

    @Test
    void aPlaceIsFreeAgainAfterAFailure() {
        var mistake = new IllegalStateException("made up");
        for (var number = 0; number < 5; number++) {
            assertSame(mistake, assertThrows(IllegalStateException.class, () -> hasty.take(SHOP, () -> {
                throw mistake;
            })));
        }
        assertEquals(4, hasty.placesOf(SHOP).availablePermits());
    }

    /** Nothing interrupts a request today. If something does, it is no reason to run without a place. */
    @Test
    void whoIsInterruptedGetsTheErrorAndStillKnowsIt() {
        Thread.currentThread().interrupt();

        var answer = patient.take(SHOP, NEVER);

        assertTrue(Thread.interrupted(), "the thread no longer knows it");
        assertEquals(BUSY, answer);
        assertEquals(4, patient.placesOf(SHOP).availablePermits());
    }

    // In the address

    private static final Identity AGENT = new Identity("agent", Identity.Kind.AGENT);

    private static String send(McpAddress address, ProjectId project, ProjectDesk desk, String method, String params) {
        var content = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"" + method + "\",\"params\":" + params + "}";
        return address.message(project.value(), new LongText(new AtomicReference<>(
                ByteBuffer.wrap(content.getBytes(StandardCharsets.UTF_8)))), desk).getBody();
    }

    private static LongText longText() {
        return new LongText(new AtomicReference<>(ByteBuffer.wrap(new byte[20_000])));
    }

    /** Would wait for longer than it may if somebody held one of them. */
    private static String withBothLongPlaces() {
        return longText().with(_ -> longText().with(_ -> "both are free"));
    }

    /** The long call would hold one of the two places for long texts, which every project needs. */
    @Test
    void onlyToolsWaitAndTheyHoldUpNobodyElseMeanwhile() throws Exception {
        var kiblet = new Kiblet(new MemoryStore(), () -> Instant.EPOCH, UUID::randomUUID);
        var owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
        owner.makeProject(SHOP, "Shop", Set.of());
        owner.makeProject(OTHER, "Other", Set.of());
        var desk = kiblet.forProject(SHOP, AGENT);
        var address = new McpAddress(() -> Instant.EPOCH);
        var text = "x".repeat(9_000);
        var proposal = "{\"name\":\"propose_rule\",\"arguments\":{\"text\":\"" + text + "\",\"reason\":\"" + text
                + "\"}}";
        var places = address.turns().placesOf(SHOP);
        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            places.acquire(4);
            CompletableFuture<String> call;
            try {
                call = CompletableFuture.supplyAsync(() -> send(address, SHOP, desk, "tools/call", proposal), threads);
                awaitOneThatWaits(address.turns(), call);

                assertEquals("both are free", withBothLongPlaces());
                assertEquals(List.of(), owner.waitingProposals());
                for (var method : List.of("ping", "tools/list")) {
                    assertTrue(send(address, SHOP, desk, method, "{}").contains("\"result\""), method);
                }
                assertTrue(send(address, SHOP, desk, "initialize",
                        "{\"protocolVersion\":\"2025-11-25\","
                        + "\"capabilities\":{},\"clientInfo\":{\"name\":\"a\",\"version\":\"1\"}}").contains("\"result\""));
                assertTrue(send(address, OTHER, kiblet.forProject(OTHER, AGENT), "tools/call",
                        "{\"name\":\"get_rules\"}").contains("No approved rule applies."));
            } finally {
                places.release(4);
            }
            assertTrue(call.get(1, TimeUnit.MINUTES).contains("Proposed as rule "));
        }
        assertEquals(new Content(text, text, null, new Reach.OneProject(SHOP), Set.of(), Set.of(), List.of()),
                owner.waitingProposals().getFirst().versions().getFirst().content());
    }
}
