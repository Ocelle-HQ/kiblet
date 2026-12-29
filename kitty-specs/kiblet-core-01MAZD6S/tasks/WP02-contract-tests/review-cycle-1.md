---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T02:10:53Z'
reviewer_agent: reviewer-renata
wp_id: WP02
---

# Review of WP02, round 1: contract tests and a store in memory

**Verdict: REJECT.** Two blocking findings. Both are gaps in what the contract tests notice, and both have small fixes. `MemoryStore` itself is right.

Reviewed: commit `b9ab6be`.

## What was checked

- Every shared sentence of `contracts/store-port.md` against the tests, and all code of the package.
- `./gradlew verify --rerun-tasks` on a copy: green in 24 s. `kiblet-store-tests`: 0 failures, 97.5 % of lines, 100 % of branches.
- 13 mistakes planted one at a time in a copy of `MemoryStore`, running `MemoryStoreTest` against each. Noticed: time cut to seconds, wrong number, `firstProposedByAsker` from the newest version, permission kept for a newer version. Not noticed: the nine listed in B1, B2, N2 and N3.
- Two correct variants: questions that never wait, with results in random order, pass the whole contract (only `MemoryStoreTest`'s own test of the reverse order fails, as it should). A store that refuses a second `close()` fails, see N1.
- Repeated runs, both classes at the same time on 4 CPUs, no failure in any:

| | `MemoryStoreTest` | `BrokenStoresTest` |
|---|---|---|
| Idle machine | 200 runs, slowest 1.7 s | 50 runs, slowest 7.4 s |
| 16 busy loops on the 4 CPUs | 100 runs, slowest 3.1 s | 50 runs, slowest 11.2 s |

- Files: only owned ones. No private paths, addresses, keys or model names, no suppression, licence line in all six Java files.

## Blocking

**B1. What a project sees inside a change is not tested.** `StoreContract.java`, `aChangeReadsWhatItHasAdded...` and `assertSeenBy`.
`ProjectChanges` is a `ProjectView`, so sentences 4 and 6 hold there too. The core checks every proposal of a project through this view. The contract only counts its rules, in a history where every rule is the asker's own, and never calls `project()` in a change. These planted mistakes leave all tests green:
- inside a project's change, `rules()` returns the rules of all projects;
- inside a project's change, `versionsLeftOut` is always false;
- inside a project's change, `project()` is empty, or is another project;
- inside an owner's change, every version is shown as waiting and without an answer.

Fix: let `assertSeenBy` compare `store.change(project, ProjectView::rules)` as well as the `ask`, and compare `project()` in both. Tried on a copy: the project mistakes above become red and the correct store stays green. For the owner, read the state of a version inside a change, before and after an approval in the same change.

**B2. An approval that replaces or outdates more than one version is never written.** `StoreContract.java`, `everyKindOfAct...`.
Every `Approved` has at most one version in `replaced` and at most one in `outdated`. A store that keeps only one of several passes. This breaks sentence 7 ("complete", "the state of a version is its newest effect") and would leave a replaced rule in force. The core can produce this: a rule may replace several others.
Fix: one approval in that history with two replaced and two outdated versions.

## Not blocking

**N1. A second `close()` must be harmless, which the port does not say.** `aCallAfterClosingIsRefused` closes the store and `closeTheStore` closes it again. A store whose second `close()` throws `IllegalStateException` fails, although sentence 9 can be read as asking for exactly that. Fix: open the store again at the end of that test.

**N2. The identity of a public permission is not told apart from the proposer.** Alice proposes, approves and allows version 23. A store that returns the proposer as the one who gave the permission passes. Fix: let Boris allow it.

**N3. No change is made after one that threw.** A store that refuses every later owner change after a failed one passes. Fix: one more `write` at the end of a test of a throwing change.

**N4. 16 skipped tests in every run.** T008 says that the run against a broken store must not be picked up as a normal test. It is picked up and then skipped, and a reader cannot tell these skips from real ones. A one-line exclude is better than a tag: a tag needs the annotation and a filter in the build. Tried on a copy, with `@EnabledIf` and `chosen()` removed: 7 and 17 tests, 0 skipped, coverage check green.
`tasks.named('test') { exclude '**/BrokenStoresTest$AgainstABrokenStore.class' }` in `kiblet-store-tests/build.gradle`. The shared-file table allows only what T008 cannot do without; this qualifies, but the orchestrator should confirm it.

**N5. Two approvals that the desks would refuse.** In `everyKindOfAct...`, version 31 replaces version 11 although its link names only a part, and version 23 (for apple) replaces version 31 (for banana). By `rules.md` a part does not replace, and the second is `ReachNotCovered`. The three rules in the Javadoc are kept, and no constraint in `data-model.md` would refuse this, so the planned SQLite store is safe. Changing the reach and the link would make the history one that the desks could make.

## The interpretations in the log

- **The wait of 200 ms: accepted.** It cannot make a correct store fail: when it runs out, the test goes on and the result is still checked, with a limit of 10 s. A broken store can slip past if the other thread needs more than 200 ms. Then `BrokenStoresTest` fails, so it is seen there; for an adapter it could be missed in one run and noticed in the next. That is acceptable, and it did not happen in 50 runs under load.
- **The package-private constructor of `Place`: accepted.** It is small, not visible to users of the library, and keeps the broken store close to the real one.
- **Histories that no desk would produce: accepted for the planned adapter**, see N5. No new version from a project of a rule with another reach was found in the contract.
- **Skipped tests: not accepted as the best form**, see N4.

## `MemoryStore`

One lock for all calls. A change works on a copy, which becomes the history only when the function has returned. Views are built from the entries and filtered by project; the results hold nothing beyond what the port names. No finding.

## Time

The tests of the module take 8.3 s of the 24 s of `verify`, 7.0 s of them for the broken stores. Within the limit of 10 s on an idle machine; 11.2 s at worst with the CPUs overloaded.

## Definition of Done

- `verify` and coverage: met.
- Table of sentences: present, but the rows for sentences 4, 6 and 7 claim more than the tests prove (B1, B2).
- Seven broken stores, each for its named reason, under 10 s: met.
