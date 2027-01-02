---
work_package_id: WP01
title: "The link"
dependencies: []
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-015
- FR-016
- FR-017
- NFR-002
- NFR-004
- NFR-005
- C-001
- C-002
- C-003
- C-004
- C-005
planning_base_branch: feat/kiblet-origin
merge_target_branch: feat/kiblet-origin
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-origin. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-origin unless the human explicitly redirects the landing branch.
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
- T007
- T008
history:
- at: '2027-01-01T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/ItemId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Item.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/ItemKind.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/package-info.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/ItemIdTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/MadeFromTest.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0006-origin.sql
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Items.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ItemsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ItemsCrashTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-5.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-5.txt
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/ItemId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/Item.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/ItemKind.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/map/package-info.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/map/ItemIdTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/MadeFromTest.java
- kiblet-store-sqlite/src/main/resources/dev/ocelle/kiblet/store/sqlite/layout/0006-origin.sql
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Items.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ItemsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ItemsCrashTest.java
- kiblet-store-sqlite/src/test/resources/databases/layout-5.sqlite
- kiblet-store-sqlite/src/test/resources/databases/layout-5.txt
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Version.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/Act.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OldProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/PortTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryRecords.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/SourceRecordsContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Samples.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SourceRecords.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Proposals.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Layout.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/HistoryGuardTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/LayoutCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/UpgradeTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/BackupTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/RestoreTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProjectQuestionTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SearchIndexCrashTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/CrashChild.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsCrashTest.java
- examples/memory-store/src/main/java/com/example/memorystore/ProjectSide.java
- examples/memory-store/src/main/java/com/example/memorystore/OwnerSide.java
- examples/memory-store/src/main/java/com/example/memorystore/RuleBook.java
- examples/memory-store/src/main/java/com/example/memorystore/Memory.java
- examples/memory-store/src/main/java/com/example/memorystore/Records.java
- examples/memory-store/src/main/java/com/example/memorystore/SourceSide.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionBody.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/CharterInServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProposalAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/OtherProjectTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/resources/agents/tools.json
- openapi/owner.yaml
- docs/adapters.md
- docs/agents.md
- docs/sources.md
role: implementer
tags: []
tracker_refs: []
---

# WP01: The link

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

An agent can name the report that a proposal comes from. Kiblet keeps a lasting link to the record, the owner sees it with the version, and naming a record tells an agent nothing. SQLite gets layout 6; a database of `main` is upgraded whole or not at all.

## Branch Strategy

Planning and merge branch: `feat/kiblet-origin`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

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

Decisions PD-1 to PD-4, PD-7, PD-10. Contract: [map.md](../contracts/map.md), sections *Core*, *Port* (the first paragraph), *SQLite*, *Tool*. Specification: User Stories 1, 2 and 4, "What the link survives". Research R-2, R-3.

## Subtasks

### T001: The identifier and the values

`core.map` with `ItemId`, `Item`, `ItemKind`. `madeFrom` in `Act.Proposed` and `Version`; the constructors of today stay. Tests: each part of the place and the number changes the identifier, the name of the source does not; two places whose parts run into each other differ; one fixed identifier for one fixed place.

### T002: The port, the shared tests, the store in memory, the example

`ProjectView.report` with its promises as comments, in the way of its neighbours. `StoreContract` and `SourceRecordsContract`: the link comes back from every method that gives the owner a version and from the history, and from none that gives a project one; each case of `report` (last report, dealt with by this project, by the owner or by another one, older report, entry without a report, source not named, one place under two names; and for what it does not find another last report in its place, or nothing if there is none). The shared tests store the entry of the record first, then the act. `BrokenStores`: one that finds a report of a source that was not named, one that finds an older report, one that loses the link.

### T003: SQLite, layout 6

`0006-origin.sql` and a class `Items` that writes, asks and fills. An entry about a record adds its item if there is none, in the one place where entries are added. The query for a report names its index. `ProjectQuestionTest`: a hidden identifier (other project, closed source, source not in the settings) and a made-up one take the same statements and read the same rows, also when other projects are done with that report. The steps for a made-up and for a found identifier stay the same when a named source gets 50 more records with a report; a planted look by the identifier alone is seen red. The query names its index in any case: whether SQLite finds it alone depends on how the query is written. `get_rules` and a proposal without a report run no new statement but the one that stores. `HistoryGuardTest` guards both tables.

