---
work_package_id: WP02
title: "The questions"
dependencies:
- WP01
requirement_refs:
- FR-004
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-011
- FR-012
- FR-013
- FR-014
- NFR-001
- NFR-003
- NFR-006
- C-005
planning_base_branch: feat/kiblet-origin
merge_target_branch: feat/kiblet-origin
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-origin. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-origin unless the human explicitly redirects the landing branch.
subtasks:
- T009
- T010
- T011
- T012
- T013
- T014
history:
- at: '2027-01-01T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Tally.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/MapView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/GroupKey.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Choice.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Numbers.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/TallyTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/ChoiceTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/PlainCount.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MadeUp.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryMap.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryMapTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryMapHistoriesTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteMap.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteMapTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteMapHistoriesTest.java
- examples/memory-store/src/main/java/com/example/memorystore/MapSide.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryMapTest.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryMapHistoriesTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Tally.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/MapView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/GroupKey.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Choice.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Numbers.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/TallyTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/ChoiceTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MapHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/PlainCount.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MadeUp.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryMap.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryMapTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryMapHistoriesTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteMap.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteMapTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteMapHistoriesTest.java
- examples/memory-store/src/main/java/com/example/memorystore/MapSide.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryMapTest.java
- examples/memory-store/src/test/java/com/example/memorystore/MemoryMapHistoriesTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/OwnerView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApprovalTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/CoreArchitectureTest.java
- examples/memory-store/README.md
role: implementer
tags: []
tracker_refs: []
---

# WP02: The questions

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

Every store answers the ten questions of the overview and the one for the newest entry of a record, and all count the same. No door uses them yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-origin`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. CI also fails on any new finding of the static analysis: no long methods, no deep nesting, no doubled code.
- Strict where the promise depends on it: projects apart, the rule and its link together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 32, criterion 2`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- A test among your `owned_files` may get new cases. An existing assertion changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions PD-5, PD-6, PD-8, PD-10. Contract: [map.md](../contracts/map.md), sections *Core*, *Port*, *Shared tests*. Specification: *Domain Language*, all of "How things are counted". Research R-1. What WP01 left.

## Subtasks

### T009: Counting in the core

`GroupKey`, `Choice`, `Numbers` and `Tally`. The input: the projects that exist; how many items the places hold that configured sources read, for each project that such a source is for and for all, also if it is 0; the versions of one rule together, the newest first, with state, reach, kinds and items, of every rule and not only of those of the choice; for each item that a current rule comes from, who holds it and whether a configured source reads its place; the clashes of current rules. From this `itemsHeld` is the number of the store and those linked items that no configured source reads, and `itemsWithoutRule` is the number of the store without those linked items that are among it. The output: the numbers of the choice, a part of the groups, a part of the pairs. The rule for a counting link and the rule for a clash stand once in `core.map`, and the stores use them for the lists too: no store writes a counting rule of its own. `Tally` is never given all items. It holds whole numbers, no texts but the names of kinds and projects, and of the pairs only those of the part. `after` seeks its key. Tests against a plain count on random input: no kind, one, many; one rule in two projects; a rule in both groups that clashes with a third one; outdated versions before a yes, a no, a waiting one and nothing; parts of 1, 2 and 100 from any key.

### T010: The port

`OwnerView.newest` and `OwnerView.map` with `MapView`: each method with what it gives, its order and what `after` means, as the contract says, and nothing about how.

### T011: Shared tests and made-up data

- `PlainCount`: answers all questions from the list of acts and entries, by the words of the specification, slowly and plainly. It uses nothing of `core.map` but the values.
- `MapHistories`: random histories with acts with links, readings, answers, new names of sources, two sources over one place, a source for a project that does not exist, and changes of `configured` alone. All questions after some steps and at the end; each list in parts of 1, 2 and 100 and as a whole.
- `MapContract`: the stories of User Story 3 and of the edge cases, one by one, so that a broken store is named by a story and not only by a random history.
- `MadeUp`: data of any size from a seed, in the forms A to H of the specification, handed out one after the other and never held as a whole, in batches that the caller stores in one change each: acts as the owner, entries as their source, the entry of a record before a link to it. Each entry has standings written by `StandingsText` and a text that the core can read. `PlainCount` and `MadeUp` are public, and `MadeUp` also gives its configured sources: tests of the server and of SQLite use them. The sums of "How things are counted" are checked on a small one of each.

