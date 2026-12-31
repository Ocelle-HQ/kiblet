---
work_package_id: WP01
title: Storage
dependencies: []
requirement_refs:
- FR-001
- FR-007
- FR-008
- FR-009
- FR-010
- NFR-003
- NFR-004
- C-001
- C-002
- C-003
planning_base_branch: feat/kiblet-old-proposals
merge_target_branch: feat/kiblet-old-proposals
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-old-proposals. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-old-proposals unless the human explicitly redirects the landing branch.
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
- T007
history:
- at: '2026-12-31T01:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Parts.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Proposals.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0004-proposals.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsCrashTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ContentDigestTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-3.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-3.txt
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Parts.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Proposals.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0004-proposals.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsCrashTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ContentDigestTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-3.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-3.txt
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Content.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleRule.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/PortTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/SourceRecordsContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/ExceptionsContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryStoreTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProjectQuestionTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/UpgradeTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashChild.java
- examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java
- examples/memory-store/src/main/java/com/example/memorystore/ProjectSide.java
- examples/memory-store/src/main/java/com/example/memorystore/Memory.java
- examples/memory-store/README.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- docs/adapters.md
role: implementer
tags: []
tracker_refs: []
---

# WP01: Storage

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

Both stores and the example give the parts of [storage.md](../contracts/storage.md), and none reads more than it gives. SQLite gets layout 4. A database of `main` is upgraded whole or not at all. The core still works as on `main`.

## Branch Strategy

Planning and merge branch: `feat/kiblet-old-proposals`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the same answers as `main`, nothing lost.
- A test that proves a criterion of an issue says so in a comment, such as `issue 18, criterion 4`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1, PD-6, PD-7, PD-10. Contract: [storage.md](../contracts/storage.md), all of it. Research R-1 to R-6.

## Subtasks

### T001: Port and digest

The methods of the contract in `ProjectView` and `OwnerView` with its promises as comments, `VisibleRule` with `onlyForAsker` and `newestOfAsker`, and `Content.digest()`. `ProjectView.rules()` stays until WP02 takes it out. `ContentDigestTest`: one value written down in the test; the same for other white space around the text and other line ends; another one for each of text, reach, kinds and paths; the same for another reason, priority or link; order of kinds and paths does not matter; values that run into each other differ; a no-break space at the end.

### T002: Shared tests and the store in memory

`Parts` is the reference of the shared tests: from the complete rules and the history of the owner it makes what each new question must give, written plainly and without a look at the stores. `StoreContract` compares every question with it, in examples: a rule moved from one project to another; versions of the owner and of another project; became public, private again, public twice; a hidden yes; rejected and ended with one digest; 3 settled ones asked for 2; the order of storing against the times. A shared test: *Projects apart* of PD-10. Then `MemoryStore`. `BrokenStores`: each store that changed `rules()` changes the new questions, and new ones break one promise each: a version of another project, a wrong order, ended before rejected, a version from before public, a fact about only the given versions. `RandomHistories` compares the questions with `Parts` at each step; `rule()` and `version()` only for the identifiers of the step and an unknown one, and for all at the end.

### T003: SQLite, layout 4

`0004-proposals.sql` and `Proposals`, exactly as the contract; `SqliteStore` calls it. The texts are read as today for the identifiers that the small tables gave, by `json_each` over one bound text, in parts for `waiting(Consumer)`. `ProposalsTest`: the plan of each query uses its index and passes no row that it should not. `ProjectQuestionTest`: the steps of every question of a project stay the same while others get waiting, rejected, ended and approved proposals of rules of their own, also for all projects (approved ones only for themselves); and the steps of `approved()`, `waiting()` and `closedLike()` while the project itself gets closed ones. `rule()` and `version()` of a rule of another project, with one version or many, take as many steps as for a made-up identifier.

### T004: Guards

`HistoryGuardTest` covers the three tables; `waiting_version` is its one named exception for a delete. Its acts get one last proposal that stays waiting, so that this table has a row; other tests use the same acts. A test of its own: no row of `waiting_version` goes while the version waits, and none is changed or replaced, also with `INSERT OR REPLACE`. Plant: without each trigger the test is red.

### T005: The upgrade, and killed in the middle

