# Tasks: Kiblet word search

Four work packages, one after the other: WP01 to WP04.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Words | WP01 |  |
| T002 | Question | WP01 |  |
| T003 | Ranking | WP01 |  |
| T004 | Finding among 200 rules | WP01 |  |
| T005 | Port | WP02 |  |
| T006 | Shared tests, the store in memory, the example | WP02 |  |
| T007 | SQLite, layout 5 | WP02 |  |
| T008 | Guards | WP02 |  |
| T009 | The upgrade, crashes and a full disk | WP02 |  |
| T010 | A database that `main` made | WP02 |  |
| T011 | The other implementations and the guide | WP02 |  |
| T012 | Search words into the core | WP03 |  |
| T013 | What may look alike | WP03 |  |
| T014 | The search of the owner | WP03 |  |
| T015 | The tool | WP03 |  |
| T016 | Random histories and twins | WP03 |  |
| T017 | Guides | WP03 |  |
| T018 | Measure | WP04 |  |
| T019 | `docs/operating.md` | WP04 |  |

## Work Packages

### WP01: Words and ranking

**Goal**: The core turns any text into words and a question, and ranks what was found. Plain Java; nothing uses it yet. **Priority**: P1.
**Prompt**: [tasks/WP01-words.md](tasks/WP01-words.md). **Subtasks**: T001 to T004.
**Requirements**: FR-005, FR-008, FR-009, FR-012, C-005
**Dependencies**: none

T001 Words (WP01)
T002 Question (WP01)
T003 Ranking (WP01)
T004 Finding among 200 rules (WP01)

### WP02: Storage

**Goal**: Every store keeps search words, finds rules by words, and shows a project nothing that it may not see. SQLite gets layout 5; a database of `main` is upgraded whole or not at all. No door uses it yet. **Priority**: P1.
**Prompt**: [tasks/WP02-storage.md](tasks/WP02-storage.md). **Subtasks**: T005 to T011.
**Requirements**: FR-002, FR-004, FR-006, FR-007, FR-010, FR-011, FR-012, FR-013, NFR-003, NFR-005, C-001, C-003, C-004
**Dependencies**: Depends on WP01

T005 Port (WP02)
T006 Shared tests, the store in memory, the example (WP02)
T007 SQLite, layout 5 (WP02)
T008 Guards (WP02)
T009 The upgrade, crashes and a full disk (WP02)
T010 A database that `main` made (WP02)
T011 The other implementations and the guide (WP02)

### WP03: Core and server

**Goal**: An agent sends search words and hears what may look alike. The owner sees the words and searches all rules. Nothing hidden shows. **Priority**: P1.
**Prompt**: [tasks/WP03-core-and-server.md](tasks/WP03-core-and-server.md). **Subtasks**: T012 to T017.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-009, FR-013, NFR-004, NFR-005, C-001, C-002, C-004, C-005
**Dependencies**: Depends on WP02

T012 Search words into the core (WP03)
T013 What may look alike (WP03)
T014 The search of the owner (WP03)
T015 The tool (WP03)
T016 Random histories and twins (WP03)
T017 Guides (WP03)

### WP04: Numbers

**Goal**: The numbers of the specification are measured on one computer with the data of `main`, and `docs/operating.md` says what is true now. **Priority**: P1.
**Prompt**: [tasks/WP04-numbers.md](tasks/WP04-numbers.md). **Subtasks**: T018 to T019.
**Requirements**: FR-013, NFR-001, NFR-002, NFR-003, NFR-005
**Dependencies**: Depends on WP03

