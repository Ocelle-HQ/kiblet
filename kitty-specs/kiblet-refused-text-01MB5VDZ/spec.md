# Mission Specification: Kiblet refused text: agents never get what the owner refused

**Mission Branch**: `feat/kiblet-refused-text`
**Created**: 2026-12-31
**Status**: Ready, after the squad
**Input**: [Issue 20](https://github.com/Ocelle-HQ/kiblet/issues/20). Baseline: `main` at `5a6a737`.

## Intent

An approved decision record can change without a new record that replaces it. Kiblet then asks the owner whether the new text counts. After a no, agents that had a report of this record get another one: it no longer counts. That report quotes the text that was just refused, and an agent could follow it.

- **Actor**: an agent that reads the reports of its project; the owner who answered.
- **Trigger**: the owner says no to a question about a record.
- **Outcome**: agents hear that the record no longer counts and where it is, and get nothing of the refused text.
- **Rule that always holds**: the owner sees the whole text with the question, and after the answer in every report that the owner's list has, as on `main`.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning |
|---|---|
| **A no** | The owner's answer "left out" to a question about a record, or about some decisions of it. |
| **Refused record** | A record that ever got a no, to all of it or to a decision. It stays one, also after a later yes. |
| **Refused text** | The words that a no was about, while they do not count. |
| **Counts** | As in `docs/sources.md`. A record with a numbered list counts by decision. |
| **Words** | Title, headings, text and decisions of a record, and sentences quoted from it. Its number, source, file, revision and link are not words. |

## Decisions

- **BD-1** (operator, before this mission): after a no, agents hear that the record no longer counts and get nothing of the refused text. The owner still sees it.
- **BD-2** (operator, before this mission): agents never approve; projects stay apart.
- **BD-3** (orchestrator of the programme, as the consequence of BD-1; the operator is told and may turn it): when a no was about one decision and others still count, agents get which decisions count and the words of only those. No title, no other section, no whole file. A few words say that other parts are left out because not every decision of the record counts.
- **BD-4** (orchestrator of the programme): when Kiblet asks does not change here. So a refused text can count again without a new yes, for example when the record is repaired so that nothing is unclear any more. Then it is shown like every text that counts. This is a known limit, named in the guide and in the pull request; a rule made from it still needs the owner's yes.
- **BD-5** (orchestrator of the programme, before the pull request): a no holds for the source that asked. It does not go with a source whose name, address, branch, folder or project is changed, nor to a second source over the same files, as `main` works for every new source. After such a change the owner answers again; until then agents can see the refused text if another decision of the record counts. Where the reason of the question is no longer in the files, Kiblet does not ask again, and the text counts. A known limit, named in the guide and in the pull request.

## Where refused text can reach an agent today

| Way | Today | Closed by |
|---|---|---|
| W1 The list of reports | the title | FR-001, FR-003 |
| W2 One report, by its identifier | title, headings that differ, decisions, whole text | FR-001 |
| W3 A report that waited when the owner said no | held back while the question is open; it can come back after the no, with the text. Or, on a list, it was listed all the time and stays so after a no to one decision | FR-001 to FR-003 |
| W4 A record of which one decision was refused | the whole text, also of the refused decision, in this and each later report | FR-003 |
| W5 A later report, after the record changed again | names headings that stood only in the refused text | FR-004 |
| W6 The report of another record that a yes let count | quotes a sentence of the refused record as the reason why it was unclear | FR-005 |
| W7 A next part (`more`) asked after the no | made anew from what is shown now, so closed with W2 | FR-001 |
| W8 `record_done`, a repeat, a refusal, an error | never had words of a record | stays so, FR-006 |
| W9 `get_rules`, proposals, exceptions, the charter | only what an agent proposed or the owner wrote; they do not read records | stays so, FR-006 |
| W10 The link and the file | lead to the repository; the issue wants them | not closed, see Assumptions |

## User Scenarios & Testing

### User Story 1 - A no hides the text (Priority: P1)

**Independent Test**: let a record count, change it so that Kiblet asks, say no, and read every answer that an agent can get.

1. **Given** a record that counted and changed, **When** the owner says no, **Then** the next report names the record, says that it no longer counts and where it is, and has no word of it.
2. **Given** a source for all projects, **When** the owner says no, **Then** the same holds for each project.
3. **Given** a report that waits, **When** the owner says no to the same record, **Then** no answer gives the refused text any more while it does not count, also when the record is replaced or changes again later.
4. **Given** a database of the version before with such reports, **When** the new Kiblet starts, **Then** agents get no refused text, and nothing in the database was changed for it.

### User Story 2 - What counts again is shown again (Priority: P1)

1. **Given** a refused record, **When** all of it counts again, because the owner says yes to it or because it changes back to a text that counts without a question, **Then** the report has its whole text, and nothing that stands only in refused text. A text that needed a yes before gets a new question first, as on `main`.
2. **Given** a no to one decision of a list, **When** an agent reads the report, **Then** it gets what BD-3 says, also from a report that it could list before the no.
3. **Given** a record that was never refused, **Then** its reports are as before, word for word, also while a question waits.

### User Story 3 - The owner sees everything (Priority: P1)

1. **Given** a question, **Then** the owner gets the whole text with it.
2. **Given** a no and a report of the record in the owner's list, **Then** that report still has the whole text.

### Edge Cases

- The file is gone and the owner says no to that question: the record is refused too, although its text is an old one that counted.
- A refused record is replaced by another later: its text stays hidden, although its newest entry no longer shows that there was a no.
- A decision was refused, a later text without it waits, its file goes and the owner says yes: agents get an older text again, and the refused decision in it stays hidden.
- The refused record never had a report, so no project has heard of it, and another record quotes it (W6).
- A stored text that today's rules cannot read: no words of it are given for single decisions.
- A yes to a missing file leaves out decisions that still waited. That is not a no.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | No words after a no | If no decision of a refused record counts, its report gives agents the record's number, that it no longer counts (or, while a decision waits, only that it has changed), how each decision stands by its number, and its source, file, revision and link as `main` gives them to this project. The number of a record that replaced it stays. It has no title, no heading, no words of a decision, no reason why it was unclear and no text, and does not offer the link as a source for a proposal. The list of reports has no title for it. For a record without a list, the record is the one decision. The line of the whole record beside a list decides nothing here. | High | Open |
| FR-002 | By what was answered | Whether a record is refused is read from the answers that are stored, not from the state of its newest entry. So it holds for reports from before the no, for reports of the version before, and after later changes. | High | Open |
| FR-003 | Some decisions count | If some decisions of a refused record count and others do not, for whatever cause, agents get how each decision stands and the words of only those that count (BD-3), in the plain form in which Kiblet compares them, without emphasis and list marks. There is no title, also not in the list of reports. A decision counts here only if it does so in the entry whose words are shown and in the newest one; if the newest one has no such decision, it stands there as the whole record does. Text beside the numbered list belongs to no decision and is left out. Reasons keep their kind, and a sentence only if it comes from another record that is not refused. | High | Open |
| FR-011 | All of it counts | If the whole record and each decision of the entry that is shown count, agents get its whole text and title, also of a refused record. FR-004 and FR-005 still hold. | High | Open |
| FR-004 | What differs | What a report of a refused record says about differences names only what the shown words contain. A report `NEW` of a refused record names no differences. | High | Open |
| FR-005 | Sentences of a refused record | A reason that comes from another record that is refused is given without its sentence: the kind of reason and the number of that record stay. | High | Open |
| FR-006 | Other answers | No other answer to an agent, and no charter, gives words that Kiblet read from a record. | High | Open |
| FR-007 | Never refused | Every answer about a record that never got a no, and that quotes no refused record, is what `main` gives, also before an answer. | High | Open |
| FR-008 | The owner | The owner's questions, reports and sources are what `main` gives. | High | Open |
| FR-009 | Say why | A report with fewer words says in a few words that the other parts are not shown because not every decision of the record counts, or nothing of it, and that an agent must not take them from the file as decided. It does not say who answered, when or how often. | Medium | Open |
| FR-010 | Guides | `docs/agents.md`, `docs/approving-app.md`, `docs/sources.md`, `docs/adapters.md` and `openapi/owner.yaml` say what is true after the change. | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Reading | To list the reports, the store reads of each record the text of no entry but the newest and the last with a report. | Performance | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | No migration | No new table, column or index, and no stored row is changed. | Data | High | Open |
| C-002 | Projects apart | A project learns of a no only for records of its own sources and of those for all projects. The core decides what is shown. | Privacy | High | Open |
| C-003 | Storage port | The port gives a project which records of its sources are refused, also those without a report. That comes with shared tests, the example adapter and `docs/adapters.md`. | Technical | High | Open |
| C-004 | Left alone | `propose_rule`, its texts and the store of rules do not change. | Scope | High | Open |

## Success Criteria

- **SC-001**: each acceptance criterion of issue 20 has a test, named in the pull request, and each way W1 to W7 has one that is red if the way is open. W8 and W9 are shown by what they read.
- **SC-002**: random histories of a source, with yes and no, find no word in a report to an agent that stands only in text that was refused and does not count now. For records that were never refused they still find the whole text, as on `main`.
- **SC-004**: `./gradlew verify` is green, and `./gradlew weekly` once.
- **SC-003**: a database that `main` made, with a report after a no, is opened by the new server, and an agent gets no refused text over MCP.

## Out of Scope

Text that an agent received before the no; the text of rejected proposals; a list of answered questions for the owner; what agents get of a record that was never refused while a question waits; when Kiblet asks.

## Assumptions

- Kiblet knows a decision by its number, and `docs/sources.md` says never to number a list anew. If somebody does, refused words can stand under a number that counts. The same holds for a file that gets another record number: to Kiblet it is a new record. That is part of the limit in BD-4.
- The file name can have words of a title in it. The revision and the link can lead to exactly the refused text. The issue wants the place of the record, so they stay.
- A record that was refused once keeps the narrower form of FR-003 to FR-005, also years later, also for a decision that waits or was replaced. It costs an agent some context, never the text that counts as a whole.
- The same file read by two sources with other settings is two records, each with its own answer, as today.
