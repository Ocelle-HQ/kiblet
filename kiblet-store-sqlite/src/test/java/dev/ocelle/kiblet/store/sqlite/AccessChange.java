// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.sqlite;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.store.tests.Keys;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

/** Each kind of change of the access file. After {@link #prepare}, each of its statements has something to do. */
enum AccessChange {
    MAKE_OWNER, NEW_PASSWORD, ADD_SIGN_IN, PROVE, END_SIGN_IN, ADD_KEY, WITHDRAW_KEY, WITHDRAW_KEYS;

    static final ProjectId APPLE = new ProjectId("apple");
    static final OwnerAccount ALICE = new OwnerAccount("Alice", "made-up-hash-1", at(0));
    static final String HASH = ALICE.passwordHash();
    static final String NEW_HASH = "made-up-hash-2";

    /** The new sign-in removes this one and forgets it. */
    static final SignIn FORGOTTEN = signIn(1, at(10).minus(Duration.ofDays(90)).minusMillis(1), at(5));
    /** The new sign-in removes this one. */
    private static final SignIn EXPIRED = signIn(2, at(1), at(10));
    static final SignIn RUNNING = new SignIn(id(3), fingerprint(3), "app 3", at(1), at(100), Optional.of(at(2)));
    static final SignIn NEW = signIn(4, at(10), at(100));

    /** Everything in the store. */
    record State(Optional<OwnerAccount> owner, Set<SignIn> signIns, List<Optional<UUID>> earlier, Set<AgentKey> keys) {

        static State of(AccessStore store) {
            return new State(store.owner(), Set.copyOf(store.signIns()),
                    IntStream.rangeClosed(1, 4).mapToObj(number -> store.earlierSignIn(fingerprint(number))).toList(),
                    Set.copyOf(store.keys(APPLE)));
        }
    }

    void prepare(AccessStore store) {
        if (this != MAKE_OWNER) {
            store.makeOwner(ALICE);
            Keys.add(store, key(1));
            Keys.add(store, key(2));
            store.addSignIn(FORGOTTEN, HASH);
            store.addSignIn(EXPIRED, HASH);
            store.addSignIn(RUNNING, HASH);
        }
    }

    void make(AccessStore store) {
        switch (this) {
            case MAKE_OWNER -> store.makeOwner(ALICE);
            case NEW_PASSWORD -> store.newPassword(NEW_HASH, at(5));
            case ADD_SIGN_IN -> store.addSignIn(NEW, HASH);
            case PROVE -> store.prove(RUNNING.id(), at(5), HASH);
            case END_SIGN_IN -> store.endSignIn(RUNNING.id());
            case ADD_KEY -> store.addKey(key(3), RUNNING.id(), at(1));
            case WITHDRAW_KEY -> store.withdrawKey(APPLE, key(1).id(), at(5));
            case WITHDRAW_KEYS -> store.withdrawKeys(APPLE, at(5));
        }
    }

    static AgentKey key(int number) {
        return new AgentKey(id(number), fingerprint(number), APPLE, "key " + number, at(1), at(100),
                Optional.empty());
    }

    static SignIn signIn(int number, Instant begin, Instant end) {
        return new SignIn(id(number), fingerprint(number), "app " + number, begin, end, Optional.empty());
    }

    static Fingerprint fingerprint(int number) {
        return new Fingerprint("%064x".formatted(number));
    }

    static UUID id(int number) {
        return new UUID(0, number);
    }

    static Instant at(int minute) {
        return Instant.parse("2001-02-03T04:05:06.789Z").plus(Duration.ofMinutes(minute));
    }
}
