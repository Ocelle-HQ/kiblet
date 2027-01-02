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

`MapView.hanging` with `Hanging` and `JoinedBy` as the contract says. SQLite: the version that a link names gives its rule by the table of proposals; only links that name a part. The store in memory, the example, `AdapterJar` and the tests that implement a view. By hand, `-Xmx256m`, full size, every form and the chain and circle (made first, see T003), each call, also the first: more than 700 ms is a hand-back. Put the figures in the log.

### T003: Shared tests

`PlainCount.hanging` without `Tally`. `MapHistories` gets links that replace a part, whole replacements that wait, and a rule replaced in part that ends and gets a new version, and compares `hanging` with and without clashes. Stories in `MapContract`: each sentence of the contract marked Shared; a part replaced in a version whose rule has a newer one; a whole replacement connects nothing. Broken stores: a step too many, a clash followed although it was not wanted, a whole replacement that connects, the direction turned round. `MadeUp` gets a chain and a circle.

### T004: The desk and the address

`OwnerDesk.mapHanging` as its neighbours; an unknown record gives nothing, one on which nothing hangs an empty list. `GET /owner/map/items/{item}/hanging`. `AllowedTest` gets the method, which only reads. Tests: 404, empty, parts, `clashes=false` and a wrong value, who may ask, all fields against the file. `OpenApiMatchesServerTest` counts ten addresses of the overview.

### T005: The file and the guides

`openapi/owner.yaml`, `docs/approving-app.md` (also how an app explains an entry, and why it asks without clashes instead of leaving entries out), `docs/adapters.md` for the new question and what an older adapter adds.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-02, java-jenny: stopped at H-1, the time of `hanging` in SQLite

T001 and T003 are made, and T002 but for the build of the example, which was not run. T004, T005 and `verify` are not begun.

**Measured** by hand: `-Xmx256m`, 2,500 rules, 50,000 records, parts of 101, a new process for each row, 12 calls, in ms. "Not cached": the file was dropped from the file cache of the system before the process began.

| Form | First, with clashes / without | First, not cached, with / without | Later calls |
|---|---|---|---|
| MILD | 357 / 422 | 931 / 736 | 155 to 295 |
| ONE_GROUP | 362 / 388 | 794 / 870 | 159 to 287 |
| MANY_KINDS | 472 / 510 | 1,570 / 1,835 | 276 to 548 |
| MANY_CLASHES | 527 / 526 | 1,201 / 1,206 | 223 to 645 |
| LONG | 385 / 372 | 781 / 825 | 155 to 319 |
| SHORT | 555 / 750; five more runs 550 to 633 / 511 to 616 | 1,426 / 1,537 | 312 to 536 |
| ONE_RECORD | 361 / 338 | 800 / 836 | 154 to 288 |
| DIFFERENT_KINDS | 461 / 557 | 1,444 / 1,637 | 280 to 475 |
| CHAIN | 366 / 306 | 785 / 711 | 166 to 274 |
| CIRCLE | 332 / 335 | 718 / 738 | 138 to 276 |

With the whole list in place of a part, the first call took 294 to 745 (SHORT 745). The question `rulesOf`, which was there before, needs the same pass: first 281 to 421 cached and 711 to 1,135 not cached on six forms, and 513 to 677 cached on SHORT.

**Red, then green.** With `Tally.hanging` empty: 6 new tests of `TallyTest`, 8 new stories on SQLite, both random histories on SQLite and `MadeUpTest.theChainAndTheCircleHangOnTheFirstRecord` failed on the missing rules. The four new tests of `BrokenStoresTest` failed first because no failure was named yet. Now green: core 2,225, shared tests 175 (selected), SQLite 49 (selected). `SqliteMapTest.theRuleOfWhichAPartIsReplacedIsFoundByItsVersion` was written after the query; its red run is in the next entry.

