# Tasks: Kiblet source

Seven work packages: WP01; then WP02, WP05 and WP06 together; then WP03; then WP04; then WP07.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Property `records`, types of the source port | WP01 |  |
| T002 | Four new refusals | WP01 |  |
| T003 | Additions to the storage port | WP01 |  |
| T004 | `MemoryStore` | WP01 |  |
| T005 | `SourceRecordsContract` | WP01 |  |
| T006 | Four broken stores | WP01 |  |
| T007 | Fields, sections, the numbered list | WP02 | [P] |
| T008 | Normal form and what differs | WP02 |  |
| T009 | Sentences | WP02 |  |
| T035 | The form of a link | WP02 |  |
| T010 | What a record says about a replacement | WP03 |  |
| T011 | How each decision stands | WP03 |  |
| T012 | The fixed examples | WP03 |  |
| T013 | The real records | WP03 |  |
| T015 | The two texts | WP03 |  |
| T014 | `Source`, the way in | WP04 |  |
| T016 | `ReadingDesk` | WP04 |  |
| T017 | Lists, "dealt with", answers | WP04 |  |
| T018 | A source never changes a rule | WP04 |  |
| T019 | Random sequences | WP04 |  |
| T020 | Layout `0002` and the guard | WP05 | [P] |
| T021 | `SourceRecords` | WP05 |  |
| T022 | Cut-offs, kills, upgrade | WP05 |  |
| T023 | What a project's question reads | WP05 |  |
| T024 | The last time after a restore | WP05 |  |
| T025 | Two modules | WP06 | [P] |
| T026 | `SourceContract`, `MemorySource`, broken sources | WP06 |  |
| T027 | A local repository | WP06 |  |
| T028 | HTTPS: address, key, limits | WP06 |  |
| T029 | The copies | WP06 |  |
| T030 | `SourceSettings` | WP07 |  |
| T031 | `SourceRunner` and the log | WP07 |  |
| T032 | Wiring | WP07 |  |
| T033 | The packaged jar and the key | WP07 |  |
| T034 | Instructions | WP07 |  |
| T036 | The example adapter and its guide | WP07 |  |
| T037 | Since when a report or a question waits | WP07 |  |

## Work Packages

### WP01: Values and storage port

**Goal**: The words of this mission and the additions to the storage port exist, with a store in memory and shared tests that notice four kinds of broken stores. Nothing reads a record yet. **Priority**: P1.
**Prompt**: [tasks/WP01-values-storage-port.md](tasks/WP01-values-storage-port.md). **Subtasks**: T001 to T006.
**Requirements**: FR-005, FR-006, FR-014, FR-016, FR-022, FR-024, NFR-006, C-001, C-003
**Dependencies**: none

- [ ] T001 Property `records`, types of the source port
- [ ] T002 Four new refusals
- [ ] T003 Additions to the storage port
- [ ] T004 `MemoryStore`
- [ ] T005 `SourceRecordsContract`
- [ ] T006 Four broken stores

### WP02: Reading one record

**Goal**: From the text of one file Kiblet knows its fields, sections and decisions, or says why not. It knows whether two texts differ, and where. It gives the sentences of a section. **Priority**: P1.
**Prompt**: [tasks/WP02-reading-one-record.md](tasks/WP02-reading-one-record.md). **Subtasks**: T007 to T009, T035.
**Requirements**: FR-003, FR-004, FR-006, FR-007, FR-018, NFR-006, C-001, C-002
**Dependencies**: Depends on WP01

- [ ] T007 Fields, sections, the numbered list
- [ ] T008 Normal form and what differs
- [ ] T009 Sentences
- [ ] T035 The form of a link

### WP03: How decisions stand

**Goal**: From all files of one revision Kiblet knows how each decision stands and why, whatever the order of the files. When it is not sure, a person is asked. What earlier readings and answers said goes on. **Priority**: P1.
**Prompt**: [tasks/WP03-how-decisions-stand.md](tasks/WP03-how-decisions-stand.md). **Subtasks**: T010 to T013, T015.
**Requirements**: FR-005, FR-008, FR-009, FR-010, FR-012, FR-018, NFR-001, NFR-006, C-001, C-002, C-006
**Dependencies**: Depends on WP02

- [ ] T010 What a record says about a replacement
- [ ] T011 How each decision stands
- [ ] T012 The fixed examples
- [ ] T013 The real records
- [ ] T015 The two texts

### WP04: Reports, questions, answers

