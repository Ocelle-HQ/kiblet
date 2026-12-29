# Tasks: Kiblet adapter

Three work packages, one after the other: WP01, WP02, WP03.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | `StoreAdapter` in the core | WP01 |  |
| T002 | `SqliteAdapter`, `BadFileName` moves | WP01 |  |
| T003 | `StoreAdapters`: find, check, choose, open | WP01 |  |
| T004 | `StoreConfiguration`, analyzer, log line | WP01 |  |
| T005 | Tests with the packaged server | WP01 |  |
| T006 | `adapterKit` and the licence in every jar | WP02 |  |
| T007 | The example store and its adapter | WP02 |  |
| T008 | The example's tests | WP02 |  |
| T009 | The example in `verify` | WP02 |  |
| T010 | `docs/adapters.md` | WP03 |  |
| T011 | `docs/operating.md` and README | WP03 |  |
| T012 | The walk from an empty folder | WP03 |  |

## Work Packages

### WP01: Choice of the adapter

**Goal**: The server uses the storage adapter that the settings name, from its own file or from one folder, or it does not start. **Priority**: P1.
**Prompt**: [tasks/WP01-choice-of-the-adapter.md](tasks/WP01-choice-of-the-adapter.md). **Subtasks**: T001 to T005.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-016, NFR-003, C-001, C-002
**Dependencies**: none

### WP02: Adapter kit and example

**Goal**: One command gives an author all they need, and an example outside the main build proves it on every `verify`. **Priority**: P1.
**Prompt**: [tasks/WP02-kit-and-example.md](tasks/WP02-kit-and-example.md). **Subtasks**: T006 to T009.
**Requirements**: FR-011, FR-012, FR-013, FR-014, NFR-001, C-005
**Dependencies**: Depends on WP01

### WP03: Guide

**Goal**: Someone who never saw Kiblet's source writes, tests and runs an adapter with one page. **Priority**: P2.
**Prompt**: [tasks/WP03-guide.md](tasks/WP03-guide.md). **Subtasks**: T010 to T012.
**Requirements**: FR-015, C-007
**Dependencies**: Depends on WP02

Every package also keeps NFR-002 (coverage), C-003, C-004 (out of scope), C-006 (public repository) and C-007 (delivery).

## Shared-file protocol

| File | Owner | Others | Allowed edit |
|---|---|---|---|
| `docs/operating.md`, `README.md` | WP03 | none | |
| root `build.gradle`, `kiblet-core/build.gradle` | WP02 | none | |
| `kiblet-core/gradle.lockfile` | WP02 | none | written with the README's command, never by hand |
| any file of an earlier package | its owner | a later package | only a mistake that blocks it; the smallest fix with a test, named in the report |

## Hand-back points

- **H-1**: a rule in `contracts/` that cannot be built or contradicts the spec. Stop, report, do not choose.
- **H-2** (WP02): the storage port or the shared tests would have to change. Stop.

## Orchestration rules

- Agents write no git and no GitHub state. The orchestrator commits after a scope check and a key check, and merges each lane into the next.
- `feat/kiblet-adapter` is pushed after each finished phase. No other branch is pushed.
- The pull request records once: the proofs of PD-10, the walk of T012, and the time of `verify` on GitHub before and after. Limits: draft run 5 minutes (past it, stop and ask the maintainer), ready run 12 (NFR-001).
- The history is folded at the end: one planning commit, then one per work package. Every commit is signed off. The tree stays identical.
- If issue 5 is merged first and has changed the storage port, WP02's example gets the new methods before the pull request (C-005).

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | decides where the truth is kept |
| WP02 | sonnet | java-jenny | well specified, tried in R-15 |
| WP03 | sonnet | java-jenny | well specified |
| reviews | opus | reviewer-renata | every package |

## Readiness

**Regression coverage.** No existing assertion changes. `StoreConfigurationTest`, `CommandsTest`, `KibletServerTest` and `PackagedJarTest` stay as they are and must stay green: they guard the default database, its messages, the one bean and the closed store.

**Handoff.** WP02 starts from WP01's lane and needs `StoreAdapter` in the core and a server that reads both settings. WP03 starts from WP02's lane and needs `./gradlew adapterKit`. No red interval: `verify` passes at the end of each package.

**Probes.** Loading, refusals, threads, kit, example and shared tests were tried before the tasks ([research.md](research.md), R-1 to R-15). Not tried: the time on GitHub.

## Operator steps

None.

## Rulings

1. **Names in the example's build.** The example names Kiblet's version once. A new version of Kiblet turns `verify` red until that line is changed; this is wanted.
2. **How a refused start ends (WP01).** `AdapterRefused` is not an `ExitCodeGenerator`. For an exit code Spring Boot publishes an event in the context that failed to start; a listener of the actuator fails there, so the code is not set and a stack trace follows the message. `KibletServer` ends the process itself. The contract in settings.md stays as it is.
- **Changes from the check of the whole change, before the pull request:** `KibletServer` ends the process after every failed start, not only after an `AdapterRefused` (a taken port with a thread left by an adapter kept the process alive; now it ends with 1). The kit also holds the source jars. The nested build always gets the kit of this build. The example's tests see `slf4j-api`, as the guide says for a library of the server.
