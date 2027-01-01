# Tasks: Kiblet asks again

Two work packages, one after the other: first what a store gives, then what is made of it.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | The port and the shared tests | WP01 |  |
| T002 | The stores | WP01 |  |
| T003 | The guide for adapters | WP01 |  |
| T004 | The words and the last answer | WP02 |  |
| T005 | The question | WP02 |  |
| T006 | What agents get | WP02 |  |
| T007 | The words over the web and for agents | WP02 |  |
| T008 | Random readings | WP02 |  |
| T009 | The guides | WP02 |  |

## Work Packages

### WP01: What a reading sees of the past

**Goal**: A reading can ask which records of its source and siblings ever got a no, and go through the old entries of one record. It sees no other source. **Priority**: P1.
**Prompt**: [tasks/WP01-past-records.md](tasks/WP01-past-records.md). **Subtasks**: T001 to T003.
**Requirements**: FR-004, FR-008, C-001, C-002, C-003
**Dependencies**: none

T001 The port and the shared tests (WP01)
T002 The stores (WP01)
T003 The guide for adapters (WP01)

### WP02: Ask again

**Goal**: A text that the owner refused never counts again without a new answer, except in the ways that stay open by name. **Priority**: P1.
**Prompt**: [tasks/WP02-ask-again.md](tasks/WP02-ask-again.md). **Subtasks**: T004 to T009.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, NFR-001, C-001, C-002, C-004
**Dependencies**: WP01

T004 The words and the last answer (WP02)
T005 The question (WP02)
T006 What agents get (WP02)
T007 The words over the web and for agents (WP02)
T008 Random readings (WP02)
T009 The guides (WP02)

## Shared-file protocol

No file belongs to both packages. A package may add a new file beside its own and names it in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond the list of the package; a sentence of the spec, the plan or the contract that cannot be kept or contradicts another; an existing test that would have to change and is not in the plan's table; any change of the database layout or of the owner's interface. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check and a key check. Every commit is signed off.
2. WP02 starts after WP01 is approved. `feat/kiblet-ask-again` is pushed after each finished phase, and after each approved package with a green `./gradlew verify`. No other branch is pushed.
3. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff, `./gradlew weekly` once, the measurement of NFR-001 before and after, the run of SC-003 with both servers. Then one commit for planning and one for each package, with the same tree.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | sonnet | java-jenny | a port with a written contract |
| WP02 | opus | java-jenny | a wrong rule lets a refused text count |
| reviews | opus | reviewer-renata | look for a leak and a needless question with histories of their own |

## Operator steps

None before the merge. After it, an adapter for another store needs a new build (`docs/adapters.md`), and going back to an older Kiblet needs the backup (`docs/operating.md`).

## Rulings

1. **PD-5, during WP02**: a record counts as refused for agents if any sibling got a no for its number, not only if an entry has the new reason. The first form let an old report in a sibling keep words that were refused later (FR-006). The new one is also shorter.
2. **PD-2, after the first review of WP02**: a section that counted without a list brings back nothing as a list; else a refused text could count again after two changes. A yes takes its words out of each earlier no, also if it covers only a part; else a part that got a yes was asked about again. "The no left out only some decisions" means that others still counted: a decision that another record has replaced does not matter.
3. **PD-2, after the second review of WP02**: if each text that a no left out had counted before, the no is about exactly these words, and a returned list does not bring them back. This is the edge case "Return or repair?" of the specification; in doubt Kiblet asks.
4. **Kept as it is**: after a no, a status that says "not accepted" for a while and then "accepted" again gives a new question. The reasons changed in between, and only the newest entry is compared.

5. **After the landing review**: which sources share answers (BD-4, PD-4); a decision that a no left out is kept word for word too (PD-1); marks of form are no part of a text; of each record only the last entry is remembered between readings (PD-4, NFR-001). The two methods of the port get a parameter for it. Built and reviewed after both packages were done.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change on purpose* names each test. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| the three tests of `RefusedTextTest` | after a repair agents get marks for text that counts, or an old text | the same assertions, now after the yes; before it, none of the refused words |
| `RandomReadingsTest` | a report with another text than the one that counts; a wrong or a second question | the model works out itself when a question comes, and compares every step as before |
| `SourceFixture` | a reading that stores or asks again without a change | everything is still read twice, now also with the same desk |
| `BrokenStoresTest` | a shared test that no store can fail | the exact sets stay, with more entries |

**Handoff**

| Edge | Merge target of WP01 | Start of WP02 | Check |
|---|---|---|---|
| WP01 to WP02 | its lane; both lanes go to `feat/kiblet-ask-again` at the end | the lane of WP02, into which the claim merges the approved lane of WP01 | `git merge-base --is-ancestor` of the lane of WP01, and `Past.java` is there; `./gradlew verify` was green on WP01 |

No red interval is planned: each package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Does today's reader find the words in old texts fast enough? | about 0.3 ms for each text | research.md R-2 |
| Can the old entries be read in order without sorting whole texts? | yes, with an inner question for the numbers of the rows | research.md R-6, contract |

**Time.** `./gradlew verify` on `main` at `084a9e5` on the computer of this mission: 4:10.
