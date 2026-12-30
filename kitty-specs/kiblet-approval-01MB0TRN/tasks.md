# Tasks: Kiblet approval

Seven work packages. WP01 and WP02 side by side, then WP03, WP04, WP05, WP06, WP07, one after another.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | All addresses in `openapi/owner.yaml` | WP01 | [P] |
| T002 | What an app maker must know | WP01 |  |
| T003 | The proof | WP01 |  |
| T004 | Two exceptions, with a guard | WP01 |  |
| T006 | One approval, three ways | WP02 | [P] |
| T007 | `no` for many, `look` | WP02 |  |
| T008 | `preview` | WP02 |  |
| T009 | Random histories | WP02 |  |
| T033 | `Kiblet.forOwner(owner, allowed)` | WP02 |  |
| T005 | `Problem` and `Problems` move | WP03 |  |
| T010 | The door is asked again | WP03 |  |
| T011 | Answers for the reasons | WP03 |  |
| T034 | A test server with sources | WP03 |  |
| T012 | `VersionBody` and `PreviewBody` | WP04 |  |
| T013 | `Page` | WP04 |  |
| T014 | Addresses 1, 3, 4 | WP04 |  |
| T015 | Addresses 5 and 10 | WP04 |  |
| T016 | `EveryAddressTest` | WP04 |  |
| T017 | Speed, once by hand | WP04 |  |
| T018 | `StrictContent` | WP05 |  |
| T019 | Address 6 | WP05 |  |
| T020 | Addresses 7, 8, 9, 11 | WP05 |  |
| T021 | Address 2 | WP05 |  |
| T022 | `Repeats` | WP05 |  |
| T023 | Races, over a real port | WP05 |  |
| T024 | Proof | WP05 |  |
| T025 | Addresses 12, 13, 16 | WP06 |  |
| T026 | Addresses 14 and 15 | WP06 |  |
| T027 | Addresses 17 and 18 | WP06 |  |
| T029 | `docs/approving-app.md` | WP07 |  |
| T030 | `ApprovingAppTest` | WP07 |  |
| T031 | End of `x-planned` | WP07 |  |
| T032 | Links and the packaged jar | WP07 |  |
| T035 | What needs issue 8 | WP07 |  |

## Work Packages

### WP01: The interface file

**Goal**: The file describes all eighteen new addresses so completely that an app can be written from it now, before the server has them. The door already asks for a proof where the file says so. **Priority**: P1. **Model**: sonnet.
**Prompt**: [tasks/WP01-interface-file.md](tasks/WP01-interface-file.md)
**Requirements**: FR-018, FR-019, FR-016, C-003, C-006
**Dependencies**: none

T001 All addresses in `openapi/owner.yaml` (WP01)
T002 What an app maker must know (WP01)
T003 The proof (WP01)
T004 Two exceptions, with a guard (WP01)

### WP02: The core

**Goal**: The core can store a text and its yes in one step, says what a yes would do, and shows what public projects would get. A desk of the owner can ask a last question inside each change. **Priority**: P1. **Model**: opus.
**Prompt**: [tasks/WP02-core.md](tasks/WP02-core.md)
**Requirements**: FR-003, FR-006, FR-007, FR-009, FR-010, FR-013, FR-023, C-001, C-002, C-004, SC-001, SC-003
**Dependencies**: none

T006 One approval, three ways (WP02)
T007 `no` for many, `look` (WP02)
T008 `preview` (WP02)
T009 Random histories (WP02)
T033 `Kiblet.forOwner(owner, allowed)` (WP02)

### WP03: The door is asked again

**Goal**: No change of the owner begins to be stored after the sign-in or the proof has ended. The server has one answer for each reason of the core, and the tests of the next packages have a server with sources. **Priority**: P1. **Model**: opus.
**Prompt**: [tasks/WP03-door-again.md](tasks/WP03-door-again.md)
**Requirements**: FR-016, FR-017, C-003
**Dependencies**: Depends on WP01, WP02

