---
affected_files: []
cycle_number: 1
mission_slug: kiblet-access-01MAZQMQ
reproduction_command:
reviewed_at: '2026-12-29T08:45:38Z'
reviewer_agent: user
wp_id: WP01
---

**Verdict: changes needed.** Only `AccessStoreContract` has to change. The core, the values and the build are fine; `verify` is green.

Each broken store below was built from `MemoryAccessStore` and passes all 25 tests of the suite. Each test proposed here was tried: it turns that store red and stays green on `MemoryAccessStore`.

**Issue 1 (sentence 4, "in the same change")**: a store that compares `checkedHash` in one transaction and writes in the next stays green, for `addSignIn` and for a `prove` that writes back the row it read. A sign-in made with the old password then survives `newPassword`. WP02 lists no test for this either. Fix: in rounds, three threads start together on stores of one place: `newPassword(next)`, `addSignIn(new, old hash)`, `prove(existing, old hash)`. After each round `signIns()` is empty, whoever came first. One place is enough for all rounds. With 50 rounds and a bare `Thread.yield()` between check and write, the broken `addSignIn` was noticed in 12 of 20 runs and the broken `prove` in 20 of 20, in about 20 ms a run; take more rounds (for example 200) if SQLite's time allows.

**Issue 2 (sentence 4, forgetting)**: a store that keeps the earlier record of a sign-in that still runs stays green. `anEarlierSignInIsForgottenOnly...` says in a comment that this record goes, but does not assert it. Fix: assert `earlierSignIn(running)` is empty. Then add a second sign-in with the fingerprint of `running` and expect `StoreFailed`: a store that looks for taken fingerprints only among the earlier ones is green today too (sentence 6).

**Issue 3 (`withdrawKey`)**: a store that withdraws every key of the project when the identifier exists stays green. Fix: two keys in one project, withdraw one, the other is unchanged.

**Issue 4 (sentence 1, "seen by every later call, also after opening again")**: two stores stay green: one that remembers the owner account per open store, so the old password still counts after another store changed it; and one whose removals by `newPassword` and `addSignIn` come back after opening again. Fix: change through one open store and read through another that was open before; read again after `reopen()` when `newPassword` and `addSignIn` have removed sign-ins.

**Issue 5 (sentence 8, "judges no proof")**: a store whose `prove` refuses a time after the end of the sign-in, or keeps the later of two proofs, stays green. Fix: prove after the end gives true; a second proof with an earlier time replaces the first.

**Not blocking**
- Random histories: let both steps share the old 5 percent, 3 for `ChangeProject` and 2 for `SetPublic`, and give new rules their 12 percent back. Every act, refusal, state and field is still reached with the fixed seeds.
- `fingerprint(n)` differs only in the last digits and never has a letter; a store that compares only the last 16 digits is green. Use values that differ in all 64 digits.
- A key and a sign-in with the same fingerprint: the contract allows it, the suite does not ask.
