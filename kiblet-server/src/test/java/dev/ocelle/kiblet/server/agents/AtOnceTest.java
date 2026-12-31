// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.server.agents;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.AskAnswer;
import dev.ocelle.kiblet.core.Case;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.DriftAnswer;
import dev.ocelle.kiblet.core.ExceptionId;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.ProjectDesk;
import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.RequestState;
import dev.ocelle.kiblet.core.RequestTexts;
import dev.ocelle.kiblet.core.VersionId;
import dev.ocelle.kiblet.store.sqlite.SqliteStore;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Calls that arrive at the same time, through the core on SQLite. Not over a port: a project has four calls at a time,
 * so a port would test the turns (SC-004 of the mission {@code kiblet-exceptions-01MB3P6E}).
 */
class AtOnceTest {

    private static final int CALLS = 20;
    /** So that one that happens to go in turn does not pass alone. As many as may wait for a project. */
    private static final int ROUNDS = 20;
    private static final ProjectId SHOP = new ProjectId("shop");

    @TempDir
    Path folder;

    private SqliteStore store;
    private OwnerDesk owner;
    private ProjectDesk shop;
    private VersionId version;

    @BeforeEach
    void start() {
        store = SqliteStore.open(folder.resolve("kiblet.db"));
        var kiblet = new Kiblet(store, InstantSource.system(), UUID::randomUUID);
        owner = kiblet.forOwner(new Identity("Robin Example", Identity.Kind.PERSON));
        owner.makeProject(SHOP, "Shop", Set.of());
        var proposal = owner.proposeRule(new Content("Amounts are whole cents.", "Rounding.", null,
                new Reach.OneProject(SHOP), Set.of(), Set.of(), List.of()));
        owner.yes(proposal.version());
        version = proposal.version();
        shop = kiblet.forProject(SHOP, new Identity("key of the shop", Identity.Kind.AGENT));
    }

    @AfterEach
    void stop() {
        store.close();
    }

    private static <T> List<T> atOnce(int calls, IntFunction<T> call) throws Exception {
        var start = new CyclicBarrier(calls);
        try (var threads = Executors.newFixedThreadPool(calls)) {
            var answers = IntStream.range(0, calls).mapToObj(number -> threads.submit(() -> {
                start.await();
                return call.apply(number);
            })).toList();
            return answers.stream().map(AtOnceTest::of).toList();
        }
    }

    private static <T> T of(Future<T> answer) {
        try {
            return answer.get();
        } catch (Exception failed) {
            throw new AssertionError(failed);
        }
    }

    private AskAnswer ask(String work, String wrong, String reason) {
        return shop.askException(version, new Case(work, "src/Sum.java"), wrong,
                new RequestTexts(reason, "None.", Optional.empty()), _ -> {
                    // No limit of a key.
                });
    }

    private static Map<String, Long> kinds(List<AskAnswer> answers) {
        return answers.stream().collect(Collectors.groupingBy(answer -> answer.getClass().getSimpleName(),
                Collectors.counting()));
    }

    @Test
    void ofEqualRequestsOneIsStored() throws Exception {
        for (var round = 1; round <= ROUNDS; round++) {
            var work = "pull request " + round;

            var answers = atOnce(CALLS, _ -> ask(work, "Uses a float.", "Faster."));

            assertEquals(Map.of("Waits", 1L, "Already", 19L), kinds(answers));
            assertEquals(round, owner.exceptions().size());
        }
    }

    @Test
    void ofEqualReportsOneIsStored() throws Exception {
        for (var round = 1; round <= ROUNDS; round++) {
            var about = new Case("pull request " + round, "src/Sum.java");

            var answers = atOnce(CALLS, _ -> ((DriftAnswer.InForce) shop.reportDrift(version, about, "Uses a float.",
                    _ -> true)).stored());

            assertEquals(1, answers.stream().filter(DriftAnswer.Stored.NEW::equals).count(), answers::toString);
            assertEquals(round, owner.drift(Optional.empty(), Optional.empty(), 100).size());
        }
    }

    @Test
    void ofRequestsForOneBreakWithDifferentReasonsOneIsStored() throws Exception {
        for (var round = 1; round <= ROUNDS; round++) {
            var work = "pull request " + round;

            var answers = atOnce(CALLS, number -> ask(work, "Uses a float.", "Reason " + number));

            assertEquals(Map.of("Waits", 1L, "Already", 19L), kinds(answers));
            assertEquals(round, owner.exceptions().size());
        }
    }

    @Test
    void ofRequestsForOneCaseWithDifferentBreaksThreeAreStored() throws Exception {
        var answers = atOnce(CALLS, number -> ask("pull request 42", "Break " + number, "Faster."));

        assertEquals(Map.of("Waits", 3L, "Full", 17L), kinds(answers));
        assertEquals(3, owner.exceptions().size());
    }

    @Test
    void ofAYesAndANoOneIsStoredAndTheOtherHearsWhich() throws Exception {
        for (var round = 1; round <= ROUNDS; round++) {
            var id = ((AskAnswer.Waits) ask("pull request " + round, "Uses a float.", "Faster.")).id();

            var refusals = atOnce(2, number -> answer(id, number == 0));

            var state = owner.exception(id).asked().state();
            var isYes = state == RequestState.APPROVED;
            assertEquals(isYes ? RequestState.APPROVED : RequestState.REJECTED, state);
            assertTrue(refusals.get(isYes ? 0 : 1).isEmpty(), refusals::toString);
            var refused = refusals.get(isYes ? 1 : 0).orElseThrow();
            assertEquals(isYes, ((Reason.ExceptionAnswered) refused).answer().yes());
        }
    }

    /** Empty if it was stored, else why not. */
    private Optional<Reason> answer(ExceptionId id, boolean yes) {
        try {
            if (yes) {
                owner.yes(id);
            } else {
                owner.no(id);
            }
            return Optional.empty();
        } catch (Refused refused) {
            return Optional.of(refused.reason());
        }
    }
}
