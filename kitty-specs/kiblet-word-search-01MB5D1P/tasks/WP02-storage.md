---
work_package_id: WP02
title: Storage
dependencies:
- WP01
requirement_refs:
- FR-002
- FR-004
- FR-006
- FR-007
- FR-010
- FR-011
- FR-012
- FR-013
- NFR-003
- NFR-005
- C-001
- C-003
- C-004
planning_base_branch: feat/kiblet-word-search
merge_target_branch: feat/kiblet-word-search
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-word-search. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-word-search unless the human explicitly redirects the landing branch.
subtasks:
- T005
- T006
- T007
- T008
- T009
- T010
- T011
history:
- at: '2026-12-31T07:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-sqlite/
create_intent:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SearchIndex.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0005-search.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexCrashTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-4.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-4.txt
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SearchIndex.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0005-search.sql
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexCrashTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-4.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-4.txt
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Version.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Act.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/PortTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Parts.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Samples.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryStoreTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Proposals.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/UpgradeTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProposalsCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProjectQuestionTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteStoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteRandomHistoriesTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashChild.java
- examples/memory-store/src/main/java/com/example/memorystore/ProjectSide.java
- examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java
- examples/memory-store/src/main/java/com/example/memorystore/RuleBook.java
- examples/memory-store/src/main/java/com/example/memorystore/Memory.java
- examples/memory-store/README.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- docs/adapters.md
role: implementer
tags: []
tracker_refs: []
---

# WP02: Storage

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

Every store keeps search words, finds rules by words, and shows a project nothing that it may not see. SQLite gets layout 5; a database of `main` is upgraded whole or not at all. No door uses it yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-word-search`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the rule and its entry together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 28, criterion 4`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text. A list is never called "the same", only "may look alike".
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-3, PD-4, PD-6, PD-9, PD-10. Contract: [search.md](../contracts/search.md), sections *Port* and *SQLite*. Research R-2. `core.search` as WP01 left it.

## Subtasks

### T005: Port

`searchWords` in `Act.Proposed` and `Version`, with the short constructors kept; `ProjectView.alike` and `OwnerView.find` with the promises of the contract as comments, marked *Shared* and *Adapter* as their neighbours.

### T006: Shared tests, the store in memory, the example

The store in memory and the example answer from their complete rules with `core.search`. `Parts` checks both questions as PD-10 says, not for an exact list. `StoreContract` gets the stories of PD-10, each act one by one, and that the search words come back from every method that gives the owner a version and from the history. `BrokenStores`: each broken store that PD-10 names is found.

### T007: SQLite, layout 5

`0005-search.sql` and `SearchIndex` as the contract says: three rows, the names, the index `proposal_by_seq`, the `SAVEPOINT`. `readVersions` with the search words only for the owner. At each step of a random history `alike` and `find` give the same lists in the same order as the store in memory. After each random history the words in the index (`fts5vocab`) are those of an index made again. A question of a public project reads through no more rows (as PD-10 counts them) with 3,000 own proposals from before it became public than without; nor with 3,000 of other projects, for a public and a private project; nor, for a public one, with 3,000 for all projects that have a yes but no permission; nor, for a private one, with 3,000 in force for another project alone.

### T008: Guards

`HistoryGuardTest` names `search` and its four shadow tables, and nothing else; `version_search_word` is guarded as all others. A test plants a normal table under the exception and sees the guard fail (criterion 10).

### T009: The upgrade, crashes and a full disk

Java step in `Layout` for layout 5, one version at a time. Killed in the middle of the upgrade, of a proposal and of a yes: rule and entry both there or both not (criterion 8). A file that may not grow (`max_page_count`) in an act with 0, 1, 2 and more free pages, until it succeeds, leaves a store that still answers each time; without the `SAVEPOINT` this is red, and the log has that run; and in the upgrade a database of layout 4. `ProposalsCrashTest` upgrades to layout 4 only. Measure early: data A of the specification, made by the old program, upgrades within 60 seconds and 256 MB; more is a hand-back.

### T010: A database that `main` made

`layout-4.sqlite` and its text, made with the program of `main`, whose place the dispatch message names; the head of the text says so. Everything in it is made up. Two projects at least, one that became public after it proposed and one that is private again after a time in public; versions that wait, are rejected, outdated, withdrawn, replaced, and in force with and without a permission. `UpgradeTest`: everything is there, the owner finds each rule by a word of its text, and each project gets from `alike` what the store in memory gives for the same history; the older Kiblet refuses the result. A backup of the upgraded one is restored and searched (criterion 9).

### T011: The other implementations and the guide

`AdapterJar`, the tests of the core that implement a view, `docs/adapters.md`: the new methods, what an older adapter adds, that it must find what it held before, and that `core.search` does the work. Keep the steps with the files of the example true.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

