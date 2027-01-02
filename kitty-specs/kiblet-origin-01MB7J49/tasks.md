# Tasks: Kiblet origin

Four work packages, one after the other: WP01 to WP04. The first starts when `main` has pull request 39 and is merged into this branch.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | The identifier and the values | WP01 |  |
| T002 | The port, the shared tests, the store in memory, the example | WP01 |  |
| T003 | SQLite, layout 6 | WP01 |  |
| T004 | The upgrade, crashes, a full disk, a database of `main` | WP01 |  |
| T005 | The desk | WP01 |  |
| T006 | The tool and the owner's version | WP01 |  |
| T007 | Twins | WP01 |  |
| T008 | Guides and the gap of issue 28 | WP01 |  |
| T009 | Counting in the core | WP02 |  |
| T010 | The port | WP02 |  |
| T011 | Shared tests and made-up data | WP02 |  |
| T012 | SQLite | WP02 |  |
| T013 | The other implementations and the guide | WP02 |  |
| T014 | Broken stores | WP02 |  |
| T015 | The desk | WP03 |  |
| T016 | The addresses | WP03 |  |
| T017 | The interface file | WP03 |  |
| T018 | Tests at the door | WP03 |  |
| T019 | The guide | WP03 |  |
| T020 | Measure | WP04 |  |
| T021 | The weekly test | WP04 |  |
| T022 | The guide for operators | WP04 |  |

## Work Packages

### WP01: The link

**Goal**: An agent can name the report that a proposal comes from. Kiblet keeps a lasting link to the record, the owner sees it with the version, and naming a record tells an agent nothing. SQLite gets layout 6; a database of `main` is upgraded whole or not at all. **Priority**: P1.
**Prompt**: [tasks/WP01-link.md](tasks/WP01-link.md). **Subtasks**: T001 to T008.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-015, FR-016, FR-017, NFR-002, NFR-004, NFR-005, C-001, C-002, C-003, C-004, C-005
**Dependencies**: none

T001 The identifier and the values (WP01)
T002 The port, the shared tests, the store in memory, the example (WP01)
T003 SQLite, layout 6 (WP01)
T004 The upgrade, crashes, a full disk, a database of `main` (WP01)
T005 The desk (WP01)
T006 The tool and the owner's version (WP01)
T007 Twins (WP01)
T008 Guides and the gap of issue 28 (WP01)

### WP02: The questions

**Goal**: Every store answers the ten questions of the overview and the one for the newest entry of a record, and all count the same. No door uses them yet. **Priority**: P1.
**Prompt**: [tasks/WP02-questions.md](tasks/WP02-questions.md). **Subtasks**: T009 to T014.
**Requirements**: FR-004, FR-006, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-013, FR-014, NFR-001, NFR-003, NFR-006, C-005
**Dependencies**: Depends on WP01

T009 Counting in the core (WP02)
T010 The port (WP02)
T011 Shared tests and made-up data (WP02)
T012 SQLite (WP02)
T013 The other implementations and the guide (WP02)
T014 Broken stores (WP02)

### WP03: The owner's addresses

**Goal**: The owner goes from everything to one rule and its records over nine addresses, in a few small answers. No agent can. **Priority**: P1.
**Prompt**: [tasks/WP03-addresses.md](tasks/WP03-addresses.md). **Subtasks**: T015 to T019.
**Requirements**: FR-006, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-016, NFR-003, C-002, C-004, C-006
**Dependencies**: Depends on WP02

T015 The desk (WP03)
T016 The addresses (WP03)
T017 The interface file (WP03)
T018 Tests at the door (WP03)
T019 The guide (WP03)

### WP04: Numbers

**Goal**: The numbers of the specification are measured on one computer, before and after, and `docs/operating.md` says what is true now. **Priority**: P1.
**Prompt**: [tasks/WP04-numbers.md](tasks/WP04-numbers.md). **Subtasks**: T020 to T022.
**Requirements**: FR-014, FR-016, NFR-001, NFR-002, NFR-003, NFR-004, NFR-006
**Dependencies**: Depends on WP03

T020 Measure (WP04)
T021 The weekly test (WP04)
T022 The guide for operators (WP04)

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `SqliteStore`, `SourceRecords`, `MemoryStore`, `MemoryRecords`, `OwnerSide` and `Records` of the example, `AdapterJar`, `docs/adapters.md` | WP01 | WP02 | what the new questions need |
| `OwnerView` | WP02 | WP01 | only comments about `madeFrom` |
| `StoreContract`, `SourceRecordsContract`, `Samples`, `BrokenStores`, `BrokenStoresTest` | WP01 | WP02 | new stories and broken stores |
| `HistoryGuardTest`, `OldProposalsTest` | WP01 | WP02 | only so that they compile |
| `KibletTest`, `ApprovalTest` and other tests of the core that implement a view | WP02 | WP01 | only the new method, so that they compile |
| `CoreArchitectureTest` | WP02 | WP01 | only if `core.map` needs a line |
| `openapi/owner.yaml` | WP01 | WP03 | everything about the nine addresses |
| `Records` of the core, `AllowedTest`, `docs/sources.md` | WP01 | WP03 | what the owner's answers need |
| `Items`, `SqliteMap`, `core.map` | WP01, WP02 | the later ones | only a mistake that blocks: the smallest fix with a test, named in the log |
| anything under `src/main` | its owner | WP04 | none: a number past its limit is a hand-back |

