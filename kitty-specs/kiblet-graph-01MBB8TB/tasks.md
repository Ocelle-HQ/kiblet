# Tasks: Kiblet graph

Five work packages. WP01 starts when `main` has pull request 41 and is merged into this branch. WP03 and WP04 can be made side by side once T012 has passed.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Counting in the core | WP01 |  |
| T002 | The port and all stores | WP01 |  |
| T003 | Shared tests | WP01 |  |
| T004 | The desk and the address | WP01 |  |
| T005 | The file and the guides | WP01 |  |
| T006 | The values and the port | WP02 |  |
| T007 | SQLite | WP02 |  |
| T008 | The other stores | WP02 |  |
| T009 | Shared tests | WP02 |  |
| T010 | The desk | WP02 |  |
| T011 | The guide | WP02 |  |
| T012 | The first figure, and the module | WP03 | [P] |
| T013 | What only ArcadeDB has | WP03 | [P] |
| T014 | Cypher | WP03 | [P] |
| T015 | The shared tests | WP03 | [P] |
| T016 | Libraries and licences | WP03 | [P] |
| T017 | Settings and state | WP04 | [P] |
| T018 | The folder | WP04 | [P] |
| T019 | The one thread | WP04 | [P] |
| T020 | The runner and its place in the server | WP04 | [P] |
| T021 | The addresses | WP04 | [P] |
| T022 | Harm | WP04 | [P] |
| T023 | Harm with the real library | WP05 |  |
| T024 | Measure | WP05 |  |
| T025 | The weekly test | WP05 |  |
| T026 | The guide | WP05 |  |

## Work Packages

### WP01: What hangs on a record

**Goal**: The owner can ask which current rules hang on a record, each with its steps, the rule that it hangs on and the kind of connection, with clashes or without them. There is no graph yet. **Priority**: P1.
**Prompt**: [tasks/WP01-hanging.md](tasks/WP01-hanging.md). **Subtasks**: T001 to T005. **Concern**: IC-01.
**Requirements**: FR-006, FR-008, FR-016, NFR-001, C-001, C-003, C-006
**Dependencies**: none

T001 Counting in the core (WP01)
T002 The port and all stores (WP01)
T003 Shared tests (WP01)
T004 The desk and the address (WP01)
T005 The file and the guides (WP01)

### WP02: The port and the feed

**Goal**: The core has a port for a graph, every store gives what was stored after a position, and shared tests hold any graph equal to the store. The desk can be given a graph, and takes its answer only if it is from the newest position. **Priority**: P1.
**Prompt**: [tasks/WP02-port-and-feed.md](tasks/WP02-port-and-feed.md). **Subtasks**: T006 to T011. **Concern**: IC-02.
**Requirements**: FR-001, FR-002, FR-004, FR-005, FR-008, FR-016, NFR-003, C-001, C-002
**Dependencies**: Depends on WP01

T006 The values and the port (WP02)
T007 SQLite (WP02)
T008 The other stores (WP02)
T009 Shared tests (WP02)
T010 The desk (WP02)
T011 The guide (WP02)

### WP03: ArcadeDB

**Goal**: A new module keeps the graph in ArcadeDB, inside the process, and passes the shared tests. It is in the server file, and nothing uses it yet. **Priority**: P1.
**Prompt**: [tasks/WP03-arcadedb.md](tasks/WP03-arcadedb.md). **Subtasks**: T012 to T016. **Concern**: IC-03.
**Requirements**: FR-002, FR-007, FR-008, FR-014, FR-015, FR-017, NFR-001, NFR-006, NFR-007, NFR-010, C-005
**Dependencies**: Depends on WP02

T012 The first figure, and the module (WP03)
T013 What only ArcadeDB has (WP03)
T014 Cypher (WP03)
T015 The shared tests (WP03)
T016 Libraries and licences (WP03)

### WP04: The graph in the server

**Goal**: The server makes the graph, follows, asks it, shows how it is and stops it, and nothing that the graph does can harm it. This is shown with a planted adapter that fails in every way. **Priority**: P1.
**Prompt**: [tasks/WP04-server.md](tasks/WP04-server.md). **Subtasks**: T017 to T022. **Concern**: IC-04.
**Requirements**: FR-003, FR-004, FR-005, FR-009, FR-010, FR-011, FR-012, FR-013, FR-014, FR-017, NFR-002, NFR-008, NFR-009, C-002, C-003, C-004
**Dependencies**: Depends on WP02

T017 Settings and state (WP04)
T018 The folder (WP04)
T019 The one thread (WP04)
T020 The runner and its place in the server (WP04)
T021 The addresses (WP04)
T022 Harm (WP04)

### WP05: Proof, numbers and the guide

