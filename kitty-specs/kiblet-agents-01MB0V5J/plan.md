# Implementation Plan: Kiblet agents: the rules that apply, records and proposals over MCP

**Branch**: `feat/kiblet-agents` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-agents-01MB0V5J/spec.md`

**Condition**: written before the source and the access mission were merged, compared with `main` at `0c18883` on 30 December 2026 (last sections). Building may start.

## Summary

The core learns three things: which rules apply to some work, which proposals are the project's and how they stand, and that the same proposal is stored once. The server gets one address, where the MCP Java SDK answers five tools. Each tool is a thin text around one call of `ProjectDesk`. The storage port keeps its signatures; one of its facts gets a narrower meaning for public projects.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: new in the server: `io.modelcontextprotocol.sdk:mcp-core` and `mcp-json-jackson3` 2.2.1, without their own Jackson; six jars in all ([research.md](research.md))
**Storage**: unchanged; no new table or layout
**Testing**: JUnit; shared store tests; the MCP Java client over a real port; other clients and a real agent by hand, recorded
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: an answer under 500 ms with 3,000 rules (measured before the plan: reading 75 ms)
**Constraints**: `verify` grows by at most 60 seconds; tools and text at connecting at most 1,500 tokens
**Scale/Scope**: a few projects, some thousand rules, several agents at once

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved is a rule; no agent can approve | PD-3: no such tool, a test with the full list; `ProjectDesk` has no such method | pass |
| Core free of Spring, storage, I/O; ports | PD-1, PD-5 | pass |
| Test first, one shared suite per port, 90 percent | PD-5, PD-10 | pass |
| Projects apart, nothing revealed | PD-4, PD-5, PD-6, PD-10 | pass |
| CI budget | PD-10 | pass |
| Public repository | made-up names only | pass |

## Decisions

- **PD-1 Choosing is core code.** [contracts/choosing.md](contracts/choosing.md). `ProjectDesk.rulesFor(Work)` asks the store once for the project and its rules, then filters outside the store's lock. New: `Work`, `Applying`, `PathPattern`. BD-1 is one expression. Patterns and files are divided once for each call, not for each pair.
- **PD-2 The MCP SDK without Spring AI's starter.** [research.md](research.md), section 1. `McpAddress` is an ordinary controller with `ProjectDesk` as a parameter, so the door and the test of all addresses of the access mission hold without a change. It takes `@RequestBody LongText` (section "What the access mission landed") and, after the message is read inside `LongText.with`, hands it to the SDK's stateless server through `Transport`, about 30 lines. The desk travels in the SDK's context of the request, never in a field. With `immediateExecution(true)` the SDK calls the tool on the same thread. Tools catch every failure themselves. The SDK also turns failures into JSON-RPC errors with the exception's message: `Transport` keeps only the code, writes fixed words for it and drops `data`; our log gets the code only, because the SDK's message can hold content. An own `JsonSchemaValidator` stops at the first error and cuts its message. The SDK's own log is fixed to errors, because it can hold content.
- **PD-3 Five tools.** [contracts/tools.md](contracts/tools.md). Answers are text once; a structured copy would double the tokens.
- **PD-4 One place for each kind of text.** `Parts` divides every long answer, `Quoted` marks every text that no person approved, `Words` turns each `Reason` into a sentence by a `switch` without a default. No tool writes any of these itself.
- **PD-5 Whose proposal, and its state.** [contracts/proposals.md](contracts/proposals.md), sections 1 and 2. A project that becomes public starts afresh: only the meaning of "proposed by the asker" in the port changes, computed from the order of entries. So no method of the desk needs a check of its own. The followers: `MemoryStore`, `SqliteStore` (one more question by an existing index), `StoreContract` with a broken store that must fail, `Model`, `store-port.md`, `rules.md`, the Javadoc of the two records and of `ProjectDesk`, `docs/adapters.md`, `examples/memory-store`.
- **PD-6 The same proposal once.** Section 3 there. It is looked for inside the change, among what the desk has read anyway, so no key, no table and no lock. `Sight` moves unchanged from `ProjectDesk` into a file of its own first.
- **PD-7 The limit.** The core asks a `Limit` just before it stores; `ProposalLimits` in the server counts for each identity: 200 in 24 hours, 5 new versions of one rule. In memory: what is older than 24 hours is dropped at each call. The clock comes from outside. A count is not given back if the store then fails. `Waits` of the access mission does not fit: it makes one wait longer after each mistake, and here nothing is a mistake. A limit of what *waits* for each key would need the proposer in what the port gives a project.
    - Another limit came during the build: `Turns` lets four calls of tools of one project run at the same time, because 300 at once kept others waiting for minutes. It stands before the store and after `LongText`, never inside.
- **PD-8 The size of a proposal.** Section 4 there: 40,000 characters in all, in the core, for everyone. This mission owns it, as agreed with the approval mission.
- **PD-9 Reports.** `waiting_records` and `record_done` call `reports()` and `dealtWith(EntryId)` of the source mission and add no judgement.
- **PD-10 Tests and time.** Expected in `verify`: core and stores 5 s, server 20 to 25 s, build 5 s; limit 60.
  - *Core*: every row of the contracts; the random histories with `rulesFor`, `proposals` and repeats, `Model` as second opinion, and a project that goes public and back.
  - *Apart*: `TwinsTest` builds pairs of servers that differ only in one hidden thing of SC-002 and compares the complete answers of every tool byte for byte, without numbering anything anew.
    - Hidden things are made through a `Kiblet` with its own identifiers and clock; visible things and all requests go through one with a counter and a fixed clock. Both have the same configured sources, or hidden reports could never show.
    - Each server has its own `ProposalLimits`, and the requests reach them. Proposals from before the project became public count there; the request that shows this is the last of its pair.
    - Each list needs at least two parts; the `more` of one server is sent to both. The requests repeat each hidden content. Each request names the kind of answer that it expects, so two equal failures do not pass. Where a named exception makes the two differ, both answers are written down. Nothing is skipped.
    - It must turn red for leaks planted by wrapping a tool with one that also reads the store: a count of all rules, the stored state, the order by the stored state (the proposal with the hidden yes is older than a second waiting one), a part value over the whole view.
  - *Server over a real port*: one context for all. The Java client of the SDK; tools of A with the key of B, wrong keys, a foreign `Origin`, broken content, 1 MB; 20 equal proposals at once; a store that throws, with the log and the answer searched for its text (this one without the port); each row of section 4 of the tools contract, among them `initialize` without and with wrong `params`.
  - *Instructions*: `ToolListTest`; the size of NFR-001; texts of reports with every line end, with control characters and with lines that imitate the marks.
  - *By hand, in the pull request*: two generations of the TypeScript client, Claude Code, the run of SC-005 and SC-006, and NFR-002: 3,000 rules in SQLite with three patterns each, 200 ordinary files.
  - If a draft run of CI passes five minutes, stop and ask the maintainer, also when this mission's part is within 60 s.
- **PD-11 Guide.** `docs/agents.md`; `README.md` gets a link. `docs/operating.md` says that a project that becomes public starts afresh, and what still can be seen: rules allowed in public.
- **PD-12 Agents in the cloud.** A section of `docs/agents.md` (in IC-06), no code:
  - `.mcp.json` in the repository: type `http`, the full address `https://<host>/agents/<project>/mcp`, no key and no variable for the address. In a public repository everyone can read the address and the name of the project in it.
  - One cloud environment for each project. Its network access allows the host, and the key is a network secret for that host, sent as `Authorization: Bearer`.
  - **A session in the wrong environment is refused.** The door compares the key with the project in the address, so it gets no rules at all, not those of the other project. That holds only while the address stands in the file in full, so the guide says not to take it from the environment.
  - A missing or wrong key shows in that the agent says its tools were not loaded. Then it works without the rules, so a team's own instructions (FR-018) say: stop if the Kiblet tools are missing.
  - The agent does not see the key, but every program in the session can use it. Everyone who can use the environment has its access.
  - Connectors on a Claude account: not supported yet.

