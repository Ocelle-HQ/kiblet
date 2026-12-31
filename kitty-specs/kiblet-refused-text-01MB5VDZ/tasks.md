# Tasks: Kiblet refused text

One work package. The port has one new question, and nothing is of use without the other half.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | The port, the shared tests and all stores | WP01 |  |
| T002 | The words are taken out in the core | WP01 |  |
| T003 | The stories W1 to W7 | WP01 |  |
| T004 | What an agent reads | WP01 |  |
| T005 | Random readings | WP01 |  |
| T006 | A database that `main` wrote | WP01 |  |
| T007 | The guides | WP01 |  |

## Work Packages

### WP01: Refused text

**Goal**: No report gives an agent words of a record that stand only in text that the owner refused. The owner sees what they see on `main`, and nothing changes for a record that was never refused and that quotes no refused one. **Priority**: P1.
**Prompt**: [tasks/WP01-refused-text.md](tasks/WP01-refused-text.md). **Subtasks**: T001 to T007.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-011, NFR-001, C-001, C-002, C-003, C-004
**Dependencies**: none

T001 The port, the shared tests and all stores (WP01)
T002 The words are taken out in the core (WP01)
T003 The stories W1 to W7 (WP01)
T004 What an agent reads (WP01)
T005 Random readings (WP01)
T006 A database that `main` wrote (WP01)
T007 The guides (WP01)

## Shared-file protocol

With one package no file is shared. It may add a new file beside its own and names it in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond the list of the package; a sentence of the spec, the plan or the contract that cannot be kept or contradicts another; an existing test that would have to change and is not in the plan's table; any change to what is stored. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check and a key check. Every commit is signed off.
2. `feat/kiblet-refused-text` is pushed after each finished phase, code only after a green `./gradlew verify`. No other branch is pushed.
3. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff, `./gradlew weekly` once, the run of SC-003 with both servers, then one commit for planning and one for the package, with the same tree.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | a leak of refused text, projects apart |
| review | opus | reviewer-renata | looks for a leak with histories of its own |

## Operator steps

None before the merge. After it, an adapter for another store needs a new build (`docs/adapters.md`).

## Rulings

None yet.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `RandomReadingsTest` | a report with another text than the one that counts | the expected text comes from the document, not from the report; the same assertion for each record that was never refused or that counts as a whole |
| `QuestionAddressesTest`, `ReadingDeskTest`, `RecordsTest`, `SourceStoriesTest` | after a yes, agents or the owner get another text than was shown | the same strings are compared, only unwrapped |
| `ProjectQuestionTest`, `SourceRecordsTest` | a question that reads what others have, or a text that it does not need | the same limits, now also for the new question |

**Handoff.** One package, so no edge between packages. It starts from the head of `feat/kiblet-refused-text`. No red interval is planned: the package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Can a no be found in an old database without a migration and without reading a text? | yes, from the index `record_entry_with_question`, but only without `DISTINCT` | research.md R-2 |
| Do agents get refused text on `main`? | yes, all six kinds of marked words | research.md R-1 |
| Can a sentence of the refused text come out when everything counts? | yes, after a yes to a missing file; run on the classes of `main` | plan.md PD-3 |

**Time.** `./gradlew verify` on `main` at `5a6a737` on the computer of this mission: 4:05.
