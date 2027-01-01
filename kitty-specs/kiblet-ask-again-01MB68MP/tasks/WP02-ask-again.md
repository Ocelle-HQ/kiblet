---
work_package_id: WP02
title: Ask again
dependencies:
- WP01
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
- NFR-001
- C-001
- C-002
- C-004
planning_base_branch: feat/kiblet-ask-again
merge_target_branch: feat/kiblet-ask-again
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-ask-again. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-ask-again unless the human explicitly redirects the landing branch.
subtasks:
- T004
- T005
- T006
- T007
- T008
- T009
history: []
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/LeftOut.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AskAgainTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/LeftOut.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AskAgainTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ReadingDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Withheld.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Cause.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Standings.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/RecordReader.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Sentences.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RefusedTextTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RandomReadingsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReadingDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceFixture.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/RecordReaderTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/StandingsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RecordTools.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/QuestionAddressesTest.java
- docs/sources.md
- docs/approving-app.md
- docs/agents.md
- docs/operating.md
- openapi/owner.yaml
role: implementer
tags: []
tracker_refs: []
---

# WP02: Ask again

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read this file, [tasks.md](../tasks.md) (Hand-back points), [plan.md](../plan.md), [spec.md](../spec.md) and [past-records.md](../contracts/past-records.md).

## Objective

A text that the owner refused never counts again without a new answer, in the source or a sibling, except in the ways that the specification names as open. Kiblet asks once, and agents get nothing of the text before the answer. A record that never got a no is treated exactly as on `main`.

## Branch Strategy

Planning and merge branch: `feat/kiblet-ask-again`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test of a way red on the behavior of `main` or with its rule taken out, then green. Tests that keep what `main` does are green from the start. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- SonarQube refuses any new finding: no slow regular expression, no names that differ only in capitals, no record with an array, no swallowed `InterruptedException`.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Plain English.
- A test that proves a criterion of the issue says so in a comment: `issue 37, criterion 1`. Only made-up names in test data.
- An existing test changes only as the plan's table says; any other is a hand-back.
- While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

The criteria of issue 37, by number:

1. A no, then only the status is repaired: Kiblet asks again, and agents get nothing of the text until the answer.
2. The same when another record made it unclear and no longer does, and when a missing file comes back.
3. The source is renamed or changed after a no (not its project, BD-3): Kiblet asks again, also where the reason is gone from the files.
4. After a yes the text counts, and Kiblet does not ask about the same text again.
5. A return to the text that counted before the refused change gives no question.
6. A new text that nobody refused is treated as today.
7. A database from before gives the same protection for an old no, without asking about records that never got one.
8. The guides say what is true now, with the ways that stay open.

## Subtasks

### T004: The words and the memory

PD-1 and PD-2. The words of a decision come from `RecordReader`, with code blocks and link targets. `LeftOut` has no store and no clock: it takes the entries one after the other and says whether the words of a decision are refused now. Tests for it go through readings where a story is readable there; only what a reading cannot reach is tested directly.

### T005: The question

PD-3, and what the desk remembers (PD-4). An old yes never answers for a refused text. The reason stays at each decision, and a list that is numbered anew after a no gives no new question. `withoutFile` and `Records.question` have their own part (point 6). There:

- When a file that is already missing is asked about again, the earlier question of the newest entry stays the earlier one, and `NO_FILE` is not added twice.
- Two more tests: the question shows the short sentence also after an earlier question that was answered; an open question gets the reason, with the same identifier, when the sibling's no comes later. First the red stories in `AskAgainTest`: V1 to V5, criteria 1 to 7, FR-003 and each edge case of the specification. `SourceFixture` keeps one desk for each source, as the server does, and learns to read another source and to change the configured ones; no second fixture. It reads everything twice, so a record that is stored again without a reason is found.

### T006: What agents get

PD-5. For a changed source: a decision that waits, one that its files replaced, one that got a yes. For another project: the whole answer is that of `main`. Sentences of records that a sibling refused.

### T007: The words over the web and for agents

The question over the web with its new words, against the file; `waiting_records` while the question waits.

### T008: Random readings

