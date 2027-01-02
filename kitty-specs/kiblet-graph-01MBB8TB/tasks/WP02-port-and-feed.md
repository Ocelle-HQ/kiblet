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