T018 Measure (WP04)
T019 `docs/operating.md` (WP04)

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `KibletTest`, `ApprovalTest`, `WatchedStore` and other tests of the core that implement or wrap a view | WP03 | WP02 | only the new methods, so that they compile |
| `RandomHistories`, `Model`, `Step` | WP03 | WP02 | only what lets `Parts` compare the new questions at each step |
| `TextRules` | WP03 | WP01 | only makes the check for default-ignorable characters reachable from `core.search` |
| `core.search` | WP01 | WP02, WP03 | only a mistake that blocks: the smallest fix with a test, named in the log |
| the port, the stores, the example, `Parts`, `StoreContract`, `Samples`, `BrokenStores`, `docs/adapters.md` | WP02 | WP03 | the same |
| `docs/agents.md`, `docs/approving-app.md` | WP03 | none | |
| anything under `src/main` | its owner | WP04 | none: a number past its limit is a hand-back |

A package may add a new file beside its own, or change a test that only has to compile after a new signature, if no other package owns it, and names it in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the spec or the contract that cannot be kept or contradicts another; anything that a project could learn from the list; a measurement past its limit. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off.
2. The next package starts from the approved commit of the one before.
3. `feat/kiblet-word-search` is pushed after each finished phase and each approved package with a green `verify`. No other branch is pushed.
4. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff, then one commit for planning and one for each package, with the same tree. After it: the CI time of `verify` against `main` (NFR-005), named in the pull request.
5. Measurements run alone on the computer.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | small, but every store rests on it |
| WP02 | opus | java-jenny | projects apart, upgrade, crash |
| WP03 | opus | java-jenny | what an agent hears, twins |
| WP04 | sonnet | java-jenny | numbers and one guide, written down exactly |
| reviews | opus | reviewer-renata | every package; WP02 and WP03 also look for a leak |

## Operator steps

None before the merge. After it: a backup before the new version starts on a real database (`docs/operating.md`).

## Rulings

