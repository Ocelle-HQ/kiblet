# Tasks: Kiblet exceptions

Six work packages: WP01 and WP03 together; then WP02; then WP04 and WP05 together; then WP06.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Types and port | WP01 | [P] |
| T002 | Shared tests and the store in memory | WP01 |  |
| T003 | SQLite | WP01 |  |
| T004 | Guards | WP01 |  |
| T005 | Killed in the middle | WP01 |  |
| T006 | A database that `main` made | WP01 |  |
| T007 | The other implementations and the guide | WP01 |  |
| T008 | Four questions for `Sight` | WP02 |  |
| T009 | `Exceptions`: the answer to a drift report | WP02 |  |
| T010 | `Exceptions`: a request | WP02 |  |
| T011 | `ProjectDesk` | WP02 |  |
| T012 | `OwnerDesk` | WP02 |  |
| T013 | Reasons with words, status and data | WP02 |  |
| T014 | Random histories | WP02 |  |
| T015 | `Values` | WP03 | [P] |
| T016 | Use it wherever a rule is shown | WP03 |  |
| T017 | Texts that try it | WP03 |  |
| T018 | The guide | WP03 |  |
| T019 | Failures and the header | WP04 | [P] |
| T020 | Limits of a key | WP04 |  |
| T021 | `report_drift` | WP04 |  |
| T022 | `request_exception` and `get_exceptions` | WP04 |  |
| T023 | Exceptions in `get_rules` | WP04 |  |
| T024 | List of tools and the text at connecting | WP04 |  |
| T025 | Texts that try it | WP04 |  |
| T026 | Look at requests | WP05 | [P] |
| T027 | Yes, no, withdrawal | WP05 |  |
| T028 | Drift reports | WP05 |  |
| T029 | `openapi/owner.yaml` | WP05 |  |
| T030 | Guides for the owner | WP05 |  |
| T031 | The twins | WP06 |  |
| T032 | At once | WP06 |  |
| T033 | Measurements | WP06 |  |
| T034 | Guides | WP06 |  |
| T035 | With a real client | WP06 |  |
| T036 | Every criterion | WP06 |  |

## Work Packages

### WP01: Storage

**Goal**: Both stores and the example keep requests, answers, withdrawals and drift reports: whole or not at all, never changed, and a project gets only its own from after it last became public. A database of `main` is upgraded. **Priority**: P1.
**Prompt**: [tasks/WP01-storage.md](tasks/WP01-storage.md). **Subtasks**: T001 to T007.
**Requirements**: FR-002, FR-008, FR-014, FR-017, NFR-002, NFR-004, NFR-005, C-003, C-005, C-006, C-007
**Dependencies**: none

- [ ] T001 Types and port
- [ ] T002 Shared tests and the store in memory
- [ ] T003 SQLite
- [ ] T004 Guards
- [ ] T005 Killed in the middle
- [ ] T006 A database that `main` made
- [ ] T007 The other implementations and the guide

### WP02: Core

**Goal**: The core answers a drift report by the first row that fits, stores one request for a break, and lets only the owner answer it. A yes for one case never shows as allowed in another. **Priority**: P1.
**Prompt**: [tasks/WP02-core.md](tasks/WP02-core.md). **Subtasks**: T008 to T014.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-011, FR-012, FR-014, NFR-002, NFR-004, NFR-005, C-001, C-002, C-005, C-006, C-007
**Dependencies**: Depends on WP01

- [ ] T008 Four questions for `Sight`
- [ ] T009 `Exceptions`: the answer to a drift report
- [ ] T010 `Exceptions`: a request
- [ ] T011 `ProjectDesk`
- [ ] T012 `OwnerDesk`
- [ ] T013 Reasons with words, status and data
- [ ] T014 Random histories

### WP03: Values in their place

**Goal**: In no answer of a tool can a value of a rule look like the start of a rule or like a line of Kiblet (issue 21). Stored rules get this too. **Priority**: P1.
**Prompt**: [tasks/WP03-values-in-their-place.md](tasks/WP03-values-in-their-place.md). **Subtasks**: T015 to T018.
**Requirements**: FR-015, NFR-004, NFR-005, C-005, C-006, C-007
**Dependencies**: none