## Project Structure

```
kiblet-core/.../core/         Work, Applying, PathPattern, Limit, OwnProposal, ProposalState, Sight (moved); changed: ProjectDesk, TextRules, Reason
kiblet-store-tests/           StoreContract, Model, RandomHistories, Step, MemoryStore
kiblet-store-sqlite/          SqliteStore (whose proposal)
kiblet-server/.../access/     LongText, LongTexts
kiblet-server/.../agents/     McpAddress, Transport, Tools, RuleTools, RecordTools, ProposalTools, ProposalLimits, Turns, Parts, Quoted, Words
examples/memory-store/        ProjectSide
docs/                         agents.md; adapters.md, operating.md
```

**Shared files**

| File | Change here | Also changed by |
|---|---|---|
| `ProjectDesk` | `Sight` moves out; `rulesFor`, `proposals`, `Limit`, repeats | source: two methods. Approval: uses `Sight` for its preview |
| `Reason` | `ProposalTooLong` | source; approval perhaps |
| `TextRules` | the size of the whole | nobody |
| `Records`, `WaitingReport`, `docs/sources.md` | the reasons after a yes | approval |
| `Problems`, `ProblemsTest` | an answer for `ProposalTooLong` | access; approval |
| `Model`, `RandomHistories`, `Step`, `MemoryStore`, `StoreContract` | whose proposal, repeats, states | source, access; approval |
| `SqliteStore`, `ProjectView` and its records | one fact | source |
| `rules.md`, `store-port.md` of the core mission; `docs/adapters.md` | as PD-5 | source has its own contract; approval perhaps rules.md |
| `kiblet-server/build.gradle`, lock files, `application.properties` | two libraries, one logger | approval perhaps. Lock files are written again, never merged by hand |
| `README.md`, `docs/operating.md` | a link; a paragraph | all |
| `OwnerDesk`, `Proposal`, `openapi/owner.yaml` | nothing | access, approval |
| `ValuesTest`, `OneCallTest`, `examples/memory-store` | one more reason; new methods; one fact | source, access |