`Layout` runs the Java step for the digest in the transaction of `0004-proposals.sql`, one version at a time. Only the layout of the rules has it, not that of the access file. `ProposalsCrashTest`: the upgrade killed at every statement, and a proposal, a yes that ends others, a no and a withdrawal killed at every write: every table is as before or as after, the three new ones fit the others, and the act can be done again.

### T006: A database that `main` made

The dispatch message names the jar of `main` and how to make a database with it. Make a small one: two projects, one of them public after it proposed; versions that wait, were rejected, ended by a newer one, are in force with and without permission, replaced, withdrawn; a request for an exception. Keep it as `layout-3.sqlite` with `layout-3.txt`, what the owner could read then. `UpgradeTest` runs on both old files: all is still there, every question gives what `Parts` says, a repeat is found by its digest, a second start changes nothing. Then start the jar of `main` on the upgraded file once by hand; put its words and the unchanged SHA-256 into the log. Everything in the file is made up: look through it with `strings` for paths and names of this computer. `git check-ignore` prints nothing for it.

Early, as soon as the Java step of T005 runs (write it before T004): upgrade the largest database that the dispatch message names with `-Xmx256m`, and note the time (NFR-003: at most 60 seconds).

### T007: The other implementations and the guide

`AdapterJar`, the example and the views in tests of the core get the new methods; the example runs the shared tests. The other tests of the stores that ask `ProjectView.rules()` ask the new questions. `docs/adapters.md`: the new promises, and "An adapter that was built before this change starts, but its health is `DOWN`, and the calls of agents and most addresses of the owner fail. Build it again." in the way it says that for the change before. The guide already says that `approved()` takes the place of `rules()`.

## Definition of Done

- [ ] Every promise of the contract has a test that a broken store fails.
- [ ] No question reads a text that it does not give.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Try to get a version of another project, a row that does not fit `effect`, or a question whose steps grow with others. Read the upgrade as someone whose rules are in that file.

## Activity Log

### WP01, implementer java-jenny, 2026-12-31

**Files.** New: `Proposals.java`, `0004-proposals.sql`, `Parts.java`, `ContentDigestTest`, `ProposalsTest`, `ProposalsCrashTest`, `layout-3.sqlite`, `layout-3.txt`. Changed: the port, `Content`, both stores, the example, `AdapterJar`, `docs/adapters.md`, the shared tests with `BrokenStores`, tests of the SQLite module, and from the shared table `ProjectDesk` (one line), `Preview` (two calls), `KibletTest`, `ApprovalTest`, `RandomHistories`. `ExceptionRecordsCrashTest` as ruled. No git writes.

**Gates.** `./gradlew verify` was run three times. The first took 4:28 (main: 4:25) and had one red test, see *Mistakes found*; the second had the same test red for a mistake in its repair. The third was green in 1:43, with what had not changed taken from the runs before. There was no green run from a clean state.

| Module | Tests | Failed | Skipped | Line | Branch |
|---|---|---|---|---|---|
| checks | 157 | 0 | 0 | 98.9 | 99.1 |
| core | 1607 | 0 | 1 | 99.8 | 96.7 |
| server | 906 | 0 | 0 | 98.6 | 96.4 |
| source-git | 129 | 0 | 0 | 96.3 | 96.0 |
| source-tests | 21 | 0 | 0 | 100.0 | 97.6 |
| store-sqlite | 350 | 0 | 0 | 98.3 | 99.1 |
| store-tests | 156 | 0 | 0 | 99.5 | 98.9 |
| example | 70 | 0 | 0 | | |

**Upgrade** (NFR-003), `-Xmx256m`: A 0.3 s, B 1.1 s, C 1.3 s, D 2.7 s (328 MB). F took 2.2 s with an earlier form and was not repeated.

**Time of the questions**, project "quiet" with 200 approved rules, median in ms, `-Xmx256m`:

| | approved | waiting | settled(101) | closedLike | version |
|---|---|---|---|---|---|
| A | 3.56 | 0.45 | 0.05 | 0.05 | 0.39 |
| B | 3.58 | 0.90 | 0.04 | 0.04 | 0.50 |
| C | 4.47 | 0.91 | 0.05 | 0.04 | 0.50 |
| D | 4.31 | 0.93 | 0.05 | 0.05 | 0.49 |

