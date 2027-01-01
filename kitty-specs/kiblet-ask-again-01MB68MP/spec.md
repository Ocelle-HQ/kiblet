# Mission Specification: Kiblet ask again: a refused text never counts again without the owner

**Mission Branch**: `feat/kiblet-ask-again`
**Created**: 2026-12-31
**Status**: Ready, after the squad
**Input**: [Issue 37](https://github.com/Ocelle-HQ/kiblet/issues/37). Baseline: `main` at `084a9e5`.

## Intent

Kiblet asks the owner when it is not clear whether a decision record counts. After a no, the text can count again without a word: somebody repairs the status line, another record changes, a missing file comes back, or the source gets another name. Then the files are clear, and Kiblet asks nobody. Agents get the text that the owner refused.

- **Actor**: the owner; agents that read the reports of a project.
- **Trigger**: a reading in which a text that the owner refused would count.
- **Outcome**: Kiblet asks first. Agents do not get the text until the owner has answered.
- **Rule that always holds**: the same text (FR-002) never counts again without the owner knowing it, except in the ways that are named as open below.

The issue is the confirmed brief; there was no discovery interview.

## Domain Language

| Term | Meaning |
|---|---|
| **A no** | The owner's answer "left out" to a question about a record or about some of its decisions. |
| **Refused text** | The words of the decisions that a no left out, as long as no later yes to them came. For a record without a list: the words of its section "Decision". Only a no refuses. A yes to a missing file is a yes to the words of the last report and to nothing else. |
| **The same text** | Fixed in FR-002, with the return of FR-005 going first. |
| **Would count** | Without the no it would count, by its files or by an older yes. |
| **Sibling source** | Another source with the same project setting (the same project, or both for all projects) whose answers this source uses: one over the same address, branch and folder, or one that is no longer configured. A source open to public projects has fewer: of the configured ones only those that are open too, and of the others only those over the same address, branch and folder. |

## Decisions

- **BD-1** (operator, 31 December 2026): Kiblet asks again. Until the answer, agents do not get the text. It costs one extra question, also when the repair was meant well. It also holds after a change of the source.
- **BD-2** (operator): agents never approve, projects stay apart, the owner sees everything.
- **BD-3** (orchestrator of the programme, DM 01MB68NVZF411EA7QMET1RX9H7; the operator is told and may turn it): only sibling sources share answers. After a change of the *project* of a source the old no is not used: a question or a missing report would tell one project something about another. The guide names it with the way out: write "Withdrawn." in the file first.
- **BD-4** (orchestrator of the programme, after the landing review; the operator is told): unrelated repositories that are both configured do not share answers. A public project notices nothing of a source that is closed to it. Kiblet does not store whether a source that is gone was closed. So an open source that gets another address, branch or folder does not use its old no; the way out is to close it, move it, answer, and open it again; a refused record without a question at that time is withdrawn in its file. A source that was closed and is opened now keeps its old no: the project can read these files itself.

## Ways in which a no stops counting on `main`

| Way | Closed by |
|---|---|
| V1 The status line, or a sentence that was unclear, is repaired | FR-001, FR-002 |
| V2 Another record made it unclear and no longer does | FR-001 |
| V3 The file was missing at the no and comes back, also with an older yes | FR-001 |
| V4 The list is numbered anew | FR-002 |
| V5 Name, address, branch or folder of the source changes, or a second source reads the same files | FR-004, except V13 and V14 |
| V6 The project of the source changes | open (BD-3), named in the guide |
| V7 The record gets another number | open, named in the guide |
| V8 A word of the refused text is changed, or a sentence is added | a new text, treated as today, named in the guide |
| V13 An open source gets another address, branch or folder | open (BD-4), named in the guide with the way out |
| V14 Two configured sources over another branch or folder of one repository | open (BD-4), named in the guide |
| V15 The owner says yes to a longer text with the refused one in it, and later the rest is removed | open: the yes was about these sentences too; named in the guide |
| V16 The whole record was refused, and later its list changes: what already stood beside the list | open, named in the guide |
| V17 Two decisions that were refused at different times are joined | open, named in the guide |
| V18 A decision without a sentence that can be read | open, named in the guide |
| V9 A sibling, or an old database, already gives the text | open until the next good reading of that source: a commit or a start of the server; named in the guide |
| V10 A second source over the same files has another project setting, also "all" beside one project | open (BD-3), named in the guide |
| V11 A refused sentence leaves the decisions: it moves beside the list or to another section | open, named in the guide |
| V12 Today's rules cannot read a stored text | open, named in the guide |

## User Scenarios & Testing

### User Story 1 - A refused text would count again (Priority: P1)

1. **Given** a no to a record whose statuses disagree, **When** only the status is repaired, **Then** Kiblet asks one question about it, and no agent gets anything of the text before the answer.
2. The same **when** another record no longer makes it unclear, and **when** a missing file comes back.
3. **Given** a no to one decision of a list, **When** that decision would count again, **Then** the question is about that decision only, and the others count as before.
4. **Given** the new question, **When** the owner says yes, **Then** the text counts and no later reading of this source asks about the same text, unless a sibling gets a later no to it. **When** the owner says no, **Then** it stays out, and no later reading of this source asks about it until its words or the reasons change.

### User Story 2 - The source is changed (Priority: P1)

1. **Given** a no, **When** the source gets another name, address, branch or folder, **Then** the first reading asks about the refused text, also if its files are clear.
2. **Given** such a source and a record of which one decision was refused, **Then** agents get only the words of the decisions that count until the owner has answered.
3. **Given** two sources of different projects, **Then** neither the questions nor the reports of one depend on an answer for the other.
4. **Given** two configured sources over different files with the same project setting, **Then** the same holds.
5. **Given** a source that is closed to public projects and an open one, also over the same files, **When** the closed one gets a no, **Then** a public project gets the same as without it.
6. **Given** a no in a closed source, **When** the source is opened, also under a new name, **Then** the no still holds.

### User Story 3 - No needless question (Priority: P1)

1. **Given** a text that counted, then a changed text that got a no, **When** the record returns to the text that counted, **Then** there is no question.
2. **Given** a list of which one decision was changed and then all were refused, **When** the whole list returns to what counted, **Then** there is no question. If each text that the no left out had counted before, Kiblet asks: the no was about exactly these words.
3. **Given** a refused record, **When** its decision gets new words, **Then** it is treated as on `main`.
4. **Given** a record without a no in the source and its siblings, **Then** Kiblet asks exactly what `main` asks.

### User Story 4 - An old database (Priority: P1)

1. **Given** a database of `main` in which a refused text counts again, **When** the new Kiblet has read the source, **Then** it has asked. Nothing of the database is changed for it but new entries.

### Edge Cases

- **Return or repair?** The record counted, only its status broke, the owner said no, and the status is repaired. The file is then what it was before. But the owner said no to exactly these words, so this is the first criterion: Kiblet asks. A return is without a question only if the refused text was another one than the text that counted.
- No, yes, no and yes about the same words: the last answer counts.
- A no to the whole list, later a yes to one decision: the others stay refused.
- A refused text and a new reason at the same time: one question with the reasons.
- A yes to a missing file is about what agents had by the last report, not about a newer refused text. A no to a missing file is about both.
- Two sibling sources ask for themselves, as today. A yes in one ends only "left out before" in the other. It answers no question there: an own no stays while its question is the same, as on `main`.
- A no in a sibling also holds for a source that gave the same text before. Else a name that is changed and changed back would lose it.
- A refused decision is joined with another one or moves into another one: that one is then the refused text.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Priority | Status |
|----|-------|-------------|----------|--------|
| FR-001 | Ask first | If a decision would count and its text is refused, it waits, and the owner gets a question. Each question about a refused text that would count says that it was left out before, also in a changed source with other reasons. | High | Open |
| FR-002 | The same text | A text is recognised after a repair of the status, title or other sections, after a move within the decisions, after a removal of sentences, and under another number of the list. In short: it has no sentence that the section "Decision" did not have at the no, and at least one refused sentence: one of a decision that this no left out, and of none that counted beside it. A decision that is word for word one that the no left out is always the same text. Marks of form, such as emphasis or strike-through, are no part of a text. A code block and the target of a link are part of a text. A decision with any other sentence is a new text. | High | Open |
| FR-003 | The last answer | What the last answer of the source and its siblings about a text said decides whether it is refused. A yes covers only sentences that its text has; it takes them out of each earlier no, and a no ends when nothing of it is left. | High | Open |
| FR-004 | Sibling sources | FR-001 to FR-003 also use the answers of sibling sources to the record of the same number. No other source has any influence, also not on what is missing in a report. A public project notices nothing of a no in a source that is closed to it. | High | Open |
| FR-005 | A return | This goes before FR-002. A decision, or a whole section "Decision", that is word for word one that counted, in the source or a sibling, counts again without a question. It must have counted before the no or by a later yes, and the last answer about exactly these words, or this section, must not be a no. A returned section brings back a decision only if each no to it was about more than its own words: no other decision counted beside it, and at least one text that this no left out had not counted before. A text without a list that comes back as a list is no return. | High | Open |
| FR-006 | Agents wait | No answer to an agent has words of a refused text that does not count, with or without an open question, and also if only a sibling has the no. A reason does not quote a record that got a no in the source or a sibling. | High | Open |
| FR-007 | Few questions | One question for each record at most. No question that `main` would not ask about a record without a no in the source and its siblings. None again in the same source about a text after its answer while its words and reasons stay, unless a sibling gets a later no. | High | Open |
| FR-008 | Old databases | What was refused is read from the stored answers and texts. | High | Open |
| FR-009 | The owner's interface | No address, field or value of a field with fixed values changes. The question has a new reason in words. | High | Open |
| FR-010 | Guides | `docs/sources.md`, `docs/approving-app.md`, `docs/agents.md`, `docs/adapters.md`, `docs/operating.md` and `openapi/owner.yaml` say what is true, with the ways that stay open. | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Reading | With 2,000 records of 14 KB, each with 5 old answers, and 256 MB for Java, every reading ends. An unchanged folder, or one with a few changed records, takes at most about twice as long as on `main`, also with 8 sources. The worst case, all records repaired at once, is in the guide with its time. Measured in the pull request. | Performance | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | No migration | No new table, column or index; no stored row is changed. | Data | High | Open |
| C-002 | Projects apart | The store gives a reading only what was kept for sibling sources. | Privacy | High | Open |
| C-003 | Storage port | A change comes with shared tests, the example adapter and `docs/adapters.md`. | Technical | High | Open |
| C-004 | Left alone | `propose_rule`, its texts and the store of rules do not change. | Scope | High | Open |

## Success Criteria

- **SC-001**: each criterion of issue 37 has a test, named in the pull request; each of V1 to V5 has one that is red on `main`.
- **SC-002**: random histories with yes and no, read after each step, find no refused text (FR-002) that counts without a later yes or a return, and no question that `main` would not ask about a record without a no.
- **SC-003**: the new server opens a database that `main` made, in which a refused text counts again. After the first good reading it has asked, and an agent gets nothing of the text over MCP.
- **SC-004**: `./gradlew verify` is green, and `./gradlew weekly` once.

## Out of Scope

A list of answered questions; one answer for many records; telling an agent why a record waits; a record with another number.

## Assumptions

- Kiblet cannot tell a source that was removed from one that was moved. So the answers of a removed source count for the closed sources with the same project setting, by record number and words, also if its repository was another one.
- Many records that are repaired at once give one question each. The interface has one answer for each record, and it stays as it is.
- Another number makes another record for Kiblet, with or without the same words. A copy can be meant as a new decision, and the new record never got a no. So this way stays open.