### T004: The upgrade, crashes, a full disk, a database of `main`

The filling as the contract says. `layout-5.sqlite` and its text, made with the program of `main` (the dispatch message names it; the head of the text says so), all made up: a source that got another name, two sources over one place, a source for all, records that were answered, refused, changed and removed, rules in every state. `UpgradeTest`: everything reads as before, each record has one item, its identifier is that of the core, in the order of the first entries; a proposal with a report works after it; the older Kiblet refuses the result and changes no byte. Killed in the middle of the upgrade, of a proposal with a link and of a reading: all there or nothing. A file that may not grow, in the upgrade. A restored backup has the links. Measure early: 50,000 records with three entries of 15,000 characters each upgrade within 60 seconds at `-Xmx256m`; more is a hand-back.

### T005: The desk

`ProjectDesk` with the optional report, in the order of PD-3, for a new rule and a new version. The comment of the class says that a proposal with a report is among what grows with the own reports, and nothing that is not true. `MadeFromTest`: every case of User Story 2, each also as a repeat, with the limit full (the limit is never asked), and beside other refusals, among them the last ones, `ReachNotCovered` and `TooMuchNotApproved` (the other one is given); every row of "What the link survives" that the core can show; a version that differs only in the report is a repeat. It also watches the store (`WatchedStore`) and checks exactly which sources each call of `report` names, with configured sources that are own and open, own and closed, for all and open, for all and closed, and of another project, for a private and for a public project; one that is not configured is never named. Seen red when the desk passes all configured sources.

### T006: The tool and the owner's version

`propose_rule` with `report`, its description and refusal as the contract says; any text that is no identifier, also an empty one, goes to the core as the identifier of zeros. `ProposalToolsTest`: for `x`, an empty text, a blank and `1-2-3-4-5` the answer is, character for character, that of a made-up identifier, and nothing is stored; on a proposal that is there already it is the answer without `report`; both for a new rule and for a new version. `ToolListTest` keeps its limit and the tools grow by at most 150 characters. `VersionBody` and `Version` in `openapi/owner.yaml` get `madeFrom`.

### T007: Twins

In `TwinsTest`, each with a planted leak that it finds:
- each case of User Story 2 with and without the hidden record: the answer, and then every later answer of all tools. `Twins.repeatWhatIsHidden` sends every hidden identifier as `report`, for a new rule and for a new version of `first`, which the shop gets in every story. `Twins` gets one more source that only the Kiblet with hidden things has. An older report cannot be a pair, because a second reading changes what may be seen; so on one server: the same words as for a made-up identifier, with its own planted leak. Each planted leak of these shows only when `report` is sent;
- a report that counts, sent on one server only: its answer and every later answer of all tools, and `rules()` and the kinds of `project()`, from which the charter is made, for this project and for another one (a rule for all projects), while it waits, after a yes, after a no and after a repeat.

### T008: Guides and the gap of issue 28

`docs/agents.md`: when to send `report`, that it changes nothing about the rule, that a repeat stores no link, and to call `record_done` as before. `docs/sources.md`: what the link survives. `docs/adapters.md`: the new question and the two values. In `SearchIndexTest`, extend `amongEqualsWhatWaitsComesBeforeWhatHasEnded` with a rule whose version 9 was rejected and whose version 10 waits; the log shows it red with the padding of the number in `Proposals` taken away.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-01, java-jenny: T001 to T008 are done

**Files.** Every changed or new file is in `owned_files`; none is outside the map. Owned and not needed: `AllowedTest`, `ValuesTest`, `CharterInServerTest`, `BackupTest`, `RestoreTest`, `CrashChild`, `LayoutCrashTest`, `SourceRecordsTest`, `SourceRecordsCrashTest`, and `Memory`, `OwnerSide`, `Records`, `SourceSide` of the example.

**Gate.** `./gradlew verify` once at the end: green in 3:09, 4,648 tests in the reports, 0 failures, 1 skipped (see the hand-back). 47 of 70 tasks ran, the others were up to date from the runs before.