**Goal**: Each change of a record is reported once to the right projects, or a person is asked once. No reading can change a rule. **Priority**: P1.
**Prompt**: [tasks/WP04-reports-questions-answers.md](tasks/WP04-reports-questions-answers.md). **Subtasks**: T014, T016 to T019.
**Requirements**: FR-001, FR-005, FR-006, FR-010, FR-011, FR-012, FR-013, FR-014, FR-015, FR-016, FR-017, FR-018, FR-019, FR-024, NFR-002, NFR-006, C-001, C-002
**Dependencies**: Depends on WP03

- [ ] T014 `Source`, the way in
- [ ] T016 `ReadingDesk`
- [ ] T017 Lists, "dealt with", answers
- [ ] T018 A source never changes a rule
- [ ] T019 Random sequences

### WP05: Records in SQLite

**Goal**: SQLite keeps what a reading, an answer and a mark store: whole or not at all, never changed, and a project cannot see from the time of a reply what others have. **Priority**: P1.
**Prompt**: [tasks/WP05-records-in-sqlite.md](tasks/WP05-records-in-sqlite.md). **Subtasks**: T020 to T024.
**Requirements**: FR-005, FR-015, FR-024, NFR-002, NFR-006, C-003
**Dependencies**: Depends on WP01

- [ ] T020 Layout `0002` and the guard
- [ ] T021 `SourceRecords`
- [ ] T022 Cut-offs, kills, upgrade
- [ ] T023 What a project's question reads
- [ ] T024 The last time after a restore

### WP06: The git adapter

**Goal**: Kiblet fetches one folder of one branch, from a local repository or over HTTPS, and gives plain texts of one revision. A hostile or broken repository costs a bounded amount of time and disk and never shows the key. **Priority**: P1.
**Prompt**: [tasks/WP06-git-adapter.md](tasks/WP06-git-adapter.md). **Subtasks**: T025 to T029.
**Requirements**: FR-002, FR-003, FR-019, FR-020, FR-021, FR-022, NFR-002, NFR-003, NFR-004, NFR-006, NFR-007, C-001, C-006
**Dependencies**: Depends on WP01

- [ ] T025 Two modules
- [ ] T026 `SourceContract`, `MemorySource`, broken sources
- [ ] T027 A local repository
- [ ] T028 HTTPS: address, key, limits
- [ ] T029 The copies

### WP07: Server and instructions

**Goal**: An operator writes a source into the settings, starts the server and sees in the log what was noticed. A page explains it. **Priority**: P1.
**Prompt**: [tasks/WP07-server-and-instructions.md](tasks/WP07-server-and-instructions.md). **Subtasks**: T030 to T034, T036, T037.
**Requirements**: FR-001, FR-002, FR-017, FR-018, FR-019, FR-021, FR-023, NFR-002, NFR-004, NFR-005, NFR-006, C-005, C-006, C-007
**Dependencies**: Depends on WP04, WP05, WP06

- [ ] T030 `SourceSettings`
- [ ] T031 `SourceRunner` and the log
- [ ] T032 Wiring
- [ ] T033 The packaged jar and the key
- [ ] T034 Instructions
- [ ] T036 The example adapter and its guide
- [ ] T037 Since when a report or a question waits

## Shared-file protocol

| File | Owner | Others | Allowed edit |
|---|---|---|---|
| `SqliteStore.java` | WP05 | WP01 | the new methods throw "WP05" |
| `OneCallTest.java` | WP01 | WP04 | its desk methods |
| `RandomHistories.java` | WP01 | WP04 | one name more in `NOT_BY_RULES` |
| `StandingsTest.java` | WP03 | WP04 | one more test: the same reasons read twice are not counted twice |
| `KnownRecord.java`, `PortTest.java`, `MemoryRecords.java`, `MemoryStore.java`, `BrokenStores.java`, `SourceRecordsContract.java`, `SourceRecords.java`, `Records.java` (core), `WaitingReport.java`, `SourceView.java` and the tests of these | WP01, WP04, WP05 | WP07 | only T037, and the sentence that a yes gives agents nothing |
| the reading rules in `core.source`, the one call of `goOn` in `ReadingDesk.java`, the words of a reason in `Records.java`, `0002-sources.sql`, `SourceRecords.java` and the tests of these | WP02, WP03, WP05 | WP07 | only the repairs after the review of the whole |
| `RecordReaderTest.java` | WP02 | WP07 | only the time limit of `aHostileTextEndsInTime`, which was too short on a busy machine |
| `Reason.java`, `ValuesTest.java` | WP01 | WP04 | only if a refusal cannot be made as planned; report it |
| `README.md` | WP07 | WP06 | lock command and list of modules |
| `kiblet-core/build.gradle` | nobody | any | no change expected; report first |
| lock files | the module's package | any | write again with the README's command, only after a needed dependency change that was reported first |
| any other file of an earlier package or of the core mission | its owner | a later package | only a mistake that blocks it; the smallest fix with a test, named in the report |

