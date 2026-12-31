---
work_package_id: WP01
title: Refused text
dependencies: []
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-011
- NFR-001
- C-001
- C-002
- C-003
- C-004
planning_base_branch: feat/kiblet-refused-text
merge_target_branch: feat/kiblet-refused-text
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-refused-text. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-refused-text unless the human explicitly redirects the landing branch.
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
- T007
history:
- at: '2026-12-31T12:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Withheld.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RefusedTextTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Withheld.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RefusedTextTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WaitingReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RandomReadingsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReadingDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RecordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceFixture.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceStoriesTest.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SourceRecords.java
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/ProjectQuestionTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SourceRecordsTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryRecords.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/SourceRecordsContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- examples/memory-store/src/main/java/com/example/memorystore/ProjectSide.java
- examples/memory-store/src/main/java/com/example/memorystore/Records.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RecordTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ReportAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/QuestionAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AdapterJar.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/QuestionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ReportAddressesTest.java
- docs/agents.md
- docs/approving-app.md
- docs/sources.md
- docs/adapters.md
- openapi/owner.yaml
role: implementer
tags: []
tracker_refs: []
---

# WP01: Refused text

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Hand-back points), and what *Read* names below.

## Objective

An agent never gets words of a record that stand only in text that the owner refused and that does not count now. The owner sees what they see on `main`. For a record that was never refused, and that quotes no refused one, every answer is that of `main`.

## Branch Strategy

Planning and merge branch: `feat/kiblet-refused-text`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test of a way or a promise red for the right reason, on the behavior of `main` or with its rule taken out, then green. Tests that keep what `main` does are green from the start. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- SonarQube refuses any new finding: no slow regular expression, no names that differ only in capitals, no record with an array, no swallowed `InterruptedException`.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: refused text, projects apart, the owner's side, nothing written differently.
- A test that proves a criterion of the issue says so in a comment, such as `issue 20, criterion 1`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

[plan.md](../plan.md): all of it. Contract: [refused-records.md](../contracts/refused-records.md). [spec.md](../spec.md): the ways W1 to W10, the edge cases, the requirements, BD-3, BD-4 and the assumptions. [research.md](../research.md).

The criteria of issue 20, by number:

1. A record counted, changed, and the owner said no: the next report says that it no longer counts, and has nothing of the new text.
2. The same for a record that several projects see.
3. A report that already waited when the owner said no does not give the refused text any more.
4. The owner still gets the refused text with the question.
5. After a later yes, the report has the text that counts now.
6. A database with such reports from the version before works, and gives agents no refused text.

## Subtasks

### T001: The port, the shared tests and all stores

PD-1 and the contract. `ProjectView.refusedRecords()` in the port, the store in memory, SQLite, the example, and the views in `AdapterJar` and `BrokenStores`. First the shared tests in `SourceRecordsContract`, one for each promise that the contract marks *Shared*, and the same answer inside a change. A broken store for each of these promises that a store can break with this return type; `BrokenStoresTest` gets a case for each, and new entries in the lists of older broken stores where a new shared test also fails. No expected failure is taken out. SQLite: the query of the contract, word for word in what it says about `DISTINCT` and the index; `SourceRecordsTest` asks for the plan of the query and that `reports()` and `refusedRecords()` read no text that they do not need (NFR-001); `ProjectQuestionTest` counts the steps with many records of others; each source, also one of another project, has a refused record before the first count, because SQLite takes a step more when a next row is there.

### T002: The words are taken out in the core

PD-2, PD-3, PD-4. First only the types: title and text always filled, no words, every caller and every existing test follows, also `RandomReadingsTest`, and all tests are green. Then the tests of T003, red. Then `Withheld`. `Records.reports` makes each report as today and passes it through `Withheld`. `ProjectDesk` asks `refusedRecords()` in the same call as `reports()`. `Withheld` holds the three forms and nothing else; it decides in this order: is the record refused, which decisions count, which form, then title and text, words, what differs, reasons. A reason is first asked whether it is of the record itself or of another. Nothing that is stored changes, and `Records.sources` does not pass there.

