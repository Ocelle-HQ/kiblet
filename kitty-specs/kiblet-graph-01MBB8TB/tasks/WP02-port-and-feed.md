---
work_package_id: WP02
title: "The port and the feed"
dependencies:
- WP01
requirement_refs:
- FR-001
- FR-002
- FR-004
- FR-005
- FR-008
- FR-016
- NFR-003
- C-001
- C-002
planning_base_branch: feat/kiblet-graph
merge_target_branch: feat/kiblet-graph
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-graph. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-graph unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
- T010
- T011
history:
- at: '2027-01-02T14:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Graph.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/GraphAdapter.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Beside.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/FeedPosition.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Part.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/ItemLine.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/RuleLine.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/VersionLine.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/BesideTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/FeedContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/GraphContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/GraphHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreWithGraph.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryGraph.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryFeedTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryGraphTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryGraphHistoriesTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenGraphs.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenGraphsTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteFeed.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteFeedTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteGraphTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteGraphHistoriesTest.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryFeedTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Graph.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/GraphAdapter.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Beside.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/FeedPosition.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/Part.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/ItemLine.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/RuleLine.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/graph/VersionLine.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/BesideTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/FeedContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/GraphContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/GraphHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreWithGraph.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryGraph.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryFeedTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryGraphTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryGraphHistoriesTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenGraphs.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenGraphsTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteFeed.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteFeedTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteGraphTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteGraphHistoriesTest.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryFeedTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OverviewTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/CoreArchitectureTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-tests/build.gradle
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java
- examples/memory-store/README.md
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- docs/adapters.md
role: implementer
tags: []
tracker_refs: []
---

# WP02: The port and the feed

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The core has a port for a graph, every store gives what was stored after a position, and shared tests hold any graph equal to the store. The desk can be given a graph, and takes its answer only if it is from the newest position.

## Branch Strategy

Planning and merge branch: `feat/kiblet-graph`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. CI also fails on any new finding of the static analysis: no long methods, no deep nesting, no doubled code.
- Nothing of the graph runs inside `store.ask` or `store.change`.
- A test that proves a criterion of the issue says so in a comment, such as `issue 33, criterion 2`; the criteria are SC-001 to SC-011. Only made-up names in test data.
- An existing assertion changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text. No path of this computer, no address of a person, no name of another product.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Specification: BD-1, BD-2, BD-6, FR-001 to FR-008, FR-016, NFR-003. Plan: PD-1, PD-2, PD-5, PD-14. Contract: *The storage port*, *The graph*. All of the data model but *State*. Research R-5.

## Subtasks

### T006: The values and the port

`core.graph` as the contract says, each with its rules in its comment. No class names a database, a file type or Cypher. `CoreArchitectureTest` keeps its rule.

### T007: SQLite

`since`: the changed rules by one pass over the table of effects, never cut inside one act; at most 2,000 entries of records looked at; `shownFrom` and `isRead` as in the overview; which links count by `Tally`. No text is read. By hand, `-Xmx256m`, full size, all forms, each part of 200 while filling and one while following: more than 100 ms is a hand-back. Put the figures in the log.

### T008: The other stores

The store in memory, the example, `AdapterJar` and the tests that implement a view.

### T009: Shared tests

`FeedContract` with each case of PD-14. `StoreWithGraph` is a store whose overview is answered by a graph that follows it; `GraphContract` and `GraphHistories` run the tests of issue 32 and of WP01 against it, also on SQLite with `MemoryGraph` (`SqliteGraphTest`, `SqliteGraphHistoriesTest`), since a change that `SqliteFeed` misses shows only there. `MapHistories` also asks one fixed list of sources at each comparison; `StoreWithGraph` keeps the graph of that list from the first change to the last, and makes a new one for each other list. It reads the feed after each change, not only when it is asked. The fixed list is all of `SOURCES`. `MemoryGraph` keeps parts in maps and counts with `Tally`; it proves the tests and serves the server's tests later. `BrokenGraphs`, each found by fixed data: one link of each kind left out, one step, one replaced version, an item that loses its links when it comes again, a link to a later rule that is dropped. Both sides run in `verify`, with few histories.

### T010: The desk

