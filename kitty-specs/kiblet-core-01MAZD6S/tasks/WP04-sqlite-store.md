---
work_package_id: WP04
title: The SQLite store
dependencies:
- WP02
requirement_refs:
- FR-018
- FR-019
- FR-021
- FR-022
- FR-023
- NFR-001
- NFR-006
- C-003
- C-004
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T015
- T016
- T017
- T018
- T019
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-sqlite/build.gradle
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Database.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/DatabaseRefused.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Files.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/DatabaseTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteFindingsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/Statements.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ChildProcess.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-sqlite/build.gradle
- 'kiblet-store-sqlite/src/main/resources/**'
- 'kiblet-store-sqlite/src/test/resources/**'
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Database.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/DatabaseRefused.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Files.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/DatabaseTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteFindingsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/Statements.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ChildProcess.java
role: implementer
tags: []
tracker_refs: []
---

# WP04: The SQLite store

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

One file that keeps the truth: whole changes or none, a history that cannot be changed, one server at a time, and no start that could destroy something.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-6, PD-7, PD-8, PD-14. Evidence and traps: [research.md](../research.md) R-1 to R-26. Messages: [contracts/commands.md](../contracts/commands.md). Tables: [data-model.md](../data-model.md).

### T015: Layout

`0001-rules.sql` with the tables and triggers of data-model.md. The build of this module writes the list of files in the layout folder as a resource; a double number or a gap fails a test. `Layout` gets the list and the source of the files as parameters, runs each file with `executeUpdate` in one transaction together with its `user_version`. Tests use two made-up layouts from test resources, numbered after the last real one (ruling 3 in tasks.md): a correct one, one whose second statement fails, kills between the files and before each commit. They compare the resulting layout, not only its number.

### T016: Opening

`Database` follows the six steps of PD-8 in their order, for the server; `Backup` and `Restore` (WP06) use parts of it, so keep the steps separate methods within the package. `DatabaseRefused` carries the finished message for the operator. `Files` creates private files, syncs a folder and gives a finished database its name. It is an object, and every step that changes a file or folder goes through it: make, sync, link, move, delete, sync the folder, and one method `step` that runs any other file operation handed to it (WP06 packs and unpacks through it). It has a package-private constructor with one action, `void run() throws IOException`, which it calls before each step, inside the `try` of that step; `Database`, `Backup` and `Restore` call it once more after their last step. The public way in uses an action that does nothing. `Database`, `Backup` and `Restore` take their `Files` and their `Layout` through a package-private way in. These two and the connection are the only seams for tests. Any other failure of a file or of SQLite while opening, in a backup or in a restore is a `DatabaseRefused` too. A new database is built as `<database>.new`. The connection comes from one place that a test can wrap.

Tests: each refusal of commands.md that concerns a start, with the file unchanged byte by byte; a symbolic link gives the same lock; a hard link is refused; a link to nothing is refused; names with `?`, `#`, `%` and a space; a real left-over journal (made by a kill) without its database; an old `-wal` beside a database; a header with the new number beside the journal of the old state is upgraded; a second process is refused while the first goes on; settings read back from the connection the adapter opens; `rw-------` on every file, also the journal during a change; the folder does not exist; the path is a folder; the first start, halted in a child process before each file step, after the last one, and before each statement: the next start works. That last test counts the steps of a full run first and fails if one is not reached.

### T017: `SqliteStore`

One connection behind one lock. Questions in `BEGIN`, changes in `BEGIN IMMEDIATE`, everything as PD-7 says, the first failed statement included. Views are built from few queries over whole tables, not one query per rule. `SqliteStoreContractTest` extends `StoreContract`.

### T018: Guard

One test reads the tables from the database itself. First it makes every kind of act, and it fails for a table without a row, because triggers do not run on an empty one. Then, over a foreign connection with default settings, it tries on each table: update, delete, and `INSERT OR REPLACE` of an existing row through every unique key. Each must fail with the message of that trigger, and nothing changes. Through `_rowid_` the two tables with a `seq` key fail in the same way, and all others because they have no such column. It fails for a table that has another form than PD-6 allows. `SqliteFindingsTest` proves three of the four findings of C-004; the plain copy is proven in WP06.

### T019: Failures

Test tools, also for WP05 and WP06: `Statements` wraps a `java.sql.Connection` and makes statement *n* fail, or halts the process just before or just after it, `COMMIT` included, and counts statements; `ChildProcess` runs a main class of the tests in a new JVM with a time limit and captured output. It can also start a child and return at once, so that a test can wait for a line of output, let the child go on, or kill it. Tests here: each statement of a change fails once, also when the function catches it and goes on; a failed and a busy `COMMIT`; a failed `ROLLBACK`; a page limit fills the disk, plus the variant where the function catches it and adds something that would fit. After each: what is stored is right, and the next call behaves as port sentence 10 says.

Add both folders of this module to `sonar-project.properties`.

## Definition of Done

- [ ] `StoreContract` passes on SQLite.
- [ ] Red shown for: guard without `WITHOUT ROWID`; one trigger of `public_permission` removed; no rollback after a caught failure; `synchronous=FULL`; start beside a left-over journal without the check.
- [ ] No test leaves a process or a file outside its temporary folder.
- [ ] `./gradlew verify` passes; the branches of the adapter are covered by fixed examples; the added time is in the Activity Log.

## Reviewer guidance

Attack the files: every order of left-over files, two processes at once at the first start, a kill at each step of the first start. Look for any path that opens the database with a connection whose settings were not read back, and for any `catch` that hides a failed statement.

