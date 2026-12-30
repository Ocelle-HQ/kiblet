# Tasks: Kiblet agents

Seven work packages: WP01 and WP07 first, side by side; then WP02; then WP03 and WP04 side by side; then WP05, WP06. WP07 is a part of WP04 that the approval mission needs early.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | `Sight` in a file of its own | WP01 |  |
| T002 | Whose proposal, in the port, the stores and the model | WP01 |  |
| T003 | The size of a proposal | WP01 |  |
| T004 | Existing tests that change | WP01 |  |
| T025 | No hidden text | WP01 |  |
| T005 | `PathPattern` with its table | WP02 |  |
| T006 | `Work` and `Applying` | WP02 |  |
| T007 | `rulesFor`, random histories | WP02 |  |
| T008 | State of a proposal, `proposals()` | WP03 | [P] |
| T009 | The same proposal once, the limit | WP03 |  |
| T010 | The model for these | WP03 |  |
| T011 | The reasons after a yes | WP03 |  |
| T012 | Libraries and lock file | WP04 | [P] |
| T013 | `LongText` | WP07 | [P] |
| T014 | `Transport` and `McpAddress` | WP04 |  |
| T015 | `get_rules`, `Parts`, `Words` | WP04 |  |
| T016 | The reviewed list of tools, the logger | WP04 |  |
| T017 | `Quoted` | WP05 |  |
| T018 | Tools for records | WP05 |  |
| T019 | Tools for proposals, the limits | WP05 |  |
| T020 | The four tools over the real port | WP05 |  |
| T021 | `TwinsTest` | WP06 |  |
| T022 | Every tool against another project | WP06 |  |
| T023 | Real clients and recorded runs | WP06 |  |
| T024 | The guide | WP06 |  |

## Work Packages

### WP01: Whose proposal it is, and its size

**Goal**: A project that becomes public starts afresh, and a proposal has a largest size. **Priority**: P1.
**Prompt**: [tasks/WP01-whose-proposal.md](tasks/WP01-whose-proposal.md). **Subtasks**: T001 to T004, T025.
**Requirements**: FR-020, FR-021, C-002, C-003
**Dependencies**: none

### WP02: Which rules apply

**Goal**: The core says which rules apply to kinds and files, and never leaves one out in doubt. **Priority**: P1.
**Prompt**: [tasks/WP02-choosing.md](tasks/WP02-choosing.md). **Subtasks**: T005 to T007.
**Requirements**: FR-001, FR-002, FR-003, NFR-005
**Dependencies**: Depends on WP01

### WP03: The same proposal once, its state, and the reasons after a yes

**Goal**: A repeat gets the first proposal back, a project sees how its proposals stand and why a decision was unclear. **Priority**: P1.
**Prompt**: [tasks/WP03-proposals-core.md](tasks/WP03-proposals-core.md). **Subtasks**: T008 to T011.
**Requirements**: FR-007, FR-009, FR-010, FR-011
**Dependencies**: Depends on WP02

### WP04: The address and the rules

**Goal**: An MCP client connects with a key and gets the rules that apply. **Priority**: P1.
**Prompt**: [tasks/WP04-address-and-rules.md](tasks/WP04-address-and-rules.md). **Subtasks**: T012, T014 to T016.
**Requirements**: FR-002, FR-004, FR-005, FR-006, FR-012, FR-013, FR-016, FR-017, NFR-001, NFR-002, C-004, C-005
**Dependencies**: Depends on WP02, WP07

### WP05: Records and proposals

**Goal**: An agent turns a waiting record into a proposal and sees what became of it. **Priority**: P1.
**Prompt**: [tasks/WP05-records-and-proposals.md](tasks/WP05-records-and-proposals.md). **Subtasks**: T017 to T020.
**Requirements**: FR-005, FR-006, FR-007, FR-008, FR-010, FR-011, FR-012, FR-015, NFR-001
**Dependencies**: Depends on WP03, WP04