### T003: The stories W1 to W7

`RefusedTextTest` in the core: the rows W1 to W6, FR-007, FR-008 and FR-011 of PD-6, each history as a reader can follow it. After each story the owner's list has what `main` gives, and the owner's question has the whole text before the no, also a later question of a refused record (`issue 20, criterion 4`). Not only what is missing is asserted: for a refused record in the form *whole* and one in the form *part*, one story each compares the whole report, with the sentences and the differences that must stay. Each way has a test that is red without its rule. Where a history needs many steps, use `SourceFixture`; do not build a second fixture.

### T004: What an agent reads

PD-5, word for word. `RecordToolsTest`: whole answers of the tool `waiting_records`, called as this test does it now, for *none*, for *part*, for the list without a title, and for a reason with a number and without its sentence; `more` from before the no (W7). `ReportAddresses` and `QuestionAddresses` only follow the new types; the owner's JSON stays byte for byte.

### T005: Random readings

The row SC-002 of PD-6, and the two rows about `RandomReadingsTest` in *Existing tests that change*. Then plant each of these, see the test red, and take it out: a refused record is given whole; the record's own sentence is given also with other words; a heading of the refused text is named; the words of a decision that does not count are given. The time of the test stays near what it is on `main`; note both.

### T006: A database that `main` wrote

The row SC-003 of PD-6, in `SourceRecordsTest`: `Kiblet` on the SQLite store reads a source and the owner says no, so the entries are those of `main`, because this package changes nothing that is written. A project then asks its reports: no string of any report has a marked word of the refused text, the owner's report still has them all, and every row is the same before and after. Red without `Withheld` (`issue 20, criterion 6`). The run over MCP with a database that the server of `main` made is done by the orchestrator.

### T007: The guides

*Sentences that become false* in the plan, each corrected in place, short. `docs/sources.md` also says what agents get after a no, and the known limit of BD-4 with its three causes, and that a rule made from such a text still needs the owner's yes. `docs/adapters.md`: the promise in the table and the note at the upgrade. `openapi/owner.yaml`: only descriptions.

## Definition of Done

- [ ] Every way W1 to W7 has a test that is red when the way is open.
- [ ] The Activity Log names one test for each criterion of the issue and for each way W1 to W7.
- [ ] The random readings find each of the four plants of T005.
- [ ] No answer to the owner changed; nothing is written differently; no file of the layout changed.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Look for refused words that still reach an agent: make histories of your own, with lists, missing files, records that replace each other, and a source for all projects. Then look for text that counts and is hidden without need, and for an answer to the owner that differs from `main`.

## Activity Log

**2026-12-31, implementer (java-jenny): T001 to T007 done, nothing committed**

**Criteria of issue 20**
1. `RefusedTextTest.afterANoEachProjectHearsThatTheRecordNoLongerCountsAndNothingOfItsText`; for agents `RecordToolsTest.afterANoAgentsReadOnlyThatTheRecordNoLongerCountsAndWhereItIs`
2. The same core test, with two projects
3. `RefusedTextTest.aReportOnAListThatWasListedAllTheTimeIsNarrowedByTheNo`
4. The helper `answer` in `RefusedTextTest`: each question that it answers has the whole text
5. `RefusedTextTest.afterALaterYesTheReportHasTheTextThatCountsNow`
6. `SourceRecordsTest.aDatabaseWithARefusedTextGivesItToNoProjectAndStaysAsItIs`

**Ways**
- W1, W2: as criterion 1. W3: `theReportOfTheNoStaysNarrowWhileALaterTextWaits`. W4: `ofAListOnlyTheDecisionsThatCountHaveTheirWords`. W5: `whenAllCountsAgainTheReportNamesOnlyWhatItsOwnTextHas`, `theSentenceOfARefusedTextIsNotGivenWithAnotherText`, `aNewReportOfAPartNamesNoDifferences`. W6: `theSentenceOfARefusedRecordIsLeftOutOfTheReportOfAnother`. W7: `RecordToolsTest.theNextPartAfterANoHasNothingOfTheText`.

