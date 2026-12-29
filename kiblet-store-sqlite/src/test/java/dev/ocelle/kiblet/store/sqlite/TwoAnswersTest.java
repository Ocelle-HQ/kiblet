// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.ocelle.kiblet.core.Answer;
import dev.ocelle.kiblet.core.Content;
import dev.ocelle.kiblet.core.Identity;
import dev.ocelle.kiblet.core.Kiblet;
import dev.ocelle.kiblet.core.OwnerDesk;
import dev.ocelle.kiblet.core.Priority;
import dev.ocelle.kiblet.core.Reach;
import dev.ocelle.kiblet.core.Reason;
import dev.ocelle.kiblet.core.Refused;
import dev.ocelle.kiblet.core.VersionId;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TwoAnswersTest {

    private static final Identity BORIS = new Identity("Boris", Identity.Kind.PERSON);

    @TempDir
    Path temp;

    @Test
    void ofTwoYesesAtOnceOneCountsAndTheOtherIsToldWhich() throws Exception {
        try (var store = SqliteStore.open(temp.resolve("kiblet.db"));
                var threads = Executors.newFixedThreadPool(2)) {
            var kiblet = new Kiblet(store, InstantSource.system(), UUID::randomUUID);
            var alice = kiblet.forOwner(CrashChild.ALICE);
            var boris = kiblet.forOwner(BORIS);
            var together = new CyclicBarrier(2);
            for (var i = 0; i < 20; i++) {
                var proposal = alice.proposeRule(new Content("rule " + i, "because", Priority.P0,
                        new Reach.AllProjects(), Set.of(), Set.of(), List.of()));

                var ofAlice = threads.submit(yes(alice, proposal.version(), together));
                var ofBoris = threads.submit(yes(boris, proposal.version(), together));

                var refusals = List.of(ofAlice.get(), ofBoris.get());
                assertEquals(1, refusals.stream().filter(Optional::isEmpty).count(), refusals::toString);
                var winner = refusals.getFirst().isEmpty() ? CrashChild.ALICE : BORIS;
                var counted = alice.rule(proposal.rule()).versions().getFirst().answer().orElseThrow();
                assertEquals(new Answer(true, winner, counted.at()), counted);
                assertEquals(new Reason.AlreadyAnswered(counted, Optional.empty()),
                        refusals.stream().flatMap(Optional::stream).findFirst().orElseThrow());
            }
            assertEquals(40, alice.history().size());
        }
    }

    /** Gives the reason of the refusal, or nothing if the yes counted. */
    private static Callable<Optional<Reason>> yes(OwnerDesk desk, VersionId version, CyclicBarrier together) {
        return () -> {
            together.await(10, TimeUnit.SECONDS);
            try {
                desk.yes(version);
                return Optional.empty();
            } catch (Refused e) {
                return Optional.of(e.reason());
            }
        };
    }
}
