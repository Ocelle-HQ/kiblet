// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.core.access;

import dev.ocelle.kiblet.core.ProjectId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The port for the account of the owner, the sign-ins and the keys of agents. It is separate from the storage port.
 * "Shared" sentences are tested by the shared tests of this port, "adapter" ones by each adapter's own tests. A
 * failure is {@link dev.ocelle.kiblet.core.store.StoreFailed}, as in the storage port.
 *
 * <p>Shared: each call is one change, seen by every later call, also after opening again.
 * <p>Adapter: a change is stored as a whole or not at all, and seen by another process that uses the same data.
 * <p>Shared: of several {@code makeOwner} at the same moment exactly one gives true, and its account stays.
 * <p>Shared: {@code newPassword} ends every sign-in in the same change.
 * <p>Shared: {@code addSignIn} and {@code prove} compare {@code checkedHash} with the current hash in the same
 * change. After a {@code newPassword} they give false for the old one. {@code addSignIn} also removes, in the same
 * change, each sign-in whose end is not after the begin of the new one, and forgets each earlier sign-in that began
 * more than 90 days before it.
 * <p>Shared: {@code prove} replaces an earlier proof of that sign-in, never of another. {@code endSignIn} takes the
 * proof with it. {@code earlierSignIn} still knows a sign-in after its end, after {@code endSignIn} and after
 * {@code newPassword}; {@code signIn} and {@code signIns} do not. It may know one that is older than 90 days until
 * the next {@code addSignIn}.
 * <p>Shared: {@code addKey} looks in the same change whether the sign-in still counts. After an {@code endSignIn} or
 * a {@code newPassword} it gives false, and nothing changes.
 * <p>Shared: a fingerprint belongs to at most one key and one sign-in, ended ones included. A second one gives
 * {@code StoreFailed} with a known outcome, and nothing changes.
 * <p>Shared: keys are never removed. The first time of withdrawal stays. {@code withdrawKeys} leaves keys of other
 * projects alone.
 * <p>Shared: text, times (to the millisecond) and identifiers come back as given. The store reads no clock and
 * judges no proof: whether a sign-in or key has ended is the caller's work with its own clock. Only {@code addKey}
 * compares the times that it is given.
 * <p>Adapter: when a call has returned, its change survives a killed process.
 */
public interface AccessStore {

    Optional<OwnerAccount> owner();

    /** False: there is one already. */
    boolean makeOwner(OwnerAccount account);

    /** False: there is no owner. */
    boolean newPassword(String hash, Instant at);

    /** False: that hash is no longer the current one. */
    boolean addSignIn(SignIn signIn, String checkedHash);

    Optional<SignIn> signIn(Fingerprint fingerprint);

    /** In no promised order. */
    List<SignIn> signIns();

    /** False: the hash changed or the sign-in is gone. */
    boolean prove(UUID signIn, Instant at, String checkedHash);

    void endSignIn(UUID signIn);

    /** The identifier of the sign-in with this fingerprint, also when it has ended. */
    Optional<UUID> earlierSignIn(Fingerprint fingerprint);

    /**
     * Adds a key that somebody made who is signed in and has proven it.
     *
     * @return false: the sign-in is gone, or its end is not after the begin of the key, or it was not proven after
     *         {@code provenAfter}
     */
    boolean addKey(AgentKey key, UUID signIn, Instant provenAfter);

    Optional<AgentKey> key(Fingerprint fingerprint);

    /** In no promised order. */
    List<AgentKey> keys(ProjectId project);

    /** False: there is no such key in this project. True also when it was withdrawn before. */
    boolean withdrawKey(ProjectId project, UUID key, Instant at);

    void withdrawKeys(ProjectId project, Instant at);
}