- [ ] T015 `Values`
- [ ] T016 Use it wherever a rule is shown
- [ ] T017 Texts that try it
- [ ] T018 The guide

### WP04: Agent tools

**Goal**: An agent reports drift, asks for an exception and reads the answers, in few words. No answer lets it think that something passes when it does not, and nothing that an agent wrote reads like Kiblet. **Priority**: P1.
**Prompt**: [tasks/WP04-agent-tools.md](tasks/WP04-agent-tools.md). **Subtasks**: T019 to T025.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-011, FR-013, FR-015, FR-016, NFR-001, NFR-004, NFR-005, C-005, C-006, C-007
**Dependencies**: Depends on WP02, WP03

- [ ] T019 Failures and the header
- [ ] T020 Limits of a key
- [ ] T021 `report_drift`
- [ ] T022 `request_exception` and `get_exceptions`
- [ ] T023 Exceptions in `get_rules`
- [ ] T024 List of tools and the text at connecting
- [ ] T025 Texts that try it

### WP05: Owner's addresses

**Goal**: The owner sees requests and drift reports and says yes, no or withdraws. A yes needs the fresh proof. The guides say what must be on the screen before it. **Priority**: P1.
**Prompt**: [tasks/WP05-owners-addresses.md](tasks/WP05-owners-addresses.md). **Subtasks**: T026 to T030.
**Requirements**: FR-007, FR-008, FR-009, FR-013, FR-018, NFR-004, NFR-005, C-004, C-005, C-006, C-007
**Dependencies**: Depends on WP02

- [ ] T026 Look at requests
- [ ] T027 Yes, no, withdrawal
- [ ] T028 Drift reports
- [ ] T029 `openapi/owner.yaml`
- [ ] T030 Guides for the owner

### WP06: The whole path

**Goal**: It is shown on the whole server that projects stay apart, that equal calls at once store one, and that the numbers hold. The guides lead from a fresh server to an exception. **Priority**: P1.
**Prompt**: [tasks/WP06-the-whole-path.md](tasks/WP06-the-whole-path.md). **Subtasks**: T031 to T036.
**Requirements**: FR-014, FR-017, FR-018, NFR-001, NFR-002, NFR-003, NFR-004, NFR-005, C-005, C-006, C-007
**Dependencies**: Depends on WP04, WP05

- [ ] T031 The twins
- [ ] T032 At once
- [ ] T033 Measurements
- [ ] T034 Guides
- [ ] T035 With a real client
- [ ] T036 Every criterion

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `Words`, `WordsTest` | WP02 | WP04 | WP02: the new reasons. WP04: failures, busy, too long |
| `RuleTools`, `RuleToolsTest` | WP03 | WP04 | exceptions in the entry that `get_rules` builds |
| `ProposalTools` | WP03 | WP04 | only what `Window` and the words of a failure need |
| `docs/agents.md` | WP03 | WP06 | WP03: the form of a rule. WP06: the rest of T034 |
| `docs/approving-app.md`, `docs/access.md`, `docs/adapters.md` | WP05, WP01 | WP06 | only where the run of the epic got stuck |
| `McpAddressTest`, `ApprovingAppTest` | WP04, WP05 | WP03 | only "Rule: " in the three assertions that compare a rule as shown (`assertHasRule` and "Round down." in the first, `MARKUP` with `Why: ` in the second) |
| `Twins` | WP06 | WP04 | only the line that makes the tools, with the clock that is there |
| `Case`, `ExceptionRequest` and the other types of WP01, the port and both stores | WP01 | WP02 | only a mistake that blocks; the smallest fix with a test, named in the log |
| `OneCallTest`, `AllowedTest` | WP02 | none | |
| `EveryAddressTest`, `OpenApiMatchesServerTest`, `ServerWithProjects`, `WithRules`, `TestAddresses` | nobody | WP04, WP05 | none expected in the first two; in the helpers one method that prepares a request (WP05) |
| anything under `src/main` | its owner | WP06 | only to repair a mistake that its tests found, named in the log |

