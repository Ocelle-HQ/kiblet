---
work_package_id: WP04
title: Reports, questions, answers
dependencies:
- WP03
requirement_refs:
- FR-001
- FR-005
- FR-006
- FR-010
- FR-011
- FR-012
- FR-013
- FR-014
- FR-015
- FR-016
- FR-017
- FR-018
- FR-019
- FR-024
- NFR-002
- NFR-006
- C-001
- C-002
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T014
- T016
- T017
- T018
- T019
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ReadingDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WaitingReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/SourceView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Source.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReadingDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RecordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceFixture.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceStoriesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RandomReadingsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ReadingDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WaitingReport.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/SourceView.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Source.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReadingDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RecordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceFixture.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceStoriesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RandomReadingsTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerDeskTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP04: Reports, questions, answers

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

Each change of a record is reported once to the right projects, or a person is asked once. No reading can change a rule.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-4, PD-5, PD-6, PD-9 (core, random). Rules: all of [data-model.md](../data-model.md) up to "In SQLite"; [reading.md](../contracts/reading.md), 3.8; FR-005, FR-006, FR-011 to FR-018 of [spec.md](../spec.md). Table "What the core mission landed" in plan.md.

### T014: `Source`, `Kiblet`

`new Kiblet(store, clock, ids)` stays and means "no sources". A second constructor takes the configured `Source`s; two with the same `SourceKey` are a mistake of the caller. `forSource(SourceKey)` gives a `ReadingDesk`, or refuses with `UnknownSource`. Links come from `LinkForm` (WP02). Without a form the link is the address, the revision and the file.

### T016: `ReadingDesk`

`read(FolderAt)` and `failed(Failure)`. `Standings.of` runs before the store is called; all else happens inside one `change`. How a point stands and which reasons go on comes from WP03, except for a number without a file; the texts are written by `StandingsText`. Take the other tables of data-model.md as they stand: "One entry per change", "While no file gives the number", the table of questions, "Which report", "State of a source". The return value says what the log needs: reports, questions, new messages, whether a failure began or ended, and whether anything was stored. Identifiers are taken only for an entry that is stored.

### T017: Lists and answers

At `ProjectDesk`: `reports()` and `dealtWith(EntryId)`. At `OwnerDesk`: `sources()`, `dealtWith(EntryId)`, `answer(QuestionId, boolean)`. The work is in `Records`; the desks only call it. PD-6 says what each list holds and what each refusal is. Every list has a stated order. Each method has its refusals in its Javadoc in the order in which they are checked. An unknown project is refused first, as everywhere at that desk. A report that this project cannot list is `UnknownReport`, whatever the cause: other project, private source, held, replaced by a newer one, never existed. The Javadoc of `ProjectDesk` says what the time of a reply can show, as it does for rules. Add the new methods to `OneCallTest`.

### T018: A source never changes a rule

`SourceStoriesTest`: one test for each acceptance scenario of stories 1 to 4 except 1.5, which `SourceContract` tests, for 5.1 and for the edge cases of the spec that concern the core, named after them. In story 3 the rules, their versions and the history are compared before and after (SC-004). A reading cut off before the commit, by a store that throws at the end, and done again gives the same (NFR-002).

### T019: Random sequences

`RandomReadingsTest` as PD-9 "Random" says, with the seed handling of `RandomHistories`. What is expected comes from what the generator wrote, never from `Standings` or `Records`. After each step also: no decision that the generator left unclear counts without a yes, and no report of a record has the same words and standings as the report before it. Some records have no numbered list. It fails if a kind of step, report, reason or answer never happened. At most 3 seconds. Plant five mistakes and show that it notices them, among them: `HAD_REPLACED` is forgotten at the second reading; an answer survives a changed decision; a held report is lost.

## Definition of Done

- [ ] Every row of every table in data-model.md that WP03 does not test is a test; the sequences of 3.8 are read twice after each step, also after an answer.
- [ ] `new Kiblet(...)` with three arguments still works unchanged in all present places.
- [ ] Red shown for the five planted mistakes.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Build a small model of data-model.md of your own and compare long random sequences with the desks. Look for a report that is lost, doubled or shown to the wrong project; for a refusal that tells a project more than "unknown"; for a question whose answer is used for something it did not name.