### T012: SQLite

`SqliteMap`. One pass for one answer, clashes from the current versions, no text read but by `newest` and `now`. The stories and histories of T011. Early, with `MadeUp` at full size and `-Xmx256m`, each question on the sets C, D, G and H, for the connections also a part near the end: more than 700 ms is a hand-back. This is a run by hand, not a test. `SqliteMapTest` runs `MapContract`; `SqliteMapHistoriesTest`, a new file, runs `MapHistories`. The same for the store in memory.

### T013: The other implementations and the guide

The store in memory, the example (with `Tally`; two test classes more run `MapContract` and `MapHistories`, and `docs/adapters.md` shows them beside those of today), `AdapterJar` and the tests that implement a view. `docs/adapters.md`: the new methods, what an older adapter adds, that `core.map.Tally` does the counting for who wants it, and the list of files of the example.

### T014: Broken stores

Each that PD-10 names is found by a story: rejected links counted; links of replaced versions forgotten; the link of an outdated version kept after a no; a clash counted twice; a clash with an ended rule; a record lost under its new name; a pair dropped at the cut; a later part that begins one too late. Broken stores that change only the overview run only its stories, so that `verify` stays short.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-01, java-jenny: T009 to T014 are done

**Files.** All of `create_intent`, and of the other `owned_files` `OwnerView`, `KibletTest`, `ApprovalTest` (both only so that they compile). Owned and not needed: `CoreArchitectureTest`, the README of the example. By the shared-file protocol: `SqliteStore` (`prepare` is now package-private), `SourceRecords`, `MemoryStore`, `MemoryRecords`, the example's `OwnerSide`, `AdapterJar`, `BrokenStores`, `BrokenStoresTest`, `docs/adapters.md`. Out of the map: one new test, `MadeUpTest` in `kiblet-store-tests`, beside `MadeUp`: the core reads the made-up records and finds nothing new in them, and one seed gives the same data twice.

**Gate.** `./gradlew verify --rerun-tasks`: green in 4:18, 4,837 tests, 0 failures, 1 skipped, which was skipped before too. It ran three times in all, because I made the new tests shorter after the first two (7:00 on a busy machine, 4:42). The state before this package took 4:13 on the same machine, with `--continue`, as `RepositoryTest` needs a git folder that the copy had not. One run each, so the difference is not exact. 147 tests are new.

**Red first.** The core against a stub of `Tally`: 6 of 15 red, such as `theLinkOfAnOutdatedVersion...` expected [7] but was []. `ChoiceTest` was green with its code from the start; it was seen red only by planted faults. `MapContract` and `MapHistories` were written after the code of both stores. To see them red I ran them against a memory store whose overview is empty: 32 of 34 red. The other two: `groupsOfWhatTheChoiceNamesAlreadyAreRefused` was red in SQLite before its repair, `whatNeverExisted...` by a planted fault.

**Mistakes that the new tests found in this package, all repaired.**

- Memory: a project whose only record is not held had a group.
- SQLite: a refused choice came as `StoreFailed` instead of `IllegalArgumentException`.
- SQLite: the query for the versions looked up each row of `version`, where the texts are. It now reads `proposal`, which has none, and is faster.
- `MadeUp`: the standing of the whole record said "given", which the core does not say of a record with numbered decisions.

**Planted faults**, in a copy: 27, each found. `Choice` 3, `GroupKey` 1, `Tally` 10 (an outdated version, a rejected link, a clash with itself, a clash twice, a pair too few, a part that begins with the last entry again, a third rule that connects, items outside the settings, no refusal), SQLite 10 (place by name, folder, old versions, oldest state, first entry as newest, unknown `after`, position, order, texts, reach), memory 1, `MadeUp` 1, `PlainCount` 1. Most ran before I made the histories fewer; four ran again after it.

