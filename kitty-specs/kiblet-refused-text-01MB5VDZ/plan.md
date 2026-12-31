# Implementation Plan: Kiblet refused text: agents never get what the owner refused

**Branch**: `feat/kiblet-refused-text` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-refused-text-01MB5VDZ/spec.md`

**Basis**: `main` at `5a6a737`. Work happens on `feat/kiblet-refused-text` and goes into `main` by one pull request.

## Summary

Nothing that is written changes. The store tells a project which records of its sources ever got a no. With that, the core takes the words out of a report before a project gets it. The owner's side does not pass there.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: SQLite as it is; the storage port gets one question ([contracts/refused-records.md](contracts/refused-records.md))
**Testing**: JUnit, shared store tests, random readings, a database made by `main`
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Constraints**: no migration (C-001); `propose_rule` and the store of rules stay as they are (C-004)

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | an answer is read, never made | pass |
| Core free of Spring, storage, I/O | PD-1, PD-2 | pass |
| Projects apart, nothing revealed | PD-1: only sources of the asker or of all projects | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-6 | pass |
| Public repository | made-up records only | pass |

## Decisions

- **PD-1 One question to the store.** `ProjectView.refusedRecords()` gives, for each source that the asker may see, the numbers of the records that ever got a no. `VisibleReport` stays as it is: it has only records with a report, and a refused record without one can be quoted too (W6). Rejected: a mark in the text of the standings, because older entries do not have it; judging by `LEFT_OUT`, because later entries lose it and a yes to a missing file also makes it.
- **PD-2 The words are taken out in the core, on the way to a project.** `Records.reports` makes each report as today and then passes it through a new class `Withheld` in `core`. `Records.sources`, the owner's way, does not. `Withheld` also gets whether the shown words are those of the newest entry (`sameWords` in `waiting`), because the finished report no longer says it. So no server code can forget it, and entries are written as on `main`.
- **PD-3 Three forms of a report of a refused record.** *Counting* is a decision that is `COUNTS` in the entry that is shown and in the newest one, where a decision that is not there stands as the whole record does; for a record without a list, the record itself.

| Form | When | Title, text | Decisions | What differs | Sentences of reasons |
|---|---|---|---|---|---|
| whole | every decision counts | yes | as on `main` | `NEW`: nothing. Else only sections and decisions that are in the shown text | of this record, only if the shown words are those of the newest entry; and of records that are not refused |
| part | some count | no | as on `main`; one that counts also with its words | `NEW`: nothing. Else only the numbers of decisions that count, and how decisions stand | only of other records that are not refused |
| none | none counts | no | as on `main`, without reasons | nothing | none |

  One rule stands behind the first row: what comes from another entry than the one that is shown is given only if it belongs to the shown words. The reasons come from the newest entry, and the text can be older.

  A reason that loses its sentence keeps its kind. It keeps the number only if that is another record.

  The form comes only from how the decisions stand, never from whether words are there. Words of a decision are given only if today's reading of the shown text finds the same decision numbers as its stored standings; else the form *part* has none.

  A report of a record that is not refused changes in one thing: a sentence of another record that is refused goes, its kind and number stay.
- **PD-4 Types.** In `WaitingReport.Shown`, `title` and `text` become `Optional`; both are there or neither. `Decision` gets `Optional<String> words`, filled only in the form *part*. The comment of `Why.number` changes: a number can be there without a sentence. The owner's types stay complete: where the owner's side reads them, a missing one is a mistake in the program.
- **PD-5 What an agent reads** (`RecordTools`). List: without a title, "Its source:" and only the source. Report: `Decision 1 says:` and the words as quoted text; without title and text one line why. For *part*: "Not every decision of this record counts. Only decisions that count are given here with their words; the title and the rest of the text are not shown. The file can still have them: do not take anything else in it as decided. The words are given without the marks of lists and tables. If their meaning is not clear, ask a person before you propose a rule." This is true with and without words of a decision. For *none*: "Nothing in this record counts, so its title and text are not shown. The file can still have them: do not take anything in it as decided." In the form *none* the link is called "Link:". A report without title and text is *part* if a decision counts, else *none*. A reason with a number and no sentence: "It comes from ADR-3. Its sentence is not shown."
- **PD-6 Tests.** See the table below. First the red ones, on the code of `main`.

| Way or requirement | Test |
|---|---|
| W1, W2, FR-001, FR-009 | core: the report after a no, for a source of one project and of all, two projects; server: the answers of the tool `waiting_records`, whole answer compared, for *none*, for *part* and for the list without a title |
| W3, FR-002 | a report that waited, held and listed again after a no; one listed all the time on a list; a refused record that is replaced later |
| W4, FR-003 | one decision refused, in this and in a later report after another decision changed; a decision refused and then replaced; the story with a missing file of the spec; a missing file and a no; a stored text whose decision numbers are read otherwise today, or not at all; a text beside the list; every decision left out while the line of the whole record counts |
| W5, FR-004 | a heading only in the refused text, then a later yes and a return. A sentence of the record itself, without a list and above a list: text 1 counts; text 2 with "This decision is superseded." gets a no; text 1 comes back; text 2 comes again; the file goes; a yes. Agents get text 1 and the kind of the reason, not the sentence. A report `NEW` in the form *part* names nothing that differs: decisions 1 and 2 count; a sentence above the list gets a no; it moves into decision 2, and decision 1 gets new words |
| W6, FR-005 | a new record is refused without ever having had a report, and quoted by a yes to another one; server: the whole answer has the number and not the sentence |
| W7 | `more` from before the no gives the beginning again, without the text |
| FR-007, FR-008 | the present tests stay as they are for records without a no; the owner's list after each story has the text |
| FR-011 | later yes; return to a text that counts by itself; the limit of BD-4 |
| SC-002 | `RandomReadingsTest`: title, a heading, the words and the record's own sentence say from which text they are; every string of a report is looked at (title, text, words, names that differ, sentences); for a refused record none of a text that does not count, else the whole text as today. The mark of a decision goes with its words, so that a moved decision is still found, and the model follows a question whose sentence changed. The fixed seed must reach a yes without a file after a no to the same words, if needed by a step of its own |
| SC-003 | a store test with entries as `main` wrote them; by hand the database that the server of `main` made |
| NFR-001 | the store test that no text is read asks also `reports()` and `refusedRecords()` |
| the port | shared tests, and a broken store for each promise that a store can break; steps of SQLite do not grow with the records of others |

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `RandomReadingsTest.checkListed` | asks for the whole text only if the record was never refused or all of it counts | the same assertion for these; a new one for the others |
| `RandomReadingsTest`, where the told text is kept and expected (lines 581, 667, 687) | the model keeps the text of the document at the time of the report, not that of the agent's report | the same text, from a source that is not narrowed |
| `RecordsTest` 366, 678; `ReadingDeskTest` 380, 397; `SourceStoriesTest` 385; `QuestionAddressesTest` 146, 162, 174 | they compile but fail: the expected text is compared with an `Optional`, so they unwrap it | the same values; none is made weaker |
| tests that make a `Shown` or `Decision`, or read title and text | the new types | the same values |
| implementers of `ProjectView` in tests | the new method | none |
| `ProjectQuestionTest`, `SourceRecordsTest` | the new question is counted and asked for its index too; the first count has a refused record in each source | the same limits, now also for the new question |
| `BrokenStoresTest` | new cases, and new entries where a new shared test also fails for an older broken store | the lists stay exact; no expected failure is taken out |

## Sentences that become false

`docs/approving-app.md`: "Leaving out does not hide the text", "agents get it together with these reasons", "agents get the new text, marked as changed", "With `earlierText`, agents get that text". `docs/sources.md`: the sentences of a reason after a yes; there also the known limit of BD-4 with its three causes: the record is repaired, its list is numbered anew, or it gets a new number. `docs/agents.md`: *Decision records*. `docs/adapters.md`: the table of promises, and a note at the upgrade: `ProjectView.refusedRecords` is new; an adapter without it does not build, and an old build starts, but `waiting_records` fails. `openapi/owner.yaml`: `leaveRecordOut`, `treatRecordAsAccepted`, `unclear` of a report, `earlierText`. Only descriptions change, no address and no field.

## Risks

| Risk | Answer |
|---|---|
| A way was missed | the random readings mark every text; the run with the database of `main` looks for marked words in every answer |
| The owner's side loses text | it does not pass through `Withheld`; asked after each story |
| Issue 28 changes `ProjectView` at the same time | one method at the end of the part about reports; a conflict is only text |

## Implementation Concern Map

- **IC-01 All of it**: port, both stores, the example, core, words for agents, guides. One package: the port has one new question, and nothing is of use without the other half. Order inside: port and stores, core, words, guides.
