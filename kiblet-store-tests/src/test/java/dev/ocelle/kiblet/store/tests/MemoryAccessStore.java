// SPDX-License-Identifier: EUPL-1.2
package dev.ocelle.kiblet.store.tests;

import dev.ocelle.kiblet.core.ProjectId;
import dev.ocelle.kiblet.core.access.AccessStore;
import dev.ocelle.kiblet.core.access.AgentKey;
import dev.ocelle.kiblet.core.access.Fingerprint;
import dev.ocelle.kiblet.core.access.OwnerAccount;
import dev.ocelle.kiblet.core.access.SignIn;
import dev.ocelle.kiblet.core.store.StoreFailed;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** An access store that keeps everything in memory. Each call holds the lock of its place. */
final class MemoryAccessStore implements AccessStore {

    private record Earlier(UUID id, Instant begin) {}

    /** Holds the data, and its monitor is the lock. Stores of one place see the same data. */
    static final class Place {
        private OwnerAccount owner;
        private final Map<UUID, SignIn> signIns = new HashMap<>();
        private final Map<Fingerprint, Earlier> earlier = new HashMap<>();
        private final Map<UUID, AgentKey> keys = new HashMap<>();
    }

    private final Place place;

    MemoryAccessStore(Place place) {
        this.place = place;
    }

    @Override
    public Optional<OwnerAccount> owner() {
        synchronized (place) {
            return Optional.ofNullable(place.owner);
        }
    }

    @Override
    public boolean makeOwner(OwnerAccount account) {
        synchronized (place) {
            if (place.owner != null) {
                return false;
            }
            place.owner = account;
            return true;
        }
    }

    @Override
    public boolean newPassword(String hash, Instant at) {
        synchronized (place) {
            if (place.owner == null) {
                return false;
            }
            place.owner = new OwnerAccount(place.owner.name(), hash, at);
            place.signIns.clear();
            return true;
        }
    }

    @Override
    public boolean addSignIn(SignIn signIn, String checkedHash) {
        synchronized (place) {
            if (!isCurrent(checkedHash)) {
                return false;
            }
            // Checked before anything is removed, so that a failed call changes nothing.
            if (place.earlier.containsKey(signIn.fingerprint()) || signInWith(signIn.fingerprint()).isPresent()) {
                throw taken();
            }
            place.signIns.values().removeIf(other -> !other.end().isAfter(signIn.begin()));
            var limit = signIn.begin().minus(Duration.ofDays(90));
            place.earlier.values().removeIf(other -> other.begin().isBefore(limit));
            place.signIns.put(signIn.id(), signIn);
            place.earlier.put(signIn.fingerprint(), new Earlier(signIn.id(), signIn.begin()));
            return true;
        }
    }

    @Override
    public Optional<SignIn> signIn(Fingerprint fingerprint) {
        synchronized (place) {
            return signInWith(fingerprint);
        }
    }

    @Override
    public List<SignIn> signIns() {
        synchronized (place) {
            return List.copyOf(place.signIns.values());
        }
    }

    @Override
    public boolean prove(UUID signIn, Instant at, String checkedHash) {
        synchronized (place) {
            var found = place.signIns.get(signIn);
            if (found == null || !isCurrent(checkedHash)) {
                return false;
            }
            place.signIns.put(signIn, new SignIn(found.id(), found.fingerprint(), found.app(), found.begin(),
                    found.end(), Optional.of(at)));
            return true;
        }
    }

    @Override
    public void endSignIn(UUID signIn) {
        synchronized (place) {
            place.signIns.remove(signIn);
        }
    }

    @Override
    public Optional<UUID> earlierSignIn(Fingerprint fingerprint) {
        synchronized (place) {
            return Optional.ofNullable(place.earlier.get(fingerprint)).map(Earlier::id);
        }
    }

    @Override
    public boolean addKey(AgentKey key, UUID signIn, Instant provenAfter) {
        synchronized (place) {
            var found = place.signIns.get(signIn);
            if (found == null || !found.end().isAfter(key.begin())
                    || found.provenAt().filter(at -> at.isAfter(provenAfter)).isEmpty()) {
                return false;
            }
            if (keyWith(key.fingerprint()).isPresent()) {
                throw taken();
            }
            place.keys.put(key.id(), key);
            return true;
        }
    }

    @Override
    public Optional<AgentKey> key(Fingerprint fingerprint) {
        synchronized (place) {
            return keyWith(fingerprint);
        }
    }

    @Override
    public List<AgentKey> keys(ProjectId project) {
        synchronized (place) {
            return place.keys.values().stream().filter(key -> key.project().equals(project)).toList();
        }
    }

    @Override
    public boolean withdrawKey(ProjectId project, UUID key, Instant at) {
        synchronized (place) {
            var found = place.keys.get(key);
            if (found == null || !found.project().equals(project)) {
                return false;
            }
            place.keys.put(key, withdrawn(found, at));
            return true;
        }
    }

    @Override
    public void withdrawKeys(ProjectId project, Instant at) {
        synchronized (place) {
            place.keys.replaceAll((id, key) -> key.project().equals(project) ? withdrawn(key, at) : key);
        }
    }

    private boolean isCurrent(String hash) {
        return place.owner != null && place.owner.passwordHash().equals(hash);
    }

    private Optional<SignIn> signInWith(Fingerprint fingerprint) {
        return place.signIns.values().stream().filter(signIn -> signIn.fingerprint().equals(fingerprint)).findFirst();
    }

    private Optional<AgentKey> keyWith(Fingerprint fingerprint) {
        return place.keys.values().stream().filter(key -> key.fingerprint().equals(fingerprint)).findFirst();
    }

    private static StoreFailed taken() {
        return new StoreFailed("the fingerprint is taken", false, null);
    }

    /** The first time of withdrawal stays. */
    private static AgentKey withdrawn(AgentKey key, Instant at) {
        return new AgentKey(key.id(), key.fingerprint(), key.project(), key.name(), key.begin(), key.end(),
                key.withdrawnAt().or(() -> Optional.of(at)));
    }
}