T005 `Problem` and `Problems` move (WP03)
T010 The door is asked again (WP03)
T011 Answers for the reasons (WP03)
T034 A test server with sources (WP03)

### WP04: Reading: proposals, rules, versions, preview

**Goal**: The owner sees everything that is needed before an answer: complete, unshortened, in pages, and exactly as the file says. **Priority**: P1. **Model**: sonnet.
**Prompt**: [tasks/WP04-reading.md](tasks/WP04-reading.md)
**Requirements**: FR-001, FR-002, FR-003, FR-009, FR-011, FR-017, NFR-001, NFR-002, FR-023
**Dependencies**: Depends on WP03

T012 `VersionBody` and `PreviewBody` (WP04)
T013 `Page` (WP04)
T014 Addresses 1, 3, 4 (WP04)
T015 Addresses 5 and 10 (WP04)
T016 `EveryAddressTest` (WP04)
T017 Speed, once by hand (WP04)

### WP05: Answering: approve, write, reject, withdraw

**Goal**: The owner's yes counts for exactly the version that was on the screen, once, only with a sign-in and a fresh proof. **Priority**: P1. **Model**: opus.
**Prompt**: [tasks/WP05-answering.md](tasks/WP05-answering.md)
**Requirements**: FR-004, FR-005, FR-006, FR-007, FR-008, FR-010, FR-012, FR-013, FR-016, FR-017, NFR-001, SC-001, SC-002, SC-004, SC-006
**Dependencies**: Depends on WP04

T018 `StrictContent` (WP05)
T019 Address 6 (WP05)
T020 Addresses 7, 8, 9, 11 (WP05)
T021 Address 2 (WP05)
T022 `Repeats` (WP05)
T023 Races, over a real port (WP05)
T024 Proof (WP05)

### WP06: Records in question, sources, reports

**Goal**: The owner sees which records wait for an answer or for an agent, reads them, and answers for exactly the text that was shown. **Priority**: P1. **Model**: sonnet.
**Prompt**: [tasks/WP06-records.md](tasks/WP06-records.md)
**Requirements**: FR-008, FR-014, FR-015, FR-016, FR-017, FR-022, FR-023, SC-004, SC-006
**Dependencies**: Depends on WP05

T025 Addresses 12, 13, 16 (WP06)
T026 Addresses 14 and 15 (WP06)
T027 Addresses 17 and 18 (WP06)

### WP07: Guide and the whole way

**Goal**: A maker of an approving app needs the file and one short guide, nothing else. A client written from these two alone does the whole way. **Priority**: P1. **Model**: sonnet.
**Prompt**: [tasks/WP07-guide.md](tasks/WP07-guide.md)
**Requirements**: FR-017, FR-019, FR-020, FR-021, SC-005, NFR-004, NFR-005, FR-023, C-005, C-007
**Dependencies**: Depends on WP06

T029 `docs/approving-app.md` (WP07)
T030 `ApprovingAppTest` (WP07)
T031 End of `x-planned` (WP07)
T032 Links and the packaged jar (WP07)
T035 What needs issue 8 (WP07)

## Rules for every package

- Test first: see each new test red for the right reason, then green. The command and the decisive line go into the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond the package file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, what exactly, refusals, secrets.
- The repository is public: only made-up rules, names and secrets, no private paths, no names of people, other products or models. An app is called "approving app".
- Words: a rule is "approved", never "confirmed", "accepted" or "released". Text for people is short, plain English.
- A test never waits for real time to pass and has no tight time limit; it takes a free port. A server test extends `AgainstTheFile` or `RealPort` with settings that another test already has, so that it starts no server of its own; from WP04 on that is `@ServerWithProjects`. `whileTheStoreIsHeld` waits until the request is at the store, not for a time.
- Text from an agent, a secret or content that was sent never appears in a log or an exception message.
- The server of the tests and its database are shared. No test makes `test` or `other` public: it makes a project of its own. A test of a list filters by its own project or looks only at its own entries; a test of a preview looks for its own projects, never at the whole set. One exception (WP04): the entry for projects made later shows only if no other public project gets the same, so that test makes all of them private first. So each test makes its public project itself, not once for a class.
- SonarQube looks at the pull request. It reports, among others: names that differ only in capitals, patterns that can match the same text in several ways, a swallowed `InterruptedException`, a record with an array, SQL put together from text.
- Every existing test stays as it is, except where the plan names it under "Existing tests that change" or a subtask names it. For each assertion that changes: what it protected, a planted mistake that makes the new one red, and green again.
- No git writes and no GitHub writes. One Gradle build at a time; the tests you need while you work, `verify` at the end. The dispatch message has the setup of the machine.