## Activity Log


### Implementation (java-jenny)

Files: new in `kiblet-store-sqlite/src`: `SqliteStore`, `Database`, `DatabaseRefused`, `Layout`, `Files`, `layout/0001-rules.sql` (main); `SqliteStoreContractTest`, `SqliteStoreTest`, `DatabaseTest`, `LayoutTest`, `LayoutCrashTest`, `HistoryGuardTest`, `SqliteFindingsTest`, `Statements`, `ChildProcess`, `layouts/notes.sql`, `marks.sql`, `broken.sql` (test). Changed: `kiblet-store-sqlite/build.gradle` (list of layout files, native access for tests), `sonar-project.properties` (two folders). No lock file changed.

Gates: `./gradlew --offline verify --rerun-tasks` green in 35 and 40 s (24 to 25 s after WP02), so about 10 to 15 s more. 79 tests, 0 skipped, about 7 s, with some 40 child processes, four at a time. Module: 99 % lines, 100 % branches. Six more runs of the module: 0 failures.

Red first, `:kiblet-store-sqlite:test`: the contract against a store that only throws: `17 tests completed, 17 failed` (`UnsupportedOperationException: not built yet`). The other tests were written after the code they test. They were shown red with mistakes planted in a copy, 79 tests each:

| Planted | Red |
|---|---|
| `answer` without `WITHOUT ROWID`; each of the three triggers of `public_permission` removed; replace guard of `version` forgets `rule, number` | `HistoryGuardTest` |
| no rollback after a caught failure | 4, among them the full disk and `aStatementThatFailsBeforeTheCommit...` |
| later statements after a failure reach SQLite | 2 |
| `synchronous=FULL`; foreign keys not set | `theConnectionHasTheSettings...` |
| start without the check for left-over files | 3, among them the journal of a killed server |
| busy commit not rolled back; "no transaction is active" not accepted; store goes on after an unknown outcome | 2; 4; 1 |
| layout number only from the plain header | 2 |
| database built in place; half-built file not deleted; files not private | 66; 5; 1 |
| no operating-system lock; no lock inside the process; no hard link check | 1; 2; 1 |
| priority may be empty; double number; gap | 1; 73; 73 |

The unknown-outcome mistake was not noticed at first; `afterAnUnknownOutcomeNothingWorksEvenIfTheConnectionCouldNotBeClosed` was added for it.

Ruling 3: with a real `0002` added in the copy (a column and an index) all tests stay green. A new table needs its act in `HistoryGuardTest.ACTS`; until then the guard test fails and says so.

Interpretations:
- PD-8 step 5 says "plain path". The driver takes what follows a `?` in a plain path as settings, so `k?foreign_keys=off` could not be opened. The path goes to the driver as a file URI.
- Questions end with `ROLLBACK`, so a question can never store anything.
- If a statement failed and the function then throws something else, the caller gets `StoreFailed` (sentence 10 before sentence 1).
- A rollback that fails before any `COMMIT`: the store gives up as PD-7 says, but the outcome is known, since nothing was committed. Refused later calls also have a known outcome.
- An error of any kind inside a view method, such as a time out of range, counts as a failed statement, so half an act is never stored.
- A view used after its call, and `close()` from inside a call, throw `IllegalStateException`.
- Two refusals are not in commands.md: a database switched to a write-ahead log, and a file that appears during the first start.
- The header beside the journal of the old state is put together from real files of one upgrade, not made by a kill.

### Review round 1

Changed: `SqliteStore`, `Database`, `Layout`, `DatabaseTest`, `HistoryGuardTest`, `LayoutTest`, `SqliteStoreTest`; and the Javadoc of `Store` in the core (ruling 6, no code).

- B-1: a view throws `IllegalStateException` on another thread and after its call, also when the call threw.
- B-2: the number in the name of a layout file no longer depends on the default language.
- 1: the guard test asks each `seq` for its reference to `history` and each `version` for its reference to `version`. 2: only the first close of a lock does something. 3: a question starts with `BEGIN`. 4: `connect` on a missing file fails and makes none. 5: first start through a link to the folder. 6: the first cause is a suppressed exception of the failure.
- Ruling 7: the first start is killed at each file step and from `BEGIN` to `COMMIT`. The failures in the same process still cover every statement.

Red first, `:kiblet-store-sqlite:test` with the new tests and the old code: `86 tests completed, 6 failed`: another thread, language, second close, first cause (3). The other new checks guard code that was already right, so they were shown red with planted mistakes.

The nine mistakes that stayed green, planted again: seven are red now (kept view after a throw, two references, no `BEGIN`, `CREATE` flag, folder not resolved, `closed` set later). The two missing syncs stay green, as expected. Also red when planted: other thread not refused, default language, second close, first cause lost. A real `0002` (a column and an index) still leaves all tests green.

Default language, character set, time zone: searched the main code of all modules; `Layout` was the only place that depends on one. All tests of the module are green under `fa-IR` with another time zone. Not a fault of the store, but for WP07: when the system's character set is not UTF-8 (`LC_ALL=C`), Java's `Path.of` refuses a file name with other letters with `InvalidPathException`, before the store is called.

Gates: 86 tests, 0 skipped, 4.7 s of test time (about 7.5 s before); 10 more runs: 0 failures. Module: 99 % lines, 100 % branches. `verify --rerun-tasks` green in 29 s. These numbers replace the ones above.
