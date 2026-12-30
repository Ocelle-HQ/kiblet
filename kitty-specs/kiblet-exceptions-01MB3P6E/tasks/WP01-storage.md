---
work_package_id: WP01
title: Storage
dependencies: []
requirement_refs:
- FR-002
- FR-008
- FR-014
- FR-017
- NFR-002
- NFR-004
- NFR-005
- C-003
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-exceptions-01MB3P6E
base_commit: 88034decb971dee5512230f98883f8ed0b889d59
created_at: '2026-12-30T15:28:53.275704+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
- T007
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Case.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ExceptionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ExceptionRequest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RequestTexts.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Signed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/DriftReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/StoredDrift.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/CaseTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/ExceptionsContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryExceptionsTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecords.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0003-exceptions.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteExceptionsContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/UpgradeTest.java
- examples/memory-store/src/main/java/com/example/memorystore/Exceptions.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryExceptionsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Case.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ExceptionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ExceptionRequest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RequestTexts.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Signed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/DriftReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/StoredDrift.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/CaseTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/ExceptionsContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryExceptionsTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecords.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0003-exceptions.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ExceptionRecordsCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteExceptionsContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/UpgradeTest.java
- kiblet-store-sqlite/src/test/resources/databases/**
- examples/memory-store/src/main/java/com/example/memorystore/Exceptions.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryExceptionsTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Store.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/PortTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApprovalTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Restore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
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

Both stores and the example keep requests, answers, withdrawals and drift reports: whole or not at all, never changed, and a project gets only its own from after it last became public. A database of `main` is upgraded.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: a check that passes work wrongly, projects apart, a yes without the owner.
- A test that proves a criterion of an issue says so in a comment, such as `issue 9, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` and note its time before and after (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1, PD-2, PD-10, PD-11. Contract: [core.md](../contracts/core.md), *Types*, *Storage port*, *SQLite*. Spec: *The same case*. Research R-1 to R-5.

## Subtasks

### T001: Types and port

The types of the contract that the port names, and the ten methods with the promises as comments. `Case` holds the text as written; `isSame` and `isSamePlace` compare as the spec says. Not here: `RequestState`, `Asked`, the digest, text checks (WP02). `CaseTest`: every sentence of *The same case* with a pair that is the same and one that is not, among them capitals, runs of white space inside work and place, `#42` against an address, and characters such as U+00A0.

### T002: Shared tests and the store in memory

`ExceptionsContract` holds every promise of the table: what a project gets, its order, `texts` only of what `exceptions()` gives, `hasDrift`, the pages of `drift`, answer and withdrawal with who and when, `history()` and `rules()` unchanged, nothing left after a change that failed. *Last became public* by name: private again; public twice; public from the start; a change that leaves it public. Then `MemoryStore`. `BrokenStores` gets stores that break one promise each: another project's request, one from before public, a wrong order, an answer lost. Each is red in the contract. The four stories also check `fromBefore` in `OwnerView.exceptions()`; one broken store always says false.

### T003: SQLite

`0003-exceptions.sql` and `ExceptionRecords`, exactly as the contract. A light list never selects a long text. `ExceptionRecordsTest`: the plan of each question of a project uses its index and does not sort, and the pages of `drift` for one project neither. `Restore` also looks at the four new tables for the time of the last change, after a look of its own whether they are there: requests and reports by `seq`, answers and withdrawals by the latest time, as for marks. `theTimeIsThatOfTheLastChangeOfAnyKind` gets four more steps, `BackupTest` the new statements, and `RestoreTest` a backup with only the first two layout files, which is restored with the time of its history.

### T004: Guards

`HistoryGuardTest` fills the four tables and tries to change, delete and replace every row, also `INSERT OR REPLACE` by `id`. Plant: without the look at `id` in the trigger the test is red.

### T005: Killed in the middle

A request, an answer, a withdrawal and a drift report, killed at every write, in the frame of `SourceRecordsCrashTest`: every row of every table is as before or as after, and the change can be done again. The same for the upgrade, in the frame of `LayoutCrashTest`.

### T006: A database that `main` made

The dispatch message names the jar of `main`. Make a small database with it once, with rules, a public project, reports and a rule whose source has a line end; keep it with a text file of what the owner could read. `UpgradeTest` opens a copy: all is still there, requests can be stored, a second start changes nothing. Then start the jar of `main` on the upgraded file once by hand and put its words into the log. Make it in a folder outside the repository. The source is a git repository at a made-up path, such as `/srv/example/records`; this one folder may be outside the folder for scratch files, remove it afterwards. Stop the server, then copy only the database file to `databases/main.sqlite`: git ignores `*.db`, and the lock file beside a database stays and would not be ignored. `git check-ignore` must print nothing for the copy. Everything in it is made up: look through the file with `strings` for paths and names of this computer. The rule whose source has a line end is approved and in force; the text file of what the owner could read names its project.

### T007: The other implementations and the guide

`KibletTest`, `ApprovalTest`, `AdapterJar` and the example get the new methods; the example runs the new shared tests. `docs/adapters.md`: the fourth test class, the files to copy in the `cp` line, the new promises, and "An adapter that was built before this change starts, but `get_rules` fails. Build it again." Fill a store once with ten projects of 1,000 requests and note what the light list of the owner takes in memory (a throwaway program).

## Definition of Done

- [ ] Every promise of the port has a test that a broken store fails.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Try to get a request of another project, one from before the project became public, or a changed row. Read the upgrade as someone whose rules are in that file.

## Activity Log

### WP01, implementer java-jenny, 2026-12-30

**Files.** All in *owned_files*, none outside. `Layout.java` and the example's README needed no change. No git writes.

**Gates.** `./gradlew clean verify`: green, 77 of 77 tasks run. 2:58; the baseline of main was 3:42, measured at another load, so the two do not compare well. The new classes in the SQLite module take 11.0 s together, and tests run side by side.

| Module | Tests | Failed | Skipped | Line | Branch |
|---|---|---|---|---|---|
| checks | 157 | 0 | 0 | 98.9 | 99.1 |
| core | 1502 | 0 | 1 (RealRecordsTest, not from here) | 99.5 | 96.6 |
| server | 827 | 0 | 0 | 98.4 | 96.7 |
| source-git | 129 | 0 | 0 | 96.3 | 96.0 |
| source-tests | 21 | 0 | 0 | 100.0 | 97.6 |
| store-sqlite | 328 | 0 | 0 | 98.1 | 99.0 |
| store-tests | 159 | 0 | 15 (see *Interpretations*) | 99.5 | 98.6 |

**Red first.**
- `CaseTest` with a plain `equals`: 12 of 30 red, `expected: <true> but was: <false>`.
- `MemoryExceptionsTest` on a stub: 12 of 15 red, "a project gets another one's request".
- `BrokenStoresTest`: 23 stores with one mistake each; every one is noticed by exactly the named shared tests with the named words.
- `SqliteExceptionsContractTest` without `0003-exceptions.sql`: 15 of 15 red, `StoreFailed`.
- `BackupTest`, `RestoreTest` before `Restore` was changed: `expected: <1005> but was: <1004>`, and the new statements missing.
- `UpgradeTest` without the new layout: 2 of 3 red. With a layout that changes a rule's text: 2 of 3 red. `aSecondStartChangesNothing` was not seen red.
- Example, with the start of "public" always 0: 4 red, "since the project last became public".

**Plants, all taken out.**
- Trigger without the look at `id`: `HistoryGuardTest` red, `INSERT OR REPLACE INTO exception_request ... through [id]`.
- `Restore` without its own look: both backups from older layouts red, `no such table: exception_request`.
- List without `after_history`; `texts` over the unique index; no index for the owner's pages; a long text in the list; "public" only if public now: each red in `ExceptionRecordsTest` or the shared tests.
- A commit in the middle of a request: the kill test red (`change 1, killed after 4`). A commit at the end of the upgrade script: red (`killed before 15`).
- The answer, withdrawal and drift report were not planted one by one; the same test code runs for them.

**Main's jar on the upgraded file**, by hand, exit code 1, file unchanged (same SHA-256): "this database has layout 3, and this Kiblet knows only up to 2. Use a newer Kiblet."

**Memory of the owner's light list**, 10 projects of 1,000 answered requests, every text at its limit: 19.3 MB with plain letters, 31.4 MB with characters of two bytes. One project: 2.0 and 3.2 MB. R-4 estimated 12 MB. The server with 256 MB (NFR-002) was not run here.

**Changed assertions.** One: the exact statement list in `BackupTest.bothCommandsOpenEveryConnectionWithTheSettings` has five more lines, as the plan says. It protects which statements run on every connection; it is still exact, and was red while `Restore` lacked the five. `HistoryGuardTest` and `RestoreTest` only got more. `BrokenStores` was refactored to two wrapper classes; no old assertion in `BrokenStoresTest` changed.

**Interpretations.**
- A second answer or withdrawal, or one for an unknown request, fails in every store and stores nothing.
- The shared test of "one moment" asks for a project. For the owner's three new questions it is not tested; in SQLite they run in the same transaction code.
- The 15 skipped tests are the shared tests inside `BrokenStoresTest`: they run only with a broken store, so that `build.gradle` (not owned) stays as it is.
- `texts` for a project reads the project's own rows since it became public, not the unique index: another project's identifier takes as many steps as a made-up one.
- The killed upgrade is in `ExceptionRecordsCrashTest`, because `LayoutCrashTest` is not owned.

**Open.** The comment "they fill every table that has no act" in `SourceRecordsTest` is no longer exact; the file is not owned.

### After review 1, java-jenny

- New shared test `everythingOneQuestionOfTheOwnerReadsIsFromOneMoment`: the owner's `exceptions()`, `texts()` and `drift()`. New broken store `asksAnewForTheExceptionsOfTheOwner`: only these three are questions of their own. Before the test was there, no shared test for exceptions noticed it (`expected: <[everythingOneQuestionOfTheOwner...]> but was: <[]>`).
- The test for a project is now `everythingOneQuestionOfAProjectReadsIsFromOneMoment` and also asks `texts()` and `hasDrift()`, which had the same gap. Its wrong comment is gone. Its old assertion stays; the message now names `exceptions()`.
- Each of the other four assertions was seen red alone, by plants that are taken out again: "read texts() from another moment" and "read drift() from another moment" for the owner, "read texts()" and "read hasDrift() from another moment" for a project.
- Outside the owned files, as allowed: one more exclude in `kiblet-store-tests/build.gradle`; the condition and its helper are gone, no test of that module is skipped. The comment in `SourceRecordsTest` now says "every table about sources".
- `:kiblet-store-tests:check :kiblet-store-sqlite:check` and the example's check: green. `verify`: green, 2:11 with 45 of 70 tasks up to date, so not a time to compare. store-tests 146 tests, 0 skipped, 99.5 line and 98.4 branch; store-sqlite 329, 98.1 and 99.0; the other modules as before.