## Activity Log


### WP04 done (implementer)

Files, all in lane-d. New: ReadingDesk, Records, WaitingReport, SourceView, source/Source; tests SourceFixture, ReadingDeskTest, RecordsTest,
SourceStoriesTest, RandomReadingsTest. Changed: Kiblet (second constructor, `forSource`), ProjectDesk (`reports`, `dealtWith`), OwnerDesk (three
methods at the end). Outside, as tasks.md allows: OneCallTest (new desk methods), StandingsTest (one test). No existing assertion changed.

Gates: `./gradlew --offline verify` green, 1 m 46 s. Core 1022 tests, 0 failed, 1 skipped (`RealRecordsTest`, no `-Precords`), lines 99.7 %,
branches 95.6 %. Store-sqlite 155, store-tests 56, server 17, checks 140. Afterwards only three long lines were wrapped in
RandomReadingsTest; `:kiblet-core:check` green again. RandomReadingsTest takes 2.7 s (60 fixed and 60 fresh sequences).
A throwaway run of 2 x 40,000 sequences on the final code: no difference from the model.

**Order of work.** The code was written before its tests, so no test was seen red against a missing method. Red is shown by planted mistakes
and by what the random run found.

| Found by the random run in my own code | Now a test |
|---|---|
| Yes to a missing file offered a whole record again of which no decision counted in the last report | `aYesToAMissingFileGivesNothingBackThatHadEnded` |
| Yes to a missing file replaced the last report, although its words had been in question | `aYesToAMissingFileOffersNoOtherWordsAlsoIfADecisionIsLeftOut` |

Planted in a copy, one at a time, 24 mistakes, all red. (R): the random run was red too. It has fresh seeds, so a rare case may need luck.

| Planted | Red |
|---|---|
| `HAD_REPLACED` forgotten at the second reading | R, `whatWasReplacedNeverCountsAgainByItself` |
| Answer survives a changed decision; a changed reason; changed statuses | R, R, `aQuestionAndItsAnswerHoldUntilWhatTheyAreAboutChanges` |
| Held report lost; held report still shown | R, R |
| Words compared without a file; a decision that left the text never ends | R, R (the two rulings) |
| Given point that waits forgotten; its end not reported | R, R |
| Yes without a file: everything counts; the whole of the last report counts | R, `aYesToAMissingFileGivesNothingBackThatHadEnded` |
| Missing file asked at every reading; its earlier question forgotten; new list not given | R, `anAnswerHoldsWhenTheFileComesBack`, `ifTheListIsNew...` |
| Setting for public projects ignored; mark of a held or hidden report; source not configured | RecordsTest |
| Second answer accepted; `failingSince`, `readSince` restart; identifier taken for nothing | RecordsTest, ReadingDeskTest |
| `!now...contains(cause)` removed in `Standings.goesOn` | only `theSameReasonsReadTwiceAreNotCountedTwice` |

The end of a given point was at first seen only by the random run; `aGivenPointThatWaitedAndHasEndedIsAChange` now asks for a new report.

Interpretations:
- "Same reasons without `REPLACED`": compared are the reasons of the points in question. A reason of a decision that is replaced anyway asks nothing again.
- After a yes without a file, if the kept words differ from the last report, no report is made at all, also if a given decision is left out by
  it. The last report waits again as it was. When the file is back, the end is reported.
- "A point counted or waited" includes the whole record: a file that is gone is asked about even if all its decisions were replaced.
- A report shows the newest text and place if the words are the same, otherwise the entry with the report.
- For the owner a report of a source for one project no longer waits when this project has dealt with it.
- `sources()` gives only configured sources, in the order given to `Kiblet`, also one that was never read.
- `NO_FILE` comes on top of the 20 reasons.
- A record that names a missing one is a question too (contract 3.4), so one deleted file can open two questions.
- Not in the random run: `MANY` (StandingsTest), a mark, a source that fails, a store that fails (`s1n6`).

### After review 1 (implementer)

Changed in lane-d, not committed. Core: OwnerDesk, Records, Reason, SourceView. Tests: OneCallTest, RandomReadingsTest, ReadingDeskTest,
RecordsTest, SourceFixture, ValuesTest. Outside, needed: RandomHistories in kiblet-store-tests (one more name in `NOT_BY_RULES`).

