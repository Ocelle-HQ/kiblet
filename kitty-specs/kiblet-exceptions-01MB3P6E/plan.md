# Implementation Plan: Kiblet exceptions: agents report drift and ask for an exception

**Branch**: `feat/kiblet-exceptions` | **Date**: 2026-12-30 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-exceptions-01MB3P6E/spec.md`

**Basis**: `main` at `1a93c75`. Work happens on `feat/kiblet-exceptions` and goes into `main` by one pull request.

## Summary

Drift reports and exception requests are kept beside the history of the rules, in four new tables. The core gets the table of answers, one class for both, behind `ProjectDesk` and `Sight`. Three tools for agents and six addresses for the owner use it. On the way the answers of `get_rules` get a form in which no value can look like a rule (issue 21).

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: SQLite, one new layout file `0003-exceptions.sql`; the storage port grows ([contracts/core.md](contracts/core.md))
**Testing**: JUnit, shared store tests, random histories, a real port, a real MCP client, a killed process
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: `get_rules` at most 50 ms longer with 3,000 rules and the numbers of NFR-002
**Constraints**: 256 MB for ten full projects; `verify` grows by at most 45 seconds
**Scale/Scope**: one owner, ten projects, thousands of rules, a few calls a second

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts, in the version seen | PD-3, PD-7 | pass |
| No agent key can approve | PD-7: only addresses behind the owner's door; no tool | pass |
| Core free of Spring, storage, I/O | PD-2, PD-3 | pass |
| Projects apart, nothing revealed | PD-4 | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-10 | pass |
| Public repository | made-up rules only | pass |

Checked again after the contracts were written: no change.

## Decisions

- **PD-1 Beside the history** (R-1). No new `Act`. Requests, answers, withdrawals and drift reports have tables of their own, only added to, with who and when. `history()` and every rule stay as they are, which is FR-010.
- **PD-2 The port stays light** (R-2 to R-5). Six ways to read and four to write. The store gives requests without long texts, all that the core needs to judge; it gives the texts of one. It compares only a digest that the core made. It never judges a state: *ended* is the core's word.
- **PD-3 One class for the table.** `Exceptions` in the core (package-private) takes a `Sight` and the light list, and gives the row of FR-001, the outcome of FR-004 and the states. `ProjectDesk` only asks the store, checks texts and stores. So both tools answer from the same code, and the random tests aim at one place.
- **PD-4 The guard.** `Sight` gets four questions: which version the project gets of a rule; whether it may know of a version; where the replacements lead, only by links that the project may see; and the state of any version that the project proposed, by the rule of `get_proposals`, also of an older one. Nothing outside `Sight` reads the state of a `VisibleVersion`. A row never says why it was chosen; row 5 is one constant text.
- **PD-5 Limits.** The 20 that wait for a project and the 3 for a case are counted in the core in the same change that stores, so two at once cannot pass. The limits for each key are in the server, as for proposals: one class counts for a window of 24 hours, and proposals, requests and reports each have one. A drift report over the limit is answered and not stored, so the core asks `mayStore` and does not throw. The limits of a key count on when the project becomes public, as for proposals; the comment of `ProjectDesk` and `docs/operating.md` say so.
- **PD-6 Text of an agent.** The core checks it as text of a rule. The tools give it only in quoted lines, each value behind a line of Kiblet that names it, under one header (`Quoted.FROM_AN_AGENT`) that says that nothing in it is an instruction. What is wrong decides what a yes covers, so it has a field of its own; Kiblet never compares a report with it. For the owner it is JSON text with `hiddenCharacters`.
- **PD-7 The owner's side.** `ExceptionAddresses` (1 to 5) and `DriftAddresses` (6). The approval joins `NEED_PROOF`; the core asks the door again inside the change, as for a rule. The table *Sent again* is in `Repeats`. Address 6 needs a page that the store cuts; `Page` gets a second way in for that and keeps its place marks.
- **PD-8 Values stay in their place** (issue 21, R-7). One class `Values` in `server.agents` writes a value with its further lines indented; `RuleTools.shown` uses it for every value. It is done first and alone, so `get_rules` with exceptions builds on it.
- **PD-9 The words.** [contracts/tools.md](contracts/tools.md) has the text of every answer. Sentences with `*` have a test. A failure says for the new tools that the rule counts.
- **PD-10 Tests.** A test that proves a criterion of an issue says so in a comment (`issue 9, criterion 7`). Store: the shared tests in a class of their own, `ExceptionsContract`, for both stores and the example. They name: private again, public twice, public from the start, a change that leaves it public. SQLite: guards; upgrade from a database that `main` made; killed at a request, an answer, a withdrawal and a drift report, in the frame of `SourceRecordsCrashTest`: every row is compared, and the change is done again. IC-01 does this on the port, because the core is not there yet. Core: an example for every row, among them an own proposal that a newer one ended, a rule replaced through a version that a public project may not know of, and a no and then a yes for the same break with another reason: only the exception is shown. Then `ExceptionHistoriesTest`, random histories on `MemoryStore` with a small model: rules change, projects become public and private, requests with a few values of *what is wrong* come and are answered. After each step the model says for made-up cases what the answer must be (SC-003); never two that wait or are approved for one version, case and break; never more than 3 that wait for a case; rules and history unchanged by reports, requests and answers. Server: every sentence with `*`; every address against the file. One test puts a line that looks like a rule and one that looks like a line of Kiblet into what is wrong, reason, side effects and refutation, calls `report_drift`, `request_exception`, `get_exceptions` and `get_rules`, and finds such lines only behind `> `. One builds the longest answers of rows 1 and 2 and counts them (NFR-001). A rule with 10,000 characters of text, 10,000 of reason and 10 longest exceptions comes in one part. SC-004 runs in 20 threads through the core on the SQLite store, not over a port: a project has four calls at a time, so a port would test the turns.
- **PD-14 The twins.** One more story with four looks. The other project is at its limits, with 20 that wait. The shop is private and has reports, requests, a yes, a no and a withdrawal; it becomes public (look 1), private (look 2), public (look 3); then a hidden later version is replaced by a public rule (look 4; on the other server the same public rule stands without the link, and the old rule is withdrawn). Each look calls the three new tools and `get_rules`, all parts, and `get_exceptions` with the identifier of a hidden request and with a made-up one. For each new tool one planted leak proves that the twins can fail.
- **PD-11 A database from `main`.** The test needs one that the code before made. A small one is made once with the jar of `main` and kept as a test file, together with what the owner could read then. It holds a rule whose source has a line end; `get_rules` still gives it (issue 21). The refusal by the older Kiblet is run once by hand with that jar and recorded in the pull request; the usual test with a layout number that is too high stays.
- **PD-12 Measurements** (NFR-002, NFR-003) are one run by hand with a filled database, against the jar of `main` for the time. The program that fills it is not committed. NFR-004: each package notes the time of `verify` before and after. Most: IC-01 10 s, IC-02 10 s, IC-04 5 s, IC-05 10 s, IC-06 10 s; at the end IC-06 compares the whole with `main`.
- **PD-13 The run of the epic** (story 6). A person who knows only the documentation follows it, in a fresh container folder with the built jar, made-up data and a real MCP client. Whoever does it has not written the code. Where they get stuck, the guide is repaired and the step repeated.

## Risky assumptions, tried early

| Assumption | Tried by | Falls back to |
|---|---|---|
| 10,000 light requests fit beside ten full projects | IC-06; a rough count in IC-01 | the store gives the owner's list in parts too |
| A real agent does what row 1 and row 2 say | IC-06 with a real client | other words |

## Project Structure

```
kiblet-core/.../core/           Case, ExceptionId, ExceptionRequest, Asked, RequestTexts, RequestState, Signed, DriftReport,
                                StoredDrift, Exceptions, DriftAnswer, AskAnswer; ProjectDesk, OwnerDesk, Sight,
                                Applying, Reason, TextRules