SC-002. The model works out the refused words in its own way, not by a call of `LeftOut`. A renamed source and a second one join the steps, each with one desk that stays. The fixed seed reaches each of: a repair, a return, a yes after a no, a no after a yes, a sibling's no. Plant at least three mistakes in the code, one of them in the return and one in the siblings, and see it red.

### T009: The guides

PD-8: each part of the plan's list, also the comments. `docs/sources.md`, *After a no*, says when Kiblet asks again, what the same text is, and names each open way with its way out. Short.

## Definition of Done

Each criterion and each of V1 to V5 has a test that was red. `./gradlew verify` is green. The Activity Log has the red lines, the planted mistakes, the counts and the time.

## Reviewer Guidance

Play stories of your own against the built classes, above all: return against repair, lists with some refused decisions, no-yes-no over two sources, a file that goes and comes back. Look for a needless question as hard as for a missing one.

## Activity Log

### 2026-12-31, implementation (java-jenny)

**Files.** All in `owned_files`; new are `LeftOut.java` and `AskAgainTest.java`. `StandingsTest` needed no change: no `goesOn` for the new reason is seen through readings.

**Red first.** New tests and fixture with the production code of `main`:

- `:kiblet-core:test` (six classes): 416 tests, 62 failed: 59 cases of `AskAgainTest`, both of `RandomReadingsTest`, and `ReadingDeskTest.aNoToAMissingFile...`. V1, `aRepairedStatusAsksAndAYesIsTheLastWord`: `expected: <[1: whole]> but was: <[]>`. V5, `aSecondSourceAsksForItself`: the same line. FR-006, `aSentenceOfARecordThatOnlyASiblingRefusedIsNotGiven`: `expected: <[whole: ASKED 2]> but was: <[whole: ASKED 2 Supersedes ADR-0001 for some zebras.]>`.
- `:kiblet-server:test` (two classes): 35 tests, 3 failed: the words of each reason, `aTextThatWasLeftOutIsShownAgainOnlyAfterAYes`, `aTextThatWasLeftOutIsAskedAboutAgainWhenItsRecordIsClear`.
- Two stories came later, for planted mistakes that survived: `aListThatWasRefusedReturnsOnlyAfterAYesToIt` and `aListWithOtherDecisionsIsNoReturn`. They were seen red with their rule taken out, not on `main`.

**Changed assertions.** What they kept, the regression planted, what went red:

| Test | Kept before | Now | Planted | Red |
|---|---|---|---|---|
| `RefusedTextTest`, three tests | a repaired text counts and is given whole | one question and nothing for agents, then after a yes the old assertions | the reason is never given | all three (4 cases): `expected: <[1: whole]> but was: <[]>` |
| `ReadingDeskTest.aNoToAMissingFile...` | the text counts when the file is back | the same change | the same | `expected: <[1: 1, 2, 3]> but was: <[]>` |
| `SourceFixture` | a second reading stores nothing | the same with the desk that stays, then with a new one | the desk never renews what it remembers | 32 tests, `stored=false` expected |
| `RandomReadingsTest` | the model lets a repaired text count | the model asks | see below | both tests |
| `RecordToolsTest.everyStandingKindAndReason...` | words of each reason | one more | other words | that test |

**Planted mistakes**, each in a copy, each red, all green when restored: no reason; no return; a return in spite of a no to one decision; a return of a list after a no to it; a list with other decisions taken for a return; noes of siblings not used; an old yes used again; a desk that does not renew its memory; a no to a missing file without the newest text; the reason lost for a decision that a yes did not give; a new report while a missing file is asked about again; no narrowing for a changed source; the end mark of a code line left out; the reason in `unclear`; other words for agents.

`RandomReadingsTest` with its 60 sequences found these: no reason, no return (return), a return in spite of a no to one decision (fixed seed only), siblings, old yes, stale memory, no narrowing. The others are held by a story of their own. Before the end 4,000 fresh sequences agreed with the model.

**Mistakes that the random readings found in the new code**, now fixed: a list that had counted with one decision that has all its words gave back other decisions; a section came back after a no to it; a missing file that was asked about again made a new report, and then the question said that a yes gives nothing; a decision that a yes to a missing file did not give lost its reason. A new test of `words()` found that a code line lost its end mark.