`rules()` of main takes 923 ms on B. Before `approved_version` had its copy of the texts, `approved()` took 17 to 22 ms on B to D and 4.8 ms on A.

**Main's jar on the upgraded `layout-3.sqlite`**, by hand: exit code 1, same SHA-256 before and after (`ba40e172...5bf563`), "this database has layout 4, and this Kiblet knows only up to 3. Use a newer Kiblet."

**Red first.** Command: `./gradlew :<module>:test --tests '<class>'`.
- `BrokenStoresTest`: 9 red before the new stores and words were entered. Seven new stores with one mistake each; each is noticed by the named shared tests with the named words.
- `:kiblet-store-sqlite:test` with layout 4 and the old tests: 6 of 332 red, such as `waiting_version has no row, so its triggers are not tested` and `expected: <3> but was: <4>`.
- `ProjectQuestionTest`: `steps for rule 2 ==> expected: <88> but was: <96>`, a real leak, see *Mistakes found*.
- `ContentDigestTest` with the pinned value of SHA-256: `expected: <5e4b...> but was: <fc63121a-2f8c-3b58-a045-e046bd458807>`. The new value was also computed apart from the Java code.
- The new methods of the example were not seen red.

**Plants, all taken out** (the file has the same SHA-256 after the last ones). Red in `HistoryGuardTest`, `ProposalsTest` or both: each of the 12 triggers left out. Red in the tests named:
- links in reverse, reason in place of text: `ProposalsTest`, `UpgradeTest`
- `approved()` reads another table (`version_kind`): `ProposalsTest`, `expected: <[]> but was: <[version_kind]>`
- `approved()` without its index: `ProposalsTest`, `ProjectQuestionTest` (`approved=620` was `2124`); `waiting()` without the project first: the same two
- `closedLike()` without its index: `ProjectQuestionTest`, `<621> but was: <1101>`
- no Java step; a commit before it; a proposal stored after the commit: `ProposalsCrashTest`
- a part too far in the owner's `waiting`: `ProposalsTest`
- ended before rejected; `settled`, `closedLike`, `waiting` from before public; proposals of others for all without a yes: `SqliteStoreContractTest`
- the digest cuts a no-break space: `ContentDigestTest`

**Mistakes found.**
- `reach IN ('', ?1)` let SQLite go through all versions of a rule of another project: one with 30 versions took 366 steps, a made-up one 88. Now two looks into the index; the steps are equal.
- The plant "own from before public" was green at first: no shared test had a closed proposal from before the project was public. `theSettledProposalsAreTheNewestOfEachRuleInTheOrderOfStoring` has one now, and the plants are red.
- `CoreArchitectureTest` refused `java.security`, so the digest is `Cause.fingerprint`, as ruled. The upgrade and the questions were measured after that change.
- With the new digests `theClosedProposalsOfTheProjectAreNotReadForTheOtherParts` was red by one step (491, 492): the row was the last of its index, and SQLite needs a step more when a next row follows. The test now starts with rows after it, and asks for 50 settled ones so that their steps still grow.

**Changed assertions.**
- `ExceptionRecordsCrashTest`: fills an older layout with triggers and tables of its time and upgrades to layout 3 only. Same assertions, same kill points. It protects that the step from 2 to 3 is one transaction. A commit between the script and the number is red with the new form: `expected: <COMMIT> but was: <BEGIN IMMEDIATE>`.
- `HistoryGuardTest`: `waiting_version` has other words for a refused delete. Without that trigger: `Expected java.sql.SQLException to be thrown`.
- `UpgradeTest`: runs on both files; layout 4 in place of 3; exceptions and drift are compared with what each file had. Without the Java step and with a wrong copy it is red.
- `SourceRecordsTest`, `RestoreTest`: only how the old database is filled. Assertions unchanged.
- `ProjectQuestionTest`, `SqliteStoreTest`, `StoreContract`, `SourceRecordsContract`, `ExceptionsContract`: `rules()` of a project became the new questions, compared with `Parts`. Without the index of `approved()`: `steps for the rules ==> expected: <396> but was: <1148>`.
- `BrokenStoresTest`: more shared tests notice a store, and some notice it first by another question, so names and words were added or changed. No store was taken out.