**Done**, in general: every subtask with its evidence; `./gradlew verify` green; at least 90 percent line and branch coverage in each module and for the new code; no new warning of the compiler; the time of `verify` in the log; the Activity Log short: files, counts, a table of what was shown red, and each interpretation.

## Shared-file protocol

A change that this table or a subtask names needs no question, also outside `owned_files`.

| File | Owner | Others |
|---|---|---|
| `openapi/owner.yaml` | WP01 | WP04 to WP06 remove their `x-planned`; WP07 the last sentence about it. Any other change is a mistake in WP01: it is reported, decided by the orchestrator and told to app makers |
| `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest` | WP01 | WP05 and WP06 add what their addresses with a proof need, and what of the state must not change; WP07 removes the exceptions |
| `Doors` | WP01: `NEED_PROOF` | WP03: only the bean method `desks` |
| `Problem`, `ProblemsTest` | WP03 | WP02 adds `VersionExists` and `NeedsSeparateYes` (409) where the files are today |
| imports of `Problem`: `Visitors`, `Refusal`, `KeyAddresses`, `ProjectAddresses`, `SignInAddresses`, `TestAddresses`, `ProxyTest`, `SignInTest` | WP03, T005 | nobody |
| the annotation of the five test classes in T034 | WP03 | nobody |
| `docs/access.md` | WP03, one sentence | WP07, one link |
| `Repeats`, `RepeatsTest` | WP05 | WP06: rows 14 and 15 |
| `VersionBody`, `Page`, `WithRules` | WP04 | later packages use them; a needed change is named in the review |

Any other file outside `owned_files` is asked for first, with one sentence why.

## Hand-back points

- WP02 after the move of `Sight` (T008), WP03 after the move of `Problem` (T005): each becomes a commit of its own.
- A dependency that is missing on the machine, a test that neither the plan's list nor a subtask names and that has to change, anything in the core that the contract does not give: stop and report.
- Before the pull request, the orchestrator: `openapi/owner.yaml` compared with that of WP01; `acceptance-matrix.json` copied from the coordination worktree; the seconds of `verify`; every commit signed off, one pull request (C-007); SonarQube without a new issue and 90 percent of new code (PD-14).

## Rulings

- **TD-1** Addresses that answer are in `AnswerAddresses`, addresses that read in the classes of WP04. So no two packages own the same file.
- **TD-2** The limit of 40,000 characters, `ProposalTooLong` and `LongText` come from issue 8. WP01 names the code; WP05 tests with 40,000 characters; the limit itself is tested in T035.
- **TD-3** Issue 8 merges first. The orchestrator merges `main` between two packages, never while one runs. The merge commit itself makes everything compile and `verify` green: words for `VersionExists` and `NeedsSeparateYes` in `server/agents/Words` and its test; the import of `server.problem.Problem` wherever issue 8 uses it; its `Sight.java` and `LongText` if ours differ. A trial merge in a copy with what issue 8 had pushed by then (only the long texts, neither its core nor its new address) was green. That says little about the real merge; still T029 to T032 start before it; T035 and the field `unclear` of a report wait for it, and one merge while WP07 is not being worked on is enough.
- **TD-4** The core and the door are two packages (WP02, WP03): two modules, two different dangers.

## Reviews

Every package: one reviewer on opus who did not write it, runs the proofs again and plants mistakes. WP02, WP03 and WP05: also one attacker on opus who only tries to get something approved that the owner did not see or without being the owner.