**Measured** (2,000 records of 14 KB, 5 answers each; this branch, `main`): first reading 9.3 s, 2.9 s (+6.4 s, limit 10); later reading with one change 1.6 to 1.8 s, 1.7 to 2.1 s; `waiting_records` about 0.5 s, 0.6 s; all repaired 4.8 s with 1,000 questions, 4.5 s with none; memory 97 MB, 58 MB. The numbers of `main` are from an earlier run on the same machine.

**With real servers.** The server of `main` made a database in which a refused text counts and the agent gets it. The new server asked once at its first reading, with the new words, and the agent no longer got the text. After a yes it did, also after a restart. In another copy, after a no, it did not; after a new name of the source there was one question, and nothing for the agent before the yes.

**`./gradlew verify`**: green, 226 s, 4,073 tests, 1 skipped, none failed. `weekly` was not run.

**How the plan was read**

- A section comes back only if the last answer about it was not a no (FR-005), also if a decision counted in it later after a yes of its own.
- A section that counted without a list also brings back its decisions as a list. A list brings back only decisions that counted in it.
- "Left out its whole list": every decision stands as left out after the answer.
- At a missing file the reason at the whole record is only about the last report. It is worked out anew for each decision, and is stored for a left out one after a yes to the missing file (a small addition to PD-3 point 5, needed for FR-006).
- While a missing file is asked about again, no new report is made: the last one is what the yes is about (`Records.due`).
- If an answer is about the same words as a decision that had ended, the next reading stores one more entry without a question, because PD-3 point 5 keeps the reason of ended decisions.
- Which texts a question had only for this reason is taken from the past, by the identifier of the question.

**Open.** A text that had ended in one source, was changed there while ended, and is refused later only in a sibling: the old report "no longer counts" of the first source keeps its words, because PD-5 looks only at the reasons of the two entries. Not tested; for the reviewer to judge against FR-006.

### 2026-12-31, Rework after ruling 1 (PD-5)

This replaces the point "Open" above, and the small addition to PD-3 point 5 in "How the plan was read".

- **Red first.** `AskAgainTest.aLaterNoHidesTheWordsOfAnOldReport` (ended in one source, changed there while ended, refused later only in the sibling): 75 tests, 1 failed, `expected: <Optional.empty> but was: <Optional[---`. Green with the change.
- **Simpler.** `Withheld` has one set again: the numbers with a no in any source with the same project setting. Its code is that of `main`; only the comment on the set differs. The check of the reasons and the parameter `shown` are gone. So is the addition to PD-3 point 5: no test needed it, not for the owner and not for the second reading.
- **New story** for the wider effect: `aNoOfASiblingNarrowsAReportOfWhichNotAllCounts`. A sibling refused another text; the report is whole while all counts, and has only the words that count when one decision waits. It was not run before the change, but is red with the first planted mistake below.
- **Random model**: a record is refused for agents if any source with the same project setting got a no for its number. 3,000 fresh sequences agreed.
- **Planted**, red, green when restored: only the noes of the own source (11 failures, both new stories and both random tests among them); the noes of all sources (5 failures, among them `aNoSaysNothingToASourceWithAnotherProjectSetting` and both random tests).
- **Guides**: one sentence each in `docs/sources.md` and `docs/agents.md`; `docs/approving-app.md` and the descriptions in `openapi/owner.yaml` say the same.
- **`./gradlew verify`**: green, 250 s, 4,075 tests, 1 skipped, none failed. The measurement and the run with real servers were not repeated.

### 2026-12-31, Rework 2 after the first review (rulings 2 and 3)

Files: `LeftOut`, `ReadingDesk`, `Sentences`, `AskAgainTest`, `RandomReadingsTest`.

**Red first** (`AskAgainTest`, 81 tests, 6 failed), all green now:

| Rule | Test | Red |
|---|---|---|
| B1: a section that counted without a list brings back nothing as a list | `aRefusedTextDoesNotReturnOverAListMadeOfANewText`, `aSectionWithoutAListBringsBackNoDecision` | `expected: <[1: 2]> but was: <[]>` |
| B2: a yes takes its words out of each earlier no | `aYesToAPartHoldsForWhatIsLeftOfIt`, `twoDecisionsThatEachGotAYesCountTogether` | `expected: <[]> but was: <[1: 1]>` |
| "left all out": nothing counted beside it | `aListReturnsAlsoBesideAReplacedDecision` | `expected: <[]> but was: <[1: 3]>` |
| a missing file of a list that is left out | `aMissingFileOfAListThatIsLeftOutAsksNothing` | `expected: <[]> but was: <[1: whole]>` |