**Goal**: With the real library and the packaged server, each criterion of the issue is shown, the numbers are measured, and an operator finds all they need in one guide. **Priority**: P1.
**Prompt**: [tasks/WP05-proof.md](tasks/WP05-proof.md). **Subtasks**: T023 to T026. **Concern**: IC-05.
**Requirements**: FR-002, FR-003, FR-009, FR-011, FR-012, FR-015, NFR-001, NFR-002, NFR-003, NFR-004, NFR-005, NFR-006, NFR-007, NFR-008, NFR-009, NFR-010, C-006
**Dependencies**: Depends on WP03, WP04

T023 Harm with the real library (WP05)
T024 Measure (WP05)
T025 The weekly test (WP05)
T026 The guide (WP05)

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `OwnerDesk`, `AllowedTest`, `OverviewTest`, `KibletTest` | WP02 | WP01 | the new question |
| `BrokenStores`, `BrokenStoresTest`, `AdapterJar`, `SqliteStore`, `docs/adapters.md` | WP02 | WP01 | what the new question needs |
| `MapView`, `Tally`, `SqliteMap`, `MemoryMap`, `MapSide` | WP01 | WP02 | what the feed shares with them: the rule for links, where an item is shown from |
| `MapContract`, `MapHistories`, `PlainCount`, `MadeUp` | WP01 | WP02 | only so that they also run against a graph; no assertion |
| tests of the core that implement a view | none | WP01, WP02 | only the new method, so that they compile |
| `openapi/owner.yaml`, `docs/approving-app.md` | WP01 | WP04 | everything about `/owner/graph` |
| `docs/adapters.md` | WP02 | WP03 | only what the real adapter shows to be wrong, and the sentence under *Libraries* |
| `docs/graph.md`, `README.md` | WP03 | WP05 | all but the table of libraries |
| `core.graph`, `FeedContract`, `GraphContract`, `GraphHistories`, `MemoryGraph` | WP02 | WP03, WP04 | only a mistake that blocks: the smallest fix with a test, named in the log |
| `OpenApiMatchesServerTest`, `EveryAddressTest` and other tests of `/owner` that list all addresses, tests of the stop | none | WP01, WP04 | the new addresses; the graph closes too |
| anything under `src/main` | its owner | WP05 | none: a number past its limit is a hand-back |

WP03 and WP04 share no file but for a blocking mistake in what WP02 made: while both are at work it is reported first, and the orchestrator gives it to one of them and merges it into the other lane. A package may add a new file beside its own, or change a test that only has to compile after a new signature, if no other package owns it, and names it in the log. Only WP03 adds a dependency and changes lock files.

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the specification or the contract that cannot be kept or contradicts another; any way in which the graph can harm the server that is not covered; a number past its limit, also `verify` more than 60 seconds slower in all than before WP01. Stop, report, do not choose.
- **H-2** (WP03, T012 and WP05, T024): more than 768 MB for the whole process with the graph, or 512 MB without it. Only the owner can name another number.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off.
2. Before WP01: pull request 41 is on `main`, `origin` is fetched anew, `main` is merged, `verify` is green, its time is noted, and the plan is checked against what was merged.
3. WP02 starts from the approved commit of WP01, WP03 from that of WP02, and WP04 too, but only after T012 has passed. WP05 starts when both are merged into its lane and `verify` is green there. A lock file is written again after a merge, never merged by hand.
4. `feat/kiblet-graph` is pushed after each finished phase and each approved package with a green `verify`. No other branch is pushed.
5. Before the pull request: `main` is merged if it moved, `verify`, `weekly` once, a squad over the whole diff with one lens only on harm, then one commit for planning and one for each package, with the same tree. After it: the CI time of `verify` against `main` (NFR-006), named in the pull request.
6. Measurements run alone on the computer, so figures of time that WP03 takes while WP04 works are only for orientation; WP05 takes them alone.
7. The pull request names the memory of the whole server with the graph on and off, the size of the server file before and after, the follow-up of BD-6, who decided BD-5 and BD-6, and that the comparison with another database is a described result only.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | a walk whose every rule is a promise |
| WP02 | opus | java-jenny | a change that is missed makes the graph wrong without a word |
| WP03 | opus | java-jenny | a large library with a life of its own |
| WP04 | opus | java-jenny | threads, folders and every way to fail |
| WP05 | opus | java-jenny | the proof that it does no harm |
| reviews | opus | reviewer-renata | every package; WP04 also with a second seat that looks only for harm |

## Operator steps

None before the merge. The graph is off until someone sets `kiblet.graph`.

## Rulings