**Changed in old tests.** No assertion is removed. In `MapHistories` a yes now replaces as a whole what the version names, where it was a random rule before; that this happens is now asserted. `MapView.Connection` hides `java.sql.Connection` in a class that implements `MapView`, so `SqliteMap` names that one in full.

### 2027-01-02, java-jenny: finished after ruling 1

T001 to T005 are made. `./gradlew verify` in the lane: `verify exit 0 after 293 s` (main checkout before: 345 s). Tests: core 2,227 (1 skipped), shared 321, SQLite 503, server 1,465, Git source 129, source tests 21, checks 157, example 152; no failures.

**Measured as ruling 1 says**: one call, then 20 more, `-Xmx256m`, 2,500 rules, 50,000 records, parts of 101, file cached, in ms.

| Form | First, with clashes / without | Slowest of the 20, with / without |
|---|---|---|
| MILD | 355 / 353 | 217 / 266 |
| ONE_GROUP | 325 / 346 | 219 / 221 |
| MANY_KINDS | 511 / 472 | 451 / 328 |
| MANY_CLASHES | 416 / 404 | 338 / 322 |
| LONG | 352 / 323 | 194 / 262 |
| SHORT | 528 / 571 | 466 / 434 |
| ONE_RECORD | 295 / 399 | 216 / 205 |
| DIFFERENT_KINDS | 471 / 587 | 549 / 368 |
| CHAIN | 308 / 330 | 206 / 200 |
| CIRCLE | 339 / 288 | 198 / 195 |

**Red, then green.** `./gradlew :<module>:test --tests <class>`; all are green in `verify`.

| Test | Red, and why |
|---|---|
| `SqliteMapTest.theRuleOfWhichAPartIsReplacedIsFoundByItsVersion` | the query kept from its index (`+p.version`): `was: <[..., SCAN p USING INDEX proposal_by_reach]>` |
| `OverviewTest.whatHangsOnAnItemComesWithItsRulesAndInParts`, `whatThereIsNotIsEmpty` | `mapHanging` always empty |
| `HangingAddressTest`, all but the next row | without the address: `[unknown-item] ... 404`. The very first red run was for a wrong reason (a null pointer in the test's own set-up), so it was repeated |
| `HangingAddressTest.aPartEndsWhenItsTextsAreTooLong` | size of an entry taken as 0: `expected: <49> but was: <51>` |
| the same class, `theListComesInParts...`, a second time | the mark without the value of `clashes`: `expected: <400 bad-request> but was: <200 ...>` |
| `MapNumbersTest.whatHangsOnARecordIsAsAPlainCount`, `aListReadInPartsOfOne...`; three tests of `MapAddressesTest`; `MapGuideTest` | without the address: 404 |

`AllowedTest` got the new method in its list; it was not seen red without that line.

**Changed assertion.** `OpenApiMatchesServerTest`: 9 addresses of the overview are now 10. The old one caught an address that the test does not find in the file, so that its example is never compared. With the path missing from the file: `expected: <10> but was: <9>`; with it, green. Nothing else is changed or removed.

**Interpretations.**
- `MapView.Connection` of the contract is named `MapView.JoinedBy`, as the old name hid `java.sql.Connection` in every adapter for SQL. The values, and `by` in the API, stay. `contracts/graph.md` still has the old name.
- An entry of the answer is flat: the fields of `ShortRule`, then `steps`, `from`, `by`.
- `MapHistories`: a yes replaces as a whole what its version names, where it was a random rule before. Without this a whole replacement would not be what the links say.
- `OwnerDesk.mapRulesFrom` and `mapHanging` share one private method for "no such item", so `mapRulesFrom` changed in form, not in its answers.

**Files outside the owned list**: `OwnerDesk`, `OverviewRule`, `AllowedTest`, `OverviewTest` (the desk), `OpenApiMatchesServerTest` (the count), `BrokenStores`, `BrokenStoresTest` (T003), `docs/adapters.md` (T005). Each is asked for by a subtask.