**With the approval mission.** Its preview for a public project should use `Sight`, the code that gives rules to agents. The move is a commit of its own without any other change. If that mission is first, it makes the same move and this one drops its commit. Either can merge first. Each mission gives its own new `Reason`s their answer in `Problems`. Whoever is second also gives the other's words in `Words`; there the compiler says where. The OpenAPI file gets `ProposalTooLong` with the approval mission's addresses. Agents first is a little easier: then the preview is tested against what agents really get.

**Needed from others**

| From | What | If it is missing |
|---|---|---|
| Access | an ordinary controller below `/agents/{project}/` gets `ProjectDesk` as a parameter; the origin is refused before it; the name in the history holds the key's identifier | all three are in its plan; nothing more is asked |
| Source | `ProjectDesk.reports()` with the fields of its FR-006, `dealtWith(EntryId)` idempotent, `UnknownReport` | in its plan. The exact type is compared when it is merged |
| Approval | nothing | |

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| An own `Transport` | one refusal and no stack trace; the test of all addresses knows it | the SDK's servlet and Spring AI's address do neither |
| An own `PathPattern` | in doubt it must match, and no hostile pattern may be slow | library globs decide "no" where tools differ |
| A narrower meaning in the port | a public project must not learn of its private time | a check in each method of the desk could be forgotten; the desk does not know when something was proposed |
| `Limit` in the core | a repeat must be answered at the limit, and counted never | a count before the call refuses repeats; one after it lets two calls at once pass |

## Implementation Concern Map

Six concerns, one work package each; `LongText` is taken out of IC-04 into a small one of its own, because the approval mission needs it early. The core also refuses more than two invisible characters without a visible one between them (FR-021, WP01): longer rows can carry text that a person does not see when they say yes, and no ordinary text was found that needs them. Order: 01, and beside it WP07 with `LongText`; 02; then 03 and 04 side by side; 05; 06. The first three share `ProjectDesk`; 04 is only the server.

