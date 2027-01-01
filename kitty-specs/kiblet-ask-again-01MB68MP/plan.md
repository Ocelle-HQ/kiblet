# Implementation Plan: Kiblet ask again: a refused text never counts again without the owner

**Branch**: `feat/kiblet-ask-again` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-ask-again-01MB68MP/spec.md`

**Basis**: `main` at `084a9e5`. Work happens on `feat/kiblet-ask-again` and goes into `main` by one pull request.

## Summary

At a reading, the core goes through the stored entries of each record that ever got a no, in the source and its siblings, and works out which words are refused now. A decision with such words gets one more reason, `LEFT_OUT_BEFORE`. It then waits and is asked about by the rules that exist. The storage port gets two questions for this. Nothing new is stored but entries.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: SQLite as it is; two new methods in `SourceChanges` ([contracts/past-records.md](contracts/past-records.md))
**Testing**: JUnit, shared store tests, random readings, a database made by `main`
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001; old texts are read one after the other, never all at once
**Constraints**: no migration (C-001); `propose_rule` and the store of rules stay as they are (C-004)

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | an answer is read, never made | pass |
| Core free of Spring, storage, I/O | PD-1 to PD-3 and PD-5 are in the core | pass |
| Projects apart, nothing revealed | PD-4: the store gives a reading only sources with the same project setting | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-7 | pass |
| Public repository | made-up records only | pass |

## Decisions

### PD-1 The same text

The **words** of a decision are the set of its sentences as a reader sees them, each with the targets of its links, and the lines of its code blocks. A full stop, question mark or exclamation mark at the end is not part of a sentence. Order and repetition do not count. A record without a list is one decision: its section "Decision".

A no keeps two sets: **section**, all words of the section "Decision" at the no, and **refused**, the words of the decisions that it left out, without those that also stand in a decision that counted beside it. It also keeps the exact words of each decision that it left out; without them a decision that shares its sentences with others would be forgotten. Words beside a list are only in **section**. Marks of form, also strike-through, are no part of a word. A sentence with struck-out words is a word of its own: a no to one form finds both, a yes to one ends only a no to that form, because these marks can turn the meaning. The no to an exact decision ends when each of its words got a yes since. Kept as it is: after a yes to a text with struck-out words, a part of it with these words is asked about once more.

A decision **is refused** if it has words, none of them is missing in **section**, at least one is in **refused** of the same no, and it has not counted (PD-2). So a repaired status, title or other section, a sentence that moves within the decisions or goes away, joined decisions and a new number in the list change nothing.

Not recognised, because it would be a guess, and named in the guide: a changed word, an added sentence, a place beside the list or in another section, a record with another number.

### PD-2 The last answer

A class `LeftOut` in the core goes through the entries of one record number in the order in which they were stored, those of the siblings among them:

| Entry | Effect |
|---|---|
| a yes | The words of each decision that the question was about and that counts now have **counted**. These words leave **refused** of each no before, and a no without such words ends. |
| a no | It is kept with its two sets. The words of each decision that it left out have no longer counted. The section with exactly these words is no return any more. If the no left some decisions counting, or if each text that it left out had counted before, no returned section brings back those that it left out: the no was about exactly these words. Sentences beside the list are such a text too, if the no left out the whole record. |
| a decision counts without a question | It has counted, unless it is refused at that moment. So a refused text that counts in a database of `main` is found. |

"Has counted" is kept twice: as the words of a decision, and, for the return of a whole list, as the words of the section with the decisions that counted in it. A section returns only with the same decisions: one that counted without a list brings back nothing as a list.

A yes or a no to a missing file is also about the decisions that counted in the last report of the same source, and about none that did not count there. A yes gives agents exactly these again, so only these have counted. A no refuses these and the decisions of the newest text that the question was about.

An entry that today's rules cannot read, or in which they find other decision numbers than its standings have, has no effect.

### PD-3 The reason `LEFT_OUT_BEFORE`

1. `ReadingDesk.next` gives this reason to each decision that is refused now, before it looks at any answer, whatever other reasons there are. It stays at each decision, also if all of a list are refused. It changes nothing in how a decision stands that its files or another record have ended.
2. The question is the same as before (`sameQuestion`) if it is so without this reason. The reason itself is compared only for a decision that has no other. If a question has only this reason, the two statuses are not compared. Decisions that have only this reason are compared by their words, without their numbers: the question is the same if each of them was in it with only this reason. So a no from before a repair does not answer, and a list that is numbered anew after a no gives no new question.
3. **An earlier yes is never used while a decision in question is refused**: the last answer about its words was a no, so the yes is older. The record gets a new question. An earlier no is used as today.
4. The reason is worked out anew at each reading and never goes on by itself (`goesOn` is false, as for `STATUSES`).
5. A record is not stored again if it differs from its newest entry only in this reason of decisions that count or are left out, and in the question that a yes has ended. Else each answer would make one more entry. For a decision that waits the reason is stored: the owner reads it. For one that has ended it can be missing after a start; no view shows it.
6. A missing file (`withoutFile`): the reason is worked out anew here too, at each decision that waits, and at the whole record if a decision that **counted in** the last report is refused now.
   - If this changes an open question, the record is stored again with the same question.
   - If the file is already missing, an earlier yes lets the record count, and a decision that counted in the last report is refused now, there is a new question: a sibling got a later no.
   - The question says "You left out the same text before." once, also if the question before it was answered, and only for a decision that counted in the last report: only this text would come back.
   - At the whole record of a list the reason is only there for a missing file, and `sameQuestion` leaves it out like `NO_FILE`.
7. The owner reads that the text, or a sentence in it, was left out before, here or in a source whose answers count here, that Kiblet therefore asks, and what a yes and a no do.

The kind is a new word in the stored text of an entry, at the end of `Cause.Kind`. This adds no layout of its own, but an older Kiblet cannot read such an entry. `docs/operating.md` says so: after this version, go back only with the backup.

Rejected: a mark in a new column (a migration, and old databases stay open); a comparison with only the newest entry (an old no is forgotten after one more change); a separate kind of question (changes the owner's interface).

### PD-4 The port

`SourceChanges` gets `leftOutRecords` and `past`. The core says which sources they cover, and the store itself keeps to those with the same project setting. Details in the contract.

Which sources these are, the core works out from the settings, once for each desk; `Records` uses the same rule for the reports:

| The other source, with the same project setting | Reader closed to public projects | Reader open to them |
|---|---|---|
| configured, same address, branch and folder | yes | only if it is open too |
| configured, anything else | no | no |
| not configured, same address, branch and folder | yes | yes |
| not configured, anything else | yes | no |

The past of a record is not read if file, text and reasons are the same as in its newest entry, and this desk has already compared that with the last entry of all these sources. Of what it found, the desk keeps only the identifier of that last entry: more was too much memory. It is set after the store has kept the reading.

The settings can change only at a restart, and an older no can then be new to the reader. So at the first reading after a start the past is left out only if the own newest entry is the last one of all, and nothing counts or waits, or what counts got a yes after each no. Kept as it is: a yes of a source that newly shares its answers is then overlooked for a record that was left out here a second time, until that record changes. It hides a text and gives none away.

### PD-5 What agents get while it waits

- `Withheld` treats a record as refused if its number ever got a no in the source of the report or in one whose answers this source uses (PD-4). So the three forms of the mission before hold for a changed source and for an older report. A report of which not all counts is then narrowed also if a sibling refused another text under this number. That is as it is within one source today, and the guide says so.
- A sentence of another record is left out by the same rule. `ProjectView.refusedRecords` has these sources, also those no longer configured. It has others too, and those are not used.
- `LEFT_OUT_BEFORE` is never among the reasons that a report gives, neither to a project nor to the owner.

### PD-6 The owner's interface

No address, no field, no fixed value changes. `openapi/owner.yaml` says in words when the question comes.

### PD-7 Tests

First the red ones, on the code of `main`. `SourceFixture` and `RandomReadingsTest` keep one desk for each source, as the server does; today they make a new one for each reading, and then no test would see what a desk remembers wrongly.

| What | Test |
|---|---|
| V1, criterion 1 | core: status repaired; an unclear sentence taken out of the decision, or moved out of the section |
| V2, V3, criterion 2 | core: the other record changes; the file comes back, with and without an older yes, with the text of the last report or a newer one; a text that had ended before the no to the missing file is no refused one |
| V4 | core: a list numbered anew, also after a no to the new question (no question), a decision inserted before, a clear decision added to a refused list, two decisions joined, a refused sentence moved into another decision; a sentence that two decisions share; a changed code block and a changed link are new texts |
| V5, criterion 3 | core: name, address, branch, folder one after the other, and a second source; the reason gone (ADR-2 replaced ADR-1, a no, ADR-2 deleted, new name); one refused decision beside one that counts: agents get only the other, also if the refused one waits for another reason or is replaced; renamed and renamed back |
| Two sources, one desk each | a yes in one, a later no in the other, and the other way round, each seen at the next reading; an own no stays; the last report of a missing file is that of its own source; a file is missing here with a yes and the sibling gets a no: a new question and nothing for agents; the sibling's no comes first and then the file goes: the question says it |
| BD-4 | core: each row of the table in PD-4, for the question and for what a public project gets; a closed source over the same files that is opened, also under a new name; a restart with other settings after which an old no is new to the reader |
| BD-3, C-002 | core and shared store tests: another project, and a project beside "all", in both directions: no question, no missing report, no missing sentence, nothing from the two new methods |
| Criterion 4 | yes, then readings with other changes, a new name, a repaired status: no question. No, then the same |
| Criterion 5, FR-005 | return of one decision; return of a list of which a decision stands in both texts; no return after a no to one decision; a text that `main` let count after the no is no return; a status-only change asks |
| Criterion 6 | one new sentence; a new decision beside refused ones |
| FR-001 | one question with the new reason and others, in the own and in a changed source |
| FR-003 | no-yes, yes-no, no-yes-no, a no to all and a yes to one |
| FR-006 | a sentence of a record that only a sibling refused; no report has the new reason |
| Criterion 7, SC-003, V12 | core and store tests with entries as `main` wrote them, one of them with a text that cannot be read today; by hand the database that the server of `main` made |
| FR-007 | no question that `main` would not ask for records without a no; one question for a record with several refused decisions; nothing is stored twice |
| FR-009 | server: the question over the web with its new words, checked against the file |
| SC-002 | `RandomReadingsTest`: its model knows the refused words and expects a question; a sibling and a changed name join the steps |
| NFR-001 | measured before and after, by hand; a store test that `leftOutRecords` reads no text; `ProjectQuestionTest` counts the steps of both new methods with many records of others |
| the port | shared tests, a broken store for each promise |

V9 stays open and has no test: it is in the guide.

### PD-8 Guides and comments that change

| File | What |
|---|---|
| `docs/sources.md` | *Settings* (a change makes a new source: a no still holds, except after a change of the project); *When Kiblet asks a person*; the reasons after a yes; *After a no*: siblings, when Kiblet asks again, what the same text is, the open ways V6 to V18 each with its way out, and which sources share answers; "A no holds only for the source that asked" goes; "To make a no last" is the way out for the open ways |
| `docs/approving-app.md` | *Questions about records*: when Kiblet asks again; what leaving out does, also for siblings; `unclear` can be empty after a yes to only this reason |
| `docs/agents.md` | *Decision records*: a no also in another source with the same project setting |
| `docs/adapters.md` | what a reading sees, the table of promises, the upgrade |
| `docs/operating.md` | going back needs the backup, also if the layout is the same |
| `openapi/owner.yaml` | only descriptions: `leaveRecordOut`, `treatRecordAsAccepted`, the questions, `unclear`, `earlierText` |
| comments | `SourceChanges`, `Store`, `Cause`, `ReadingDesk`, `Withheld`, `RefusedTextTest` |

## Existing tests that change on purpose

| Test | Today | Then |
|---|---|---|
| `RefusedTextTest.aRefusedTextThatIsRepairedCountsAndIsGiven` | the text counts, no question | one question, nothing for agents; after a yes the assertions of today |
| `RefusedTextTest.aRefusedTextCountsWhenTheOtherRecordNoLongerMakesItUnclear` | the same | the same |
| `RefusedTextTest.aTextThatWasRefusedWhileItsFileWasMissingCountsWhenTheFileIsBack` | the same | the same |
| `ReadingDeskTest.aNoToAMissingFileEndsWhatWasGivenUntilTheFileIsBack` | the text counts when the file is back | one question, nothing for agents; after a yes the assertion of today |
| `RandomReadingsTest` | its model lets a repaired text count | its model asks |
| `SourceFixture`, `RandomReadingsTest` | a new desk for each reading | one desk for each source; the same assertions |
| `RecordToolsTest.everyStandingKindAndReasonHasItsWords` | compares the words of every kind of reason | one more line |
| `BrokenStoresTest` | the exact set of tests that each broken store fails | new broken stores, and new entries for older ones where a new shared test also fails; none is taken out |
| `ProjectQuestionTest`, `SourceRecordsTest` | steps and plans of the questions | also of the two new ones; the same limits |

The three tests of `RefusedTextTest` get names that say what is true now. Test doubles that only have to compile are not listed.

A test that is not in this table and turns red is a stop (H-1).

## Risks

| Risk | Answer |
|---|---|
| The old texts take too long under the lock | one read of a 14 KB text takes 0.3 ms (research R-2); the past of an unchanged record is not read (PD-4) |
| A return is taken for a repair or the other way round | both stories are tests, and the random model has both |
| Issue 28 changes `SourceChanges` or `ProjectView` at the same time | it does not touch sources; a conflict is only text |

## Implementation Concern Map

- **IC-01 The port**: two methods, both stores, the example (it keeps no order over several sources today and needs one), shared tests, `docs/adapters.md`. Files: `core/store/SourceChanges`, `kiblet-store-*`, `examples/memory-store`.
- **IC-02 Ask again**: `LeftOut`, `ReadingDesk`, `Records`, `Withheld`, `Cause`, `Standings`, `RecordTools`, guides, random readings. Needs IC-01.

One package for each, IC-02 after IC-01.
