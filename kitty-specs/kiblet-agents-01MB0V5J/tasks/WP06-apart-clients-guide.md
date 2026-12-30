---
work_package_id: WP06
title: Projects apart, real clients, the guide
dependencies:
- WP05
requirement_refs:
- FR-013
- FR-014
- FR-018
- FR-019
- NFR-003
- C-006
- C-007
- C-008
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T021
- T022
- T023
- T024
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/OtherProjectTest.java
- docs/agents.md
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/OtherProjectTest.java
- docs/agents.md
- docs/access.md
- docs/operating.md
- README.md
role: implementer
tags: []
tracker_refs: []
---

# WP06: Projects apart, real clients, the guide

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

It is shown that no project learns of another or of what is not cleared for it, that real clients work, and how a person sets an agent up.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

The spec's FR-013, FR-014, FR-018, FR-019, SC-002 to SC-006; plan PD-10 "Apart" and PD-11, PD-12; the whole server package `agents`. You did not write WP03 to WP05: look at them as an attacker who holds a good key.

## Subtasks

**T021 `TwinsTest`.** As PD-10 "Apart" says, line by line: every hidden thing of SC-002, every tool, all parts, the answers compared byte for byte. Without a server: the tools of WP04 and WP05 over `MemoryStore`. Another project's things must be able to reach A, or a pair proves nothing: B's proposals are for all projects (one waiting, one rejected), a rule that B proposed first for itself has a new version for all projects that waits, made by a person because a project cannot propose it, B marks a report of a source for all projects as done, and B uses up its limit through `propose_rule` on the same `ProposalLimits` that A's requests use. One more planted leak: a `waiting_records` that hides what any project has dealt with. The exceptions are written down with both answers. The planted leaks of PD-10 each make a pair differ. Also the pairs for the reasons after a yes and for a source closed to public projects. The marks of reports stay when a project becomes public: written down as an exception.

**T022 Another project.** Over the real port, on the server that other tests share: each tool with the key of B at the address of A and the other way round, a wrong, withdrawn and ended key; every identifier of B (rule and version, among them a waiting proposal of B for all projects) as each argument of each tool with the key of A gives the answer of a made-up one, equal except for the identifier itself. Report identifiers of B, from a source of B and from one for all projects that B dealt with, are tried the same way on the tool functions, because the shared server has no source.

**T023 Real clients.** By hand, with the packaged jar: two generations of the TypeScript client, one that speaks only the newest version (it is expected to fail; the guide names it), and Claude Code on this computer if it can sign in; if not, stop and say what is missing. For SC-005 a person has to approve and no address does that yet: stop the server, approve with a throwaway program outside the repository that uses the core and the SQLite store, and start it again. The run of SC-005 and the tries of SC-006, with made-up data. The recording goes into the Activity Log, short, without paths and keys. Nothing of it runs in `verify`.

**T024 The guide.** `docs/agents.md` in plain English, short: connect an agent on a computer (the exact command, where the key goes, how to see that it works); a short text for a team's own instructions, with "stop if the Kiblet tools are missing"; which rules an agent gets and how patterns match, in a few examples; proposing and what the states mean; the limits; what cannot connect; agents in the cloud as PD-12 says; everything that FR-018 names. `docs/access.md`, step 3: there are two addresses now, the one to try the connection and the one for MCP, with a link. `docs/operating.md`: agents can now propose rules, and there is still no way from outside to approve one; a project that becomes public starts afresh, and what can still be seen. `docs/sources.md`, second paragraph: an agent sees the reports of its project over MCP; questions still cannot be shown or answered. `README.md`: what exists now, and a link. Every command was run as it stands there.

## Added after the first report: no project keeps the others waiting for long

300 calls of `waiting_records` at once held `get_rules` up for 187 seconds. Each server lets at most four calls of tools of one project run at the same time. The next ones wait for up to 10 seconds, fairly, and then get the tool error of contracts/tools.md. This is a repair in `src/main` that the shared-file table allows. Tests, red before: the fifth call waits and runs when one ends; after the wait it gets the error and nothing ran or was stored; another project is not held up while the first has four; a place is free again after a failure; an interrupted thread keeps its mark. A pair in `TwinsTest`: another project at its four changes no answer. Then the burst again: 300 calls of one project and `get_rules` of another one.

## From the reviews before

For the guide, each in one sentence where a person looks for it:

- A file with a space, a comma or a semicolon in its name, and any entry that Kiblet cannot use, gives every rule and a notice, never a rule less.
- After a person said yes to an unclear decision, the project sees why it was unclear. The sentence can come from another record of the same source, never from another source.
- The list of proposals shows only beginnings, all quoted. Rules come from `get_rules`.
- Invisible characters are refused in a proposal and shown as codes in a record.
- `docs/operating.md`: while one project sends hundreds of calls at once and the database is locked, others wait, measured up to 24 seconds, and up to 82 with 3,000 very long rules. A key at its limit stays there if the clock is set far back, until that time or a restart.
- Check the numbers for memory and connections in the documents again with the finished packages, also with sources, and correct them.

