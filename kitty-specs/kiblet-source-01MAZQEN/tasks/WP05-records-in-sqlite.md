---
work_package_id: WP05
title: Records in SQLite
dependencies:
- WP01
requirement_refs:
- FR-005
- FR-015
- FR-024
- NFR-002
- NFR-006
- C-003
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T020
- T021
- T022
- T023
- T024
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SourceRecords.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0002-sources.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteSourceRecordsContractTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsCrashTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-sqlite/**
role: implementer
tags: []
tracker_refs: []
---

# WP05: Records in SQLite

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

SQLite keeps what a reading, an answer and a mark store: whole or not at all, never changed, and a project cannot see from the time of a reply what others have.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Tables: [data-model.md](../data-model.md), "In SQLite". Contract: [store-port.md](../contracts/store-port.md). Decisions: PD-5, PD-9 (store). Present classes: `SqliteStore`, `HistoryGuardTest`, `ProjectQuestionTest`, `CrashTest`, `RestoreTest`. `Database`, `Layout`, `Files` and `0001-rules.sql` are not touched: another mission changes the first three.

### T020: Layout and guard

`0002-sources.sql` with four tables, their triggers and indexes. Other keys refer to `source (seq)` and `record_entry (id)`. SQLite gives the numbers.

`HistoryGuardTest`: one named set says which tables number themselves: `history`, `source`, `source_state`, `record_entry`. Every other `seq` must still refer to `history`. A column `source` must refer to `source (seq)` and a column `entry` to `record_entry (id)`. A second list fills the new tables with a reading, an answer and a mark, through the port. **Every check that runs on a table today runs on the new ones too**, also the replace through every unique key and through `_rowid_`. For each changed assertion give the evidence that the implementer rules ask for.

### T021: `SourceRecords`

A class of its own that works on `Transaction`; `SqliteStore` only calls it. In `SqliteStore` make visible in the package what is needed, nothing else. The row in `source` is made with the first thing that is stored for a source. `known()` reads one source with few queries, not one for each record: 2,000 records in well under a second. A second mark of the same asker changes nothing and is no failure.

### T022: Cut-offs and upgrade

With `Statements`: a reading with a new record, a changed one and a state; an answer; a mark. Each statement fails once: nothing is stored and the next call works. In a child process each of the three is killed at each statement that writes and around the commit, in the way of `CrashTest` and with the same number of processes at once: the old state or the new one, and after the old one the same change done again gives the new one. A database with layout `0001` and rules in it is upgraded: the rules and the history are the same, the new lists are empty.

### T023: A project's question

A test like `ProjectQuestionTest`: the number of steps for `reports()` and for the project's `dealtWith` stays the same when other projects get 50 sources with records, reports and marks, and when others mark a report that all may see. It shows that the steps are counted at all.

### T024: The time after a restore

`Restore` takes from `history`, `source_state` and `record_entry` the time of the row with the highest `seq`, from `report_mark` the highest `at`, and returns the latest of these. It works for a backup with layout `0001`, which has only `history`. Correct its Javadoc. `RestoreTest` stays as it is, also the case of an earlier entry with a later time; new cases are added. `BackupTest` lists the statements of a restore exactly: only the ones that read the time change there.

## Definition of Done

- [ ] `SourceRecordsContract` and `StoreContract` pass on SQLite, and `UnsupportedOperationException("WP05")` is gone.
- [ ] Red shown: one trigger missing, one of the new references missing, `REPLACE` through `_rowid_` on a new table, no index on `project`, the time only from `history`.
- [ ] The added time of the module is in the Activity Log, at most 10 seconds.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Attack the new tables from a foreign connection. Take away each index and see which test notices. Compare `known()` with `MemoryStore` on random data. Check that not one check of the guard became weaker.

## Activity Log


### WP05 implementation (T020 to T024)

**Changed, all owned** (kiblet-store-sqlite)
- New: `0002-sources.sql`, `SourceRecords`, `SqliteSourceRecordsContractTest`, `SourceRecordsTest`, `SourceRecordsCrashTest`.
- Changed: `SqliteStore` (the new methods call `SourceRecords`; `Transaction`, `run`, `Work`, `Column`, `insert`, `read`, `who`, `at` visible in the package), `Restore`.
- Tests: `HistoryGuardTest`, `ProjectQuestionTest`, `RestoreTest` (cases added), `BackupTest` (one list), `LayoutTest` (helper `withoutSources`), `CrashTest` and `CrashChild` (two parts taken out for reuse, no assertion changed).
- Not touched: `Database`, `Layout`, `Files`, `0001-rules.sql`. Outside owned: nothing.

**Gates**: `./gradlew --offline verify --rerun-tasks` green, 93 s with other builds running. Tests / failed: checks 140/0, core 279/0, server 17/0, store-sqlite 190/0 (SourceRecordsContract 22, StoreContract 16), store-tests 56/0. Coverage of store-sqlite: 98.5 line, 99.5 branch; every module above 90.
**Added time**: about 5 s in the new classes and cases (contract 1.5, crash 2.1, SourceRecordsTest 0.4, rest below 1). Sum of all test classes of the module 24.3 s before, 31.5 s in the final run; the present classes were slower there too.
**known()** with 2,000 records of 10 KB and three entries each: 60 to 72 ms; `reports()` 64 to 84 ms.

**Red first** (`:kiblet-store-sqlite:test --tests ...`; mistakes planted in a copy outside the repository)

| Planted | Red |
|---|---|
| methods not there yet | contract on SQLite: `UnsupportedOperationException: WP05` |
| guard without the second list | "source has no row, so its triggers are not tested" |
| one trigger missing: source delete, state update, entry replace, mark delete | guard, "nothing was thrown" for that statement |
| reference missing: state.source, entry.source, mark.entry | guard, "... does not refer to ..." |
| `report_mark` with a row number (the way in for REPLACE through `_rowid_`) | guard, "has a hidden row number" |
| replace trigger without seq, without id, without the five parts | guard, `INSERT OR REPLACE` through that key |
| unique key of `source` with `project` last | steps for the reports 1576, then 1776 |
| no index on entries; no index on states | steps for the reports; steps for a reading |
| all sources or all marks read, then filtered | steps for the reports |
| older entries deleted (contract stays green, N-4) | `everyOlderRowStaysAfterAnswersMarksAndLaterReadings` |
| time only from history; one of the three queries missing; highest time in place of last row; no look at the layout | the two new cases of `RestoreTest` |
| a commit in the middle of a reading | crash test, cut-off test, contract |
| one more query for each record; answer without a question kept | `SourceRecordsTest` |

**Changed assertions**

| Assertion | Protected | Regression reproduced, red on it |
|---|---|---|
| guard: `seq` refers to history, now but for four named tables | a row that belongs to no act | reference missing in `project_entry` and in `effect` |
| guard: every table has a row, filled by acts and now changes | a table that nobody checks | the list left out; `history` without its delete trigger still red |
| `BackupTest`: exact statements of a restore | a check or the settings left out | restore without integrity check; restore on a plain connection |

A throw-away probe compared `MemoryStore` and SQLite on 40 random sequences of 60 calls (six sources, three projects): equal. Not kept.

**Interpretations**
- An answer without a question is `IllegalArgumentException`, as in `MemoryStore`. A mark of an unknown entry is refused by the reference, so it is `StoreFailed`, and nothing is stored.
- The cut-off test leaves out the commit: its outcome is unknown and the store gives up (sentence of the core, `SqliteStoreTest`).
- A foreign program that adds a row with `seq` -1 blocks later rows of that table: SQLite shows a missing number as -1 to a trigger. It changes no stored row.
- After the review: a foreign program that can write to the file can also block later rows with the smallest or largest `seq`, and with the largest one mix up which entry of a source is the newest. It could add false rows anyway, so no check was added.
