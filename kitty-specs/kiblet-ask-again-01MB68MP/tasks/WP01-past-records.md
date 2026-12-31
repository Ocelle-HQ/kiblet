---
work_package_id: WP01
title: What a reading sees of the past
dependencies: []
requirement_refs:
- FR-004
- FR-008
- C-001
- C-002
- C-003
planning_base_branch: feat/kiblet-ask-again
merge_target_branch: feat/kiblet-ask-again
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-ask-again. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-ask-again unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-ask-again-01MB68MP
base_commit: 9e83191c7d7984172c5d1ff0aad394e3d9cc325f
created_at: '2026-12-31T15:01:40.868706+00:00'
subtasks:
- T001
- T002
- T003
history: []
agent_profile: java-jenny
authoritative_surface: kiblet-store-tests/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Past.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Past.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/SourceChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Store.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SourceRecords.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProjectQuestionTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryRecords.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/SourceRecordsContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- examples/memory-store/src/main/java/com/example/memorystore/SourceSide.java
- examples/memory-store/src/main/java/com/example/memorystore/Records.java
- examples/memory-store/src/main/java/com/example/memorystore/Memory.java
- examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java
- examples/memory-store/src/main/java/com/example/memorystore/ExampleStore.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceStoriesTest.java
- docs/adapters.md
role: implementer
tags: []
tracker_refs: []
---

# WP01: What a reading sees of the past

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read this file, [tasks.md](../tasks.md) (Hand-back points), [plan.md](../plan.md) PD-4 and [past-records.md](../contracts/past-records.md).

## Objective

A reading can ask the store which records of its source and siblings ever got a no, and go through the old entries of one record. No other source shows. Nothing uses it yet: that is WP02.

## Branch Strategy

Planning and merge branch: `feat/kiblet-ask-again`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- SonarQube refuses any new finding: no slow regular expression, no names that differ only in capitals, no record with an array, no swallowed `InterruptedException`.
- In proportion: short, plain code in the way of its neighbours. Comments only where the reason is not visible. Plain English.
- An existing test changes only as the plan's table says; any other is a hand-back.
- While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Subtasks

### T001: The port and the shared tests

The two methods and `Past`, with their *Shared* and *Adapter* sentences. First the tests in `SourceRecordsContract`, one for each *Shared* sentence: siblings that differ in name, address, branch or folder; another project; a project and "for all", in both directions; the order over several sources, with two siblings by turns (A, B, A, B) and times and identifiers that run backwards; answers yes and no and none; what the call itself added; the value changes with every entry of a sibling and with nothing else. A broken store for each sentence that a store can break, one of them giving the entries source by source. Where a new test also fails for an older broken store, its list gets a new entry; none is taken out. The comments of `Store` and `SourceChanges` that say a reader sees only its own source say what is true now.

### T002: The stores

In memory, SQLite, the example. The example keeps one list for each source and so no order over several: it needs one. SQLite as in the contract; `SourceRecordsTest` asks for the plan of `leftOutRecords` (no text is read) and for `past` (by the index, without the rows of other numbers and other projects), and that a database with entries as `main` wrote them answers both. `ProjectQuestionTest` counts the steps of both beside many records of others.

### T003: The guide for adapters

`docs/adapters.md`: the table of promises, and in *upgrade* the two new methods: an adapter without them does not build, and an old build starts, but every reading of a source fails.

## Definition of Done

Each *Shared* sentence has a test and a broken store. `./gradlew verify` is green. The Activity Log has the red lines, the counts and the time.

## Reviewer Guidance

Break each promise in SQLite yourself, above all the project setting (an empty project is "for all", not "every"). Look whether time or steps show what other projects have.

## Activity Log

WP01 implemented (java-jenny), in lane-a, not committed.

- Files: `Past` (new), `SourceChanges`, `Store`; `SourceRecords`, `SqliteStore`; `MemoryStore`, `MemoryRecords`; example `Memory`, `SourceSide`, `OwnerSide`; `SourceRecordsContract`, `BrokenStores`, `BrokenStoresTest`, `SourceRecordsTest`, `ProjectQuestionTest`, `SourceStoriesTest`; `docs/adapters.md`. All owned. `AdapterJar` needed no change (its store throws at a reading).
- Red first, memory store giving nothing: `:kiblet-store-tests:test --tests '*SourceRecords*'`, "36 tests completed, 7 failed" (all seven new shared tests; e.g. "a sibling does not see the no").
- Red first, SQLite giving nothing: `:kiblet-store-sqlite:test --tests '*SourceRecords*' --tests '*ProjectQuestionTest'`, "60 tests completed, 11 failed" (the 7 shared, 3 in `SourceRecordsTest`, 1 in `ProjectQuestionTest`). One more test there, for failing statements, was added after green.
- Broken stores: 20 new. `BrokenStoresTest` only grows: `mixesTwoSources` also fails `sourcesOfOneProjectSettingAreSiblings`.
- Planted in SQLite, then restored: "for all" read by every reader in `past` (contract red); `past` starting at the entries of all projects (plan and step tests red); an empty project meaning every project in the noes of `leftOutRecords` (first only the step test was red; the shared test now gives each source, without a no, the numbers of the others, and is red too).
- Gate: `./gradlew verify` green, 3993 tests, 0 failures, 1 skipped, 3:59.
- Interpretations: `past` calls its consumer outside the database error handling (`Transaction.forEach`), so what it throws arrives unchanged. Whether the consumer may add entries while it runs is promised by nobody. The "entries as `main` wrote them" test writes them with the unchanged write path.

Rework after review (not committed).

- `aReadingSeesNothingOfAnotherProjectSetting` now compares the whole map of `leftOutRecords`, values too. New broken store `takesTheValueFromASourceForAll`.
- Plant `s.project IN (?1, '')` in the outer WHERE of `LEFT_OUT`: "61 tests completed, 1 failed", "the value is from another project setting". Restored.
- `each` calls nothing of the store: the comments in the example's `SourceSide.past` and `MemoryRecords.past` no longer say otherwise, and both copies are gone (`MemoryRecords.past` gives a stream). This replaces the earlier note that nobody promises it.
- Gates: tests of kiblet-store-tests, kiblet-store-sqlite and the example green; `./gradlew verify` green, 3994 tests, 0 failures, 1 skipped, 2:46.