Lock files are never merged by hand: after a merge they are written again.

Issue 6, built at the same time, also changes `RandomHistories`, `Kiblet` and `OwnerDesk.changeProject`. Our edits there stay small and each in one place: the set of four names; the second constructor with `forSource`; the new methods at the end of `OwnerDesk`.

## Hand-back points

- **H-1**: a rule in `contracts/` or `data-model.md` that cannot be built, contradicts the spec, or would offer a decision that a careful reader calls replaced. Stop, report, do not choose.
- **H-2** (WP06, T025): a library beyond the four of research.md.
- **H-3** (WP07): when everything is green locally. The orchestrator opens the pull request and sends back the times on GitHub.

## Orchestration rules

- Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the shared-file table) and a key check, and merges lanes: each dependency into its dependents.
- `feat/kiblet-source` is pushed after each finished phase and whenever approved work is on it. No other branch is pushed.
- If the pull request of issue 4 or 6 is merged first, `main` is merged here before WP07 ends, and the example adapter of issue 4 gets the new port methods. Issue 4 is merged: T036.
- The history is folded at the end: one planning commit, then one per work package. Every commit is signed off. The tree stays identical.
- `verify` on GitHub above 5 minutes: stop and ask the maintainer. Sonar is not run.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | sonnet | java-jenny | well specified |
| WP02 | sonnet | java-jenny | well specified |
| WP03 | opus | java-jenny | a wrong "counts" breaks the promise |
| WP04 | opus | java-jenny | the heart: once, right project, right question |
| WP05 | opus | java-jenny | transactions, guard |
| WP06 | opus | java-jenny | hostile input, key |
| WP07 | sonnet | java-jenny | well specified |
| reviews | opus | reviewer-renata | every package; WP06 also one that looks only at security |

## Operator steps (not work packages, nothing waits for them)

1. After the merge: write a source into the settings, as `docs/sources.md` says, with a key that can only read this one repository.
2. Protect the branch that Kiblet reads.

## Follow-ups after the merge

Issues 7 and 8 give the lists and answers their addresses and tools.

## Rulings

1. **The numbers of the spec are the measure (WP03).** The prototype that gave them follows the same contract. Where the code differs from it, the contract decides, not the prototype.
2. **Answers and "dealt with" are tested in the core and the store only.** Nothing outside calls them before issues 7 and 8.

## Readiness

**Regression coverage**

| Existing test | Regression it catches | What changes, what stays | Would the new form fail for it? |
|---|---|---|---|
| `ValuesTest.theReasonsAreThoseOfTheContract` | a refusal that tells a project more than agreed | four more in the list; the comparison stays exact | yes: any part more or less differs |
| `RandomHistories.historiesWithAFixedSeedReachEverything` | a kind of act or refusal that the random runs never reach | four refusals left out by name; all others stay | yes: a fifth new one, or one of the old ones not reached, is still missing. Shown red in WP01 |
| `HistoryGuardTest.noRowOfAnyTableCanBeChangedDeletedOrReplaced` | a table with a way past "only added" | named tables may number themselves; new tables are filled by a reading, an answer and a mark; all checks run on all tables | yes: a trigger, a reference or a key missing in an old or new table. Shown red in WP05 for one of each |
| `RestoreTest` (time of the last entry) | a restore that names no or a wrong last change | the time may come from another table; the present cases stay | yes: they have only `history`. New case: a mark after the last act |
| `BackupTest.bothCommandsOpenEveryConnectionWithTheSettings` | a connection without the settings, or a check left out | the list of a restore gets the statements that read the time; the comparison stays exact | yes: any statement more or less differs |
| `OneCallTest`, `BrokenStoresTest` | more than one call for one question; a broken store that nobody notices | their helper classes get one method more; assertions stay | yes, assertions are the same |
| `PackagedJarTest` | address, start and stop of the packaged server | its helper may be shared; tests and assertions stay | yes, assertions are the same |
| `RepositoryTest.sonarKnowsEverySourceFolder` | a module that Sonar skips | unchanged; the file grows | yes |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02, WP05, WP06 | the three lanes | approved lane of WP01 | `git merge-base --is-ancestor <lane> HEAD`; `core/store/SourceChanges.java` exists |
| WP02 to WP03 | lane of WP03 | approved lane of WP02 | same; `core/source/RecordReader.java` exists |
| WP03 to WP04 | lane of WP04 | approved lane of WP03 | same; `core/source/Standings.java` exists |
| WP04, WP05 and WP06 to WP07 | lane of WP07 | the three approved lanes | same for all three; `./gradlew verify` green before any edit |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**: done during planning, see [research.md](research.md). Open and only visible later: the time of `verify` on GitHub (owner: the orchestrator; stop condition: above 5 minutes).