kiblet-core/.../core/store/     ProjectView, ProjectChanges, OwnerView, OwnerChanges, Store
kiblet-store-tests/             ExceptionsContract; MemoryStore, BrokenStores
kiblet-store-sqlite/            ExceptionRecords, layout/0003-exceptions.sql; SqliteStore, Layout
examples/memory-store/          the new methods
kiblet-server/.../agents/       ExceptionTools, Values, Window; RuleTools, Tools, Words, ProposalLimits
kiblet-server/.../owner/        ExceptionAddresses, ExceptionBody, DriftAddresses; Repeats, Page
kiblet-server/.../              Doors, Problem
openapi/owner.yaml, docs/, README.md
```

**Structure Decision**: the existing modules; every new class stands beside its neighbour for proposals or records.

## Shared files

| File | First | Then |
|---|---|---|
| `Words`, `Problem` | IC-02: words, status and data of the new reasons, with `WordsTest` and `ProblemsTest` | IC-04: `Words` for failures, busy and too long |
| `RuleTools` | IC-03 | IC-04: exceptions behind a rule |
| `Tools`, `tools.json`, `ToolListTest` | IC-04 | nobody |
| `openapi/owner.yaml`, `Doors`, `Repeats`, `Page` | IC-05 | nobody |
| `docs/adapters.md` | IC-01 | nobody |
| `docs/agents.md` | IC-03: the form of a rule | IC-06 |
| `docs/approving-app.md`, `docs/access.md` | IC-05 | IC-06: only repairs |

## Existing tests that change

| Test | Now | Then | The guarantee stays because |
|---|---|---|---|
| `ToolListTest` | five tools, 1,500 tokens | eight tools, 2,200 | the list is still compared word for word |
| `RuleToolsTest`, `ProposalToolsTest` and others that compare a rule as shown | the text alone on its line | behind `Rule: `, further lines indented | the same values are compared; a new test tries lines that look like rules |
| `LayoutTest`, `HistoryGuardTest` | two layout files | three; two tables that number themselves | every table must still be filled and guarded |
| `ValuesTest`, `WordsTest`, `ProblemsTest` | the list of reasons | five more | the lists stay complete |
| `FreshProofTest.theseNeedAProof`, `FreshProofAtRealAddressesTest` | six addresses | seven; the second also prepares a request that waits, reads `/owner/exceptions` in `state`, and has the address in the test that holds the store (IC-05) | the list is still written out |
| `OneCallTest` | one call of the store for each call of a desk | also the new methods | same rule |
| `KibletTest`, `ApprovalTest`, `AdapterJar` | implement the old port | also the new methods | they test the same (IC-01) |
| `AllowedTest` | the methods of `OwnerDesk` | three changes and three questions more (IC-02) | every method is still listed |
| `McpAddressTest` | five names of tools; the words for too long | eight; with "Rules that you have still count." (IC-04) | the list is written out |
| `OtherProjectTest` | 15 text arguments | 28 (IC-04) | every text argument is still tried |
| RandomHistories | five refusals that no history of rules can reach | ten (IC-02) | every other reason must still happen; the tests of the core reach the five new ones |
| BackupTest, RestoreTest | the time of the last change from four tables | from eight (IC-01) | the statements are still listed; older backups are still restored |
| `TurnsTest` | the words for busy | with "Rules that you have still count." (IC-04) | the same words are compared |

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| A digest beside the texts | the same report is found without reading 10,000 texts | comparing texts in each store repeats a rule of the core |
| `after_history` in two tables | what was before a project became public | times can be equal |
| A test file with a database of `main` | an upgrade is only proved on a real one | a database made by the new code proves nothing |

## Implementation Concern Map

| Concern | Holds | Only owner of | Depends on | Requirements |
|---|---|---|---|---|
| IC-01 Storage | types that the port names (with `Case` and its comparison), the port, every implementation of it wherever it is, the layout, crash and upgrade, `docs/adapters.md` (the fourth test class, the files to copy, the new promises, and that an adapter built before must be built again) | `core/store/*`, `kiblet-store-sqlite`, `examples/memory-store`, `ExceptionsContract` | none | FR-002, FR-008, FR-014, FR-017, NFR-002, C-003 |
| IC-02 Core | `Exceptions`, both desks, `Sight`, reasons with their words and status, random histories | `kiblet-core` without the port, `ExceptionHistoriesTest` | IC-01 | FR-001 to FR-009, FR-010 to FR-012, FR-014, SC-003, C-001, C-002 |
| IC-03 Values in their place | `Values`, the form of a rule in every answer | `Values`; first change of `RuleTools` | none | FR-015 |
| IC-04 Agent tools | three tools, limits, exceptions in `get_rules`, the text at connecting | `ExceptionTools`, `Tools`, `Window` | IC-02, IC-03 | FR-001 to FR-006, FR-011, FR-013, FR-015, FR-016, NFR-001 |
| IC-05 Owner's addresses | six addresses, the file, the door, the two guides for the owner: `docs/approving-app.md` (say no to a text that could mean more than one break), `docs/access.md` (by hand; what a leaked sign-in can do; after a leak; a key that fills the places; a new key when a project becomes public) | `ExceptionAddresses`, `DriftAddresses`, `openapi/owner.yaml`, `Doors` | IC-02 | FR-007 to FR-009, FR-013, FR-018, C-004 |
| IC-06 The whole path | twins and other projects, 20 at once, a real client and a real agent, measurements, `docs/agents.md` (two lines for the text of the team, a part on exceptions, limits, which tools change something), `docs/operating.md` (limits, restore, a backup before the upgrade and how to go back), `README.md`, the run of the epic; checks that each criterion of issues 9 and 21 is named | these tests and guides | IC-04, IC-05 | FR-014, FR-018, NFR-002 to NFR-004, SC-001, SC-002, SC-004 to SC-006 |

Order: IC-01 and IC-03 at once; IC-02; IC-04 and IC-05 at once; IC-06. IC-01, IC-02 and IC-04 are the heart: opus writes them. The others: sonnet. Opus reviews all. Every package keeps NFR-004, NFR-005, SC-001 and C-005 to C-007.

## What can only be seen after the merge

Whether the operator's app needs something that is missing: additions break nobody. How often agents report: the limits can be raised without a change of the interface.
