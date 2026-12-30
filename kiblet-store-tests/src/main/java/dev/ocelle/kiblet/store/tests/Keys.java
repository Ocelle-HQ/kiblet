// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** For tests that need a key and do not look at the owner or at sign-ins. */
public final class Keys {

    /** So early that adding the sign-in removes and forgets no other. */
    private static final Instant BEGIN = Instant.EPOCH;
    private static final Instant END = Instant.parse("9999-12-31T00:00:00Z");

    private Keys() {}

    /** Makes an owner if there is none, and adds the key with a sign-in that is ended again. */
    public static void add(AccessStore store, AgentKey key) {
        store.makeOwner(new OwnerAccount("Owner of the keys", "made-up-hash-for-keys", BEGIN));
        var id = UUID.randomUUID();
        var fingerprint = new Fingerprint(id.toString().replace("-", "").repeat(2));
        assertTrue(store.addSignIn(new SignIn(id, fingerprint, "app of the keys", BEGIN, END, Optional.of(BEGIN)),
                store.owner().orElseThrow().passwordHash()), "addSignIn");
        assertTrue(store.addKey(key, id, BEGIN.minusMillis(1)), "addKey");
        store.endSignIn(id);
    }
}