**Red first** (command: `./gradlew :<module>:test --tests '<class>'`, with a stub that compiles):

| Tests | Decisive line |
|---|---|
| `ItemIdTest` | 4 of 5 red: `placesWhosePartsRunIntoEachOtherDiffer` expected 13 but was 1 |
| `StoreContract`, `SourceRecordsContract` in SQLite and memory | SQLite 5 of 132 red: `history() differs at entry 2`, `report() of project apple differs for entry` |
| `HistoryGuardTest`, `UpgradeTest`, `SearchIndexCrashTest`, `BrokenStoresTest` | red from layout 6 and the new stories alone, for example expected 5 but was 6 |
| `MadeFromTest` | 12 of 17 red: `made up: Expected Refused to be thrown, but nothing was thrown`. The other 5 are red by the faults 7 to 9 below |
| `ProposalToolsTest`, `OtherProjectTest`, `ToolListTest`, `ProposalAddressesTest` | 6 of 58 red: `Proposed as rule ...` instead of the refusal, expected 60 but was 58, `madeFrom` was null |
| `TwinsTest` | no stub run before the code; red with the faults 5, 6, 11 and 13 below, and each planted leak is found |
| `SearchIndexTest.amongEquals...` | red with the padding taken away: expected rule 6 but was rule 1. A first form of this test stayed green with the fault and was changed |

`TwinsTest`, `ItemsTest` and the crash tests were seen red by planted faults, not before their code.

**Planted faults**, in a scratch copy, each red and taken back:

0. Identifier with the source's name: `ItemIdTest`, `MadeFromTest`
1. Identifier without lengths: `ItemIdTest`
2. Doubles kept in `Version` or `Act.Proposed`: `PortTest`
4. The desk names all configured sources: `MadeFromTest.theStoreIsAskedOnlyAbout...`
5. The desk leaves out `isListed`: `MadeFromTest`, `TwinsTest` (held back, both kinds of project)
6. The desk takes the reports of every source: `TwinsTest` (5), `OtherProjectTest`
7. Report looked at before the repeat: `MadeFromTest`, `OldProposalsTest`, `ProposalToolsTest`
8. Before `replacedAsWhole`, or before `checkRoom`: `MadeFromTest`
9. After the limit: `MadeFromTest`
11. The report ignored: `ProposalToolsTest`, `ProposalAddressesTest`, `TwinsTest`
13. A text that is no identifier counts as none: `ProposalToolsTest`, `TwinsTest`
14. SQLite looks by the identifier alone: `ProjectQuestionTest`, `ItemsTest`. The shared tests stay green, as they see no time
15. Another index, so that steps grow with the reports: `ProjectQuestionTest`
16. An older report found: shared tests. Links read for a project, or a link without an item dropped: `ItemsTest`
17. Upgrade: one item for each row of `source`, another order, no filling: `UpgradeTest`. The table read and not the index: `ItemsTest`. Filling outside the transaction: `ItemsCrashTest`
18. A restored backup without links: `ItemsTest`
19. Triggers of `item` and `version_item` that refuse nothing, and references left out: `HistoryGuardTest`

One fault stays green: `INDEXED BY` taken out of the query for a report. SQLite then finds the same index alone, as T003 expected. No test guards the name of the index, only the plan.

**Changed assertions**, all in the plan's table, each with a regression that the new form catches:

| Test | Old guarantee | Regression, red |
|---|---|---|
| `UpgradeTest` (layout 6, log line, older Kiblet) | the upgrade ends at the newest layout and says so | layout number stays at 5; the log names the next layout only |
| `SearchIndexCrashTest` (same kills, up to layout 5) | the index is there whole or not at all | the index filled in a second transaction |
| `HistoryGuardTest` (two tables more) | no row changes, references are there | as in 19 |
| `OldProposalsTest` | a call asks only for what it needs | a report asked for without one |
| `BrokenStoresTest` (expected stories) | exactly these stories fail | the new stories taken away: 16 red |
| `tools.json` | the list of tools is the reviewed one | another description |
| `OtherProjectTest` (30 for 29) | every argument is asked | the argument missing: 58 for 60 |
| `ProposalAddressesTest` (`madeFrom`) | the exact answer | one more field |