A package may add a new file beside its own if no other package owns it, and names it in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the spec or a contract that cannot be kept or contradicts another; a measurement past its limit. Stop, report, do not choose.
- **H-2** (WP06, after T035): the orchestrator lets an agent that wrote none of this do the run of the epic (story 6, PD-13) from a fresh server with the documentation only. WP06 repairs the guides where it got stuck, and the step is repeated.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off.
2. A lane gets the approved lanes that it depends on before its agent starts, then `verify` or the tests of the modules that changed.
3. WP04 and WP05 share no file. `ApprovingAppTest` comes changed from WP03 (one line) and from WP05 (a new method), so the merge for WP06 should have no conflict.
4. `feat/kiblet-exceptions` is pushed after each finished phase. No other branch is pushed.
5. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff, then one commit for planning and one for each package, with the same tree.
6. Several agents run Gradle on one computer: while they work they run only the tests they need.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | transactions, guard, upgrade |
| WP02 | opus | java-jenny | the heart: no wrong pass, projects apart |
| WP03 | sonnet | java-jenny | written down exactly |
| WP04 | opus | java-jenny | words that an agent follows |
| WP05 | sonnet | java-jenny | written down exactly |
| WP06 | sonnet | java-jenny | tests and guides, written down exactly |
| reviews | opus | reviewer-renata | every package; WP02 and WP04 also look for a wrong pass and a leak |

## Operator steps

None before the merge. After it: a backup before the new version starts on a real database (`docs/operating.md`).

## Rulings

1. **WP03 is beside WP01**, so `get_rules` has its new form before exceptions are added to it.
2. **What a yes covers** (BD-2) is the answer of the orchestrator of the programme. If the operator turns it, WP02 and WP04 change: hand back.

## Readiness

**Regression coverage.** The plan's table *Existing tests that change* names each test and why its guarantee stays. In addition:

| Test | Old mistake that it caught | How the new form catches it |
|---|---|---|
| `ToolListTest` | a tool, an argument or a word more than reviewed; lists that grow | the list is still compared word for word; the limit is a number of its own, 2,200 |
| `RuleToolsTest` | a value of a rule left out or changed | each value is still compared whole, now behind its word or two spaces; red if a line is lost |
| `HistoryGuardTest` | a table with a way past "only added" | runs on all tables; red if the trigger does not look at `id` (T004) |
| `FreshProofTest`, `FreshProofAtRealAddressesTest` | an address that needs a proof and does not ask | the list is written out, one longer; red if the approval is not in `NEED_PROOF` |
| `ProposalLimitsTest` | a key that proposes without end | assertions stay, the counting moves to `Window`; that the kinds do not share a window is a new test (T020) |
| `ProblemsTest`, `WordsTest`, `ValuesTest` | a reason without words or status | the lists stay exact, five more |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | approved commit of WP01 | `git merge-base --is-ancestor <commit> HEAD`; `ExceptionsContract.java` is there |
| WP02, WP03 to WP04 | lane of WP04 | both approved commits | same; `Exceptions.java` and `Values.java` are there |
| WP02 to WP05 | lane of WP05 | approved commit of WP02 | same; `Exceptions.java` is there |
| WP04, WP05 to WP06 | lane of WP06 | both approved commits | same; `ExceptionTools.java` and `ExceptionAddresses.java` are there |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| Does the query for *last became public* give the right entry? | yes, for 8 orders of public and private, SQLite 3.55 | contracts/core.md |
| Do the questions of a project use their index without a sort? | yes, with the three indexes of the contract | contracts/core.md; T003 checks it for good |
| Do eight tools fit in 2,200 tokens? | about 1,725, counted from the texts | contracts/tools.md |
| Do the longest answers fit in 1,200 characters? | 978 and 866 | contracts/tools.md |
| Does the light list of 10,000 requests fit in 256 MB? | estimate 12 MB; rough count in T007, measured in T033 | stop condition: the server ends or refuses; decided by the orchestrator; then the port gives the list in parts |

**Time.** `./gradlew verify` on `main` at `1a93c75` on the computer of this mission, 4 processors: 3:42.
