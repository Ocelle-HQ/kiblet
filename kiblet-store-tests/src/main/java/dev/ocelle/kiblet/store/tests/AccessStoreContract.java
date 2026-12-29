// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * What every {@link AccessStore} must do. To test an adapter, extend this class and say how to open a store.
 *
 * <p>It tests the sentences of the port that are marked "shared" in {@link AccessStore}. An adapter's own tests
 * prove the others: what is seen by another process, what survives a killed process, and what happens when storage
 * fails.
 *
 * <p>The store reads no clock, so every time here is made up, and some lie in the past of any real clock.
 */
@Timeout(value = 20, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
public abstract class AccessStoreContract {

    private static final Instant START = Instant.parse("2001-02-03T04:05:06.789Z");
    private static final Duration KEPT = Duration.ofDays(90);
    private static final Duration MILLI = Duration.ofMillis(1);
    private static final int RACE_ROUNDS = 200;

    private static final ProjectId APPLE = new ProjectId("apple");
    private static final ProjectId BANANA = new ProjectId("banana");

    private static final OwnerAccount ALICE = new OwnerAccount("Alice", "made-up-hash-1", START);
    private static final String HASH = ALICE.passwordHash();
    private static final String NEW_HASH = "made-up-hash-2";

    private Supplier<AccessStore> place;
    private AccessStore store;

    /**
     * A new, empty place. Each {@code get()} opens the store at that place, so a second {@code get()} finds the same
     * data.
     */
    protected abstract Supplier<AccessStore> newPlace();

    @BeforeEach
    void openAnEmptyStore() {
        place = newPlace();
        store = place.get();
    }

    // The account of the owner

    @Test
    void anEmptyStoreHasNothing() {
        assertEquals(Optional.empty(), store.owner());
        assertEquals(Optional.empty(), store.signIn(fingerprint(1)));
        assertEquals(List.of(), store.signIns());
        assertEquals(Optional.empty(), store.earlierSignIn(fingerprint(1)));
        assertEquals(Optional.empty(), store.key(fingerprint(1)));
        assertEquals(List.of(), store.keys(APPLE));
    }

    @Test
    void theOwnerIsMadeOnce() {
        assertTrue(store.makeOwner(ALICE));
        assertFalse(store.makeOwner(new OwnerAccount("Boris", NEW_HASH, at(1))));

        assertEquals(Optional.of(ALICE), store.owner());
    }

    @Test
    void ofSeveralWhoMakeTheOwnerAtTheSameMomentOneWins() throws InterruptedException, ExecutionException {
        var threads = 4;
        for (var round = 0; round < 20; round++) {
            var fresh = newPlace();
            var together = new CyclicBarrier(threads);
            var accounts = new ArrayList<OwnerAccount>();
            var results = new ArrayList<Future<Boolean>>();
            try (var pool = Executors.newFixedThreadPool(threads)) {
                for (var thread = 0; thread < threads; thread++) {
                    var own = fresh.get();
                    var account = new OwnerAccount("Owner " + thread, "made-up-hash-" + thread, at(thread));
                    accounts.add(account);
                    results.add(pool.submit(() -> {
                        together.await();
                        return own.makeOwner(account);
                    }));
                }
            }
            var winners = new ArrayList<OwnerAccount>();
            for (var thread = 0; thread < threads; thread++) {
                if (results.get(thread).get()) {
                    winners.add(accounts.get(thread));
                }
            }
            assertEquals(1, winners.size(), "the number of calls that gave true");
            assertEquals(Optional.of(winners.getFirst()), fresh.get().owner());
        }
    }

    @Test
    void aNewPasswordReplacesHashAndTimeAndKeepsTheName() {
        store.makeOwner(ALICE);

        assertTrue(store.newPassword(NEW_HASH, at(5)));

        assertEquals(Optional.of(new OwnerAccount("Alice", NEW_HASH, at(5))), store.owner());
    }

    @Test
    void withoutAnOwnerThereIsNoNewPasswordNoSignInAndNoProof() {
        assertFalse(store.newPassword(NEW_HASH, at(5)));
        assertFalse(store.addSignIn(signIn(1, at(1), at(100)), HASH));
        assertFalse(store.prove(id(1), at(2), HASH));

        assertEquals(Optional.empty(), store.owner());
        assertEquals(List.of(), store.signIns());
        assertEquals(Optional.empty(), store.earlierSignIn(fingerprint(1)));
    }

    @Test
    void aNewPasswordEndsEverySignIn() {
        store.makeOwner(ALICE);
        var one = signIn(1, at(1), at(100));
        var two = signIn(2, at(2), at(100));
        add(one, HASH);
        add(two, HASH);

        store.newPassword(NEW_HASH, at(5));

        assertEquals(List.of(), store.signIns());
        assertEquals(Optional.empty(), store.signIn(one.fingerprint()));
        assertEquals(Optional.empty(), store.signIn(two.fingerprint()));
        assertFalse(store.prove(one.id(), at(6), NEW_HASH));
        assertEquals(Optional.of(one.id()), store.earlierSignIn(one.fingerprint()));
        assertEquals(Optional.of(two.id()), store.earlierSignIn(two.fingerprint()));
    }

    @Test
    void aNewPasswordChangesNoKey() {
        store.makeOwner(ALICE);
        var key = key(1, APPLE);
        var withdrawn = withdrawnAt(key(2, APPLE), at(3));
        Keys.add(store, key);
        Keys.add(store, withdrawn);

        store.newPassword(NEW_HASH, at(5));

        assertEquals(Set.of(key, withdrawn), keys(APPLE));
        assertEquals(Optional.of(key), store.key(key.fingerprint()));
    }

    // Sign-ins and proofs

    /**
     * The three calls start together, round after round, so that a store which compares the hash in one step and
     * writes in the next lets the new password come in between.
     */
    @Test
    void noSignInOrProofWithTheOldHashOutlivesANewPasswordAtTheSameMoment()
            throws InterruptedException, ExecutionException {
        store.makeOwner(ALICE);
        var changing = place.get();
        var adding = place.get();
        var proving = place.get();
        var hash = HASH;
        try (var pool = Executors.newFixedThreadPool(3)) {
            for (var round = 1; round <= RACE_ROUNDS; round++) {
                var old = hash;
                var next = "made-up-hash-after-round-" + round;
                var there = signIn(2 * round, at(1), at(100));
                var late = signIn(2 * round + 1, at(1), at(100));
                add(there, old);
                var together = new CyclicBarrier(3);
                var calls = List.of(
                        pool.submit(() -> {
                            together.await();
                            return changing.newPassword(next, at(2));
                        }),
                        pool.submit(() -> {
                            together.await();
                            return adding.addSignIn(late, old);
                        }),
                        pool.submit(() -> {
                            together.await();
                            return proving.prove(there.id(), at(2), old);
                        }));
                for (var call : calls) {
                    call.get();
                }
                assertEquals(List.of(), store.signIns(), "sign-ins left in round " + round);
                hash = next;
            }
        }
    }

    @Test
    void whatOneOpenStoreChangesAnotherThatWasOpenBeforeSees() {
        var other = place.get();
        store.makeOwner(ALICE);
        var signIn = proven(signIn(1, at(1), at(100)), at(1));
        var key = key(2, APPLE);
        add(signIn, HASH);
        assertTrue(store.addKey(key, signIn.id(), at(0)));
        assertEquals(Optional.of(ALICE), other.owner());
        assertEquals(Optional.of(signIn), other.signIn(signIn.fingerprint()));
        assertEquals(Optional.of(key), other.key(key.fingerprint()));

        store.newPassword(NEW_HASH, at(2));
        store.withdrawKeys(APPLE, at(3));

        assertEquals(Optional.of(new OwnerAccount("Alice", NEW_HASH, at(2))), other.owner());
        assertEquals(Optional.empty(), other.signIn(signIn.fingerprint()));
        assertEquals(List.of(), other.signIns());
        assertFalse(other.addSignIn(signIn(3, at(4), at(100)), HASH));
        assertEquals(Optional.of(withdrawnAt(key, at(3))), other.key(key.fingerprint()));
    }

    @Test
    void whatWasRemovedStaysRemovedAfterOpeningAgain() {
        store.makeOwner(ALICE);
        var old = signIn(1, at(0), at(100));
        add(old, HASH);
        store.newPassword(NEW_HASH, at(1));
        reopen();
        assertEquals(List.of(), store.signIns());
        assertEquals(Optional.empty(), store.signIn(old.fingerprint()));

        var ended = signIn(2, at(2), at(3));
        add(ended, NEW_HASH);
        var late = at(3).plus(KEPT);
        var next = signIn(3, late, late.plusSeconds(60));
        add(next, NEW_HASH);
        reopen();

        assertEquals(List.of(next), store.signIns());
        assertEquals(Optional.empty(), store.signIn(ended.fingerprint()));
        assertEquals(Optional.empty(), store.earlierSignIn(old.fingerprint()));
    }

    @Test
    void aSignInWithTheCurrentHashIsAdded() {
        store.makeOwner(ALICE);
        var signIn = signIn(1, at(1), at(100));

        assertTrue(store.addSignIn(signIn, HASH));

        assertEquals(Optional.of(signIn), store.signIn(signIn.fingerprint()));
        assertEquals(List.of(signIn), store.signIns());
        assertEquals(Optional.of(signIn.id()), store.earlierSignIn(signIn.fingerprint()));
    }

    @Test
    void aSignInWithAnOldHashChangesNothing() {
        store.makeOwner(ALICE);
        var old = signIn(1, at(1), at(2));
        add(old, HASH);
        store.newPassword(NEW_HASH, at(3));
        var ended = signIn(2, at(4), at(5));
        add(ended, NEW_HASH);
        // Late enough to remove the second one and to forget both.
        var late = at(5).plus(KEPT).plus(KEPT);

        assertFalse(store.addSignIn(signIn(3, late, late.plusSeconds(1)), HASH));

        assertEquals(List.of(ended), store.signIns());
        assertEquals(Optional.of(old.id()), store.earlierSignIn(old.fingerprint()));
        assertEquals(Optional.of(ended.id()), store.earlierSignIn(ended.fingerprint()));
        assertEquals(Optional.empty(), store.earlierSignIn(fingerprint(3)));
    }

    @Test
    void addingASignInRemovesThoseThatEndedNotAfterItBegins() {
        store.makeOwner(ALICE);
        var before = signIn(1, at(1), at(10).minus(MILLI));
        var atTheBegin = signIn(2, at(1), at(10));
        var after = proven(signIn(3, at(1), at(10).plus(MILLI)), at(1));
        add(before, HASH);
        add(atTheBegin, HASH);
        add(after, HASH);
        var endedKey = new AgentKey(id(1), fingerprint(9), APPLE, "ended", at(1), at(2), Optional.empty());
        assertTrue(store.addKey(endedKey, after.id(), at(0)));
        var next = signIn(4, at(10), at(100));

        add(next, HASH);

        assertEquals(Set.of(after, next), new HashSet<>(store.signIns()));
        assertEquals(List.of(endedKey), store.keys(APPLE));
        assertEquals(Optional.empty(), store.signIn(before.fingerprint()));
        assertEquals(Optional.empty(), store.signIn(atTheBegin.fingerprint()));
        assertFalse(store.prove(atTheBegin.id(), at(11), HASH));
        assertEquals(Optional.of(before.id()), store.earlierSignIn(before.fingerprint()));
        assertEquals(Optional.of(atTheBegin.id()), store.earlierSignIn(atTheBegin.fingerprint()));
    }

    @Test
    void aSignInThatHasEndedByAnyClockIsKeptUntilTheNextIsAdded() {
        store.makeOwner(ALICE);
        var signIn = signIn(1, at(1), at(2));

        add(signIn, HASH);

        assertEquals(Optional.of(signIn), store.signIn(signIn.fingerprint()));
        assertEquals(List.of(signIn), store.signIns());
    }

    @Test
    void anEarlierSignInIsForgottenOnlyWhenItBeganMoreThan90DaysBeforeTheNewOne() {
        store.makeOwner(ALICE);
        var now = at(0).plus(KEPT);
        var older = signIn(1, at(0).minus(MILLI), at(1));
        var exactly = signIn(2, at(0), at(1));
        // Still running, so only its record as an earlier sign-in goes.
        var running = signIn(3, at(0).minus(MILLI), now.plusSeconds(60));
        add(older, HASH);
        add(exactly, HASH);
        add(running, HASH);

        add(signIn(4, now, now.plusSeconds(60)), HASH);

        assertEquals(Optional.empty(), store.earlierSignIn(older.fingerprint()));
        assertEquals(Optional.of(exactly.id()), store.earlierSignIn(exactly.fingerprint()));
        assertEquals(Optional.empty(), store.earlierSignIn(running.fingerprint()));
        assertEquals(Optional.of(running), store.signIn(running.fingerprint()));
        var again = new SignIn(id(5), running.fingerprint(), "again", now, now.plusSeconds(60), Optional.empty());
        assertFailsWithKnownOutcome(() -> store.addSignIn(again, HASH));
    }

    @Test
    void aProofReplacesTheEarlierOneOfThatSignInOnly() {
        store.makeOwner(ALICE);
        var one = signIn(1, at(1), at(100));
        var two = signIn(2, at(1), at(100));
        add(one, HASH);
        add(two, HASH);
        assertTrue(store.prove(two.id(), at(2), HASH));
        assertTrue(store.prove(one.id(), at(3), HASH));

        assertTrue(store.prove(one.id(), at(4), HASH));

        assertEquals(Optional.of(proven(one, at(4))), store.signIn(one.fingerprint()));
        assertEquals(Optional.of(proven(two, at(2))), store.signIn(two.fingerprint()));
    }

    @Test
    void aProofWithAnOldHashOrForNoSignInChangesNothing() {
        store.makeOwner(ALICE);
        var signIn = signIn(1, at(1), at(100));
        add(signIn, HASH);
        store.prove(signIn.id(), at(2), HASH);

        assertFalse(store.prove(signIn.id(), at(3), NEW_HASH));
        assertFalse(store.prove(id(2), at(3), HASH));

        assertEquals(List.of(proven(signIn, at(2))), store.signIns());
    }

    @Test
    void aProofWithTheHashFromBeforeANewPasswordIsRefused() {
        store.makeOwner(ALICE);
        store.newPassword(NEW_HASH, at(1));
        var signIn = signIn(1, at(2), at(100));
        add(signIn, NEW_HASH);

        assertFalse(store.prove(signIn.id(), at(3), HASH));

        assertEquals(List.of(signIn), store.signIns());
    }

    @Test
    void theStoreJudgesNoProof() {
        store.makeOwner(ALICE);
        var signIn = signIn(1, at(1), at(10));
        add(signIn, HASH);

        assertTrue(store.prove(signIn.id(), at(20), HASH), "after the end of the sign-in");
        assertTrue(store.prove(signIn.id(), at(5), HASH), "earlier than the proof before");

        assertEquals(List.of(proven(signIn, at(5))), store.signIns());
    }

    @Test
    void endingASignInEndsOnlyThatOne() {
        store.makeOwner(ALICE);
        var one = signIn(1, at(1), at(100));
        var two = signIn(2, at(1), at(100));
        add(one, HASH);
        add(two, HASH);
        store.prove(one.id(), at(2), HASH);

        store.endSignIn(one.id());
        store.endSignIn(id(3));

        assertEquals(Optional.empty(), store.signIn(one.fingerprint()));
        assertEquals(List.of(two), store.signIns());
        assertFalse(store.prove(one.id(), at(3), HASH));
        assertEquals(Optional.of(one.id()), store.earlierSignIn(one.fingerprint()));
    }

    // Fingerprints

    @Test
    void aSecondKeyWithAFingerprintFailsAndChangesNothing() {
        store.makeOwner(ALICE);
        var signIn = proven(signIn(3, at(1), at(100)), at(1));
        add(signIn, HASH);
        var key = key(1, APPLE);
        assertTrue(store.addKey(key, signIn.id(), at(0)));
        var second = new AgentKey(id(2), key.fingerprint(), BANANA, "second", at(1), at(100), Optional.empty());

        assertFailsWithKnownOutcome(() -> store.addKey(second, signIn.id(), at(0)));

        assertEquals(Optional.of(key), store.key(key.fingerprint()));
        assertEquals(List.of(key), store.keys(APPLE));
        assertEquals(List.of(), store.keys(BANANA));
    }

    @Test
    void theFingerprintOfAWithdrawnKeyStaysTaken() {
        store.makeOwner(ALICE);
        var signIn = proven(signIn(3, at(1), at(100)), at(1));
        add(signIn, HASH);
        var key = key(1, APPLE);
        assertTrue(store.addKey(key, signIn.id(), at(0)));
        store.withdrawKey(APPLE, key.id(), at(2));

        assertFailsWithKnownOutcome(() -> store.addKey(
                new AgentKey(id(2), key.fingerprint(), APPLE, "second", at(3), at(100), Optional.empty()),
                signIn.id(), at(0)));

        assertEquals(List.of(withdrawnAt(key, at(2))), store.keys(APPLE));
    }

    @Test
    void aSecondSignInWithAFingerprintFailsAndChangesNothing() {
        store.makeOwner(ALICE);
        var old = signIn(1, at(0), at(1));
        var running = signIn(2, at(2), at(3).plus(KEPT).plus(KEPT));
        add(old, HASH);
        add(running, HASH);
        var late = at(2).plus(KEPT).plus(KEPT);
        var expired = signIn(3, at(2), at(4));
        add(expired, HASH);
        var second = new SignIn(id(4), running.fingerprint(), "second", late, late.plusSeconds(1), Optional.empty());

        assertFailsWithKnownOutcome(() -> store.addSignIn(second, HASH));

        // A store that had done the rest of the call would have removed and forgotten.
        assertEquals(Set.of(running, expired), new HashSet<>(store.signIns()));
        assertEquals(Optional.of(running.id()), store.earlierSignIn(running.fingerprint()));
        assertEquals(Optional.of(expired.id()), store.earlierSignIn(expired.fingerprint()));
    }

    @Test
    void theFingerprintOfAnEndedSignInStaysTaken() {
        store.makeOwner(ALICE);
        var ended = signIn(1, at(1), at(100));
        var expired = signIn(2, at(1), at(2));
        add(ended, HASH);
        add(expired, HASH);
        store.endSignIn(ended.id());
        var next = signIn(3, at(3), at(100));
        add(next, HASH);

        for (var taken : List.of(ended, expired)) {
            var again = new SignIn(id(4), taken.fingerprint(), "again", at(5), at(100), Optional.empty());
            assertFailsWithKnownOutcome(() -> store.addSignIn(again, HASH));
        }

        assertEquals(List.of(next), store.signIns());
        assertEquals(Optional.of(ended.id()), store.earlierSignIn(ended.fingerprint()));
        assertEquals(Optional.of(expired.id()), store.earlierSignIn(expired.fingerprint()));
    }

    @Test
    void aFingerprintIsComparedAsAWhole() {
        store.makeOwner(ALICE);
        var signIn = proven(signIn(1, at(1), at(100)), at(1));
        var key = key(2, APPLE);
        add(signIn, HASH);
        assertTrue(store.addKey(key, signIn.id(), at(0)));

        for (var digit : List.of(0, 63)) {
            assertEquals(Optional.empty(), store.signIn(changed(signIn.fingerprint(), digit)));
            assertEquals(Optional.empty(), store.earlierSignIn(changed(signIn.fingerprint(), digit)));
            assertEquals(Optional.empty(), store.key(changed(key.fingerprint(), digit)));
        }
    }

    @Test
    void aKeyAndASignInMayShareAFingerprint() {
        store.makeOwner(ALICE);
        Keys.add(store, key(1, APPLE));

        add(signIn(1, at(1), at(100)), HASH);
    }

    // Keys

    @Test
    void aSignInThatStillCountsAddsAKeyAndItStaysAfterANewPassword() {
        store.makeOwner(ALICE);
        var signIn = proven(signIn(1, at(1), at(10)), at(5));
        add(signIn, HASH);
        var key = new AgentKey(id(2), fingerprint(2), APPLE, "key", at(10).minus(MILLI), at(100), Optional.empty());

        assertTrue(store.addKey(key, signIn.id(), at(5).minus(MILLI)));
        store.newPassword(NEW_HASH, at(11));

        assertEquals(List.of(key), store.keys(APPLE));
        assertEquals(Optional.of(key), store.key(key.fingerprint()));
    }

    @Test
    void aSignInThatNoLongerCountsAddsNoKey() {
        store.makeOwner(ALICE);
        // The key begins at 1.
        var expired = proven(signIn(1, at(0), at(1)), at(1));
        var provenTooEarly = proven(signIn(2, at(0), at(100)), at(1));
        var notProven = signIn(3, at(0), at(100));
        var ended = proven(signIn(4, at(0), at(100)), at(3));
        var before = proven(signIn(5, at(0), at(100)), at(3));
        for (var signIn : List.of(expired, provenTooEarly, notProven, ended, before)) {
            add(signIn, HASH);
        }
        store.endSignIn(ended.id());

        assertFalse(store.addKey(key(6, APPLE), expired.id(), at(0)), "the sign-in has expired");
        for (var signIn : List.of(provenTooEarly, notProven, ended)) {
            assertFalse(store.addKey(key(6, APPLE), signIn.id(), at(1)), signIn::app);
        }
        store.newPassword(NEW_HASH, at(4));
        assertFalse(store.addKey(key(6, APPLE), before.id(), at(1)), "the password is new");

        assertEquals(List.of(), store.keys(APPLE));
    }

    @Test
    void keysBelongToTheirProjectAndStayAlsoWhenTheyHaveEnded() {
        var one = key(1, APPLE);
        var two = new AgentKey(id(2), fingerprint(2), APPLE, "ended", at(1), at(2), Optional.empty());
        var other = key(3, BANANA);
        Keys.add(store, one);
        Keys.add(store, two);
        Keys.add(store, other);

        assertEquals(Set.of(one, two), keys(APPLE));
        assertEquals(Set.of(other), keys(BANANA));
        assertEquals(Optional.of(two), store.key(two.fingerprint()));
        assertEquals(Optional.empty(), store.key(fingerprint(4)));
    }

    @Test
    void theFirstTimeOfWithdrawalStays() {
        var key = key(1, APPLE);
        Keys.add(store, key);

        assertTrue(store.withdrawKey(APPLE, key.id(), at(2)));
        assertTrue(store.withdrawKey(APPLE, key.id(), at(3)));
        store.withdrawKeys(APPLE, at(4));

        assertEquals(Optional.of(withdrawnAt(key, at(2))), store.key(key.fingerprint()));
        assertEquals(List.of(withdrawnAt(key, at(2))), store.keys(APPLE));
    }

    @Test
    void aKeyIsWithdrawnOnlyInItsOwnProject() {
        var key = key(1, APPLE);
        Keys.add(store, key);

        assertFalse(store.withdrawKey(BANANA, key.id(), at(2)));
        assertFalse(store.withdrawKey(APPLE, id(2), at(2)));

        assertEquals(List.of(key), store.keys(APPLE));
    }

    @Test
    void withdrawingAKeyLeavesTheOtherKeysOfItsProjectAlone() {
        var one = key(1, APPLE);
        var two = key(2, APPLE);
        Keys.add(store, one);
        Keys.add(store, two);

        store.withdrawKey(APPLE, one.id(), at(2));

        assertEquals(Set.of(withdrawnAt(one, at(2)), two), keys(APPLE));
    }

    @Test
    void withdrawingTheKeysOfAProjectLeavesOtherKeysAlone() {
        var one = key(1, APPLE);
        var two = key(2, APPLE);
        var other = key(3, BANANA);
        Keys.add(store, one);
        Keys.add(store, two);
        Keys.add(store, other);

        store.withdrawKeys(APPLE, at(2));

        assertEquals(Set.of(withdrawnAt(one, at(2)), withdrawnAt(two, at(2))), keys(APPLE));
        assertEquals(List.of(other), store.keys(BANANA));
    }

    // Opening again, and what comes back

    @Test
    void everyChangeIsSeenAfterOpeningAgain() {
        var name = " Alice\t\n\uD83C\uDF4F\u200D ";
        store.makeOwner(new OwnerAccount(name, HASH, START));
        reopen();
        assertEquals(Optional.of(new OwnerAccount(name, HASH, START)), store.owner());

        store.newPassword(NEW_HASH, at(1).plus(MILLI));
        reopen();
        assertEquals(Optional.of(new OwnerAccount(name, NEW_HASH, at(1).plus(MILLI))), store.owner());

        var signIn = new SignIn(UUID.randomUUID(), fingerprint(1), name, at(2), at(100).plus(MILLI),
                Optional.empty());
        var proven = proven(signIn(2, at(2), at(100)), at(3).plus(MILLI));
        add(signIn, NEW_HASH);
        add(proven, NEW_HASH);
        reopen();
        assertEquals(Set.of(signIn, proven), new HashSet<>(store.signIns()));

        store.prove(signIn.id(), at(4).plus(MILLI), NEW_HASH);
        reopen();
        assertEquals(Optional.of(proven(signIn, at(4).plus(MILLI))), store.signIn(signIn.fingerprint()));

        store.endSignIn(signIn.id());
        reopen();
        assertEquals(List.of(proven), store.signIns());
        assertEquals(Optional.of(signIn.id()), store.earlierSignIn(signIn.fingerprint()));

        var key = new AgentKey(UUID.randomUUID(), fingerprint(3), APPLE, name, at(2), at(100).plus(MILLI),
                Optional.empty());
        var withdrawn = withdrawnAt(key(4, BANANA), at(3).plus(MILLI));
        assertTrue(store.addKey(key, proven.id(), at(3)));
        assertTrue(store.addKey(withdrawn, proven.id(), at(3)));
        reopen();
        assertEquals(List.of(key), store.keys(APPLE));
        assertEquals(List.of(withdrawn), store.keys(BANANA));

        store.withdrawKey(APPLE, key.id(), at(5).plus(MILLI));
        reopen();
        assertEquals(Optional.of(withdrawnAt(key, at(5).plus(MILLI))), store.key(key.fingerprint()));

        var last = key(5, APPLE);
        assertTrue(store.addKey(last, proven.id(), at(3)));
        store.withdrawKeys(APPLE, at(6));
        reopen();
        assertEquals(Set.of(withdrawnAt(key, at(5).plus(MILLI)), withdrawnAt(last, at(6))), keys(APPLE));
    }

    private void reopen() {
        store = place.get();
    }

    private void add(SignIn signIn, String hash) {
        assertTrue(store.addSignIn(signIn, hash), "addSignIn");
    }

    private Set<AgentKey> keys(ProjectId project) {
        var keys = store.keys(project);
        var set = new HashSet<>(keys);
        assertEquals(keys.size(), set.size(), "keys() lists a key twice");
        return set;
    }

    private static void assertFailsWithKnownOutcome(Runnable call) {
        var failure = assertThrows(StoreFailed.class, call::run);
        assertFalse(failure.outcomeUnknown(), "the outcome is known: nothing changed");
    }

    private static Instant at(int minute) {
        return START.plus(Duration.ofMinutes(minute));
    }

    private static UUID id(int number) {
        return new UUID(0, number);
    }

    private static Fingerprint fingerprint(int number) {
        var random = new SplittableRandom(number);
        return new Fingerprint("%016x%016x%016x%016x".formatted(
                random.nextLong(), random.nextLong(), random.nextLong(), random.nextLong()));
    }

    private static Fingerprint changed(Fingerprint fingerprint, int digit) {
        var digits = new StringBuilder(fingerprint.value());
        digits.setCharAt(digit, digits.charAt(digit) == '0' ? '1' : '0');
        return new Fingerprint(digits.toString());
    }

    private static SignIn signIn(int number, Instant begin, Instant end) {
        return new SignIn(id(number), fingerprint(number), "app " + number, begin, end, Optional.empty());
    }

    private static SignIn proven(SignIn signIn, Instant at) {
        return new SignIn(signIn.id(), signIn.fingerprint(), signIn.app(), signIn.begin(), signIn.end(),
                Optional.of(at));
    }

    private static AgentKey key(int number, ProjectId project) {
        return new AgentKey(id(number), fingerprint(number), project, "key " + number, at(1), at(100),
                Optional.empty());
    }

    private static AgentKey withdrawnAt(AgentKey key, Instant at) {
        return new AgentKey(key.id(), key.fingerprint(), key.project(), key.name(), key.begin(), key.end(),
                Optional.of(at));
    }
}