**Numbers.** Upgrade of 50,000 records with three entries of 15,000 characters (2.47 GB), `-Xmx256m`: 8.4 s with a cold cache, 1.3 s with a warm one; the limit is 60 s. Tools: 6,707 to 6,814 characters, so 107 more; the limit is 150.

**Interpretations.**

- The form of `ItemId` is in its comment. Lengths count `char`s and the hash is over UTF-16, because PD-1 takes `Cause.fingerprint`. An absent project is a hyphen alone; a project can never be empty. The expected values in `ItemIdTest` were computed apart, in another language.
- `madeFrom` has each item once, and no order is promised.
- A report that the project could list and that is held back now gets the same words, stores nothing and counts for nothing. In this first form that was more work than for a made-up one. The next two sections say what changed.

### After the first review

**Corrected sentences.**

- A sentence here about `record_done` was wrong and is gone. See *After the third review*.
- The fault "the tool does not read the identifier" stayed green in `OtherProjectTest` in the first round and was not named. `ProposalToolsTest.aReportThatIsNotThereIsRefusedInTheSameWordsWhateverWasSent` catches it. The new test in `OtherProjectTest` now does too. Both were run.

**What changed.** `ProjectView.report` gives a `LastReport` (source, number, identifier, two standings) and, for an identifier that it does not find, some other last report of the named sources. The core applies the one rule `isListed` and then compares the identifier. SQLite asks two questions, which read indexes only: `record_entry_by_report (source, id, number)` for reports and the new `record_entry_standings (source, number, seq, id, standings)`. The values in the second question have a plus sign: without it SQLite planned twice for some values, and 21 steps more showed that. All other points of the review are done as written there.

**Files.** New and not in `owned_files`: `core/store/LastReport.java`, the value of the port. `AdapterJar`, `ProjectSide`, `OtherProjectTest` and `docs/adapters.md` as in the first round.

**Gate.** `./gradlew verify`: green, 3:09, 4,653 tests, 0 failures, 1 skipped (`RealRecordsTest`, as before).

**Red first and planted faults**, each in a copy. The old form of the question does not compile with the new tests, so its parts were planted one by one.

| Fault | Red |
|---|---|
| the text is read again for a held report | `ProjectQuestionTest` (2) |
| the standings come from the row | `ItemsTest`, the plan |
| no work for an unknown identifier | `ProjectQuestionTest` (2), the shared test (2) |
| the core compares the identifier first | `MadeFromTest.whatComesInPlaceOfAMadeUpReportIsJudgedToo` |
| the core asks once more for a report that is there | `MadeFromTest` (4) |
| the core forgets the rule, or does not compare the identifier | `MadeFromTest`, `TwinsTest` |
| the plan depends on the values | `ProjectQuestionTest` |
| nothing for an identifier after the last one | `ProjectQuestionTest` (2), the shared test |
| SQLite also looks by the identifier alone | `ProjectQuestionTest` (2), `ItemsTest` |
| the place without its address; without its branch | `ItemsTest`, each |
| no item at an answer | `ItemsTest` |
| capital letters are not read | `OtherProjectTest` |
| the memory store gives nothing in place | `MemorySourceRecordsTest` (2), `BrokenStoresTest` |
| the shared test takes any answer | `BrokenStoresTest`, the new broken store |

Stayed green: `INDEXED BY` taken away from the first question. SQLite 3.55 chooses the same plan without it. The plan test turns red when the plan changes, not when the name is gone.

**Changed assertions.**

| Test | Old guarantee | Regression that the new form catches |
|---|---|---|
| shared test, the report of the named sources | only a last report of these sources is found | an older report is given; nothing in place of another |
| shared test, a report that was dealt with | it is given; the mark is of the asker or the owner | the answer has no mark any more. That of `reports()` is checked as before: `BrokenStoresTest`, the store that forgets a mark |
| `ProjectQuestionTest`, a hidden report | same work as a made-up one; now held ones too | the text read again; a look by the identifier alone |
| `ProjectQuestionTest`, how many reports | the work does not grow with them | no work for an unknown one |
| `ItemsTest`, the plan | the source first | the standings from the row; a look by the identifier alone |
| `ItemsTest`, one item for each record | the same place is one place | the three faults above |
| `UpgradeTest`, a record of before | a proposal can come from it | another number in the answer |