**Red first** (`./gradlew :<module>:test --tests '*<class>'`)
- Port, with stubs that give nothing: 4 of 5 new shared tests red, "refusedRecords() of project apple differs ==> expected: <{...=[1]}> but was: <{}>". The fifth, `aYesOrAnOpenQuestionRefusesNoRecord`, is shown by two broken stores.
- `RefusedTextTest` on the behavior of `main`: red, "expected: <Optional.empty> but was: <Optional[ADR-0001: Zebra rule]>". Some histories in it were wrong at first and were corrected. The final tests were seen red with the rule taken out: 26 of 29.
- `RecordToolsTest`: the 4 new tests red with `Withheld` switched off. `SourceRecordsTest`, criterion 6: red the same way.

**Plants, all removed**
- `RandomReadingsTest`, each red with the fixed and with fresh seeds: a refused record given whole; the own sentence with other words; a heading of the refused text; the words of a decision that does not count.
- `RefusedTextTest`, each red: `NEW` names differences; the newest entry is not asked; words although the numbers are read otherwise; the sentence of another refused record; the own sentence, title and headings in *part*; differences in *none*; decisions that are gone.
- SQLite: `DISTINCT` without the index, and reading all sources: both red.

**Changed assertions**
- `RandomReadingsTest.checkListed`: guarantee: a listed report has the text as it was read. Planted: a character more in the text of a record that was never refused: red. Green after restoring.
- The told text comes from the document. Planted: always the newest text: red, on the new assertion "the owner's title".
- The others only unwrap an `Optional` or follow a constructor or method. `BrokenStoresTest`: no expected failure was taken out.

**Gate**: `./gradlew --no-daemon verify` green, 3 min 33 s. Tests/failed: core 1696/0 (1 skipped, as before: it needs real records), server 1336/0, store-sqlite 357/0, store-tests 171/0, checks 157/0, source-git 129/0, source-tests 21/0, example 75/0. Lowest: lines 96.3 %, branches 96.0 % (source-git). A `verify` before it failed in `check-memory-store` on a stale lock of a Gradle daemon, after a run was interrupted; core, source-git and the example count from runs on the same tree just before.
- `RandomReadingsTest`: 3.6 s before, 4.8 s alone and 5.5 s inside `verify` now.

**Interpretations**
- "Every decision counts" has no check of its own for the line of the whole record. In 1,500 fresh sequences no record was given whole while that line did not count in the newest entry.
- `RecordsTest` passes a third argument to `Records.reports`. One more shared test: refused records and reports are of one moment.

**2026-12-31, implementer (java-jenny): the four points of the review**
- Guides: `docs/sources.md`, *After a no*, says which sentences are left out, for the record itself and for others. `docs/approving-app.md` points there; `openapi/owner.yaml` says it at `unclear`.
- `Withheld`: a comment says why the line of the whole record is not asked. This also answers the first interpretation above.
- `RandomReadingsTest`: looks for the marks in the whole report as a string; an own sentence that is left out has no number. Planted, each red with the fixed and with fresh seeds: the number stays ("own number"); a heading of the refused text, and the own sentence with other words (both "from another text").
- `RefusedTextTest.answer` compares the title too. Planted: another title: red in `answer`.
- Criterion 3 without a list: `RefusedTextTest.aNoToAMissingFileHidesItsText`, beside the test named above.
- Gate: `./gradlew --no-daemon verify` green, 3 min 59 s, the same counts as before. Then one comment line was made shorter, and `verify` was green again (44 s; only what depends on it ran). `RandomReadingsTest`: 4.9 to 5.1 s alone, 4.5 to 4.7 s without this change.