1. WP01: the small words also hold words that join or point ("and", "that", "en", "dat"), because two rules would else share "two words" through one of them. No word that turns a rule around is one ("not", "without", "zonder").
2. WP01: six of the 204 made-up rules got richer search words after the first run of the finding test. No question and no code changed. The reviewer therefore writes questions of their own, and the pull request names both numbers.
3. WP02: the steps that SQLite counts for a question also depend on the number of parts of the index file, which each change by anyone moves (seen: 3,485 or 4,202 steps for the same question). The rows that are read are the same with and without what is hidden. This says that something was written, as the wait for a writer does today, and not what or by whom. It is accepted and named in the pull request; the tests of the time make the index one part first.
4. WP02: `verify` took about 33 seconds more on the computer of the implementer, where the limit of 30 is for CI (NFR-005). It is measured there with the pull request; if it is over, the broken stores run fewer tests of the contract. WP03 adds no test that runs longer than a few seconds.
5. WP02: a new test helper `SearchTwins`, a hook in `RandomHistories`, and the new method in two test classes of the core are allowed.
6. WP03 does the three small remarks of the review of WP02 in `StoreContract` (a story: the own proposal of a project for another project is not found by it; the line "it is there" asks for 100) and in the comment of `SearchIndex.writeNow`, and may change `SearchTwins` and the lists of `BrokenStoresTest` where the new story needs it.
7. WP03: hidden characters in search words get a field of their own, `searchWordsHiddenCharacters`. A new value of `hiddenCharacters`, as the contract had it, is a break for the check of the interface file. The check stays as strict as it is.
8. WP03: three more tests change: `OtherProjectTest` (29 arguments; the list of a reply names only rules of the asker), the list of field names in the `WordsTest` of the server, and one exact answer in `ProposalAddressesTest`. `MemoryStore` remembers the words of a text, so that the shared tests stay fast.
9. WP03: `verify` was about a minute over `main`, so the test time is cut here: the stores that break only the search run only the stories about the search, and `TwinsTest` puts more hidden things into one case.
10. WP03: `verify` is now 27 to 36 seconds over `main` on this computer. That is accepted until CI measures it (ruling 4), and the crash tests keep all their kill points. Two more changes for time are allowed: `TextRules.isDefaultIgnorable` answers at once below the first range, and `SearchIndexTest` uses 300 hidden proposals instead of 3,000, because it counts rows and 300 still show a read of hidden rows. `SqliteRandomHistoriesTest` changes too, so that `SearchTwins` asks the database of the history itself.
11. WP04 also does three small things that came up in the review of WP03 and with the charters of `main`. A test shows that search words are in no charter and not in the owner's list of what agents get (`CharterInServerTest`, `AgentRulesAddressTest`). `SearchIndexTest` checks that an own proposal for another project has no row that the project could ask. `docs/approving-app.md` or the interface file says that a `+` is sent as `%2B`. "Before" in the measurements is `main` with the charters, and memory is also measured under a steady load.
12. WP04: `propose_rule` with a short text was over the limit of NFR-001 (7.5 to 22 ms on data A, 126 to 191 ms on data B). The limit stays. The search asks the database once for each hit and each word, so WP04 also makes that faster in the SQLite adapter (`SearchIndex`, `Proposals`, `SqliteStore` and their tests). What is found, the order, the layout and which rows are read for whom stay as they are.
13. WP04: accepted: parts of the index are put together with each act and at the end of the upgrade, a project's versions are read once in a call, and the reading of versions got faster for all calls. With data A and B `propose_rule` is within NFR-001. The file of 10,000 short rules grows by about 51 percent instead of 34, and a short proposal there stays about 20 percent slower than on `main`; no limit covers that data, so the pull request names both.
14. WP04 also takes away what the static analysis newly finds in the code and tests of WP01 to WP03, because the check in CI fails on each new finding. Only the form of the code changes, not what it does; the files are those named in the review of WP04 and in the list given to the implementer.
15. Review of the open pull request: a repeat of a proposal starts no search any more. Without this one key could keep the only lock of the store with repeats that no limit counts. So a key can start at most as many searches as proposals, 200 in 24 hours, in every store, and nothing hidden plays a part. One new proposal made for the purpose can still take about a quarter of a second. Accepted: the owner's search for a word that all rules have takes longer, because equal hits are put in order by their state (14 to about 22 ms on data B, 23 to about 56 ms with 10,000 short rules; the limit is a second). The stored words change once more, which is free as long as layout 5 is not on `main`.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `HistoryGuardTest` | a table with a way past "only added" | all tables but five named ones stay in it, and a planted normal table under a name of the exception fails |
| `UpgradeTest` | a rule or answer lost in an upgrade | the old files stay, a third one of layout 4 is added |
| `ProposalsCrashTest` | a half upgrade to layout 4 | the same kills, up to layout 4; layout 5 has its own |
| `OldProposalsTest` | a call that reads more than its answer needs | the new question joins the watched ones, expected only for a proposal |
| `ToolListTest` | tools that cost an agent too many tokens | the same limit; the list of the file is compared as before |
| `AllowedTest` | a method that changes something without a proof of the owner | the list stays exact, one more that only reads |
| `TwinsTest` | an answer that shows what is hidden | the old pairs and leaks stay |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | approved commit of WP01 | `git merge-base --is-ancestor <commit> HEAD`; `Ranking.java` is there |
| WP02 to WP03 | lane of WP03 | approved commit of WP02 | same; `SearchIndex.java` is there |
| WP03 to WP04 | lane of WP04 | approved commit of WP03 | same; `SearchAddresses.java` is there |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Which form of the index? | whole words with their beginning | research R-1 |
| Does the form with names, deletes and beginnings work in the driver, and what does it cost? | yes; numbers in the table | research R-2 |
| Does a bound on the row number hide the cost of older rows? | no; so they have a name of their own | research R-2 |
| Where does a full disk fail? | at the commit, unless FTS5 is made to write before it | research R-2; T009 checks it for good |
| Does the upgrade of data A take at most 60 seconds with 256 MB? | the index alone took 17.5 s; the whole is not known | T009, early; stop condition: longer, or out of memory; decided by the orchestrator |

**Time.** `./gradlew verify` on `main` at `c6a1f40` on the computer of this mission, 4 processors: 2:54.