**Numbers.** Replaced by those after the second review.

Upgrade of the file of 2.47 GB (150,000 entries) at `-Xmx256m`: 11.5 s cold, 1.9 s warm; the limit is 60 s. The index for reports takes 49 bytes for each report, that for standings 67 bytes for each entry with short standings, and more with longer ones. Together 14.9 MB in that file, and the whole file grows by 20.9 MB, or 0.85 percent.

### After the second review

**What changed.**

- The rule is `core.Offer.holds(reported, newest)`. `Records` uses it too; there is no second copy.
- SQLite keeps its answer in `record_offer`, written by `SourceRecords.add`, the one place that adds entries, in the same transaction. The upgrade fills it for the newest entry of each record with a report, with the standings of one record at a time. The index `record_entry_standings` is gone.
- `LastReport` has source, number, identifier and whether it may be named. The core looks at the source and the yes or no, then compares the identifier.
- In place of an unknown identifier comes the record with the lowest number in the source that was stored first, whatever was asked. SQLite reads that one and the named one every time and chooses afterwards. The asked identifier is compared with `=` only.
- `record_entry_by_report` also has the column `report`. Without it SQLite looked at the row for an identifier that is there, where `report` is behind the text. The new plan test found this while it was written.

**Files** not in `owned_files`: new `core/Offer.java`, `core/OfferTest.java`, `sqlite/Offers.java`, `sqlite/OffersTest.java`; changed `LastReport.java`, `Noticed.java` (a comment), `RandomReadingsTest`, `ProjectSide`, `docs/adapters.md`.

**Gate.** `./gradlew verify`: green, 3:34, 4,680 tests, 0 failures, 1 skipped (`RealRecordsTest`, as before). It ran twice: after the first run (green, 3:04) two comments, a line break and the standings in one shared test changed.

**Red first and planted faults**, each in a copy. The old code does not compile with the new tests, so its parts were planted one by one.

| Fault | Red |
|---|---|
| standings are read when asked | `OffersTest` (the question held 308 MB), `ItemsTest` |
| the row is forgotten for an answer of the owner | `OffersTest`, the shared tests (2) |
| the old answer is kept | `OffersTest` (2), the shared tests (2) |
| the two standings are swapped, in the store; in the core | the shared tests (2); `OfferTest`, `MadeFromTest`, `RandomReadingsTest` |
| the upgrade fills nothing; keeps the answer for the report | `OffersTest`, `UpgradeTest`, each |
| the upgrade fills after the commit | `ItemsCrashTest` |
| the upgrade reads entries in the table | `OffersTest`, the plan |
| the core does not look at the answer | `MadeFromTest`, `RandomReadingsTest`, `TwinsTest` |
| the core does not look at the source | nothing at first; then the new `MadeFromTest.aReportOfASourceThatWasNotNamedIsRefusedWhateverTheStoreSays` |
| what comes in place depends on what was asked | the shared test, `ItemsTest`, `ProjectQuestionTest` (2) |
| the one in place is read only if nothing is found | `ProjectQuestionTest` (2) |
| the index has no `report` | `ItemsTest`, the plan |
| the text is read again in a statement of its own; the plan depends on the values | `ProjectQuestionTest`, each. The text read inside the same question stayed green, which was not tried then: see *After the third review* |
| an older report; any source | the shared tests, each |
| the trigger refuses nothing; the row refers to no entry | `HistoryGuardTest`, each |
| the shared test lets what comes in place change | `BrokenStoresTest` (2) |

New broken stores: always yes; the answer of the entry with the report; what comes in place depends on what was asked.

**Changed assertions.**