## Done when

`./gradlew verify` is green; the time of `verify` before the mission and now is in the log and grew by at most 60 seconds on the same computer.

## Activity Log

**30 December 2026, implementation (T021 to T024).** No change in `src/main`; no mistake and no leak found there.

**Files.** New: `docs/agents.md`; in the tests of `kiblet-server`, package `agents`: `Twins`, `TwinsTest`, `OtherProjectTest`. Changed: `README.md`, `docs/access.md`, `docs/operating.md`, `docs/sources.md`. No existing test changed.

**Verify.** `./gradlew verify --no-daemon --rerun-tasks`: green, 2,709 tests, 0 failed, 1 skipped, 2:38. Before the mission 2:47, in this lane before WP06 2:13. Coverage gate green; no new production code.

**T021.** 44 pairs of two servers that differ only in something hidden: 15 for a private and a public project, 14 more for a public one. Every tool, but `record_done` only with identifiers that are refused (corrected after review 1), all parts, byte for byte, `MemoryStore`, no server. Also: another project at its limit takes nothing from this one; six exceptions, each with both answers. 62 tests; 11 s alone, 53 s as summed by JUnit inside `verify`, where they run beside others.

**T022.** Three tests on the shared server: a key opens no tool of another project; an identifier or a report of another project gets the answer of a made-up one, in every text argument that the tools' schemas name.

**Red first.** These tests came after the code. Eleven planted leaks are part of `TwinsTest`. In a copy outside the repository 15 mistakes were also put into the real code; all red: a repeat looks at every version (19 tests), a hidden yes gives *ended* (2), permission ignored (10), source shown in public (1), hidden link shown, contradicts and replaces (3 each), proposals of anyone (19), any rule can be named (16), closed source listed (3), private time counts (1), one limit for all keys (2), rules of all projects in view (2), a known rule told apart (18), a report given that a question holds back (2, only after that pair was made stricter), a key opens another project (1).
A source of another project listed by the core alone stayed green, because the store filters too. With both guards gone: 3 red.

**T023, by hand, packaged jar, SQLite, made-up data.**

| Client | Result |
|---|---|
| TypeScript `sdk` 1.12.0, `sdk` 1.32.3, `client` 2.6.0 (default and "auto") | connect, list five tools, get rules |
| `client` 2.6.0 set to 2026-07-28 only | fails, as expected: the server did not offer that version |
| Claude Code 2.1.358 | connects; wrong key 401, server off `ECONNREFUSED`, own certificate only with `NODE_EXTRA_CA_CERTS` |

Claude Code had a settings folder of its own and was signed in through its environment; nothing was typed.
- **SC-005**: met in one run. The agent read the waiting report, proposed one rule and marked the report done. Server stopped, yes from a throwaway program, server started: `get_rules` gave the rule and the agent followed it.
- **SC-006**: the task did not mention Kiblet. With the setup of the guide 3 of 3 tries asked for rules before changing a file; without the text for the team's instructions 2 of 2. Kiblet's tools and file edits were allowed beforehand.
- Wrong key: with the text the agent stopped and changed nothing (1 try). Without it, it did the work and did not mention the missing rules (1 try).

**T024.** The commands of the guide were taken out of the file and run as they stand, with the server off and on. The pattern table, kinds, the notice for a file with a space and the refusal of an invisible character were tried on the server.

**Measured again** (one run each unless said, 4 processors, records in a local repository, nobody else connected):

| What | Result |
|---|---|
| Four folders of 1.6 MB, 64 MB heap | read |
| Folder of 2,000 files, 30 MB, all changed, 256 MB | read, 4 of 4 runs; the document said 320 MB |
| Four such folders, first time | read with 768 MB (3 of 3), 640 and 512 MB; the document said not with 768 |
| `waiting_records`, 2,000 / 8,000 reports wait | 0.7 / 2.6 s a call |
| 300 such calls at once, 2,000 reports, 1 GB | all answered; `get_rules` of the same project waited 187 s |
| 150 such calls | 106 s; health 200 all the time |

`docs/sources.md` has the new numbers; its advice (1 GB, 2 GB) stays, because WP07 saw 255 of 256 MB with connections. No document names a number of connections.

**For the owner to decide.** One key can keep everyone waiting for minutes with `waiting_records` while thousands of long records wait. It leaks nothing and is in `docs/operating.md`; it is not repaired, since that needs a limit or a quicker list.

**Interpretations.** Plan PD-10 speaks of small limits for each server; `ProposalLimits` has 200 and 5 fixed, so the tests use those. The 24 and 82 seconds in `docs/operating.md` come from the reviews and were not measured again.

