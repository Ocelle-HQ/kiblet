# Contract: the access port

Package `dev.ocelle.kiblet.core.access`. Pure Java, no word about SQLite. It is separate from the storage port: another adapter for rules knows nothing about it, and a hosted installation can bring its own adapter for it later. That loading is not built now.

```java
public interface AccessStore {
    Optional<OwnerAccount> owner();
    boolean makeOwner(OwnerAccount account);                    // false: there is one already
    boolean newPassword(String hash, Instant at);               // false: there is no owner
    boolean addSignIn(SignIn signIn, String checkedHash);       // false: that hash is no longer the current one
    Optional<SignIn> signIn(Fingerprint fingerprint);
    List<SignIn> signIns();
    boolean prove(UUID signIn, Instant at, String checkedHash); // false: hash changed or sign-in gone
    void endSignIn(UUID signIn);
    Optional<UUID> earlierSignIn(Fingerprint fingerprint);      // also when it has ended
    boolean addKey(AgentKey key, UUID signIn, Instant provenAfter); // false: the sign-in is gone or ended, or its proof is older
    Optional<AgentKey> key(Fingerprint fingerprint);
    List<AgentKey> keys(ProjectId project);
    boolean withdrawKey(ProjectId project, UUID key, Instant at);  // false: no such key in this project; true also when it was withdrawn before
    void withdrawKeys(ProjectId project, Instant at);
}

public record OwnerAccount(String name, String passwordHash, Instant passwordSetAt) {}
public record SignIn(UUID id, Fingerprint fingerprint, String app, Instant begin, Instant end, Optional<Instant> provenAt) {}
public record AgentKey(UUID id, Fingerprint fingerprint, ProjectId project, String name,
        Instant begin, Instant end, Optional<Instant> withdrawnAt) {}
public record Fingerprint(String value) {}                      // 64 hexadecimal digits
```

`toString` of `OwnerAccount` leaves the hash out. A failure is `StoreFailed`, as in the storage port.

**Sentences.** One shared suite, `AccessStoreContract` in `kiblet-store-tests`; the SQLite adapter runs it, and so does a small store in memory in that module's tests.

1. Each call is one change, seen by every later call, also after opening again. *Adapter:* stored as a whole or not at all, and seen by another process that uses the same data.
2. Of several `makeOwner` at the same moment exactly one gives true, and its account stays.
3. `newPassword` ends every sign-in in the same change.
4. `addSignIn` and `prove` compare `checkedHash` with the current hash in the same change. After a `newPassword` they give false for the old one. `addSignIn` also removes, in the same change, each sign-in whose end is not after the begin of the new one, and forgets each earlier sign-in that began more than 90 days before it.
5. `prove` replaces an earlier proof of that sign-in, never of another. `endSignIn` takes the proof with it. `earlierSignIn` still knows a sign-in after its end, after `endSignIn` and after `newPassword`; `signIn` and `signIns` do not. It may know one that is older than 90 days until the next `addSignIn`.
6. A fingerprint belongs to at most one key and one sign-in, ended ones included. A second one gives `StoreFailed` with a known outcome, and nothing changes.
7. `addKey` looks in the same change whether the sign-in still counts: it is there, its end is after the begin of the key, and it was proven after `provenAfter`. After an `endSignIn` or a `newPassword` it gives false, and nothing changes. Keys are never removed. The first time of withdrawal stays. `withdrawKeys` leaves keys of other projects alone.
8. Text, times (to the millisecond) and identifiers come back as given. The store reads no clock and judges no proof: whether a sign-in or key has ended is the caller's work with its own clock. Only `addKey` compares the times that it is given.
9. *Adapter.* When a call has returned, its change survives a killed process.
