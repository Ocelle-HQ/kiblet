---
work_package_id: WP02
title: The access file
dependencies:
- WP01
requirement_refs:
- FR-001
- FR-003
- FR-022
- FR-028
- NFR-003
- NFR-004
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteAccessStore.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/access-layout/0001-access.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteAccessStoreContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteAccessStoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/AccessFileTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/AccessCrashTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-sqlite/**
role: implementer
tags: []
tracker_refs: []
---

# WP02: The access file

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

A second SQLite file that keeps the owner, sign-ins and keys. A running server and a command can use it at the same time. A change is stored whole or not at all.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-1, PD-2. Evidence: [research.md](../research.md) R-17 to R-19, R-23. Table: [data-model.md](../data-model.md). Port: [contracts/access-port.md](../contracts/access-port.md). Read `Database`, `Layout`, `Files`, `Backup`, `Restore` and `SqliteStore` first; keep their way of working.

### T006: `Database`

What the caller chooses: the application mark (`KIBLET_MARK` for the rules, `0x4B494241` for the access file) and how the lock is used. For the rules nothing changes: kept while open, refused at once when taken. For the access file it is held only while opening and waits up to 10 seconds; waiting covers `Lock.HELD` too. The clock of that wait can be set by a test, so no test waits 10 seconds.

The plain header of the access file is read only before this process opens its first connection to it. The class remembers the real paths it has checked. Every later call reads `application_id` and `user_version` through SQLite, and fails with `StoreFailed` for another mark or number. Why: closing a second handle on the file drops SQLite's locks for the whole process. Show the danger once in the Activity Log.

`Backup` and `Restore` go on with the rules' mark: an access file given to `backup` is refused as "not a Kiblet database". Messages that say "database" stay right for both files or get the word from the caller.

### T007: `Layout`

`Layout.shipped(...)` gets the folder. The task `listLayoutFiles` writes a `files.txt` for `layout` and one for `access-layout`. `0001-access.sql` has the tables of data-model.md, all `STRICT`. The existing tests for doubled numbers and gaps count for both folders.

### T008: `SqliteAccessStore`

`public static SqliteAccessStore open(Path file)`, throwing `DatabaseRefused`. Each call: one connection through `Database.connect` without `CREATE`, settings read back, one transaction (`BEGIN IMMEDIATE` for a change), closed at the end. A failed statement: nothing is stored, `StoreFailed` with a known outcome. A failed `COMMIT`: `outcomeUnknown` is true unless SQLite says busy; the next call works again, because it has its own connection. A unique key that is taken: `StoreFailed`, known outcome. A missing file: `StoreFailed`, and no file is made. `SqliteAccessStoreContractTest` extends the shared suite.

### T009: Claims, kills, failures

- Four processes call `makeOwner` at the same moment on a file that does not exist: one made it, three got false, none failed, one row.
- A process is killed at each statement that writes, in each kind of change, with `Statements` and `ChildProcess`: afterwards the change is there whole or not at all, and the next call works.
- One process changes while another reads for about a second: no failed read.
- Opening while another process holds the lock waits and then works; after the time it is refused with a message that names the file.
- Newer layout, foreign file, the rules database given as access file, left-over `-wal`: refused, unchanged byte by byte.
- `rw-------` on the file, the lock file and the journal during a change.
- After a restart of the class in the same process (a second `open`) no lock of the first is lost: a change that is running in the first cannot be disturbed by another process.

## Definition of Done

- [ ] `AccessStoreContract` passes on SQLite.
- [ ] Red shown for: header read again in the same process while a change runs; `BEGIN` instead of `BEGIN IMMEDIATE` in `makeOwner`; `CREATE` flag left on; lock not released after opening.
- [ ] All tests of the rules database pass unchanged, except where a method got a parameter.
- [ ] The added time of `verify` is in the Activity Log; it stays under 15 seconds.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Attack two processes and one process with two stores. Look for any second handle on the access file, for a path that opens it without reading mark and number, and for a `catch` that hides a failed statement.

## Activity Log

### 2026-12-29 implementer (java-jenny): T006 to T009 done

**Files** (all in `kiblet-store-sqlite/`): `Database`, `Layout`, `Backup`, `Restore`, `build.gradle`; new `SqliteAccessStore`, `access-layout/0001-access.sql`; tests `AccessFileTest`, `SqliteAccessStoreTest`, `SqliteAccessStoreContractTest`, `AccessCrashTest`, new helper `AccessChange`; `LayoutTest`, `DatabaseTest`.

**`./gradlew --offline clean verify`**: green, 84 s; before 78 s, so 6 s more. No failures, no skips. Tests: checks 140, core 307, server 17, store-sqlite 241 (155), store-tests 60. Coverage of store-sqlite: lines 98.0, branches 99.2 percent; the others are as before. The access tests alone: 8 of 8 runs green, 3 of them on one CPU.

**Red first**: the tests did not compile before the code ("cannot find symbol"). Then planted in a scratch copy, each run with `:kiblet-store-sqlite:test`:

| Planted | Red |
|---|---|
| header read again in the same process while a change runs | `openingAgainDuringAChangeLetsNoOtherProcessIn`: "the other process could write" |
| `BEGIN` instead of `BEGIN IMMEDIATE` | the four processes, the two shared race tests, `aChangeKeepsOthersFromWriting...` for all 8 changes |
| `CREATE` left on | `aMissingFileIsAFailureForEveryCallAndNoneIsMade`, `DatabaseTest.aConnectionToAMissingFile...` |
| lock not released after opening | `anOpenStoreLeavesTheLockFree` and every second opening |
| rules opening, or `Backup`, reads the header of a known access file | `openingAgain...`, `aBackupInAProcessThatUses...` |
| `newPassword` in two changes | `theNewHashIsNeverSeenBesideASignInFromBefore`, kill test, one-transaction test |
| `addSignIn` checks the hash before its transaction | `aNewPasswordNeverComesBetween...`, one-transaction test, shared race |
| `prove` checks before its transaction | one-transaction test only: the sign-in is gone by then, so nothing wrong is stored |
| busy commit unknown; failed commit known | `aBusyCommit...`; `aStatementThatFails...` |
| mark or number not read in a call; mark not read when opening a known file | `aCallThatFinds...` (two tests); `aNewerLayoutAndAForeignMark...` |
| no wait; wait longer than 10 s; no `busy_timeout`; connection left open; one mark for both | at least one test each |
| `addSignIn` removes before it adds, or removes itself | `aFingerprintThatTheSameCallWouldForget...`, `aSignInThatEndsAsItBegins...` |

The first row is the danger once: SQLite in this process believed that it held the lock, and another process changed the file in the middle of the change.

**Regression coverage**: no assertion changed or removed. `LayoutTest.theShippedFilesAreNumberedWithoutAGap` runs for both folders. `DatabaseTest.files` is no longer private.

**Shared race test**: with full syncing 1.4 s here, but the time depends on the disk: with 2 ms added to each sync 11 s, with 5 ms over the limit of 20 s. Fewer rounds would need a change of the shared suite, so `SqliteAccessStoreContractTest` switches syncing off and keeps all 200 rounds: 0.9 s, whole suite 1.4 s, the same with 20 ms for each sync. All other access tests sync as in production, and one test shows that a call refuses a weaker setting.

**Interpretations**
- A foreign file given as access file is "not a Kiblet access file", because the rules database is a Kiblet database.
- `Backup` in a process that has opened this access file throws `IllegalStateException`, as for an open database. In its own process it says "not a Kiblet database".
- `addSignIn` adds before it removes, so a fingerprint that the same call would forget is still taken (sentence 6).
- The wait looks every 50 ms; the last look is at 10 seconds. A rules database that this process has open is refused after the wait.
- A close that fails after a stored `COMMIT` is reported as unknown.
- Not covered: if another program switches the file to a write-ahead log and closes it while Kiblet runs, the next call switches it back instead of refusing. The header, which shows this, is read only once.