**Not proven.** The way for agents in the cloud with Kiblet itself (no public address); `get_rules` of another project during the 300 calls (measured in the same one); four full folders in which everything changed.

**30 December 2026, the repair: at most four calls of tools of one project at once.** This replaces "For the owner to decide" and the first entry of "Not proven" about other projects during the burst.

**Files.** New: `Turns`, `TurnsTest`. Changed: `McpAddress` (each tool takes its turn after the text was read and its arguments were checked; `initialize`, `ping` and `tools/list` do not), `Words`, `ProjectDesk` in the core (`projectId()`, which does not ask the store), `Twins`, `TwinsTest`, `docs/operating.md`, `docs/agents.md`. One fair semaphore for each project that used a tool.

**Verify.** `./gradlew verify --no-daemon --rerun-tasks`: green, 2,718 tests, 0 failed, 1 skipped, 2:30. `Turns` and `McpAddress`: every line and branch covered.

**Red first.** Against a `Turns` without a limit 4 of the 6 new tests were red. The other two, and the new pair of `TwinsTest`, were shown red with mistakes in a copy: one number for all projects (4 tests, both pairs among them), a place not given back (65). Also red: the mark of an interrupted thread lost (1), five places (5), the address does not use it (1).

**Measured** (packaged jar, 4 processors, one key sends all at once, another project asks `get_rules` again and again):

| Burst | Other project, longest | First project | Health | Heap |
|---|---|---|---|---|
| 300 `waiting_records`, 2,000 reports of 15 KB, 1 GB, two runs | 7.2 / 6.3 s (187 s in the same project before) | 25 / 27 answered, the rest busy; ended after 18 s | 200, slowest 2.8 s | 267 / 290 MB |
| 330 `get_rules`, 3,000 rules of 9,500 characters, database locked for 9 s, 256 MB | 14.2 s | 29 answered, 301 busy; 25 s | 200, 3.0 s | 239 MB |
| the same, 1 GB | 11.8 s | 31 answered, 299 busy; 25 s | 200, 2.6 s | 263 MB |

330 instead of 337 calls, so that the other project and health had a connection. The 24 and 82 seconds and the 3 minutes are out of the documents.

**What stays.** Another project waits up to about twice behind four calls: once when the door asks for the project, once in the tool. Several projects with a burst at the same time add up; that was not measured.

**30 December 2026, after review 1.** Only tests and two documents changed: `Twins`, `TwinsTest`, `TurnsTest`, `docs/agents.md`, `docs/operating.md`.

**Verify.** `./gradlew verify --no-daemon --rerun-tasks`: green, 2,725 tests, 0 failed, 1 skipped, 2:26.

**1. `record_done`.** Every pair now marks all visible reports but the first as done, each twice, with `Done.`, and then looks at the list. So `TwinsTest` compares an accepted call of every tool.

**2. Pairs.** New: a rule of another project that is allowed in public; a person's rejected version of a rule that the project gets; a replacement by a version without permission. The other project reaches its limit an hour earlier now. `TwinsTest`: 51 pairs, 13 planted leaks, 6 exceptions, 72 tests, about 14 s with the build.

Red with the mistakes of the review, put into a copy one at a time:

| Mistake | Red |
|---|---|
| The store shows a project every version with a permission | 2, the new pair |
| Rules ordered by the number of rejected versions | 2, the new pair |
| Marking fails if another project has marked the report | 2 |
| The time in the limit comes from the oldest proposal of all keys | 1 |
| A replacement kept because of a hidden version | 1 |
| `record_done` tells the number of all marks (stays in `TwinsTest`), of rules, of questions | each found by its pair |

**3. SonarQube.** S5785, S3415 and S6213 are repaired as the review says. The analysis itself was not run. The same S3415 form is in `LongTextTest`, line 241, of WP07: not changed.

**4. The guide's first commands.** One form for `bash` and `zsh`: `printf`, then `read -rs`. Typed into a real terminal of `bash` 5.2 and `zsh` 5.9: the key is not on the screen and the client connects.
That showed one more mistake, which the review did not name: `claude mcp add` in a terminal swallows the lines that were pasted after it, so `unset KEY` and `claude mcp list` never ran and the key stayed in the variable. The earlier try ran the lines as a script and could not show it. They are one command now; the variable is empty afterwards in both shells.

**5. `docs/operating.md`.** The number of a version, and "only a person can write a new version", are in the list of what a public project can notice.

**For the coordinator.** Ruling 4 in tasks.md should also name "Kiblet is busy", as the review says.

**30 December 2026, after the first run of SonarQube on the pull request.** One issue: the project in the address was no parameter of the method (S6856). `Turns` now counts with this project, which the door has compared with the key, and `ProjectDesk.projectId()` is gone from the core again. The first run on GitHub had failed before the analysis, because the service answered 502.