| Point | Done |
|---|---|
| A yes counts only for what was seen | `answer(question, seen, yes)`, `Reason.RecordChanged`, `Question.entry`. Order: `QuestionAnswered`, then `UnknownQuestion`, then `RecordChanged` |
| B-1, option (b) | the question about a missing file shows the reasons still open before it, and says what a yes does; `Question.yesGives`. What a yes does is unchanged |
| N-3 | `aFolderIsUnderstoodBeforeTheStoreIsCalled`, `anotherListIsAnotherQuestionAlsoWithTheSameWords` |
| N-5 | the random run compares the number of new questions, all reasons of every question, `about`, `yesGives`, and answers with an old `seen` |

Gates: `./gradlew --offline verify` in lane-d green, 1 m 49 s. Core 1037 tests, 0 failed, 1 skipped (`RealRecordsTest`), lines 99.7 %, branches
95.7 %. Store-sqlite 155, store-tests 56, server 17, checks 140. Throwaway run of 2 x 20,000 sequences: no difference; that was before
`yesGives` was added, which had only the usual 2 x 60.

Red first: the tests were written before the code, against stubs with the old behaviour. `seen`: 8 red (7 in RecordsTest and the random run).
B-1: 6 tests of ReadingDeskTest and both random tests. `yesGives`: `whatWasStillOpenIsAskedWithTheMissingFile` and both random tests; its
cases "empty" were green against the stub and are shown red by planted mistakes. The two N-3 tests were green at once, as the code was right.

Planted in a copy, one at a time, all red:

| Planted | Red (R: the random run too) |
|---|---|
| `seen` ignored | R, 4 in RecordsTest |
| `RecordChanged` before `QuestionAnswered` | OneCallTest, 3 in RecordsTest |
| Earlier reasons always shown; never shown | R, `whatWasAnswered...`; R, 3 in ReadingDeskTest |
| "Gives again" although nothing counted; "newer" never; always | R, ReadingDeskTest |
| `yesGives` with a file; although nothing counted; if only the form changed; the text shown | R, ReadingDeskTest |
| `Standings.of` inside `change`; decisions left out of `asked` | the two N-3 tests |
| A question that comes back counted as new | R, 2 in ReadingDeskTest |

Existing assertions changed:

| Where | Protected | Now | Red with |
|---|---|---|---|
| RecordsTest, closed question with an answer | it cannot be answered again | `QuestionAnswered` instead of `UnknownQuestion` | the old code |
| ReadingDeskTest `aFileThatIsGoneIsAskedAboutOnce` | the exact reason | with "A yes gives agents again ..." | "newer" always said |
| ValuesTest, list of reasons | no reason unnoticed | one more | an extra reason |
| RandomHistories, `NOT_BY_RULES` | every refusal is reached or named | one more | the name taken out |

Interpretations:
- If another reason of the points in question came, it is another question. The old one, never answered, is `UnknownQuestion`, not
  `RecordChanged`: the port gives no older entries. The same for a question that was open before its file was gone.
- If a report exists but nothing counted in it, the question says nothing of what a yes gives, as it gives nothing.
- If only the form or place changed since the report, a yes gives the newest text, which is the one shown: `yesGives` is empty.

**For WP07**
- `new Kiblet(Store, InstantSource, Supplier<UUID>, Collection<Source>)`: `IllegalArgumentException` for the same key twice.
  `new Source(SourceKey, boolean publicProjects, Optional<LinkForm>)`.
- `Kiblet.forSource(SourceKey)`: `Refused(UnknownSource)`. `ReadingDesk.read(FolderAt)` and `failed(Failure)` give
  `Outcome(stored, reports, questions, newMessages, failureBegan, failureEnded)` and pass `StoreFailed` on. Log "read revision" if `stored`.
- `ProjectDesk.reports()`, `dealtWith(EntryId)`. `OwnerDesk.sources()`, `dealtWith(EntryId)`, `answer(QuestionId, EntryId seen, boolean yes)`:
  send back `Question.entry()` as `seen`. After `RecordChanged` or `UnknownQuestion` show the questions again.
- Show `Question.yesGives()` next to `record()` if it is there. All texts and messages come unescaped.