**Broken stores.** Each of the eight is found by a story, and only by the named ones: rejected links (2 stories), links of replaced versions, an outdated link after a no, a clash twice, a clash with an ended rule, a record under its new name, a pair at the cut, a later part one too late (2 stories).

**Changed assertions.** None.

**Times.** SQLite, `-Xmx256m`, 2,505 current rules, 50,000 records with three entries, by hand, parts of 101. In ms, the slowest of six calls. The data was made before the small repair of the standings, which the overview does not read.

| Question | A mild | B one group | C many kinds | D many clashes | E long | F short | G one record | H different kinds |
|---|---|---|---|---|---|---|---|---|
| groups by project | 178 | 157 | 233 | 239 | 163 | 297 | 189 | 317 |
| groups by kind | 174 | 156 | 281 | 243 | 173 | 291 | 213 | 456 |
| position | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| connections by project, first | 195 | 156 | 238 | 308 | 160 | 286 | 220 | 318 |
| connections by project, middle | 165 | - | 231 | 310 | 153 | 288 | 216 | 301 |
| connections by project, near end | 165 | - | 239 | 312 | 156 | 310 | 214 | 301 |
| connections by kind, first | 171 | 153 | 342 | 323 | 158 | 384 | 209 | 464 |
| connections by kind, middle | 170 | - | 351 | 351 | 161 | 352 | 175 | 446 |
| connections by kind, near end | 167 | - | 370 | 296 | 165 | 354 | 227 | 485 |
| rules | 158 | 148 | 263 | 210 | 178 | 357 | 163 | 315 |
| rule | 157 | 150 | 233 | 204 | 145 | 338 | 193 | 318 |
| itemsOf | 147 | 136 | 224 | 139 | 140 | 460 | 210 | 311 |
| clashesOf | 154 | 140 | 233 | 192 | 147 | 328 | 207 | 327 |
| itemsWithoutRule | 148 | 137 | 238 | 145 | 135 | 314 | 200 | 306 |
| item | 146 | 136 | 218 | 175 | 137 | 311 | 194 | 308 |
| rulesOf | 151 | 138 | 232 | 195 | 150 | 393 | 213 | 397 |

The worst is 485 ms. The memory held after the questions of a set was 3 MB, for H 16 MB.

**Interpretations.**

- `after` with an identifier that never existed gives an empty part. A group key has its place also if there is no such group.
- `rule` of a rule that ended gives zeros, as FR-009 asks for it.
- `upTo` is the number of entries in the history and about records together.
- `AgainstABrokenMapStore`: Gradle leaves it out, as its neighbours. The line for it in `kiblet-store-tests/build.gradle` came with the merge. Before, its stories ran once more against a store without a mistake.

**Open.** Nothing. That `map` and the other questions of one call are from one moment has a test since the first review.

### 2027-01-01, java-jenny: After the first review

**Changed.** Tests, one method of `Tally` and comments. No store changed.

- B1: `MapHistories.inParts` also says that no part is longer than asked. The stories about parts use it too. One broken store more: it gives more rules than were asked.
- B2: `whatNeverExisted...` asks `itemsOf`, `clashesOf` and `rulesOf` too, for a rule and a record that have entries. New: `whatLeftTheListsOfARuleAndOfAnItemKeepsItsPlaceInThem` and `groupsComeByNameAlsoWithAHyphen`; the kinds "a-c" and "ab" are also in the histories. `groupsOfWhatTheChoiceNames...` also asks for the connections after a key of the other sort.
- N1: `Tally.connections` keeps the places of each rule.
- N2: `everythingOneQuestionOfTheOwnerReadsIsFromOneMoment` in `StoreContract` also asks `map` for its position and groups.
- N3: `theTenthVersionIsNewerThanTheNinth`.
- N4: the sentence and the branch in `BrokenStoresTest` are gone, and the two outdated sentences above are corrected.
- N5: "a current version". N6: one sentence in the comment of `MapView`: in a change, ask for a new one after an addition.

**Found by going over the sentences.** No shared test held "never a time decides", nor that `newest` is the entry added last and not the one with the latest time: in all of them times, and the identifiers of rules, grew in the order of storing. New: `theLastOneStoredComesFirstWhateverItsTime`.

**Planted faults**, in a copy. All red, and green without them.