`Beside`, given to `Kiblet` by one more constructor; the old one stays and means none. `OwnerDesk` splits each question of the overview as PD-5 says. Every test of `OverviewTurnsTest` stays as it is; new ones: each question of the overview, also `mapHanging`, takes its turn; while an overview of the store holds the lock, a question that the graph answers ends; one whose answer is too old waits for its turn outside the store. Tests with a planted `Beside`: an answer from the newest position is used; one from an older or a newer one is not; nothing; it is never asked inside the store; a change between the question and the look; no other desk asks it.

### T011: The guide

`docs/adapters.md`: the feed with its rules and what an older adapter adds; a part about a graph adapter with the port, the shared tests and that it cannot be loaded from outside yet; the lists of test classes and of files of the example.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-02, java-jenny: finished

T006 to T011 are made. `./gradlew verify` in the lane: `verify exit 0 after 309 s` (WP01: 293 s; main checkout before WP01: 345 s). Tests: core 2,272 (1 skipped), shared 397, SQLite 567, server 1,465, Git source 129, source tests 21, checks 157, example 166; no failures. No new table, column or layout change.

**Measured as ruling 1 says**: SQLite, `-Xmx256m`, 2,500 rules, 50,000 records, parts of 200, in ms. One call, then 20 more, for each of the first 15 parts and every tenth after them; the table has the slowest part. "First" is the first part of a new process. "Following" is a part after one act and one entry, first call and slowest of 20.

| Form | First | Slowest of the 20 (middle) | Following | All parts, each once |
|---|---|---|---|---|
| MILD | 140 | 57 (40) | 5.0 / 5.7 | 4,960 |
| ONE_GROUP | 186 | 67 (48) | 4.5 / 4.6 | 5,691 |
| MANY_KINDS | 158 | 68 (55) | 3.9 / 3.9 | 5,150 |
| MANY_CLASHES | 154 | 59 (53) | 3.8 / 4.1 | 5,154 |
| LONG | 134 | 48 (40) | 5.1 / 4.9 | 5,353 |
| SHORT | 158 | 82 (80) | 7.0 / 7.3 | 5,906 |
| ONE_RECORD | 130 | 46 (41) | 4.9 / 6.5 | 4,470 |
| DIFFERENT_KINDS | 150 | 64 (56) | 4.9 / 5.6 | 4,867 |
| CHAIN | 131 | 63 (49) | 3.8 / 5.2 | 4,998 |
| CIRCLE | 157 | 67 (44) | 4.9 / 4.9 | 5,490 |

Filling takes 312 parts (SHORT 325). **The first part of a new process is above 100 ms on every form**, in earlier runs up to 262. When each part was asked once, the slowest after the first took 74 to 100.4 in this run, and up to 141 in an earlier run of nearly the same code.

The first version was too slow: up to 159 (MANY_KINDS), and SHORT 137 after the first two of these three changes. So the effects are grouped by version before the rule is looked up; records wait until all changed rules are given; a part takes no further rule once it has 2,000 versions. The contract allows a part with fewer.

**Red, then green.** `./gradlew :<module>:test --tests <class>`; all are green in `verify`. "Empty feed" is `since` that returns an empty, newest part.

| Test | Red, and why |
|---|---|
| `MemoryFeedTest`, `SqliteFeedTest`, the example's `MemoryFeedTest` | empty feed: 8 of 11 stories, such as `manyEntriesOfOneRecordHideNoOther`: `expected: <[1, 2]> but was: <[]>` |
| the other three stories of `FeedContract` | `whatHappensBetweenTwoPartsIsNotMissed` and `noTextIsInAPart` by the broken feeds below; `anEmptyStoreHasOnePartWithoutAnything` with an empty history counted as 1 |
| `SqliteFeedTest.aPartLooksAtALimitedNumberOfEntries`, `aPartReadsNoText...` | empty feed, no queries |
| `SqliteFeedTest.aPartThatCannotHaveAllRules...` | `expected: <[1, 0]> but was: <[1, 1]>` (its first form, with one rule) |
| `SqliteFeedTest.aPartEndsEarlyIfItsRulesHaveManyVersions` | both rules came in one part |
| `MemoryGraphTest`, `SqliteGraphTest`, `MemoryGraphHistoriesTest` (shared and example), `SqliteGraphHistoriesTest` | empty feed: `expected: <Position[upTo=19...]> but was: <Position[upTo=0...]>` |
| the three new stories of `GraphContract` | by the broken graphs below; the position also with `isNewest` always true |
| `BrokenGraphsTest` (8), the 8 new tests of `BrokenStoresTest` | no failure named yet. `losesTheLinksOfAnItemThatComesAgain` was found by no story at first: the story put the rule again in the same part. It now puts the item alone |
| `BesideTest`, also all of `OverviewTest` with a graph | desk without `Beside`: `expected: <[]> but was: <[OverviewRule...` |
| `BesideTest`: an answer from a newer position | compared with `<=`: `but was: <[]>` |
| `BesideTest`: never inside the store | asked inside: `a call to the store from inside a call to the store` |
| `BesideTest.nothingButTheOverviewAsksIt` | `projects()` asks it: `expected: <0> but was: <1>` |
| `OverviewTurnsTest.eachQuestionOfTheOverviewTakesItsTurn` | `mapHanging` also asks the store without the lock: only its case fails, `expected: <1> but was: <2>` |
| `OverviewTurnsTest.whatTheGraphAnswersDoesNotWait...`, `anAnswerThatIsTooOld...` | desk without `Beside`: `it still waits`; `it has looked ==> expected: <2> but was: <1>` |

