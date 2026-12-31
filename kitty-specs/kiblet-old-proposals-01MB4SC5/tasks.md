# Tasks: Kiblet old proposals

Three work packages, one after the other: WP01, WP02, WP03.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Port and digest | WP01 |  |
| T002 | Shared tests and the store in memory | WP01 |  |
| T003 | SQLite, layout 4 | WP01 |  |
| T004 | Guards | WP01 |  |
| T005 | The upgrade, and killed in the middle | WP01 |  |
| T006 | A database that `main` made | WP01 |  |
| T007 | The other implementations and the guide | WP01 |  |
| T008 | The parts joined | WP02 |  |
| T009 | Room | WP02 |  |
| T010 | The cut of the list | WP02 |  |
| T011 | 200 versions | WP02 |  |
| T012 | The owner's side | WP02 |  |
| T013 | Random histories | WP02 |  |
| T014 | The twins | WP02 |  |
| T015 | Measure | WP03 |  |
| T016 | `docs/agents.md` | WP03 |  |
| T017 | `docs/operating.md` | WP03 |  |

## Work Packages

### WP01: Storage

**Goal**: Both stores and the example give the parts of the contract, and none reads more than it gives. A database of `main` is upgraded whole or not at all. The core still works as on `main`. **Priority**: P1.
**Prompt**: [tasks/WP01-storage.md](tasks/WP01-storage.md). **Subtasks**: T001 to T007.
**Requirements**: FR-001, FR-007, FR-008, FR-009, FR-010, NFR-003, NFR-004, C-001, C-002, C-003
**Dependencies**: none

T001 Port and digest (WP01)
T002 Shared tests and the store in memory (WP01)
T003 SQLite, layout 4 (WP01)
T004 Guards (WP01)
T005 The upgrade, and killed in the middle (WP01)
T006 A database that `main` made (WP01)
T007 The other implementations and the guide (WP01)

### WP02: Core and server

**Goal**: Every call reads only what it needs. A no makes room, the list of an agent is cut, a rule takes at most 200 versions from agents, and every other answer is that of `main`. **Priority**: P1.
**Prompt**: [tasks/WP02-core-and-server.md](tasks/WP02-core-and-server.md). **Subtasks**: T008 to T014.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-009, NFR-001, NFR-002, NFR-004, C-001, C-002, C-003, C-004
**Dependencies**: Depends on WP01

T008 The parts joined (WP02)
T009 Room (WP02)
T010 The cut of the list (WP02)
T011 200 versions (WP02)
T012 The owner's side (WP02)
T013 Random histories (WP02)
T014 The twins (WP02)

### WP03: Numbers and guides

**Goal**: The numbers of the specification are measured on the computer and the data of `main`, and the guides say what is true now. **Priority**: P1.
**Prompt**: [tasks/WP03-numbers-and-guides.md](tasks/WP03-numbers-and-guides.md). **Subtasks**: T015 to T017.
**Requirements**: FR-010, NFR-001, NFR-002, NFR-003, NFR-004, C-004
**Dependencies**: Depends on WP02

T015 Measure (WP03)
T016 `docs/agents.md` (WP03)
T017 `docs/operating.md` (WP03)

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `ProjectDesk`, `Preview` | WP02 | WP01 | only what the new parts of `VisibleRule` need: one line, two calls |
| tests of the core that implement a view (`KibletTest`, `ApprovalTest` and others), `SourceRunnerTest` | WP02 | WP01 | only the new methods, so that they compile |
| `RandomHistories` | WP02 | WP01 | only a call that compares the questions of the store with `Parts` at each step |
| the port, both stores, the example, `AdapterJar`, `Parts`, the shared tests, `BrokenStores`, `docs/adapters.md` | WP01 | WP02 | takes out `ProjectView.rules()`; else only a mistake that blocks: the smallest fix with a test, named in the log |
| any test that names `TooMuchNotApproved` or the list of an agent | WP02 | none | |
| anything under `src/main` | its owner | WP03 | none: a number past its limit is a hand-back |

A package may add a new file beside its own if no other package owns it, and names it in the log. No dependency is added, so no lock file changes.

