# Tasks: Kiblet charter

Five work packages: WP01 and WP02 together; WP03 after WP02, also beside WP01; then WP04; then WP05.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | The question in the core | WP01 | [P] |
| T002 | Its address | WP01 |  |
| T003 | `openapi/owner.yaml` | WP01 |  |
| T004 | `HeardStore` | WP01 |  |
| T005 | `Follower` | WP01 |  |
| T006 | `RuleText` | WP02 | [P] |
| T007 | `PackContent` | WP02 |  |
| T008 | `PackArchive` | WP02 |  |
| T009 | `PackVersion` | WP02 |  |
| T010 | The comparison | WP02 |  |
| T011 | `CharterReason` and `CharterClient` | WP03 | [P] |
| T012 | The stand-in and its contract | WP03 |  |
| T013 | `charterTest` | WP03 |  |
| T014 | `Publication` | WP03 |  |
| T015 | Cut everywhere | WP03 |  |
| T016 | Only its own, and kinds | WP03 |  |
| T017 | `CharterSettings` | WP04 |  |
| T018 | `Charters`: the state | WP04 |  |
| T019 | Wiring and stop | WP04 |  |
| T020 | The addresses of the charters | WP04 |  |
| T021 | Every change follows | WP04 |  |
| T022 | Every failure | WP04 |  |
| T023 | The packaged jar | WP04 |  |
| T024 | `docs/charter.md` | WP05 |  |
| T025 | The other guides | WP05 |  |
| T026 | Memory | WP05 |  |
| T027 | The real run | WP05 |  |
| T028 | Every criterion | WP05 |  |

## Work Packages

### WP01: What an agent gets; following changes

**Goal**: The owner reads what an agent of a project gets, and how many rules are left out and why. Two small classes hear of each stored change and do work again until it succeeds; they know nothing about charters. **Priority**: P1.
**Prompt**: [tasks/WP01-what-an-agent-gets.md](tasks/WP01-what-an-agent-gets.md). **Subtasks**: T001 to T005.
**Requirements**: FR-009, FR-015, C-002, C-004, C-005, SC-009, NFR-003, NFR-004, C-001, C-003, C-007, C-008
**Dependencies**: none

- [ ] T001 The question in the core
- [ ] T002 Its address
- [ ] T003 `openapi/owner.yaml`
- [ ] T004 `HeardStore`
- [ ] T005 `Follower`

### WP02: The content of a charter

**Goal**: From the identifier of a project, its kinds, the rules that it gets and a number comes the archive of its pack. It has exactly these rules, and nothing shows that another one exists. **Priority**: P1.
**Prompt**: [tasks/WP02-the-content.md](tasks/WP02-the-content.md). **Subtasks**: T006 to T010.
**Requirements**: FR-004, FR-005, FR-006, FR-018, SC-002, NFR-003, NFR-004, C-001, C-003, C-007, C-008
**Dependencies**: none

- [ ] T006 `RuleText`
- [ ] T007 `PackContent`
- [ ] T008 `PackArchive`
- [ ] T009 `PackVersion`
- [ ] T010 The comparison

### WP03: A publication

**Goal**: One publication makes the charter of one project right, or ends with one reason. Whatever the service does, Kiblet changes only its own, the token goes nowhere else, and the charter has all old or all new rules. **Priority**: P1.
**Prompt**: [tasks/WP03-a-publication.md](tasks/WP03-a-publication.md). **Subtasks**: T011 to T016.
**Requirements**: FR-003, FR-008, FR-010, FR-011, FR-012, FR-016, SC-003, SC-005, SC-010, NFR-003, NFR-004, C-001, C-003, C-007, C-008
**Dependencies**: Depends on WP02

- [ ] T011 `CharterReason` and `CharterClient`
- [ ] T012 The stand-in and its contract
- [ ] T013 `charterTest`
- [ ] T014 `Publication`
- [ ] T015 Cut everywhere
- [ ] T016 Only its own, and kinds

### WP04: In the server