Not seen red: `BesideTest.withoutAnAnswerTheStoreIsAsked` and the case of an older position, which pass without a `Beside` too.

**Changed in old tests.** No expected value changed. `OverviewTest` asks `desk()` in place of `source.owner`, so that it runs again with a graph; with an unknown item taken for an empty list, `whatThereIsNotIsEmpty` fails in both. `OverviewTurnsTest` makes its `Kiblet` with a `Beside` that has nothing unless a test wants it; its three old tests are as they were. In `BrokenStoresTest` the helper is split, and a wrong reason now reads "did not fail for this reason". It caught a real slip: a filter in `MemoryMap` changed what `losesARecordUnderItsNewName` shows, so the filter went to `MemoryGraph`. `MapHistories` also asks all of `SOURCES`.

**Files beside the list.** New: `core/graph/package-info.java`, `MemoryFeed` (shared tests), `FeedSide` and `MemoryGraphHistoriesTest` (example). `ApprovalTest` only to compile. `OverviewTurnsTest` as T010 says.

**Interpretations.**

- `Tally.withCountingLinks` is public in place of the private rule for links; `Tally` uses it itself. The store in memory and the example make their overview from the same lines as their feed.
- "One step" left out: only what comes from the item itself is found. "One replaced version": its items are lost when the rule comes again; a second broken graph keeps the version itself.
- `BrokenGraphsTest` names one or two stories for each mistake, not all that fail: most fail many.
- The guide lists eight classes for a store, not seven: `GraphHistories` too, because only it shows a change that a feed misses.
- `Beside.NONE` is the "none" of the old constructor.
- An unknown rule still costs the store no count: the desk asks the map only after it has found the rule.

### 2027-01-02, java-jenny: after the review

No production code changed but the comment of `FeedPosition`. `./gradlew verify` in the lane: `verify exit 0 after 188 s`, with 42 of 70 tasks up to date, so the time does not compare with the 309 s above. Tests: shared 399, SQLite 569, example 168 (two more each), the others as before; no failures.

| Test | Red, and why | Green |
|---|---|---|
| `FeedContract.rulesComeInTheOrderOfTheirLastChanges` | `SqliteFeed.CHANGED` with `ORDER BY min(e.last)`, `min(p.seq)` and `p.rule \|\| ''`, each alone: of 66 tests only this one fails | SQLite, in memory, example |
| `FeedContract.anItemComesAfterAnyNumberOfItsEntries` (2,500 entries of one record) | SQLite with each empty part as `isNewest`: of 66 tests only this one fails, `expected: <[1]> but was: <[]>` | SQLite, in memory, example |
| `GraphContract.aRuleCanComeBeforeTheRulesAndTheItemsThatItNames`, now also `rulesOf` and `hanging` before the item has come | a graph in memory that answers only `rulesOf`, then only `hanging`, for such an item: `expected: <[]> but was: <[RuleCounts...` and `but was: <[2 COMES_FROM]>` | `SqliteGraphTest`, `MemoryGraphTest` |

The story of the entries is in `FeedContract`, as every store can say it. It asks for the item only, not for an empty part, which only a store with a limit gives.

`BrokenStoresTest`: the new story of the order also finds two feeds that were broken before, `missesWhatIsBeyondTheCut` and `givesEverythingEachTime`. Both lists name it now; nothing else in them changed.

`docs/adapters.md` has the measured times and the limit of 100 ms. The guide and `FeedPosition` say the same: the store chooses what the two numbers mean, as long as none gets smaller from one part to the next. Outside the stores, code uses only their sum.