### WP06: Projects apart, real clients, the guide

**Goal**: No project learns of another, real clients work, and a person can set an agent up. **Priority**: P1.
**Prompt**: [tasks/WP06-apart-clients-guide.md](tasks/WP06-apart-clients-guide.md). **Subtasks**: T021 to T024.
**Requirements**: FR-013, FR-014, FR-018, FR-019, NFR-003, C-006, C-007, C-008
**Dependencies**: Depends on WP05

### WP07: Long content

**Goal**: An address behind a door can take up to 262,144 bytes as one text. **Priority**: P1.
**Prompt**: [tasks/WP07-long-text.md](tasks/WP07-long-text.md). **Subtasks**: T013.
**Requirements**: FR-008, FR-020
**Dependencies**: none

Every package: NFR-004, C-001, C-006, C-007.

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `ProjectDesk` | WP01 | WP02, WP03 | WP02: `rulesFor`. WP03: `proposals`, the methods with a `Limit`, repeats |
| `Sight` | WP01 | WP03 | a method that `proposals` or the repeats need; nothing that exists changes its answer |
| `Reason`, `TextRules`, `ProblemsTest`, `ValuesTest` | WP01 | none | |
| `Problem` | WP01 | WP07 | `storageFailed()` becomes public, nothing else |
| `Model`, `RandomHistories`, `Step`, `ProjectDeskTest`, `ReplacingTest` | WP01 | WP02, WP03 | WP02: the check of `rulesFor` in `RandomHistories`. WP03: repeats, states, their counters, the row in the plan's table |
| `rules.md`, `store-port.md` in `kitty-specs/kiblet-core-01MAZD6S/contracts/`; `store-port.md` of the source mission (WP03 only) | WP01 | WP03 | changed in the main checkout, like the Activity Log, never in the lane |
| `ReadingDeskTest` | nobody here | WP03 | the tests for a missing file compare everything but `unclear` with the last report, and `unclear` with the newest reasons |
| `Applying`, `ApplyingTest` | WP02 | WP03, WP05 | WP03: the check for line numbers. WP05: several files in one entry |
| `OneCallTest` | WP02 | WP03 | a line for each new method |
| `Transport`, `RuleTools`, `RuleToolsTest`, `WordsTest` | WP04 | WP05 | only for what the review of WP04 asks for |
| `Tools`, `ToolListTest` and its file, `Words`, `McpAddressTest`, `Parts`, `PartsTest`, `McpAddress` | WP04 | WP05 | WP05: four tools, their words and tests; what `Parts` and the wiring of `ProposalLimits` need for them |
| `docs/sources.md` | WP03 | WP06 | the second paragraph |
| `TestAddresses`, `Connections`, `ConnectionsTest` | WP07 | none | |
| `EveryAddressTest`, `RealPort` | nobody here | WP04 to WP06 | none expected; a need is a hand-back point |
| anything under `src/main` | its owner | WP06 | only to repair a mistake that its tests found, named in the log |
| `OwnerDesk`, `Proposal`, `Desks`, `Doors`, `openapi/owner.yaml` | the approval mission | nobody here | none |

Lock files are written by Gradle (`--write-locks`), never merged by hand. A package may add a new file beside its own if no other package owns it, and names it in the log.

## Hand-back points

An agent stops and reports when: it needs a file beyond this table; a library cannot be loaded; a sentence of the spec or a contract cannot be kept or contradicts another; a measurement passes the limit that its prompt names; a client needs an account. The orchestrator commits, merges and pushes. Agents never do. Every commit is signed off.

## Implement-phase orchestration rules

1. A lane gets the approved lanes that it depends on before its agent starts. WP05 gets WP03 and WP04: they share no file, so the merge has no conflict.
2. After each merge: key check, and `./gradlew verify` before the agent starts.
3. Before the pull request: merge main, `verify`, squad over the whole diff, then one commit for planning and one for each package, with the same tree.
4. `acceptance-matrix.json` is copied from Spec Kitty's coordination worktree before the pull request.
5. The approval mission builds at the same time and merges after this one. A change of a file that its plan names is told to it early.