`aSectionWithoutAListBringsBackNoDecision` replaces my own `aSectionThatCountedReturnsAlsoAsAList`, which said the opposite of ruling 2. The reading "a section that counted without a list also brings back its decisions" in the first entry no longer holds.

**One more fault, found by the random readings.** Two decisions have the same words, and only one gets a no while the other counts. An older no then held for the other one, and Kiblet asked right after the answer. Now such a no is not about words that still count beside it, as PD-1 says for **refused**. `aNoToOneOfTwoSameDecisionsLeavesTheOther` was red (`stored=true, reports=1, questions=1` at the second reading) before the change.

**The missing file** is one small condition in `withoutFile`: every decision of the list is left out. That needs a no, so a record without one is as on `main`.

**Tidied:** the loop of `ReadingDesk.read` has its body in `compare`; `Sentences.code` collects; no line of the changed files is over 120 characters.

**Random model.** It looks for each sentence whether a later yes had it (B2) and lets only the same decision return (B1). New steps: a refused text gets a sentence, becomes a list and stands alone again; a list gets a no, each decision a yes, and they are joined; a list with a replaced decision returns. The first form of the steps did not find B2 and "left all out" without their rule, so the last two steps were added. 6,000 fresh sequences agreed at the end.

**Each rule taken out**, in a copy: B1, B2, "left all out" and the missing file each turn their story and both random tests red; restored, all green. This was before the last fault was fixed; that rule was seen red only by its story and by one random sequence.

**`./gradlew verify`**: green, 219 s, 4,081 tests, 1 skipped, none failed. It ran three times in this round, because tests and then code changed after the first two. SonarQube, the measurement and the run with real servers were not repeated.

### 2026-12-31, Rework 3 after the second review (ruling 3 as changed)

Files: `LeftOut`, `ReadingDesk`, `AskAgainTest`, `RandomReadingsTest`.

**Red first** (`AskAgainTest`, 84 tests, 2 failed), green now:

| Rule | Test | Red |
|---|---|---|
| B3: a later no of a sibling asks about the missing file again, also if the newest text is left out | `aLaterNoOfASiblingAsksAlsoBesideANewestTextThatIsLeftOut` | `expected: <[1: whole]> but was: <[2: whole]>` |
| Ruling 3: a no about texts that had all counted is about exactly these words | `aListBringsBackNoWordsThatHadCountedAndGotANo` | `expected: <[1: 1]> but was: <[]>` |

The first test now looks only whether `1: whole` is asked. In this story record 2, whose status names record 1, also has an open question, with and without the change; my first expectation had overlooked it.

**B4.** The condition is the method `asksWithoutFile`. Measured with the Sonar Java rule S3776: `withoutFile` has 12 (16 before), and no other method of the two changed classes is above 10.

**How ruling 3 was read.** "Each text that the no left out" includes the sentences beside a list, if the no left out the whole record. Without this, `RefusedTextTest.theSentenceOfARefusedTextIsNotGivenWithAnotherText` (an existing test, not in the plan's table) was red: there only a new sentence above the list was refused, and the list without it returns without a question. The test is unchanged. `aSentenceAboveTheListCanBeWhatWasRefused` has both cases: the sentence was new (no question), or it had counted (Kiblet asks). At a missing file, both the last report and the newest text must have had nothing new.

**Random model.** It looks back whether each text of a no had counted or got a yes before. Two new steps reach the ruling and B3, and the fixed seed must reach both. It has no sentences above a list, so that part is covered by the stories only. 6,000 fresh sequences agreed with the final code.

**Each rule taken out**, in a copy: B3 and ruling 3 each turn their story and both random tests red. The sentences beside the list, ignored or always taken as new: only the stories are red. The rule for two decisions with the same words, from the last round: only its story is red. Restored, all green.

**`./gradlew verify`**: green, once, 230 s, 4,085 tests, 1 skipped, none failed. SonarQube itself, the measurement and the run with real servers were not repeated.