**Interpretations.**
- *Own* is every version that the project proposed since it last became public, also one for another project. `newestOfAsker` counts it. `settled` gives nothing for a rule whose newest own version is not for the asker.
- `everInForce` means: had a yes.

**Open points.**
- For WP02: a test in the core that a closed version with the same digest but other content does not make a new proposal a repeat. The core does not call `closedLike` yet, so it has no place here. The comment of `digest()` says that the content must be compared.
- A rule that another project proposed for all projects, without a yes, still costs some steps more than a made-up one. Left as ruled.
- `Content.digest` has the rule for white space of `Sight.plain` a second time; `Sight` belongs to WP02.

### WP01, after review 1 (orchestrator)

`ofClosedProposalsWithOneDigestARejectedOneComesFirst` has one more proposal: its own, waiting, for another project. `BrokenStoresTest` expects the words that this store now fails with. Red first: with `proposal.reach IN ('', ?1)` taken out of the query of `waiting()`, `SqliteStoreContractTest` fails with "waiting() of apple"; restored, it passes, with all of `kiblet-store-tests`.

### WP01, addition: the waiting texts (R-2b), java-jenny, 2026-12-31, in the lane of WP03

**Files.** `0004-proposals.sql`, `Proposals.java`, `ProposalsTest`, `HistoryGuardTest`. The view is called `version_to_copy` now and fills both tables. `Proposals.copies` reads both; the join of `waiting_version` with `proposal` is gone. No index of `proposal` became useless. `waiting_version_by_project` stays, and `version` is `UNIQUE` there.

**Gates.** `./gradlew verify` once: green, 4:25.

**Red first**, on the layout before: `no such column: seq` (rows compared), `waiting_version ==> expected: <[]> but was: <[version, version_kind, version_link, version_path]>` (what is read), and the guard test, which writes the new columns.

**Plants, 13, all red and taken out** (same SHA-256 of both files after): the guard without the look at `seq`, and without the one at `version`; delete and change unguarded; `effect_waits` without the project; `effect_ends` empty; the upgrade without the waiting ones, and with the text as the reason; `waiting()` of the project and of the owner from `version`; a version for another project given; one from before public given; no index.

**Upgrade**, `-Xmx256m`, no OutOfMemoryError:

| | Time | Size before | Size after | Size after, without this change |
|---|---|---|---|---|
| A | 0.3 s | 1.2 MB | 1.6 MB | 1.6 MB |
| B | 1.2 s | 109.4 MB | 110.4 MB | 110.4 MB |
| C | 1.6 s | 109.6 MB | 202.8 MB | 110.7 MB |
| D | 3.9 to 4.2 s (2.6 s without this change) | 325.8 MB | 604.6 MB | 328.2 MB |

D has 3,755 waiting versions with 275 MB of text, reason, links and paths; `waiting_version` takes 276.5 MB. When a version no longer waits, SQLite uses its space again, but the file does not get smaller.

**`waiting()` for "quiet" with 60 waiting ones**, median of 400, two runs, ms:

| | With the copy | Before |
|---|---|---|
| A | 1.59, 1.73 | 1.59, 1.27 |
| B | 1.63, 1.28 | 7.04, 7.63 |

With its 5 waiting ones: A 0.42, B 0.36, C 0.27, D 0.31. The other questions are as before: `approved()` 2.8 to 3.4, all others under 0.5.

**Changed assertions.**
- `HistoryGuardTest`: the refused delete through the hidden row number has the words of `waiting_version` for this table, as it has a row number now. It protects that this way is closed too; red without the trigger.
- Its test of `waiting_version` tries each insert twice: the same version with another number, and the same number with another version.
- `eachQueryUsesItsIndex`: the plan of `waiting()` is now one look by project and number; one for the parts of the owner is new. `ProjectQuestionTest` is red without the index.
- `assertFits`: the comparison of `approved_version` with the four tables moved into a method and runs for both tables.

**Interpretation.** The owner's `waiting` first reads all identifiers and then the copies in parts of 20. In a change, a version that stopped waiting meanwhile is no longer given; before, it was given with its new state.