## Rulings

- WP01 also owns `ExceptionRecordsCrashTest`: it fills a database of layout 2 with today's store, which now writes to a table of layout 4. It upgrades to layout 3 only, with the same assertions and kills; `ProposalsCrashTest` has the kills of layout 4 and one start from layout 2.

- `approved_version` also holds what an approved version says (R-2a). Without that, `approved()` misses NFR-001 by 12 ms because of the texts of others. The contract is changed; the port is not.

- WP02 adds the test that a closed version with the same digest and another content is no repeat: the core asks `closedLike()` only then.

- The digest is made by `Cause.fingerprint`, not SHA-256: the architecture test of the core stays as it is (R-5).

- `rule()` and `version()` of a rule that another project proposed for all projects, without a yes, may take a few steps more than a made-up identifier. As on `main`: the comment of `ProjectDesk` says so, and identifiers are random. Nothing is built for it.

- The preview of the owner does not read `approved()`: 15,454 previews without it are equal to those of `main`. PD-2 is changed.

- `newestOfAsker` alone decides whether a rule has a line in the list of an agent. The store also counts a version that the project proposed for another project there, but no desk can store one.

- WP03 found `propose_rule` past the limit of NFR-001 (7 ms in place of 5): the own waiting texts were read from `version`. `waiting_version` holds them now, as `approved_version` does (R-2b). The change is made in the lane of WP03 by the implementer of WP01, with the small repairs of the last squad, and reviewed as WP01 was.

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the spec or the contract that cannot be kept or contradicts another; an answer that differs from `main` and is not FR-002, FR-004 or FR-005; a measurement past its limit. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off.
2. The next package starts from the approved commit of the one before.
3. `feat/kiblet-old-proposals` is pushed after each finished phase. No other branch is pushed.
4. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff, then one commit for planning and one for each package, with the same tree.
5. Measurements run alone on the computer.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | upgrade, guards, projects apart |
| WP02 | opus | java-jenny | the same answers as before from fewer parts |
| WP03 | sonnet | java-jenny | numbers and guides, written down exactly |
| reviews | opus | reviewer-renata | every package; WP01 and WP02 also look for a leak |

## Operator steps

None before the merge. After it: a backup before the new version starts on a real database (`docs/operating.md`).

## Rulings

1. **The limits of FR-004 and FR-005** are the decision of the orchestrator of the programme. If the operator turns one, WP02 changes: hand back.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `StoreContract` | a version of another project given; a wrong fact | the same examples; each new question is compared with `Parts`; red for each broken store |
| `ProjectQuestionTest` | a question that reads what others have | steps counted for each question, now also with rejected, waiting and ended ones of others for all projects |
| `HistoryGuardTest` | a table with a way past "only added" | all tables but one stay in it; the exception is written out, and `waiting_version` has a test of its own |
| `KibletTest` | a check that says "well" while the rules cannot be read | the question is another one; red if the store fails to answer it |
| `UpgradeTest` | a rule or answer lost in an upgrade | the old file stays, a second one of layout 3 is added |
| `ProposalToolsTest`, `WordsTest`, `ProblemsTest`, `ValuesTest` | a wrong word, a reason without words or status | the lists stay exact, one more |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | approved commit of WP01 | `git merge-base --is-ancestor <commit> HEAD`; `Parts.java` is there |
| WP02 to WP03 | lane of WP03 | approved commit of WP02 | same; `OldProposalsTest.java` is there |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Do triggers on `effect` and `answer` keep the two small tables right, also with several effects in one act? | yes, tried twice with SQLite; delete, change and replace are refused | contracts/storage.md; T004 checks it for good |
| How does `main` do with the data of NFR-001 and NFR-002? | one call of another project: 1.09 s in place of 0.02 s; with 30 full projects it never became well with 256 MB | T015 measures the same after the change |
| Does the upgrade of 326 MB take at most 60 seconds with 256 MB? | not known yet | T006, early; stop condition: longer, or out of memory; decided by the orchestrator |

**Time.** `./gradlew verify` on `main` at `5c1dee4` on the computer of this mission, 4 processors: 4:25.