| Test | Old guarantee | Now |
|---|---|---|
| `MadeFromTest.whatComesInPlaceOfAMadeUpReportIsJudgedToo`, removed | what comes in place is judged like a found one, seen by standings that cannot be read | The core has no standings there any more, only a yes or no. That a comparison of the identifier first would skip this is not tested: no work is left that could show. That the store does the same work is tested by `ProjectQuestionTest` |
| `ItemsTest`, the plan of the two questions | source first, standings from an index | source first, `=` only, no statement names standings. Caught: standings read, another one in place, the row read |
| shared test, every entry comes back | any text as standings, also an empty one | They must be of the form of the core, as a store hands them to it. Line ends, tabs and a zero are still in them; a store that changes line ends or drops the zero is red. Empty standings are no longer tried; the core never writes them. An empty text still is |
| shared tests, `SourceRecordsTest`, `Samples` | made-up standings "standings 1" and so on | the same numbers in readable standings |
| `UpgradeTest`, a record of before | the two standings of the answer | the yes or no; a new test compares it with the core for every record of the old file |

**Numbers**, run alone, at the end. `propose_rule`, refused. Medians in µs, two rounds (2,000 calls each at the desk, 1,500 over HTTP):

| | Desk | HTTP |
|---|---|---|
| made up, twice | 359.0, 359.9; 374.4, 376.0 | 1,551.3, 1,555.5; 1,551.5, 1,549.6 |
| held, small standings | 361.3; 375.9 | 1,550.5; 1,554.5 |
| held, very long | 362.2; 376.2 | 1,555.9; 1,549.6 |
| two other unknown identifiers | 359.0, 359.5; 375.0, 378.0 | 1,553.5, 1,555.9; 1,548.7, 1,549.7 |
| all 26 cases, lowest to highest | 357.6 to 362.7; 372.9 to 378.2 | 1,549.6 to 1,562.4; 1,546.3 to 1,554.5 |

The order of the cases changes from round to round.

Storing one entry in a change of its own, medians of two runs with and without the new row:

| Standings of the last report | Entry | With | Without |
|---|---|---|---|
| 25 characters | no report | 909, 925 µs | 793, 794 µs |
| 20,012 | no report | 965, 965 µs | 824, 818 µs |
| 20,012 | with a report | 1,176, 1,180 µs | 877, 917 µs |
| 3,267,179 | no report | 18.3, 18.0 ms | 2.3, 2.3 ms |
| 3,267,179 | with a report | 35.8, 34.1 ms | 7.0, 7.3 ms |

So the second reading of such long standings costs some 16 ms for each entry, or 28 ms if the entry has a report with standings as long. It is the reading of a source that waits, or the owner's answer, not a question of a project.

Upgrade at `-Xmx256m`; the limit is 60 s:

| File | Warm | Cold |
|---|---|---|
| 2.47 GB, 50,000 records, 150,000 entries | 2.8 s | 7.1 s |
| 1.86 GB, 200 records, 600 entries with 3 million characters of standings each | 11.1 s | 12.2 s |

Growth: a row of `record_offer` takes 47 bytes, and there is one for each entry of a record with a report, after an upgrade one for each such record. The index for reports takes 56 bytes for each report (49 before). The first file grows by 13.9 MB, or 0.56 percent.

**Limits that stay.** Standings of 50 million characters do not fit in 256 MB: the upgrade ends with an `OutOfMemoryError` and the file stays at layout 5; with 1 GB it takes 2.7 s. The Kiblet of before fails for such a file at 256 MB too, when a project lists its reports. Standings that the core cannot read stop the upgrade and the storing, as there is no answer to keep; the core has never written any.

### After the third review

**What changed.**

- `record_done` answers a report that is held back like a made-up one, whatever its size. `Records.dealtWith` asks `ProjectView.report` and shares the code with `propose_rule` (`Records.named`), so one path decides what may be named. The owner's `dealtWith` is as before. The class comment of `ProjectDesk` is still true and did not change.
- `ItemsTest` also forbids `text` in the question for a report.
- The shared test of what comes in place also asks for an older report of a source that is not the first one.
- Some comments in the code and sentences in `docs/adapters.md` and in this log are shorter.

**Files** not in `owned_files`: new `sqlite/RecordDoneTest.java`; changed `Offer.java` (a comment), `docs/adapters.md`.

**Gate.** `./gradlew verify` once: green, 4:13, 4,682 tests, 0 failures, 1 skipped (`RealRecordsTest`, as before).

**Red first.** each new test was red with the code before this round and is green now: the two of `RecordDoneTest`, and `MadeFromTest.theStoreIsAskedTheSameForEveryReportThatMayNotBeNamed`, now with `record_done`.