A package may add a new file beside its own, or change a test that only has to compile after a new signature, if no other package owns it, and names it in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the specification or the contract that cannot be kept or contradicts another; anything that an agent could learn by naming a record; a number past its limit. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off.
2. Before WP01: pull request 39 is on `main`, `origin` is fetched anew, `main` is merged, `verify` is green, and the plan is checked against what was merged.
3. The next package starts from the approved commit of the one before.
4. `feat/kiblet-origin` is pushed after each finished phase and each approved package with a green `verify`. No other branch is pushed.
5. Before the pull request: `main` is merged if it moved, `verify`, `weekly` once, a squad over the whole diff, then one commit for planning and one for each package, with the same tree. After it: the CI time of `verify` against `main` (NFR-006), named in the pull request.
6. Measurements run alone on the computer.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | what an agent can learn, upgrade, crash |
| WP02 | opus | java-jenny | the counting that all else shows |
| WP03 | opus | java-jenny | many fields that an app rests on |
| WP04 | sonnet | java-jenny | numbers and one guide, written down exactly |
| reviews | opus | reviewer-renata | every package; WP01 also looks only for a leak, with a second seat |

## Operator steps

None before the merge. After it: a backup before the new version starts on a real database (`docs/operating.md`).

## Rulings

1. `main` with pull request 39 (`a318aa8`) was merged before WP01 and the plan checked against it: no new layout; `isListed`, which decides what `record_done` accepts, is the same; still one place adds entries about records; the two new questions of `SourceChanges` read by other indexes. A source that is gone can still share its answers; it holds no items for that.
2. WP01, first review (two reviewers, both rejected). Blocking: no test notices when a place is compared without its address or branch; a refusal of `propose_rule` was not the same work for every report. The port's question for a report now gives no text and does the same work for an identifier that it does not find; PD-2 and the contract are changed.
3. WP01, second review (one approved, the leak reviewer rejected). A refusal was still not the same work in every case. The answer of the rule is now stored with the entry; PD-2 and the contract are changed again.
4. Allowed out of the map for WP01: `core/store/LastReport.java`, `core/Offer.java` (the rule, so that a store can apply it) and `Offers.java` of the SQLite store, with their tests; the comment of `Noticed`; `RandomReadingsTest` (the stored answer against the list, over random histories); `RecordDoneTest` of the SQLite store (ruling 6).
5. Accepted: standings that the core cannot read stop the storing of an entry and the upgrade (the core never writes such). Storing an entry with standings of millions of characters takes up to some 30 ms more. A database with standings of some 50 million characters needs more than 256 MB for the upgrade, as `main` does to list its reports; the file then stays at layout 5, unchanged.
6. Added to WP01 by the coordinating agent: `record_done` answers a report that is held back like a made-up one, whatever its size. It asks the same question as `propose_rule`.
7. Added by the coordinating agent, as a small commit of its own in the lane of WP01: `waiting_records` takes the same time whatever the size of what is held back. `ProjectView.reports` leaves out reports that may not be named, and the store reads nothing long of them. Allowed for it: `WaitingRecordsTest` of the SQLite store, `VisibleReport` (comment), `RecordsTest`, `MemoryStoreTest`.
8. Allowed out of the map for WP02: one line in `kiblet-store-tests/build.gradle` (the stories against a broken store run only through `BrokenStoresTest`) and `MadeUpTest`.
9. WP03: `MapNumbersTest` is allowed out of the map, and gives Kiblet the sources of `MadeUp` directly and not in the settings of the server, which would try to read them from the network. The rules of an item that has none take a second count, to tell it from an item that does not exist: accepted, it stays below the limit and the port stays as it is. The very first request after a start took up to 996 ms: the reviewer measured up to 1,211 ms when the file is not in the cache of the system (about 480 the work, 250 Java that is still cold, 400 the disk). NFR-001 sets its limit after one warm-up call, so this is no breach; WP04 measures both, and the pull request names them.
10. WP04: the memory of the process under a steady load is not measured: every measurement ran with `-Xmx256m` and none ran out of it. The review of WP03 saw 338 MB for the whole process with 16 requests at once. The comments of tests from WP01 that named a wrong criterion of the issue are corrected here.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `HistoryGuardTest` | a table with a way past "only added" | the two new tables are in its complete list; a trigger that refuses nothing is planted |
| `UpgradeTest` | a rule or answer lost in an upgrade | the old files stay, a fourth one of layout 5 is added |
| `SearchIndexCrashTest` | a half upgrade to layout 5 | the same kills, up to layout 5; layout 6 has its own in `ItemsCrashTest` |
| `OldProposalsTest` | a call that reads more than its answer needs | the question for a report is watched, and expected only if one is sent |
| `ToolListTest` | tools that cost an agent too many tokens | the same limit; the file is compared as before |
| `AllowedTest` | a method that changes something without a proof of the owner | the list stays exact; the new ones only read |
| `TwinsTest` | an answer that shows what is hidden | the old pairs and leaks stay |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | approved commit of WP01 | `git merge-base --is-ancestor <commit> HEAD`; `Items.java` is there |
| WP02 to WP03 | lane of WP03 | approved commit of WP02 | same; `SqliteMap.java` is there |
| WP03 to WP04 | lane of WP04 | approved commit of WP03 | same; `MapAddresses.java` is there |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Can the groups and their connections be counted within a second and 256 MB? | yes, at most some 0.4 seconds | research R-1 |
| Does a hidden report take as much work as a made-up one? | yes, if the query names its index | research R-2 |
| Does the upgrade with long texts take at most 60 seconds? | not known | T004, early; stop condition: longer, or out of memory; decided by the orchestrator |
| Do whole answers with texts stay below a second? | not known | T012, early, for the questions; T020 over HTTP; stop condition: 700 ms, one second; decided by the orchestrator |

**Time.** `./gradlew verify` on `main` at `e2b9617` on the computer of this mission, 4 processors: 6:02.
