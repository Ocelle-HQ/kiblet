---
work_package_id: WP01
title: What hangs on a record
dependencies: []
requirement_refs:
- FR-006
- FR-008
- FR-016
- NFR-001
- C-001
- C-003
- C-006
planning_base_branch: feat/kiblet-graph
merge_target_branch: feat/kiblet-graph
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-graph. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-graph unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-graph-01MBB8TB
base_commit: 457bdc9a7f16dd48682d1b9900404e9f1f3f856c
created_at: '2027-01-02T14:36:25.489187+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
history:
- at: '2027-01-02T14:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/
create_intent:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/HangingAddressTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/HangingAddressTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Tally.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/MapView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/TallyTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/PlainCount.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MadeUp.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryMap.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MadeUpTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteMap.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteMapTest.java
- examples/memory-store/src/main/java/com/example/memorystore/MapSide.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapBody.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapNumbersTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapGuideTest.java
- openapi/owner.yaml
- docs/approving-app.md
role: implementer
tags: []
tracker_refs: []
---

# WP01: What hangs on a record

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The owner can ask which current rules hang on a record, each with its steps, the rule that it hangs on and the kind of connection, with clashes or without them. There is no graph yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-graph`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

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

Specification: *Domain Language*, BD-5, User Story 2, FR-006, NFR-001. Plan: PD-3, PD-14, the table *Existing tests that change*. Contract: *The overview*, the address `/owner/map/items/{item}/hanging`.

## Subtasks

### T001: Counting in the core

`Tally` is also told which rule replaces a part of which, and answers `hanging`. Breadth first from the rules that come from the item. Steps, `from` and `by` are worked out over the whole walk before the list is cut. The rule for `from` is the newest of those one step nearer, by the first version; `REPLACES_PART` wins over `CLASH` between the same two. Tests against a plain walk on random input: circles, a chain of 2,500, a rule that names itself, the walk without clashes, parts of 1, 2 and 100.

### T002: The port and all stores

`MapView.hanging` with `Hanging` and `Connection` as the contract says. SQLite: the version that a link names gives its rule by the table of proposals; only links that name a part. The store in memory, the example, `AdapterJar` and the tests that implement a view. By hand, `-Xmx256m`, full size, every form and the chain and circle (made first, see T003), each call, also the first: more than 700 ms is a hand-back. Put the figures in the log.

### T003: Shared tests

`PlainCount.hanging` without `Tally`. `MapHistories` gets links that replace a part, whole replacements that wait, and a rule replaced in part that ends and gets a new version, and compares `hanging` with and without clashes. Stories in `MapContract`: each sentence of the contract marked Shared; a part replaced in a version whose rule has a newer one; a whole replacement connects nothing. Broken stores: a step too many, a clash followed although it was not wanted, a whole replacement that connects, the direction turned round. `MadeUp` gets a chain and a circle.

### T004: The desk and the address

`OwnerDesk.mapHanging` as its neighbours; an unknown record gives nothing, one on which nothing hangs an empty list. `GET /owner/map/items/{item}/hanging`. `AllowedTest` gets the method, which only reads. Tests: 404, empty, parts, `clashes=false` and a wrong value, who may ask, all fields against the file. `OpenApiMatchesServerTest` counts ten addresses of the overview.

### T005: The file and the guides

`openapi/owner.yaml`, `docs/approving-app.md` (also how an app explains an entry, and why it asks without clashes instead of leaving entries out), `docs/adapters.md` for the new question and what an older adapter adds.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log