| Concern | Only owner of | Depends on | Requirements |
|---|---|---|---|
| IC-01 Whose proposal, size | the move of `Sight`; the port's two facts and their followers (PD-5) with `examples/memory-store` and `docs/adapters.md`; what `Model`, `RandomHistories` and `ValuesTest` need for that and for `ProposalTooLong` (left out of "reaches everything" by name); `Problems` and `ProblemsTest` of the access mission for that reason (422, with `limit`); the size and its worst-case test; `rules.md` and `store-port.md` for these | none | FR-020, C-002, C-003, BD-3 |
| IC-02 Choosing | `Work`, `Applying`, `PathPattern`, `rulesFor`, their tests | 01 | FR-001 to FR-003, NFR-005, SC-001 |
| IC-03 Proposals | the same proposal, states, `proposals()`, `Limit`, `OwnProposal`; adds repeats and states to `Model` and `RandomHistories`, and `rules.md` for these; the reasons after a yes in `Records` and `WaitingReport`, `docs/sources.md` | 01, 02 | FR-009, FR-010, FR-011 (the question), SC-003, FR-007 (the reasons) |
| IC-04 The address and the rules | libraries and lock files, `McpAddress`, `Transport`, `Tools`, `RuleTools`, `Parts`, `Words`, logger; `ToolListTest` with `get_rules`; server tests on broken content, origin, keys, a store that throws | 02 | FR-004 to FR-006, FR-012, FR-013, FR-016, FR-017, NFR-001, NFR-002, C-004, C-005 |
| IC-05 Records and proposals | `RecordTools`, `ProposalTools`, `ProposalLimits`, `Quoted`; adds its four tools to `Tools` and to the reviewed list; 20 proposals at once | 03, 04 | NFR-001, FR-012, SC-003, FR-006 to FR-008, FR-010, FR-011, FR-015 |
| IC-06 Apart, clients, guide | `TwinsTest`, every tool with the key of another project, clients, `docs/agents.md`, `README.md`, `docs/operating.md`, the recorded run; the section for agents in the cloud (PD-12), and a test that the key of one project at the full address of another is refused | 05 | C-008, FR-014, FR-018, FR-019, SC-002, SC-004 to SC-006, NFR-003 |

Every package: NFR-004, C-001, C-006, C-007.

IC-01, IC-03 and IC-06 decide whether projects stay apart: opus reviews them, and `TwinsTest` is written by someone who did not write IC-03 to IC-05.

## Existing tests that change

| Test | Now | Then | The guarantee stays because |
|---|---|---|---|
| `ProjectDeskTest.aProjectMayNameAVersionThatItProposed` | a public project names a version from its private time | unknown | BD-3; the same is tested for a version proposed while public |
| `ReplacingTest.aPublicProjectGetsTheSameAnswerWithAndWithoutALinkToAVersionThatIsNotReleased`, two cases | `NotInForce` | `UnknownVersion` | the answers are still the same with and without the link; a case proposed while public keeps `NotInForce` |
| `ProjectDeskTest.aLinkThatIsHiddenByNowIsRefusedBeforeUnchangedAndThatBeforeTheKinds` | `UnknownRule`, then `Unchanged` | both are repeats: answered, nothing stored, the hidden link not shown | a new proposal with a hidden link is still refused, with a test |
| tests of `Unchanged` for a project, and the row in `Model` | refused | answered, nothing stored | the three cases that must not confirm a guess stay as they are |
| `CrashTest.HaltsWithPagesInTheMainFile`, also used by `BackupTest` | one rule with 50 paths of 9,000 characters | 4 such paths | it is still more than the cache of one page before the commit |
| `ValuesTest.theReasonsAreThoseOfTheContract`, `nothingMayBeMissing` | the list of reasons | one more | a further one still fails |
| `GivenRuleTest` | what a reply to a project holds | one more record, `OwnProposal` | `Proposal` keeps its three parts |

## What the source mission landed

Read on `main` at `6685217`; the whole comparison follows when the access mission is merged too.

| Fact | What it means here |
|---|---|
| `reports()` gives `WaitingReport` with all fields of FR-007; `dealtWith` twice is accepted; else `UnknownReport` | as planned |
| `reports()` took about 1 s with 1,800 reports on a busy computer | IC-05 measures it first, with 100 and with 1,800, before the tools are built on it. NFR-002 speaks of rules; the numbers for reports go into the pull request |
| No method for "propose and dealt with" in one change | not needed: one report can need several rules, so an agent says that it is done after the last one. If the reply is lost, both calls can be repeated |
| `WaitingReport` has no reasons, also when a person said that an unclear record counts | FR-007 is corrected and the core gives them (next section) |
| Marks stay when a project becomes public | a report that was dealt with before does not come back. The project cannot tell why it is not listed. `TwinsTest` writes it down as an exception |
| One test guards that a public project gets no report of a closed source | IC-06 has its own over the tools: list, one report, done |
| Modules are tested side by side (`org.gradle.parallel=true`) | free ports, no tight time limits. The server tests of IC-04 to IC-06 share one server that a test has already started |