- 2026-12-31, implementer, all subtasks done, not committed. One number is past its limit, see *Time of verify*.
  - **Files, owned.** Core: `Version`, `Act`, `ProjectView`, `OwnerView`, `PortTest`. Shared: `Parts`, `MemoryStore`, `StoreContract`, `Samples`, `BrokenStores`, `BrokenStoresTest`. SQLite: `SearchIndex`, `0005-search.sql`, `SqliteStore`, `Proposals`, `Layout`; `SearchIndexTest`, `SearchIndexCrashTest`, `layout-4.sqlite`, `layout-4.txt` (new), `HistoryGuardTest`, `LayoutTest`, `UpgradeTest`, `BackupTest`, `ProposalsCrashTest`, `ProjectQuestionTest`, `SqliteRandomHistoriesTest`. Example: `ProjectSide`, `OwnerSide`, `RuleBook`. `AdapterJar`, `docs/adapters.md`.
  - **Files, allowed out of the map.** `KibletTest`, `ApprovalTest`: the new method, so that they compile. `RandomHistories`: a hook `afterStep`. New: `SearchTwins` in the tests of SQLite, which compares both stores.
  - **Gate.** `./gradlew clean verify`: BUILD SUCCESSFUL in 3m 45s, 3,645 tests, 0 failures, 1 skipped.
  - **Time of verify.** 226 s. The commit before, in a copy, on the same machine just before: 193 s, with `--continue`, because three checks need a git folder or the network and failed. So about 33 s more, where 30 is the limit. Most of it: `BrokenStoresTest` (48 to 76 s in its own module), `SearchIndexTest` (11 s before two parts were taken out), the random histories of SQLite (52 to 59 s).
  - **Upgrade, `-Xmx256m`, copies of the data of `main`.** a: 16.3 s, 598,056,960 to 620,249,088 bytes, 255 MiB for the whole process. b: 6.6 s, 58,781,696 to 80,039,936, 257 MiB. c: 1.8 s, 16,433,152 to 21,946,368, 250 MiB. The program of `main` refuses the upgraded c and leaves its bytes as they are.
  - **Red first.** Store in memory with empty answers: 10 of the 11 new stories fail; `whatOnlyASourceOrALinkSaysFindsNothing` is shown red by `findsByTheSource`. Each of the 12 broken stores of PD-10 is noticed. The search that they change has no failure when nothing is wrong with it.
  - **Planted in a copy of the lane, each seen red, then restored:**
    - no `SAVEPOINT`: `aFullDiskInAnActStoresNothingAndTheStoreStillAnswers`, `with 5 free pages: ... it is not known whether the change was stored`;
    - a public project asks `a_P_w` with a bound on the number: `aPublicProjectReadsNothingFromBeforeItBecamePublic`, `expected: <4> but was: <6004>`; the shared tests stay green, so only the count of rows finds it;
    - the row of the permission stays after the end: `SearchIndexTest`, `StoreContract`, both random histories;
    - filling forgets who was public, or gives no row for a permission: `UpgradeTest`, random histories;
    - the rule that is left out counts; no entry for a yes; the owner loses the search words of what waits: `StoreContract`;
    - a project's question reads search words: `noQuestionOfAProjectReadsSearchWords`;
    - `alike` reads all versions: `theRulesOfOthersAreNotReadForWhatMayLookAlike`, `3221 and then 4487`.
  - **Regression coverage, changed assertions.**
    - `UpgradeTest`, last layout `4` to `5`. Guarantee: every older database ends at the newest layout. Planted: the upgrade stops one short. All its tests red.
    - `HistoryGuardTest`, leaves out the five tables of the index. Guarantee: no other table goes unguarded. Planted: a trigger of `version_search_word` that refuses nothing. Red. `aNormalTableUnderANameOfTheIndexIsNoticed` plants a normal table under each name (criterion 10).
    - `ProposalsCrashTest`, upgrades to layout 4 only. Guarantee: a kill leaves the old layout or the whole new one. Planted: a commit before the filling. Red there and in `SearchIndexCrashTest`.
    - `BrokenStoresTest`, new stories in ten old lists. Guarantee: each broken store is noticed by exactly these tests. Nothing was taken out. No separate regression: each list is itself a run against a broken store.
  - **Interpretations.**
    - `ACTS` stays as it was, because older layouts are filled from it. `ACTS_OF_TODAY` has one proposal more, with search words.
    - The steps of `alike` that SQLite counts have those of FTS5 in them. They depend on how many parts the index has, which every change of anyone moves: 4202 and 3485 steps before and after 47 other projects. With an index of one part they were 3155 and 3152. The test makes it one part and allows 20 steps. What is read is counted in rows, as PD-10 says.
    - `SearchTwins` compares by the newest text at each step, and by all texts at every fifth entry and at the end.
    - No step of a random history has search words, because the core takes none before WP03. `SearchTwins` adds them.
    - The full disk in the upgrade was not seen red without the `SAVEPOINT`: a failure at the commit leaves the old layout too.