**Same answers as before.** No existing assertion about `record_done` changed. In a copy, each call also asked the old way and failed if the two answers differed. 123 tests of the core (`MadeFromTest`, `RecordsTest`, `SourceStoriesTest`, `OneCallTest`, the random ones) and 134 of the server (`TwinsTest`, those about records) found no difference: also for public projects, reports already dealt with, and sources gone or closed. Two were red only because the copy asks twice and they count the questions.

**Planted faults**, each in a copy:

| Fault | Red |
|---|---|
| `record_done` reads the whole list first | `MadeFromTest` (2), `RecordDoneTest` (2) |
| the core does not look at the answer | `RecordsTest`, `MadeFromTest` (6), `RecordDoneTest` (2) |
| the text is read inside the question | `ItemsTest`, `RecordDoneTest` |
| for an older report one of its own source comes in place | the shared test; green with the shared test of before |

**Correction.** The table of the second review said that reading the text is red in `ProjectQuestionTest`. That is so only for a statement of its own, which was the fault that was planted. Read inside the same question it left every test of the SQLite store green.

### After the second reviewer's third round (orchestrator)

`OffersTest.eachEntryOfARecordWithAReportHasAnAnswerAndAnUpgradeMakesItForTheLast`: entry 5 now has standings for which the rule gives another answer when the two are swapped. Planted in a copy (`Offers.fill` with the two swapped): red, expected [5 0] but was [5 1]; clean: green. One import moved.

### waiting_records

`waiting_records` takes the same time whatever the size of what is held back.

**What changed.**

- `ProjectView.reports` leaves out the reports that may not be named. That is the simplest promise for a second store: the list has exactly the reports of which `report` says yes. It is in the comment, in `docs/adapters.md` and in the shared tests. The memory store and the example follow.
- SQLite looks first at `record_offer` for the newest entry of each record with a report, and reads whole rows only for a yes. No new table and no new index.
- The core still leaves them out too, and has a test for it. `ProjectDesk` is its only caller. Its class comment is more exact.

**Files** not in `owned_files`: new `sqlite/WaitingRecordsTest.java`; changed `VisibleReport.java` (the comment), `RecordsTest`, `MemoryStoreTest`, `ProjectSide`, `docs/adapters.md`.

**Gate.** `./gradlew verify` once: green, 3:26, 4,691 tests, 0 failures, 1 skipped (`RealRecordsTest`, as before).

**Red first**, with the old code:

the tests of `WaitingRecordsTest`, and the shared tests `aProjectGetsOnlyReportsThatMayBeNamed` and `whetherAReportMayBeNamedIsWhatTheCoreSaysForTheList`.

**Same answers as before.** In a copy SQLite also made the old list, left out what the rule of the core holds back, and failed if the two differed. 452 tests of the SQLite store and 159 of the server (`TwinsTest`, `OtherProjectTest`, those about records and reports) found no difference. Two were red there, because the copy reads the old way too.

**Planted faults**, each in a copy:

| Fault | Red |
|---|---|
| SQLite gives held ones | `WaitingRecordsTest`, the shared tests (2) |
| held ones are read and then left out | `WaitingRecordsTest` (3) |
| the answer of the entry with the report, not of the newest | `WaitingRecordsTest` (2), the shared tests (4) |
| SQLite looks at the text to find what is given | nothing at first; then the new `WaitingRecordsTest.noStatementLooksAtATextToFindWhatIsGiven` |
| the memory store gives held ones | the shared tests (2) |
| the core lists what the store gives | `RecordsTest` |

New broken store: gives reports that may not be named. The one that keeps the answer of the entry with the report now takes the standings from the sources of the owner, as the list of the project no longer has them; it still fails in the same two tests. Three older ones fail in the new case or in the random one too. No assertion about a list changed. The entries of `MemoryStoreTest` have readable standings.

**Numbers.** The time does not depend on what is held back: 4.1 to 4.5 ms at the desk with 23 sources, for nothing held and for the longest texts.

### After the review of waiting_records (orchestrator)

Approved. The query is now prepared once for all sources. WP04 measures the whole call. The comment of `Offer` names both questions. `./gradlew verify` green, 5:51, with other work on the computer.
