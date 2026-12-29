# Tasks: Kiblet core

Seven work packages: WP01, WP02, then WP03 and WP04 together, then WP05 and WP06 together, then WP07.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Two modules, dependencies, lock files, `weekly` | WP01 |  |
| T002 | Values of the model | WP01 |  |
| T003 | `Refused` and `Reason` | WP01 |  |
| T004 | `TextRules` | WP01 |  |
| T005 | The port types | WP01 |  |
| T006 | `StoreContract` | WP02 |  |
| T007 | `MemoryStore` | WP02 |  |
| T008 | Seven broken stores | WP02 |  |
| T009 | Sonar folders | WP02 |  |
| T010 | `Kiblet` and the way in | WP03 | [P] |
| T011 | `OwnerDesk`: projects, proposals, answers | WP03 |  |
| T012 | `OwnerDesk`: replace, withdraw, public permission, questions | WP03 |  |
| T013 | `ProjectDesk`: questions | WP03 |  |
| T014 | `ProjectDesk`: proposals | WP03 |  |
| T015 | Layout 0001 and `Layout` | WP04 | [P] |
| T016 | `Database`: opening, lock, settings | WP04 |  |
| T017 | `SqliteStore` | WP04 |  |
| T018 | Guard of the history | WP04 |  |
| T019 | Failures and the tools to cause them | WP04 |  |
| T020 | `Model` | WP05 | [P] |
| T021 | `RandomHistories` | WP05 |  |
| T022 | Runs on both stores, weekly run | WP05 |  |
| T023 | Planted mistakes | WP05 |  |
| T024 | Kill at every statement of a change | WP06 | [P] |
| T025 | `Backup` | WP06 |  |
| T026 | `Restore` | WP06 |  |
| T027 | Backup beside a writing server, two answers at once | WP06 |  |
| T028 | Weekly kills | WP06 |  |
| T029 | Setting and beans | WP07 |  |
| T030 | `Commands` | WP07 |  |
| T031 | The packaged jar | WP07 |  |
| T032 | `docs/operating.md` and README | WP07 |  |
| T033 | `weekly.yml` | WP07 |  |

## Work Packages

### WP01: Build, model and port

**Goal**: The build knows all five modules. The core has its words, its text rules and the storage port, without any behaviour of the desks. **Priority**: P1.
**Prompt**: [tasks/WP01-build-model-port.md](tasks/WP01-build-model-port.md). **Subtasks**: T001 to T005.
**Requirements**: FR-002, FR-003, FR-006, FR-010, FR-014, C-001, C-002, C-003, C-005
**Dependencies**: none

### WP02: Contract tests and a store in memory

**Goal**: A library that says what a store must do, proves it with a store in memory, and notices seven kinds of broken stores. **Priority**: P1.
**Prompt**: [tasks/WP02-contract-tests.md](tasks/WP02-contract-tests.md). **Subtasks**: T006 to T009.
**Requirements**: FR-018, FR-019, FR-020, SC-005
**Dependencies**: Depends on WP01

### WP03: The desks: approval, projects apart

**Goal**: The promise itself: only a version that a person approved counts, and a project learns nothing it may not know. **Priority**: P1.
**Prompt**: [tasks/WP03-desks.md](tasks/WP03-desks.md). **Subtasks**: T010 to T014.
**Requirements**: FR-001, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-013, FR-014, FR-015, FR-016, FR-017, FR-018
**Dependencies**: Depends on WP02

### WP04: The SQLite store

**Goal**: One file that keeps the truth: whole changes or none, a history that cannot be changed, one server at a time, and no start that could destroy something. **Priority**: P1.
**Prompt**: [tasks/WP04-sqlite-store.md](tasks/WP04-sqlite-store.md). **Subtasks**: T015 to T019.
**Requirements**: FR-018, FR-019, FR-021, FR-022, FR-023, NFR-001, NFR-006, C-003, C-004
**Dependencies**: Depends on WP02

### WP05: Random histories against a second opinion

**Goal**: Thousands of random sequences, compared step by step with a small model that someone else wrote from the spec. **Priority**: P1.
**Prompt**: [tasks/WP05-random-histories.md](tasks/WP05-random-histories.md). **Subtasks**: T020 to T023.
**Requirements**: FR-009, FR-015, FR-016, FR-027, NFR-003, SC-001, SC-003
**Dependencies**: Depends on WP03, WP04

### WP06: Crashes, backup and restore

**Goal**: Proof that a kill never leaves half a change, and a way back for the operator that never makes things worse. **Priority**: P1.
**Prompt**: [tasks/WP06-crashes-backup-restore.md](tasks/WP06-crashes-backup-restore.md). **Subtasks**: T024 to T028.
**Requirements**: FR-007, FR-024, FR-025, FR-027, NFR-001, NFR-002, NFR-006, SC-002, C-004
**Dependencies**: Depends on WP03, WP04

### WP07: Server, commands and instructions

**Goal**: A server that keeps its data in one file, two commands for the operator, and one page that explains them. **Priority**: P2.
**Prompt**: [tasks/WP07-server-and-instructions.md](tasks/WP07-server-and-instructions.md). **Subtasks**: T029 to T033.
**Requirements**: FR-022, FR-024, FR-025, FR-026, FR-027, NFR-004, SC-004, C-008
**Dependencies**: Depends on WP05, WP06

Every package also keeps NFR-005 (coverage), C-006 (out of scope) and C-007 (public repository).

## Shared-file protocol