**Goal**: With three settings the charters follow by themselves and the owner sees how they stand. Without them nothing of it runs. No failure of the charter service slows an approval, `get_rules`, a start or a stop. **Priority**: P1.
**Prompt**: [tasks/WP04-in-the-server.md](tasks/WP04-in-the-server.md). **Subtasks**: T017 to T023.
**Requirements**: FR-001, FR-002, FR-007, FR-013, FR-014, NFR-001, NFR-002, NFR-005, SC-004, SC-007, SC-008, NFR-003, NFR-004, C-001, C-003, C-007, C-008
**Dependencies**: Depends on WP01, WP03

- [ ] T017 `CharterSettings`
- [ ] T018 `Charters`: the state
- [ ] T019 Wiring and stop
- [ ] T020 The addresses of the charters
- [ ] T021 Every change follows
- [ ] T022 Every failure
- [ ] T023 The packaged jar

### WP05: Guides and the real run

**Goal**: Somebody who only has the guide turns the add-on on, connects an agent and knows what a charter does not promise. It was done once with both released versions and a real agent. **Priority**: P1.
**Prompt**: [tasks/WP05-guides-and-the-real-run.md](tasks/WP05-guides-and-the-real-run.md). **Subtasks**: T024 to T028.
**Requirements**: FR-017, NFR-006, SC-001, SC-003, SC-006, NFR-003, NFR-004, C-001, C-003, C-006, C-007, C-008
**Dependencies**: Depends on WP04

- [ ] T024 `docs/charter.md`
- [ ] T025 The other guides
- [ ] T026 Memory
- [ ] T027 The real run
- [ ] T028 Every criterion

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `openapi/owner.yaml` | WP01 | WP04 | the two addresses of the charters and `unknown-charter` |
| `VersionBody`, `Page` and other neighbours in `server.owner` | nobody | WP01, WP04 | nothing expected; the smallest opening of something private, named in the log |
| `ServerWithProjects`, `WithRules`, `PackagedServer`, `TestAddresses` and other helpers of tests | nobody | all | one method that a new test needs, named in the log |
| `StandIn` | WP03 | WP04 | one more behaviour, named in the log |
| `CharterClient`, `CharterLimits`, `Publication`, `Follower`, `HeardStore` | WP03, WP01 | WP04 | only a mistake that blocks; the smallest fix with a test, named in the log |
| anything under `src/main` | its owner | WP05 | only to repair a mistake that the real run found, named in the log |

A package may add a new file beside its own if no other package owns it, and names it in the log. No dependency is added, so no lock file changes.

**Public between packages.** All else that is new is package-private; what is public today stays so.

| Package | Public | For |
|---|---|---|
| `core` | `AgentGets`, `OwnerDesk.whatAgentsGet` | `owner` |
| `agents` | `RuleText.shown` | `charter` |
| `follow` | `HeardStore` with its kinds of writer; `Follower`; `Follower.Times` with the real ones | `StoreConfiguration`, `charter` |
| `charter` | `CharterSettings`; `CharterLimits` with the real ones; `Charters` with its states; `CharterReason` | `StoreConfiguration`, `owner` |
| `problem` | `Problem.unknownCharter` | `owner` |
| tests of `agents` | `AskedRules` | tests of `charter` and the server |
| tests of `charter` | `StandIn`: start, stop, address, faults, the requests it got, the packs it holds, unpacked | tests of the server and of `owner` |

## Hand-back points