### The reasons of a decision that a person let count

Agreed after the squad on the plan, so the squad on the tasks looks at this again.

- **Rule.** `Records.shown` fills `Decision.unclear` if the decision counts and has reasons, of its own or of the whole record. The source mission's `how` lets such a decision count only after a person's yes. The reasons of the whole record are not repeated at its decisions, so both lists are joined.
- **What is left out.** The number and fingerprint that stand in place of too many reasons: the fixed words say only that there are too many. Waiting and left-out decisions give an empty list.
- **Size of the change.** One more part in one record and a few lines in `Records`. Nothing in the store, the port or the owner's methods. The owner's desk uses the same `WaitingReport`, so it gets them too, and the approval mission can show them.
- **Proof, core**: a yes gives the sentences; before it, after a no, and for a decision left out beside one that counts, there is nothing; a reason of the whole record shows at each decision that counts; the sentence of another source with the same record number never shows. **Proof, tools** (IC-06, `TwinsTest`): two servers that differ only in the sentence of a question that waits, or in one of a source closed to public projects, answer the same.
- **Owner of the work**: IC-03, with `Records`, `WaitingReport`, `RecordsTest` and a sentence in `docs/sources.md` that says what a project gets after a yes. The pull request says plainly that this is new for a project.

**Quality gate.** SonarQube runs on pull requests soon: no new issue, and at least 90 percent of the new code covered. Each work package looks at the coverage of what it adds, so that nothing is left for the end.

## What the access mission landed

Read on `main` at `0c18883`.

| Fact | What it means here |
|---|---|
| `Desks` gives `ProjectDesk` as a parameter; `/agents/{project}/**` is open only to a key of exactly this project; another origin is refused first; `Asker.nameInHistory` holds the key's identifier | as planned |
| `EveryAddressTest` accepts content only as `@RequestBody` of a record of ours, so that `AfterContent` asks the door again after it is read | **changed**: `LongText`, a record in `server.access` that holds the checked bytes, with a converter of its own. It gives the text only inside a call, of which 2 run at once. The address does not read the request itself |
| Content has at most 16,384 bytes for everyone, because 65,536 did not survive at 256 MB: many field names need far more memory than one text, and the sign-in takes content without a secret | **changed**: the setting stays. `LongText` reads at most 262,144 bytes. Holding them is safe, parsing 500 at once ended a server with 256 MB. So only 2 are parsed at once, only a small result leaves (at most 50,000 characters and 1,000 values), and the store is asked outside. `Connections` counts 768 KB instead of 512 for each: 341 connections instead of 512 at 256 MB. In a trial with the packaged jar and trial code each request then got its answer. WP07 and WP04 measure it again. The approval mission uses the same record |
| `json-schema-validator` 3.0.9 is a library of the tests | the server takes 3.0.9 too, not the 3.0.8 of the SDK, so there is one version. Its own Jackson is left out as well |
| A streamed answer goes on after its key was withdrawn | an agent holds no stream: each request has one answer and ends, GET is refused. JSON of more than 10,000 tokens is refused, because very many empty parts can end a small server |
| A change can wait for the store after the door has let it in, up to 10 seconds, and long content before that up to 10 for its turn | a key that is withdrawn in this time can still store one proposal. It waits for a person like every other, so the door is not asked a third time |
| `Problems` answers what fails before the SDK: too long, not UTF-8, another content or method | its shape stays as at every address |
| `verify` took 2:40 to 4:00 on GitHub | no new start of the packaged jar and no new Spring context: `RealPort` with its shared server. `TwinsTest` needs no server, only the tools and a store in memory |

Checked before the first code: the six jars and `json-schema-validator` 3.0.9 have no known fault at osv.dev; licences as in research.md; `itu` is 1.17.0, as 3.0.9 asks for it. The last two changes of the patterns were compared again on 2.8 million random pairs: nothing hidden that minimatch matches; picomatch alone reads `++` as a regular expression.

## What can only be seen after the merge

Agents in the cloud against the real server (the way was tested with a made-up one), and other agent tools than those that were tried.
