---
work_package_id: WP01
title: Values and storage port
dependencies: []
requirement_refs:
- FR-005
- FR-006
- FR-014
- FR-016
- FR-022
- FR-024
- NFR-006
- C-001
- C-003
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-source-01MAZQEN
base_commit: ffc222b79fb809cceea7fca74e4e603485f8da76
created_at: '2026-12-29T08:49:50.104785+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceFolder.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FolderAt.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FileAt.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceFailed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Failure.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceKey.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/EntryId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/QuestionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/SourceChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Noticed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/SourceState.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/KnownRecord.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/KnownSource.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Mark.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ReportKind.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/SourceValuesTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/SourceRecordsContract.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceFolder.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FolderAt.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FileAt.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceFailed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Failure.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/SourceKey.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/EntryId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/QuestionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/SourceChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Noticed.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/SourceState.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/KnownRecord.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/KnownSource.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Mark.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ReportKind.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/SourceValuesTest.java
- build.gradle
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Store.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectChanges.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerChanges.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/PortTest.java
- kiblet-store-tests/**
role: implementer
tags: []
tracker_refs: []
---

# WP01: Values and storage port

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

The words of this mission and the additions to the storage port exist, with a store in memory and shared tests that notice four kinds of broken stores. Nothing reads a record yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-1, PD-2, PD-5, PD-9 (store). Contracts: [store-port.md](../contracts/store-port.md) word for word, [source-port.md](../contracts/source-port.md). What each value holds: [data-model.md](../data-model.md). The table "What the core mission landed" in plan.md names each class that must change with it.

### T001: Property and types of the source port

The root `build.gradle` passes the Gradle property `records` to the tests as `seed` is passed. The types of source-port.md in `core.source`: `TextFile` and `UnreadableFile` are nested in `FileAt`, `Why` too. `SourceFailed` holds its `Failure` and a text; it takes a cause. `FolderAt` copies its list. `SourceKey`, `EntryId` and `QuestionId` as in the contract. All refuse `null` as the core's values do. The Javadoc of `SourceFolder` holds sentences 1 to 9 with "Shared" and "Adapter", as `Store` does.

### T002: Refusals

`Reason` gets `UnknownReport(EntryId report)`, `UnknownSource(SourceKey source)`, `UnknownQuestion(QuestionId question)` and `QuestionAnswered(Answer answer)`. Add them to the lists in `ValuesTest`. `RandomHistories` leaves out exactly these four, named one by one in one set with the reason: no rule history can reach them. A fifth new one must still make it fail.

### T003: The storage port

As in store-port.md. The sentences 12 to 16 go into the Javadoc of the types they are about, marked "Shared" or "Adapter" as there. The two test classes that implement `Store` get the third asker. In `SqliteStore` the new methods throw `UnsupportedOperationException("WP05")`: the only edit there. A failure of `verify` because these lines are not covered is not expected; if it happens, say so.

### T004: `MemoryStore`

`Place` also holds the records. A change that throws stores nothing of both kinds. Lists come in reverse order, as for rules, so that a caller that forgets to sort fails.

### T005: `SourceRecordsContract`

An abstract class beside `StoreContract`, used in the same way, with the same time limit. It tests each shared sentence of 12 to 16, and for the new asker and the new methods the sentences 1 to 5, 8 and 9 of the core's contract: whole or not at all, seen after opening again, one after the other, one moment. A time comes back to the millisecond. Text comes back exactly: line breaks, quotes, characters outside the first plane, 256 KiB. What `standings` and `messages` say in these tests is not the core's form. One test holds that a change of a project and of the owner can store a rule entry and a mark together, and neither if it throws.

### T006: Broken stores

`mixesTwoSources`, `forgetsAMark`, `keepsAnAnswerWithoutTheAnswer`, `showsAnotherProjectsReport`, each red for its named test and message, in the way `BrokenStoresTest` does it. `kiblet-store-tests/build.gradle` leaves out the new helper class as it does the present one.

## Definition of Done

- [ ] `SourceRecordsContract` passes on `MemoryStore` and fails for each broken store with the expected words.
- [ ] `SqliteStore` still passes `StoreContract`.
- [ ] Red shown: `RandomHistories` with a fifth, made-up `Reason`.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Compare every signature and every sentence with store-port.md. Look for a shared test that a correct SQL store could not pass, and for one that asks for an order nobody promised. Check that `SourceChanges` gives no way to a rule, an answer or a mark.

## Activity Log

### WP01 implementation (T001 to T006)

**Changed, owned** (`core` = kiblet-core sources, package dev.ocelle.kiblet.core)
- New in `core.source`: SourceFolder, FolderAt, FileAt (with TextFile, UnreadableFile, Why), Failure, SourceFailed, SourceKey, EntryId, QuestionId.
- New in `core.store`: SourceChanges, Noticed, SourceState, KnownSource, KnownRecord, VisibleReport, Mark, ReportKind.
- Changed: Reason, Store, ProjectView, ProjectChanges, OwnerView, OwnerChanges, root build.gradle (`records`), kiblet-store-tests/build.gradle.
- kiblet-store-tests: MemoryStore, new MemoryRecords, new SourceRecordsContract, RandomHistories, StoreContract (helpers now package-visible for reuse; class Javadoc).
- Tests: new SourceValuesTest and MemorySourceRecordsTest; ValuesTest, PortTest, OneCallTest, BrokenStores, BrokenStoresTest, MemoryStoreTest.

**Outside owned**: SqliteStore, only the new methods, each throwing `UnsupportedOperationException("WP05")` (shared-file protocol).

**Gates**: `./gradlew --offline verify --rerun-tasks` green, 73 s. Tests / failed: checks 140/0, core 279/0, server 17/0, store-sqlite 155/0 (StoreContract 16), store-tests 53/0 (SourceRecordsContract on MemoryStore 20). Line / branch coverage in percent: checks 98.9/99.1, core 97.2/100, server 97.5/95.0, sqlite 97.2/99.5, store-tests 99.2/98.7.

**Red first** (mistakes planted in a copy outside the repository, or the broken stores)

| Planted | Red |
|---|---|
| fifth, made-up `Reason` | RandomHistories fixed seed: never happened `[refused MadeUp]` |
| store mixes two sources | "a reader does not see exactly its own source" |
| store forgets a project's mark | 4 tests, e.g. "a second mark of an asker must change nothing" |
| answer not kept | "an answer must store its entry and the answer" |
| another project's report shown | 3 tests, "reports() of project banana differs" |
| half a change kept | "a reading that threw has stored something" and 2 more |
| first state wins; newest is first | "the state differs ..."; "newest and reported must be the last ones added" |
| second mark kept; marks of all entries | "a second mark ..."; "reports() of project apple differs" |
| only the last answer; owner mark ignored | "an answer must stay"; "reports() of project banana differs" |
| answer adds to history | "history() has changed" |
| no lock; two moments | "ran its function before the first was stored"; "read from two moments" |
| nested and closed calls allowed | both IllegalStateException tests |
| null check or copy removed (SourceKey, FolderAt, KnownRecord, Mark) | SourceValuesTest, PortTest |
| `records` not passed by the build | a probe test reading the property fails; passes with the change |

**Changed assertions**

| Assertion | Protected | Regression reproduced, red on it, restored green |
|---|---|---|
| `ValuesTest.theReasonsAreThoseOfTheContract`, four more names | a refusal that tells more than agreed | one more part in `AlreadyAllowed` and in `QuestionAnswered` |
| `RandomHistories` "never happened", leaves out four names | a refusal or act that the random runs never reach | `OwnRule` not counted; a fifth new reason |

BrokenStores: its old wrappers only pass the new methods on. MemoryStoreTest and BrokenStoresTest only gained cases.

**Interpretations**
- `SourceFailed(Failure, String, Throwable)`: the cause may be null, as in `StoreFailed`.
- "Keeps an entry of answer without the answer" is built on the reading side: the entry is stored, `known()` and `sources()` show no answers. The owner's changes have no way to add an entry without an answer.
- No contradiction between the documents and the code was found.

### After review 1

- B-1: new `anAnswerIsOnlyAtItsOwnRecordAndSource`. B-2 and N-3: new `everyAskerHasAMarkOfItsOwn`. N-2: a folder with quotes and one that differs only in case, in the key test.
- N-1: `MemoryStore` throws `IllegalArgumentException` for an answer without a question and for a mark of an unknown entry; tested in `MemoryStoreTest`.
- `BrokenStoresTest`: three expected maps gained the new test that now fails too; nothing removed.
- Red, planted in a copy: the four answer mistakes, the dropped second-project mark, the mark dropped after the owner's, the owner's mark unseen in the same change, the folder compared without case, and both N-1 checks removed. Each red on the new or extended test.
- Gates: `./gradlew --offline verify --rerun-tasks` green, 69 s. Tests / failed: checks 140/0, core 279/0, server 17/0, store-sqlite 155/0, store-tests 56/0 (SourceRecordsContract 22). Store-tests coverage 99.2 line, 98.8 branch.
- **For WP05 (N-4):** every older entry is kept; that cannot be seen through the port and must be shown by WP05's own tests.