## Model routing

| Package | Model | Profile | Why |
|---|---|---|---|
| WP01 | opus | java-jenny | what is private |
| WP02 | sonnet | java-jenny | written down exactly |
| WP03 | opus | java-jenny | what is private, order of checks |
| WP04 | opus | java-jenny | the open address |
| WP05 | sonnet | java-jenny | written down exactly |
| WP06 | opus | java-jenny | looks as an attacker |
| WP07 | opus | java-jenny | content before the second question at the door |
| reviews | opus | reviewer-renata | every package; those of WP03, WP05 and WP06 try to reach another project |

## Operator steps

None before the merge. T023 may need a signed-in Claude Code on this computer.

## Rulings

1. **WP03 and WP04 side by side.** WP04 needs only `rulesFor` of the core. What WP03 adds is used from WP05 on.
2. **A key that is withdrawn while a long proposal waits for its turn or for the store**, together up to about 20 seconds, can still store this one proposal (plan, "What the access mission landed").
3. **Agents hold no stream**, and need no rule of their own for origins: agent programs send none, and a foreign one is refused by the door.
4. **Kinds of the project and the limit of a public project's past** are named exceptions, not leaks: FR-014. So is the 503 of a busy server: it shows that Kiblet is busy, not for whom. `Kiblet is busy with other calls of this project` is counted for the project alone; that others slow the store can make it come sooner.

## Readiness

### Regression coverage

The table "Existing tests that change" of the plan names each test, its old guarantee and where it goes on. In addition:

| Test | Old mistake that it caught | How the new one catches it |
|---|---|---|
| `ProjectDeskTest.aProjectMayNameAVersionThatItProposed` | a public project cannot name its own version | the same with a version proposed while public; red if `isByAsker` is always false for public projects |
| `ReplacingTest.aPublicProjectGetsTheSameAnswer…` | the refusal tells of a link that is not released | both variants of the pair are still compared with each other; red if `UnknownVersion` and `NotInForce` depend on the link |
| tests of `Unchanged` for a project | a repeat stores a second entry | number of entries after the repeat; red if the comparison is left out |
| `CrashTest.HaltsWithPagesInTheMainFile` | a crash before the commit leaves a half change | the test still demands that pages reached the main file before the halt; red if they did not |

### Handoff

| Edge | Merge target | Start | Check |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | the approved commit of WP01 | `Sight.java` is there |
| WP02 to WP03 | lane of WP03 | the approved commit of WP02 | `ProjectDesk.rulesFor` is there |
| WP02, WP07 to WP04 | lane of WP04 | both approved commits | `rulesFor` and `LongText` are there |
| WP03, WP04 to WP05 | lane of WP05 | both approved commits | `OwnProposal` and `McpAddress` are there, `verify` green |
| WP05 to WP06 | lane of WP06 | the approved commit of WP05 | `ProposalTools` is there |

`verify` is green after every package. There is no planned red time.

### Probes

| Question | Result | Where |
|---|---|---|
| Do the libraries work without their own Jackson? | yes, the server's present tests pass | research.md, section 1 |
| Do the last changes of the patterns hide a rule? | 2.8 million pairs: no | plan, "What the access mission landed" |
| Is content of 262,144 bytes safe at 256 MB? | holding: yes. Parsing all at once: no, 508 ended such a server. With 2 at once, small results and 768 KB counted for each connection: all 337 got their answer, at most 192 MB, another project's `get_rules` below 1 s. Not tried: a really locked database, large answers, running sources | T013 and T014 measure it again and stop if not |
| Is `reports()` fast enough? | 1 s with 1,800 on a busy computer | T018 measures it first and stops above two seconds |

**Time.** `./gradlew verify --no-daemon` at `0c18883` on the computer of this mission, 4 processors: 2:47. WP06 compares with it.