- **H-1**: a file beyond this table; a sentence of the spec or a contract that cannot be kept or contradicts another; a measurement past its limit (of the time of `verify` only the 30 seconds in all; the shares of PD-12 are only logged). Stop, report, do not choose.
- **H-2** (WP05, after T027): the package stops here; T027 left a charter with made-up words on each service of the dispatch message. For each version the orchestrator starts a real agent as the guide says, in an empty folder. It gets the address of the charter service, the name of the charter and a token that only reads, and nothing of Kiblet or of the record; its prompt does not have the words. The orchestrator gives its answers back for the record, and WP05 goes on to T028.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. Agents write no git and no GitHub state. The orchestrator commits after a scope check (owned files and the table above) and a key check. Every commit is signed off. WP01 and WP03 get two commits, one for each part; rule 5 joins them.
2. A lane gets the approved lanes that it depends on before its agent starts, then the tests of the modules that changed.
3. WP01 shares no file with WP02 and WP03.
4. `feat/kiblet-charter` is pushed after each finished phase, code only after a green `./gradlew verify` of the whole. No other branch is pushed.
5. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff with one seat only for hidden rules, then one commit for planning and one for each package, with the same tree. Before the pull request the orchestrator also looks up the newest releases of the charter service and the line that Spec Kitty reads then: a newer 0.2 or 0.3 is tried with `charterTest`, a newer line is a question for the operator (BD-1; issue 24, criterion 12). `charterTest` runs with both lines once more on the tree that is pushed last. The pull request gets the record of T027 with the answers of the real agents, and the table of T028, from the log of WP05.
6. The charter services for tests are started by the orchestrator, on the same computer only. Agents use names of their own there and remove them, except the charters that H-2 needs. The dispatch messages of WP03 and WP05 name both addresses, a token file with the four scopes, one that only reads, and a scratch folder. WP05 also gets the way to start a service: one that T027 stops or changes is one that WP05 started itself on this computer, and it stops only those.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | opus | java-jenny | threads, and what a project gets |
| WP02 | opus | java-jenny | hidden rules |
| WP03 | opus | java-jenny | the token, crashes, only its own |
| WP04 | opus | java-jenny | nothing may slow or stop Kiblet |
| WP05 | sonnet | java-jenny | guides and a run, written down exactly |
| reviews | opus | reviewer-renata | every package; WP01 and WP02 first for hidden rules |

## Operator steps

None before the merge. After it, only for who wants the add-on: a charter service with registration on, a token with the four scopes, three settings (`docs/charter.md`).

## Rulings

1. **Versions** (BD-1) is the answer of the orchestrator of the programme. If the operator turns it, WP03 changes in one place: hand back.
2. **A charter that is known to be right is not written.** After an upload whose end was not seen it is not known, so one more upload is right.

## Readiness

**Regression coverage**

| Test | Mistake that it catches today | How it still catches it |
|---|---|---|
| `AllowedTest` (`everyMethodOfTheDeskIsAChangeOrAQuestion`, `readingNeedsNoLastQuestion`) | a method of the owner's desk that nobody sorted; a question that asks for the proof | the list is one longer; red without the new entry |
| `OneCallTest.everyQuestionIsOneAsk` | a question that reads two moments | one more line, by hand; red if `whatAgentsGet` asks twice |
| `RuleToolsTest`, the test that calls `RuleTools.shown` | a value of a rule that looks like another line | the same assertion on `RuleText.shown`; red if a value is not indented |
| `SourceWiringTest` | sources that are not wired, or not closed | the same assertions; only the way in which `StoreConfiguration` is made changes |
| `ProblemsTest` | a code with a wrong status or form | one more line, by hand |
| `PackagedJarTest`, `NoReadableSecretTest` | a server that is open to others; a secret in a log, an answer or a file | the same assertions; also classes and threads, and the new addresses |

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP02 to WP03 | lane of WP03 | approved commit of WP02 | `git merge-base --is-ancestor <commit> HEAD`; `PackContent.java` is there |
| WP01, WP03 to WP04 | lane of WP04 | both approved commits | same; `Follower.java` and `Publication.java` are there |
| WP04 to WP05 | lane of WP05 | approved commit of WP04 | same; `Charters.java` is there |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**: [research.md](research.md), R-1 to R-12, on the released 0.2.0 and 0.3.0. Open until the code is there: the 5 seconds of NFR-001 (T023) and the 10 seconds of the stop (T019, T023); past them the package is handed back, and the orchestrator decides. The memory (T026) has no limit: the guide names what is needed.

**Time.** `./gradlew verify` on `main` at `5c1dee4` on the computer of this mission, 4 processors: 3:20, 3,289 tests. Before WP01 and WP02 began, `./gradlew verify --rerun-tasks` ran with nothing else building: 3:09. The 30 seconds of NFR-003 count from it.