1. **Time of `hanging` in the store (WP01, T002).** The first call was slower than the 700 ms at which the work had to stop: up to 750 ms, and up to 1.8 s if the system has not read the file yet. Nearly all of it is the pass over all versions that each question of the overview makes since issue 32, whose first call is as slow. NFR-001 did not say which call it means. It now says the same as issue 32: each of 20 calls after one to warm up. There every form takes at most 645 ms. The wording was made clear after the figures were known, so the pull request names the first calls too. A faster pass is not part of this mission.
2. **Later figures in WP03 and WP05** are taken the same way; the first call is noted beside them.
3. **The first read for a graph (WP02, T007).** Ruling 1 does not hold for it: the graph is made at each start, so the first part is no rare case. It held the store for 130 to 160 ms, more than the 100 ms of NFR-003. With parts of 1, 10, 50, 100 and then 200 it was 80 to 95 ms on two forms and 114 to 118 ms on the hardest one, in a process that did nothing before. So the runner (T020) starts a making with these parts. The limit stays. WP04 measures the first part in the running server; more than 100 ms is a hand-back.
4. **A `Beside` that throws (WP02, T010).** The desk does not catch it, as the port forbids it. The server's `Beside` therefore lets nothing out, also no `Error` (T020, T022).
5. **Memory, the first figure (WP03, T012).** At most 709 MB for the whole process with the graph, the largest data and the whole heap of 384 MB in use; 551 to 633 MB in plain runs. So WP04 starts. WP05 (T024) measures with all connections busy, as only 59 MB are left. Without the graph, 384 MB of heap can need up to 598 MB, more than the 512 MB of BD-4: for a server with 512 MB the guide names a smaller heap, which T024 measures with all of it in use.
6. **The first read for a graph, in the running server (WP04, T020).** With the small parts of ruling 3 it held the store for 55 to 114 ms; on the hardest form each of three starts was above 100 ms, by 14 ms at most. The part after it reads nearly the same in 15 to 33 ms, so the rest is code that runs for the first time. Smaller parts or another query would not change that, and small questions before it did not help for certain. NFR-003 now allows 150 ms for one of the first parts after a start. This number was raised after the figures were known, and the pull request says so. All other parts keep 100 ms. For comparison: the first question of the overview in a new process, measured with `hanging` (ruling 1), holds the store for 300 to 750 ms.
7. **The limit of size (WP04, T021).** Kiblet looks before each part, so the files can pass the limit by what one part adds. That is enough; the reserve on the disk is far larger.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `MapHistories`, `PlainCount` | a store that counts wrongly in some order of events | the same comparisons; new kinds of links come in beside the old ones, and the share of each kind of event that it needs to see is still asserted |
| `BrokenStoresTest` | a shared test that cannot fail | the old broken stores stay; the walk has its own |
| `OverviewTest` | an answer whose texts and numbers are from two moments | the same assertions without a graph, and again with a planted one |
| `AllowedTest` | a method that changes something without a proof of the owner | the list stays exact; the new one only reads |
| `ConnectionsTest` | more connections than the memory can hold | the old cases stay as they are, since without the setting nothing changes |
| `StoreConfigurationTest` | a store closed under a reading, a stop that hangs | the same cases without the graph, and again with one that hangs |
| `OpenApiMatchesServerTest`, `EveryAddressTest` | an address that is not in the file, or open to the wrong one | three more addresses in the same lists |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| pull request 41 to WP01 | `feat/kiblet-graph` | the merge of `main` | `MapView.java` is there, `verify` is green |
| WP01 to WP02 | lane of WP02 | approved commit of WP01 | `git merge-base --is-ancestor <commit> HEAD`; `HangingAddressTest.java` is there |
| WP02 to WP03 and to WP04 | both lanes | approved commit of WP02 | same; `GraphContract.java` is there |
| WP03 and WP04 to WP05 | lane of WP05 | both approved commits | same for both; `ArcadeAdapter.java` and `GraphRunner.java` are there; `verify` is green after the merge |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Is ArcadeDB fast enough and small enough on the disk? | yes | research R-2, R-3 |
| Does it run inside the server file, and do its threads stay in our group? | yes, 27.8 MB more | research R-6 |
| Can the store give its changes without a new index within 100 ms? | yes, at most 65 ms in Python | research R-5; T007 measures it in Java; stop condition: 100 ms; decided by the orchestrator |
| Does it hold up the stop? | by itself up to 30 seconds; not when it is taken out of its register | research R-11 |
| Does the server with the graph stay below 768 MB? | likely, at most 644 MB in a first look (research R-12); **not proven: WP03 stays conditional** | T012, first; stop condition: more; decided by the owner; to be changed then: BD-4, PD-8, the guide |
| Does `hanging` stay below a second in the store? | the pass that it needs takes at most 440 ms on one form | T002 stopped here: after one call every form takes at most 645 ms; a first call up to 750 ms, and up to 1.8 s with a file that is not read yet. See *Rulings* |