| Fault | SQLite | Memory | Test that is red |
|---|---|---|---|
| `most` ignored | all seven lists | `rules` | histories; for five of the seven also a story about parts |
| unknown `after` is the beginning | `itemsOf`, `clashesOf`, `rulesOf` | the same | `whatNeverExisted...` |
| nothing after what left the list | the same three | the same | `whatLeftTheLists...` |
| names without their hyphens | in the core | in the core | `groupsComeByName...`, histories |
| connections after a key of the other sort | in the core | in the core | `groupsOfWhatTheChoiceNames...` |
| version numbers as text | yes | yes | `theTenthVersion...` |
| `map` from a later moment | - | a broken store for this only | `everythingOneQuestionOfTheOwner...`; green without the new lines |

`whatNeverExisted...` has a fuller store than before. An unknown `after` of `rules` taken as the beginning was planted again: still red. No assertion was removed.

**Each sentence marked "Shared", and a test that fails without it.** Each was seen red with a planted fault, most of them in SQLite. "Histories" are both tests with histories.

| Sentence | Test |
|---|---|
| parts, `most` | histories, the stories about parts |
| what left a list keeps its place | `aPartGoesOn...`, `whatLeftTheLists...` |
| nothing after an unknown identifier | `whatNeverExisted...` |
| a group key has its place also without a group | `aPartGoesOn...`, `connectionsComeInParts...` |
| order of rules and items, never a time | `theLastOneStoredComesFirst...`, histories |
| `position` | `thePositionGrows...`, histories |
| `groups`: which ones come | `aProjectThatOnlyASource...`, `everythingHasItsNumbers...`, histories |
| `groups`: only kinds with a current version | histories |
| `groups`: "all projects" and "no kind" first, then by name | `groupsComeByName...`, histories |
| what is refused | `groupsOfWhatTheChoiceNames...` |
| `connections` and their order | `connectionsComeInParts...` and three more |
| `rules` of a choice | `theRulesOfAChoice...`, histories |
| `rule`: zeros if ended, empty if unknown | `aRecordLeaves...`; `whatNeverExisted...` |
| `itemsOf`, `clashesOf`: none for a rule that is not current | `aRuleThatIsReplacedAsAWhole...`, `aRuleThatEnded...`, histories |
| `itemsWithoutRule` | `itemsWithoutARuleAre...`, `anotherPlace...`, histories |
| `item` also without a rule | `anotherPlaceHasOtherRecords`, histories |
| `rulesOf`, newest first | `aRuleHasItsItems...`, `whatLeftTheLists...`, histories |
| `newest`: added last, of this source only | `theLastOneStoredComesFirst...`, `theNewestEntryIs...` |

The two lines of `docs/adapters.md` that say "shared tests" for `newest` and `map` are covered by these. One thing cannot be tested yet: that `itemsWithoutRule` looks at the kind of item, because there is only the one kind RECORD.

**Times, connections by kind.** In ms, the same three databases, `-Xmx256m`, 20 calls each after three, before and after in turn, two runs each.

| Data | Before: median | slowest | After: median | slowest |
|---|---|---|---|---|
| C | 341, 355 | 392, 370 | 335, 335 | 384, 453 |
| D | 289, 295 | 295, 410 | 250, 266 | 475, 403 |
| H | 466, 442 | 539, 518 | 444, 425 | 499, 471 |
| `Tally` alone, 3,000 rules with 50 kinds and 20 clashes each | 342, 372 | 393, 498 | 191, 201 | 243, 258 |

In longer runs, 20 calls for each question and place in the order, the slowest single call was 463 before and 614 after, on H. That run was slower in the middle of H as a whole, and the medians before and after differ by less than such runs do. So the gain shows on D and with many clashes, and is small on C and H. All are below 700.

**Gate.** `./gradlew verify`, once: green in 4:05, 4,828 tests, 0 failures, 1 skipped as before. There are fewer tests than in the first round, although some are new, because the stories against a broken store no longer run by themselves. The new stories take less than 0.2 s in each store, the broken store 0.2 s. After it I only broke one long line in `MapHistories`; the overview tests of both stores ran again, green.
