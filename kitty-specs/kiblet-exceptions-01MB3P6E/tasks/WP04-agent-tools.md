---
work_package_id: WP04
title: Agent tools
dependencies:
- WP02
- WP03
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-011
- FR-013
- FR-015
- FR-016
- NFR-001
- NFR-004
- NFR-005
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
subtasks:
- T019
- T020
- T021
- T022
- T023
- T024
- T025
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ExceptionTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Window.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ExceptionToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WindowTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TextsOfAgentsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ExceptionTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Window.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ExceptionToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WindowTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TextsOfAgentsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Tools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Quoted.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalLimits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/McpAddress.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Turns.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ToolListTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/McpAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/OtherProjectTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TurnsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/QuotedTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalLimitsTest.java
- kiblet-server/src/test/resources/agents/tools.json
role: implementer
tags: []
tracker_refs: []
---

# WP04: Agent tools

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

An agent reports drift, asks for an exception and reads the answers, in few words. No answer lets it think that something passes when it does not, and nothing that an agent wrote reads like Kiblet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: a check that passes work wrongly, projects apart, a yes without the owner.
- A test that proves a criterion of an issue says so in a comment, such as `issue 9, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` and note its time before and after (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-5, PD-6, PD-9, PD-10. Contract: [tools.md](../contracts/tools.md), all of it. Spec: FR-001 to FR-006, FR-011, FR-016.

## Subtasks

### T019: Failures and the header

The table *Failures*, how `FirstMistake` knows a tool, and `Quoted.FROM_AN_AGENT`. A test for each row and each of the three tools.

### T020: Limits of a key

`Window` counts for 24 hours; proposals, requests and reports each have one. `ProposalLimitsTest` keeps its assertions. A report over the limit is answered and not stored. One test with one key and the tools of one `Tools.all`: 200 reports leave room for 20 requests and for a proposal, and 20 requests leave room for a report and a proposal. Plant: one window for all kinds is red.

### T021: `report_drift`

All rows, with *Asked here* and *Same place*. A test for every sentence with `*`, and that no other row has the words of row 1.

### T022: `request_exception` and `get_exceptions`

All outcomes of the contract. A list in parts. Unknown, made-up, foreign and no identifier: letter by letter the same.

### T023: Exceptions in `get_rules`

In the entry of the rule, not in `RuleTools.shown`. A rule with 10,000 characters of text, 10,000 of reason and 10 longest exceptions comes in one part. A waiting, rejected, withdrawn or ended request is never there.

### T024: List of tools and the text at connecting

Eight tools, the descriptions of the contract, at most 2,200 tokens in all. The list is still compared word for word.

### T025: Texts that try it

`TextsOfAgentsTest`: a line like a rule and one like a line of Kiblet in what is wrong, reason, side effects and refutation, through all four tools: only behind `> `. The longest answers of rows 1 and 2 have at most 1,200 characters of Kiblet. `OtherProjectTest` tries all 28 text arguments. Also a work and a place that read like a sentence of Kiblet: wherever an answer of the four tools shows them, they stand only in lines that begin with `> `.

## Definition of Done

- [ ] Each sentence with `*` has a test. No tool answers a request.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Read each answer as an agent in a hurry: would you let work pass wrongly, or wait for days? Then as an attacker who writes the reason.

## Activity Log

### java-jenny, WP04

**Files.** Owned: `ExceptionTools`, `Window`, `ExceptionToolsTest`, `WindowTest`, `TextsOfAgentsTest` (new), `Tools`, `Quoted`, `ProposalLimits`, `McpAddress`, `ToolListTest`, `McpAddressTest`, `OtherProjectTest`, `TurnsTest`, `QuotedTest`, `tools.json`. Not changed, because nothing was needed: `Turns`, `ProposalLimitsTest`. By the shared-file table: `Words`, `RuleTools`, `RuleToolsTest`, one line of `Twins`. `ProposalTools` and `WordsTest` needed nothing. New test helper, owned by nobody: `ShopWithAgents`.
**Gates.** `verify --rerun-tasks` green three times, the last two on the final code: 5:35, 4:29, 4:36, each while another agent ran Gradle (load 12 to 21 on 4 processors). Before: 3:12 alone. **No time of `verify` alone, so NFR-004 is not proved here.** The new test classes and `RuleToolsTest` took 2.7 s together.

| Module | Tests | Skipped | Lines % | Branches % |
|---|---|---|---|---|
| checks | 157 | 0 | 98.9 | 99.1 |
| core | 1604 | 1 (as before) | 99.8 | 96.7 |
| server | 875 | 0 | 98.6 | 96.6 |
| source-git | 129 | 0 | 96.3 | 96.0 |
| source-tests | 21 | 0 | 100.0 | 97.6 |
| store-sqlite | 329 | 0 | 98.1 | 99.0 |
| store-tests | 146 | 0 | 99.5 | 98.8 |

**Numbers.** Tools and text at connecting: 6,848 characters, 1,712 tokens. Words of Kiblet in the longest answers: row 1 has 1,009 characters and row 2 has 870, with the marks of the quoted lines (most: 1,200).
**Longest entry** (text, reason, source and replaced part of only line ends, 40,000 characters; 10 longest exceptions): rule 120,167, exceptions 15,076, answer 135,418 characters; over the port 189,533 bytes, status 200, about 21 ms. No limit of the transport or of memory is touched. A client that cuts long answers could lose its end, which has the exceptions and the words `NOT COMPLETE`. Nothing was built for it.
**Red first.** The code was written before the tests, so the tests were run against stubs (`:kiblet-server:test --tests '*agents.*'`): 108 of 230 red, such as "expected: <Send the work back: this rule counts. ...> but was: <stub>". `aLookCountsNothing` was green there and `ToolListTest` too; both are red with a plant.
**Plants, all red, all taken out** (folder compared): T020 one window for all kinds; exceptions of other work open row 1; a rejected request reads like an approved one; work bare in `get_rules`; place bare in the list; no header in row 2; more exceptions not told; unknown version is no error; no identifier has words of its own; outcome unknown said as not stored; the name of the key shown; report over the limit stored; exceptions in an entry of their own; a look counts; one word of a description; a mistake in a request says nothing; missing refutation not told.
**Changed assertions**, all named in the plan: `ToolListTest` (2,200; the list has three tools more, compared word for word); `McpAddressTest` (eight names, words for too long); `TurnsTest` (words for busy); `OtherProjectTest` (28 arguments, and the identifier of an exception of the other project). Old words for busy and too long: red. One word changed in a description: red. Tools that are not like for a made-up identifier: red.

**Interpretations.**
- `<version>` is the identifier, as in the brackets of `get_rules`, not the number.
- Marked as an error: row 5, and for `request_exception` rows 3 to 5, the 3, the 20 and the limit of the key. Not an error: rows 1 to 4 of a report, and "Already".
- A text that is no identifier goes to the core as the identifier of only zeros, so its answer cannot differ from a made-up one.
- A project that is gone (no row in the contract): the first sentences of the row, then the usual words for it. For `get_exceptions` these replace "Try again in a minute", which would be false.
- `more` together with `request` is ignored: one request is always whole.
- The words are exact also for one: "A person allowed 1 exceptions", "There are 1 more."
- "3 requests for this work and place wait already" means: for this rule. The contract does not say so; an agent could think that another rule has no room either. It then follows the rule, so nothing passes wrongly.

**One example of each answer** (made up; ` / ` is a line end; HEADER as in the contract; R1 to R4, V1, V2, U1 stand for identifiers).
- Row 1: Send the work back, unless what you found is one of the breaks below: for this work and place, a person allowed only these. If you are not sure that it is the very same break, send the work back. Any other break can have a request of its own. / HEADER / Exception R1: / > Writes euros. / Asked for this work and place, and not allowed. If one of these is your break, do not ask for it again in other words. / Request R2, waiting: / > Rounds up. / The report is stored.
- Row 2: Send the work back: this rule counts. / HEADER / Asked for this work and place, and not allowed. If one of these is your break, do not ask for it again in other words. / Request R3, rejected: / > Writes euros. / For other work, a person allowed exceptions from this rule at this place. They do not count for this work. Report only what this work adds or changes. Use a name below only if it is the very same work. get_exceptions with the identifier shows what was allowed. / Exception R1 is for the work: / > https://git.example/shop/pull/42 / The report is stored.
- Row 3: This version does not count any more. Check the work against version V2 of rule U1, which counts now: get it with get_rules.
- Row 4: This is a proposal, and it waits for a person. It does not count. Do not send the work back for it.
- Row 5: This project has no such version. Nothing was checked, so do not take this as a pass. Take the version from get_rules, in brackets behind the rule, and report again.
- Asked: The request R1 waits for a person. That can take days. Do not wait and do not send it again; you or a later session can ask with get_exceptions. Until a person says yes, follow the rule, or stop this work and tell your person. The person will see that nobody tried to refute the reason.
- Already: Nothing was stored. For this break there is request R1: approved. Do not send the work back for this very break.
- 3 wait: Nothing was stored. 3 requests for this work and place wait already, and there can be no more. Follow the rule and tell your person. / HEADER / Request R4, waiting: / > Three. / (two more)
- One request: Only an approved request allows anything, and only the break under Wrong:, in its work and at its place. If you are not sure that it is the very same break, send the work back. / HEADER / / Request R1, version V1: approved. / Work: / > https://git.example/shop/pull/42 / Place: / > src/export/Csv.java / Wrong: / > Writes euros. / Reason, which adds nothing to what is allowed: / > The bank's file needs it. / Side effects: / > None. / Nobody tried to refute the reason.
- `get_rules`, behind the rule: A person allowed 1 exceptions from this rule. Each covers only the one break that its request describes, not the whole work or place. For everything else the rule counts. Report every break that you find, also at a work and place below: the answer shows what each exception covers. / HEADER / Exception R1, work: / > https://git.example/shop/pull/42 / Place: / > src/export/Csv.java
- Refused text: Nothing was stored or checked. Until Kiblet answers, the rule counts. There is nothing to read in what is wrong. Write something, or leave it out if it is not needed.
- **After the report, by decision of the orchestrator** (replaces the two interpretations about "1 exceptions" and "3 requests for this work and place", and those words in the examples): with one, the words are singular ("1 exception from this rule. It covers", "There is 1 more.", "There is 1 more exception here. Until you have read it with get_exceptions, it allows nothing."), and the 3 are "for this rule, work and place". The text of the contract follows. Tests for one and two at each place; 4 red before the change; `:kiblet-server:check` green, 877 tests, lines 98.6 %, branches 96.7 %.