| File | Owner | Others | Allowed edit |
|---|---|---|---|
| `kiblet-store-sqlite/build.gradle` | WP04 | WP01 | create it |
| `kiblet-server/build.gradle` | WP07 | WP01 | dependency and manifest line of T001 |
| `README.md` | WP07 | WP01 | lock command and list of modules |
| `kiblet-store-tests/build.gradle` | WP01 | WP02 | only what T008 cannot do without |
| `sonar-project.properties` | WP02 | WP04 | add its two folders |
| lock files | WP01 | any | write again with the README's command, only after a needed dependency change that was reported first |
| any other file of an earlier package | its owner | a later package | only a mistake that blocks it; the smallest fix with a test, named in the report |

Lock files are never merged by hand: after a merge they are written again.

## Hand-back points

- **H-1**: a rule in `contracts/` that cannot be built or contradicts the spec. Stop, report, do not choose.
- **H-2** (WP07, T031 to T033): when everything is green locally. The orchestrator opens the pull request and sends back the times on GitHub.

## Orchestration rules

- Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the shared-file table) and a key check, and merges lanes: each dependency into its dependents.
- `feat/kiblet-core` is pushed after each finished phase and whenever approved work is on it. No other branch is pushed.
- The history is folded at the end: one planning commit, then one per work package. Every commit is signed off. The tree stays identical.
- `verify` on GitHub above 5 minutes: stop and ask the maintainer.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | sonnet | java-jenny | well specified |
| WP02 | sonnet | java-jenny | well specified |
| WP03 | opus | java-jenny | the approval path |
| WP04 | opus | java-jenny | transactions, files |
| WP05 | opus | java-jenny | an independent model; not the agent of WP03 |
| WP06 | opus | java-jenny | crash safety |
| WP07 | sonnet | java-jenny | well specified |
| reviews | opus | reviewer-renata | every package |

## Operator steps (not work packages, nothing waits for them)

1. After the merge, start the workflow "Weekly" once by hand and look at the result. GitHub offers this only for workflows on `main`.
2. If `main` gets required checks, "Weekly" is not one of them.

## Follow-ups after the merge

The first weekly run on schedule. For issue 8: what a public project is told about its own proposal once it is approved without a public permission.

## Rulings

1. **`ProjectDesk.project()` (WP03, T013).** A project's desk also answers with the asker's own `Project`, and refuses an unknown one with `UnknownProject`. Later work asks this on every request and needs the project's list of kinds. The storage port does not change. Fixed examples prove it; WP05 needs no model for it.
2. **What later work builds on.** Keep these true; they are already planned. `StoreContract` (WP02) and `RandomHistories` (WP05) can be extended from another package with only what `kiblet-store-tests` exports. A class of the SQLite module can open `SqliteStore` with a path, and `DatabaseRefused` is a type of its own (WP04). The server opens the store in exactly one place (WP07).
3. **Tests that survive the next layout file (WP04, WP06).** The guard test (T018) finds the tables and their `seq` keys in the database itself, and takes the acts that fill them from one list. The made-up layouts of the upgrade tests (T015, T024) take the numbers after the last real layout, not fixed ones. Where a task names `0002` or `0003`, it means these.
4. **A kept link tells nothing (WP03, WP05).** The review of WP03 found that a public project could learn of a dropped link, because a proposal that repeats it was accepted. [rules.md](contracts/rules.md), "A link that is kept", now says what counts for a project. The owner's checks do not change. Fixed examples prove both cases; `Model` follows the same sentence.
5. **Order of identifiers (WP03, WP05).** Every list sorted by an identifier is sorted by its text, as `toString()` writes it. The order of `UUID.compareTo` is another one.
6. **Views stay on their thread (WP04).** The review of WP04 found that a view used from another thread could store an act of a refused change. The SQLite store refuses such a use, and [store-port.md](contracts/store-port.md) tells callers. WP04 may add the same sentence to the Javadoc of `Store`.
7. **Kills of the first start (T016).** Only from `BEGIN` to `COMMIT`, and at every file step. The statements before `BEGIN` only set the connection and write nothing, so killing there costs time and proves nothing.
8. **A backup is checked before it is called complete (WP06).** The review of WP06 made backups of damaged databases that a restore then always refused. `backup` runs the integrity and foreign key checks of `restore` on its copy, before it packs it. If one fails, there is no backup and the message says that the database is damaged.
9. **What crash tests run on each pull request (T024, T026).** Kills from `BEGIN` to after `COMMIT`, at each statement that writes, and at every file step of backup and restore. Kills where nothing is written, and those at the statements of backup and restore, run weekly. The flipped bits of a backup: its first and last ten bytes and a part of the others; all of them weekly.

## Readiness

**Regression coverage**

| Existing test | Regression it catches | What changes, what stays | Would the new form fail for it? |
|---|---|---|---|
| `KibletServerTest` (`main` at `317df70`) | health not answered; actuator list or unknown path open | adds `kiblet.database` in a temporary folder; all assertions stay | yes, assertions are the same |
| `PackagedJarTest` (same) | the server answers on another address than loopback | adds `--kiblet.database=<temporary>` and removes `KIBLET_*` from the environment; the `withServer` helper may be shared; both tests and their assertions stay | yes, shown again in WP07 by removing `server.address` once |
| `RepositoryTest.sonarKnowsEverySourceFolder` | a module that Sonar skips | unchanged; the properties file grows | yes |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | approved lane of WP01 | `git merge-base --is-ancestor <lane> HEAD`; `core/store/Store.java` exists |
| WP02 to WP03 and to WP04 | both lanes | approved lane of WP02 | same; `MemoryStore.java` exists |
| WP03 and WP04 to WP05 and to WP06 | both lanes | both approved lanes | same for both; `./gradlew verify` green before any edit |
| WP05 and WP06 to WP07 | lane of WP07 | both approved lanes | same |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**: done during planning, see [research.md](research.md). Open and only visible on GitHub: the time of `verify` there (owner: the orchestrator; stop condition: above 5 minutes).
