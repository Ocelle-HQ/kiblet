# Mission Specification: Kiblet agents: the rules that apply, records and proposals over MCP

**Mission Branch**: `feat/kiblet-agents`
**Created**: 2026-12-29
**Status**: Draft
**Input**: [Issue 8](https://github.com/Ocelle-HQ/kiblet/issues/8), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `6c88c53`, plus the source mission ([issue 5](https://github.com/Ocelle-HQ/kiblet/issues/5)) and the access mission ([issue 6](https://github.com/Ocelle-HQ/kiblet/issues/6)), which are designed but not merged yet.

## Intent

A person should not have to repeat the approved rules to every agent. An agent asks Kiblet, gets the rules for its work, and works by them. It can also turn a decision record into a proposed rule.

- **Actor**: a coding agent with a key for one project. The operator also acts: they connect an agent tool.
- **Trigger**: an agent starts work, learns which files it will touch, or is asked to turn records into rules.
- **Outcome**: the agent has every approved rule that applies or may apply, and nothing of another project. What it proposes waits for a person.
- **Rule that always holds**: when it is not clear whether a rule applies, the agent gets it. Nothing is left out without a word. The only exception is a private rule in a public project: that is never mentioned.

The issue is the confirmed brief. There was no discovery interview.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Kind of work** | A word from the project's own short list, such as `server`. | tag, topic |
| **Path pattern** | A path in a rule, which can have `*` and `**`. | glob |
| **File** | A path that the agent names, from the root of its repository. It can be a folder. | |
| **Applies** | The rule names nothing, or what it names matches, or it cannot be told. | |
| **Tool** | One thing an agent can ask of Kiblet over MCP. | endpoint |
| **Part** | A piece of an answer that is too long to be given at once. | |
| **Record** | A decision record of a source. | |
| **Report** | What waits for an agent about one record: it is new, changed or no longer counts. The word is the source mission's. | task |
| **Proposal of a project** | A version that was proposed with a key of that project. What a person proposed is none, also when it is for that project. For a public project, only one that was proposed since it last became public. | |
| **State of a proposal** | *waiting*, *approved*, *rejected*, or *ended*: it no longer waits and the project does not get it, for example because a newer version took its place. | |
| **Older and newer generation** | MCP with a handshake (up to 2025-11-25) and MCP without one (from 2026-07-28). | |

## Which rules apply

"Named" means that the agent gave a list that is not empty, and Kiblet can use every entry.

| The rule names | The agent gets it when |
|---|---|
| neither | always |
| kinds only | a kind matches, or the agent named no kind |
| paths only | a file matches, or the agent named no file |
| both | one of the two rows above says yes (BD-1). It is left out only when the agent named both and neither matches |

A kind in a rule that is not on the project's list cannot be judged, so the kinds part says yes. An unknown kind that the agent names makes the whole list of kinds count as not named, and one file of the agent in a form that Kiblet cannot use does the same for the files. How a pattern compares with a file is one table in the plan's contract, which is also the test.

## User Scenarios & Testing

### User Story 1 - An agent gets the rules for its work (Priority: P1)

An agent starts a task and asks for the rules. Later it knows its files and asks again.

**Independent Test**: approve rules through the core, connect an MCP client, compare what it gets.

**Acceptance Scenarios**:

1. **Given** a rule for each row of the table, **When** the agent asks with kinds and files, **Then** it gets exactly those that the table says, each with text, reason, priority, version and source.
2. **Given** a kind that the project does not have, **When** the agent names it, **Then** the answer names the project's kinds and holds at least every rule that it would get without a kind.
3. **Given** more rules than one answer may hold, **When** the agent asks, **Then** the answer says that it is not complete and how to go on, and all parts together hold every rule once.
4. **Given** a rule that changes between two parts, **When** the agent asks for the next part, **Then** the answer says so and begins again.
5. **Given** a rule that was approved a moment ago, **When** the agent asks again, **Then** it is there. A rule that is proposed, rejected, replaced or withdrawn is not.

### User Story 2 - An agent never sees another project (Priority: P1)

An agent of project A, or someone with its key, tries to learn about project B or about what a public project may not see.

**Independent Test**: the same requests against two servers that differ only in what must stay hidden.

**Acceptance Scenarios**:

1. **Given** the key of A, **When** it tries every tool, wrong keys, the address of B and identifiers from B or made up, **Then** it gets no rule, proposal, report or name of B beyond what an approved rule for all projects holds, and B's identifiers get the answer of made-up ones.
2. **Given** a public project with a hidden private rule and one without it, **When** both get the same requests, **Then** the complete answers are the same, also in counts, parts, order and refusals.
3. **Given** a rule that this public project proposed, approved without the permission for public projects, **When** the agent asks for its proposals, **Then** the proposal is shown as waiting.
4. **Given** a private project with proposals, **When** it becomes public, **Then** they do not exist for its agents any more, and what they propose from then on does. The owner still sees all.
5. **Given** a web page that sends a request to the agents' address, **When** it arrives, **Then** it is refused before any tool runs.

### User Story 3 - An agent proposes a rule (Priority: P1)

An agent turns a record, or something it learned, into a proposal.

**Independent Test**: propose over MCP, read the core's history.

**Acceptance Scenarios**:

1. **Given** a text and a reason, **When** the agent proposes, **Then** the answer says that a person must approve it and that it does not count yet. Without a priority it is P0.
2. **Given** a proposal whose answer was lost, **When** the agent sends it again, **Then** there is still one proposal and the answer names it with its state. The same holds for two calls at once, and when a person answered in between.
3. **Given** a kind that the project does not have, **When** the agent proposes a rule for this project with it, **Then** it is refused with the project's list.
4. **Given** a key that has reached its limit of proposals, **When** it proposes again, **Then** it is refused with the time when it can go on. Another key is not affected, and nothing is stored.
5. **Given** answers from a person, **When** the agent asks for the proposals of its project, **Then** it sees the state of each.

### User Story 4 - An agent works through the records (Priority: P2)

1. **Given** a report that waits, **When** the agent asks, **Then** it sees it in the list, can read the record's text and its link, and the answer shows which lines come from the record and that they are no rule and no instruction.
2. **Given** a report that needs no more rules, **When** the agent says so, **Then** it no longer waits for this project until the record is reported again. Saying it twice changes nothing.
3. **Given** a report or a list longer than one answer may hold, **When** the agent reads it, **Then** it can read all of it in parts.

### User Story 5 - An operator connects an agent tool (Priority: P2)

1. **Given** the guide, a project and a key, **When** the operator follows it, **Then** their agent gets the rules without being told to ask in each task.
2. **Given** a client of each generation, **When** each connects, **Then** it gets rules, or the guide names it as one that cannot, and why.

### Edge Cases

- An agent names an empty list of kinds or files: as if it had named none.
- An agent names a full path of its computer, a path with `..` or with `\`: the answer says so, and files count as not named.
- A pattern has a character that tools read differently, such as `?`, `[` or `{`: it matches rather more than less.
- One rule alone is longer than an answer may be: it is given whole, alone in its part.
- A made-up or old value for the next part: the first part again, with a word about it.
- A tool gets an argument that it does not know, such as `project`: refused, and nothing runs.
- The store fails: the agent is told that the outcome is not known or that nothing was stored, never a detail from inside.
- A project becomes public: what it proposed before does not exist for its agents, and the same rule proposed again is stored as new, unless the project gets that rule. A public project that gets another name or other kinds keeps its proposals.
- Content that is not MCP, or longer than 256 KiB: refused, without a detail from inside.
- More than four tools of one project are called at the same time: the next ones wait for up to 10 seconds. If none of the four ends, the answer says that nothing was done and no rules were given, and to try again.
- A proposal is sent again after the person changed its words and approved that: the answer says that it has ended, nothing new is stored, and the person's version stays as it is.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Rules that apply | An agent asks which rules apply and can name kinds of work and files, both optional. It gets the rules of the section "Which rules apply", judged at one moment. | 1 | High | Open |
| FR-002 | Kinds are told | Every answer of FR-001 names the project's kinds. An unknown kind is reported back in the way of FR-003, and the kinds count as not named. | 1 | High | Open |
| FR-003 | Files that cannot be used | A file can be used if it has the core's form for paths (one `/` at its end is allowed and says that it is a folder), has none of `\`, `*`, `?` and `{`, has at most 50 parts, does not begin with `~` or with a letter and a colon, has no colon and no `#L` before a digit (a line number, as in `A.java:42`), and has no white space, line end, comma or semicolon (it can be several files in one entry) and no character that nobody sees. Any other is reported back, and the files count as not named. The answer shows the first three of them, up to 200 characters of each, and how many there are. A request can name 200 files of at most 1,000 characters and 50 kinds; with more, the files or the kinds count as not named, and the answer says so. Kiblet never shortens the lists of a request to make them fit. A call with more than 50,000 characters or 1,000 values in all is refused as a whole before any of this; the refusal says to leave the files out, which gives every rule that a file could need. | 1 | High | Open |
| FR-004 | What a rule holds | Identifier of the rule and of the version, version number, text, reason, priority, whether it is for all projects, the kinds and paths it names, the links that the project may see, and its source. A public project gets no source and no sign that there was one. Text and reason are always whole. | 1, 2 | High | Open |
| FR-005 | Order and size | Rules come by priority. One answer has at most 20,000 characters of rules, or one rule. If there is more, the answer says so, with the total and how to go on. | 1 | High | Open |
| FR-006 | Next part | The next part continues exactly where the last one ended, if nothing that the agent gets has changed. Otherwise the answer says so and begins with the first part. The next call names the same kinds and files; the answer says so. Kiblet stores nothing for this. FR-005 and FR-006 hold in the same way for the list of reports, the text of one report and the list of proposals. | 1, 4 | High | Open |
| FR-007 | Reports | An agent gets the list of the reports that wait for its project, as the source mission gives them, and can read one: source, record number, title, type of change, what differs, how each decision stands and what replaced it, revision, file, link and text. A decision that counts only because a person said so also gives why it was unclear: each reason, and its sentence with the number of the record that it comes from. So the agent can see that a part of it may be replaced. The sentence can come from another record of the same source, also one that the project has not got yet. Nothing else of a question or its reasons is given: nothing of a decision that waits or was left out, and nothing if the project does not get the report itself. It can say that it is done with exactly the report that it read. A report that the project cannot get is refused like a made-up one, with the advice to ask for the list again. Saying again that a report is done is not refused. | 4 | High | Open |
| FR-008 | Propose | An agent proposes a new rule for its project or for all projects, or a new version of a rule of its project, with text, reason, priority, kinds, paths, rules that it replaces or contradicts, and a source: the link of the report, if it comes from one. A new version is the whole content, not a change to it. The core's checks hold. The answer to a proposal that was stored names rule, version and priority and says that it waits for a person. For a new version that was stored it adds the fixed sentence that an earlier proposal of this project for the rule, if one waited, is replaced by this one. | 3 | High | Open |
| FR-009 | The same proposal once | See "The same proposal once" below. | 3 | High | Open |
| FR-010 | State of proposals | An agent gets a list with the newest proposal of its project for each rule: identifiers of rule and version, state, the first 100 characters of the text, and the source if the project is private. In a public project a proposal that got a yes without permission for public projects is *waiting*; but if the project can know of any version of that rule that is or was in force, it is *ended*. It stays so after the version was replaced or withdrawn, and becomes *approved* when the permission is given. The list and FR-009 take the state from one place in the core. The list is ordered by the state as shown. | 2, 3 | High | Open |
| FR-011 | Limit | One key can store at most 200 proposals in 24 hours, among them at most 5 new versions of one rule. The limit is asked, and counted, just before storing, so a repeat and a refusal never reach it. The refusal says which limit it is, when the next proposal is possible, and that a report that is not finished should not be marked as done. Before this limit, the core refuses a proposal if those of the project that it does not see as approved would have more than 5,000,000 characters together, so that they cannot fill the memory of the server. | 3 | High | Open |
| FR-012 | No way to approve | No tool approves, rejects, withdraws or allows anything, and no tool takes a project. An argument that a tool does not name is refused. A test compares the full list of tools and arguments with a reviewed list. | 2 | High | Open |
| FR-013 | One project | The key and the address decide the project. The door of the access mission stands before every request: key, project and origin. | 2 | High | Open |
| FR-014 | Nothing hidden shows | No answer, refusal, count, order, size, part or next-part value depends on something that the project may not see. An identifier that is hidden, of another project or made up gets the same answer. The exceptions that the core names stay: the number of a version shows that there are others; a rule that once was for another project gets new versions only from a person; and a public project's own rule is unknown to it after a yes without permission. Four are added: *ended* on a project's own proposal can show that its rule got a newer version or a yes, never what it says or where it applies; a rule that is no longer given does not say why; the limit of a key also counts what it proposed before its project became public; and a report that the project marked as done stays done when it becomes public. | 2 | High | Open |
| FR-015 | Rules and other text are told apart | Approved rules are introduced as rules to follow. Every value from a report, from a proposal that is not a rule the project gets, or from the list of proposals stands only in quoted lines, also titles, file names, links and section names, and is introduced as neither rule nor instruction. Every line end begins a new quoted line, and any other character that the core refuses in a proposal is shown as its code. | 4 | High | Open |
| FR-016 | Errors | A refusal says in plain words what to do. A failure inside gives a fixed text; the cause is only in the log. | 1, 3 | High | Open |
| FR-017 | Told at connecting | The server tells every client in a few sentences what Kiblet is and when to ask for rules. The description of the tool for rules says the same by itself, and that all parts are to be read. The tool for proposals says that there is no need to check back. | 5 | High | Open |
| FR-018 | Guide | The documentation explains how to connect an agent tool on a computer, where the key goes, a short text for a team's own instructions, how patterns match, and which clients cannot connect. It says that Kiblet does not change an agent's settings, that the source of a rule for all projects is shown to every private project, that *waiting* can also mean "not released for this public project", and that waiting proposals can add up over days until the owner deals with them. | 5 | High | Open |
| FR-019 | Agents in the cloud | The guide describes one way: a connection file in the repository with the full address of the project and no key; one cloud environment for each project, with the key as a secret that its network adds for this host only. It names the limits: everyone who can use the environment, and every program in its sessions, has the access of the key; a key that does not fit the address gets nothing; how a missing or wrong key shows; connectors on an account are not supported yet. | 5 | Medium | Open |
| FR-020 | Size of a proposal | Text, reason, source, kinds, paths and parts of links have together at most 40,000 characters (UTF-16 units), so that the owner's app can send every proposal back within the 256 KiB of a request. The core checks this for agents and the owner, only for what is newly written; stored rules stay valid. The refusal names the limit. | 3 | High | Open |
| FR-021 | No hidden text | Of the invisible characters that scripts and emoji need, at most two stand in a text that is newly written without a visible character between them; white space is not visible. The third is refused with its position, for agents and the owner. Other invisible characters are refused as before. Stored rules stay valid. | 3 | High | Open |

### The same proposal once (FR-009)

Before storing, the core looks for the same proposal. If it finds one, it stores nothing and answers with that rule, version and state. This is not a refusal.

- **New rule**: the same is a rule that the project gets, or a proposal of the project, with equal text, reach, kinds and paths.
- **New version**: the same is this rule as the project gets it, or a proposal of the project for this rule, with equal whole content.

Line ends and white space around text and reason do not count. A waiting or rejected version of a person is never compared. What became of a version does not matter. If several are the same, the answer gives the one that the project gets, or else one that waits, then a rejected one, then an ended one.

For a new rule the answer adds: "Nothing of what you sent was stored. To change only the reason, the priority or the links, propose a new version of this rule. If Kiblet refuses that, only a person can change it." For a rejected one: "A person said no. Do not propose it again unless something is new."

The order, all in one change of the core: what was sent; the same proposal; the present state; how much of the project is not approved; the limit; storing. So it also holds for calls at once.

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Cheap | The tools and the text at connecting take together at most 1,500 tokens, estimated as characters divided by four. One answer has at most 24,000 characters, unless one rule or one entry of a list alone is longer. | Performance | High | Open |
| NFR-002 | Fast | With 3,000 rules in SQLite an answer to an ordinary request takes under 500 ms on a developer computer. | Performance | Medium | Open |
| NFR-003 | Light CI | This mission adds at most 60 seconds to `verify`. | Performance | High | Open |
| NFR-004 | Coverage | At least 90 percent line and branch coverage in every module. | Maintainability | High | Open |
| NFR-005 | Bounded work | Matching the longest patterns that the core accepts with the most and longest files that a request may name takes under two seconds for one rule on a developer computer. | Security | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core stays free of Spring, storage, MCP and other I/O. No language model anywhere. | Technical | High | Open |
| C-002 | One guard | What a project may see is decided by the core's `ProjectDesk` and nowhere else, also for the list of proposals and the same proposal, each in one transaction. One fact comes from the store: which proposals are the project's (C-003). The core's contract and the shared tests change with it. | Technical | High | Open |
| C-003 | Storage port | Signatures of the storage port and layout of the database do not change. The meaning of "proposed by the asker" changes for a public project: only in an entry after the newest one that made it public. An entry that leaves it public does not count. | Technical | High | Open |
| C-004 | Closed door | The mission opens one address, below `/agents/{project}/`, and no other. | Security | High | Open |
| C-005 | Pinned | Every new dependency has an exact version and is in the lock files. | Technical | High | Open |
| C-006 | Out of scope | Approving, drift and exceptions, agents' notes, telling agents about a change while they work, judging text. | Business | High | Open |
| C-007 | Public repository | No private rules, customer names, keys or private plans, also not in examples. | Business | High | Open |
| C-008 | Delivery | One pull request, tests first, every commit signed off, and a review that tries to reach another project. | Business | High | Open |

### Key Entities

- **Work**: the kinds and files that an agent names.
- **Proposal**: rule, version, state, text, source.
- **Next-part value**: the position and a fingerprint of what the agent gets.

## Success Criteria

- **SC-001**: Every row of the table of rules and of the table of patterns is a test, each with a rule that is given and one that is left out where the row allows it; also a rule for all projects with a kind that this project does not have.
- **SC-002**: Over all tools, the answers of two servers that differ only in hidden things are the same in 100 percent of the compared requests, apart from identifiers and the exceptions of FR-014. Hidden things are: rules, proposals and reports of another project; a person's waiting and rejected versions; a source and links that a public project does not get; a yes without permission, alone, before and after a version that the project gets, and withdrawn (for a yes after a version that the project got, the other server has that version withdrawn and the proposal overtaken); a report of a source that is not public; proposals from before the project became public. The requests include a repeat of each hidden content.
- **SC-003**: Of 20 equal proposals sent at once, 1 is stored.
- **SC-004**: A real client of the older generation and one of the newer are tried; each gets rules or is named in the guide.
- **SC-005**: One recorded run with a real agent on a computer: it reads a waiting report, proposes a rule, and gets it after approval.
- **SC-006**: An agent is set up only as the guide says and gets a task that does not mention Kiblet. In at least one recorded try it asks for the rules before it changes a file. The pull request says how many tries there were and in how many it did so.

## Decisions

- **BD-1 A rule names kinds and paths, and only one matches: the agent gets it.** Decided by the operator on 29 December 2026.
- **BD-2 How agents in the cloud connect.** Decided on 30 December 2026: with a connection file (FR-019). FR-013 and C-004 stay as they are.
- **BD-3 A project that becomes public starts afresh.** Its agents see only proposals from then on (29 December 2026).

Taken earlier by the operator, not reopened: each project has its own list of kinds; a rule can name kinds and paths; when it is not clear, the agent gets the rule; agents never approve; a key is for one project and each project has its own address; no language model inside Kiblet.

## Assumptions

1. **A public project and its own approved proposal.** The issue leaves this to the plan. For that project the rule does wait: for the permission. Telling more would reveal a decision that is not cleared. FR-010 names the one case in which it is *ended*.
2. **A fourth state, *ended*.** The issue names three. Without a fourth, a proposal that was overtaken or whose rule was withdrawn would be shown as something that it is not.
3. **A no stays a no.** What a person rejected is not stored again unchanged; for a rule of its own the project can propose a new version with another reason. For a public project this counts from when it last became public.
4. **The numbers of FR-005 and FR-011** are chosen: an answer stays below the size at which a common agent tool warns. A first import of many records can take more than one day.
5. **The limit is forgotten at a restart.** An agent cannot restart the server, and keys can be withdrawn.
6. **An agent's new version can overtake a waiting version of the owner.** As the approval mission is specified, none waits: the owner writes and approves in one step.
7. **Whoever holds a key** can read all approved rules of the project. That is what a key is for.
