---
work_package_id: WP03
title: Values in their place
dependencies: []
requirement_refs:
- FR-015
- NFR-004
- NFR-005
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
subtasks:
- T015
- T016
- T017
- T018
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Values.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ValuesTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Values.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ValuesTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RecordTools.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RuleToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- docs/agents.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: Values in their place

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

In no answer of a tool can a value of a rule look like the start of a rule or like a line of Kiblet (issue 21). Stored rules get this too.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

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

Decision: PD-8. Contract: [tools.md](../contracts/tools.md), *Values stay in their place*. Research R-7. Spec: FR-015, story 5.

## Subtasks

### T015: `Values`

One small class: a value with every further line behind two spaces. A line ends at `\r\n`, LF, CR, VT, FF, NEL, U+2028 and U+2029. All characters stay. Tests: each line end alone, twice, at the start and at the end; `\r\n` is one.

### T016: Use it wherever a rule is shown

`RuleTools.shown` for text, reason, source, path and part, with `Rule: ` before the text; the same for the places in `ProposalTools` and `RecordTools` that show a value of a rule outside quoted lines. List in the log every value that a tool writes and why it is safe. `McpAddressTest` (twice, one of them in `assertHasRule`) and `ApprovingAppTest` (once) compare a rule as shown: put `Rule: ` there and change nothing else in them.

### T017: Texts that try it

A rule whose text, reason and source hold a line like the first line of a rule, one like a line of Kiblet, and one with `> `: in `get_rules` and in the answer of `propose_rule`, each such line stands behind two spaces. One more test shows that a kind of work with a line end cannot exist. Comments name issue 21.

### T018: The guide

`docs/agents.md` says in two sentences how a rule looks in an answer.

## Definition of Done

- [ ] Every line of an answer that begins without two spaces is from Kiblet, or a quoted line that Kiblet named.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Write a rule that would fool you, with every line end there is. Look for a value that is still written bare.

## Activity Log

### Implementation (T015-T018)

Files: new `Values`, `ValuesTest` (kiblet-server, server.agents); changed `RuleTools`, `RuleToolsTest`, `ProposalToolsTest`,
`RecordToolsTest`, `docs/agents.md`; outside the owned files, only `Rule: ` added: `McpAddressTest` (2), `ApprovingAppTest` (1).
`ProposalTools` and `RecordTools` are unchanged: they show no value of a rule outside quoted lines except through `RuleTools.shown`.

Values that a tool writes, and why each is safe:
- get_rules / propose_rule (repeat of an approved rule), `RuleTools.shown`: text, reason, source, paths, replaced part go
  through `Values`; text behind `Rule: `. Priority is an enum; ids and version numbers are not text.
- Kinds (head and `For kinds:`): `WorkKind` accepts only a-z, 0-9 and hyphens, so no line end (tested).
- get_rules "what you sent", BadPath refusal: quoted lines (`Words.quoted`).
- get_proposals: beginning of text and source in quoted lines; state words, ids, priority are Kiblet's.
- waiting_records: every value of a record through `Quoted`; record and decision numbers are numbers.
- Refusals: kinds of the project (`WorkKind`), ids, limits, codes. Mistake in arguments: LF replaced, the rest as codes.

Red first (`./gradlew --offline :kiblet-server:test --tests '*.ValuesTest' --tests '*.RuleToolsTest' --tests '*.ProposalToolsTest'`,
with `Values` returning the value unchanged): 39 tests, 5 failed (2 in ValuesTest, noLineOfAValue..., everyValueOfARule...,
theRuleThatARepeatShows...), e.g. "expected: <one / <2 spaces>two> but was: <one / two>". aValueWithoutALineEnd and
aKindOfWorkWithALineEndCannotExist were green from the start: they hold existing behaviour.

Changed assertions (all compare a rule as shown; each protected that the named value of the rule is, or is not, in the answer):
- RuleToolsTest: two whole-answer texts, `contains` of New/For docs/For src/For java/Rule 0., the line filters of
  onlyWhatCountsNowIsThere (a rule that must not count is listed) and manyRulesComeInPartsAndEachOnce (lost or doubled rule).
- ProposalToolsTest: the repeat text, the whole rule after a repeat, and noneMatch now also refuses a `Rule: ` line in the list
  (without this a whole rule in the list would have passed).
- RecordToolsTest (1), McpAddressTest (assertHasRule, "Round down."), ApprovingAppTest (MARKUP).
Proof: without `Rule: ` in `RuleTools`, 20 of 834 server tests fail, every changed positive assertion among them. With the first
rule given twice and an approved rule added to get_proposals, the two filters and noneMatch fail. Plants removed.

Gates: `./gradlew --offline verify` green, 3:50 (baseline 3:42; another agent ran at the same time). Tests: source-git 129,
core 1470 (1 skipped), server 834, source-tests 21, memory-store 51, checks 157, store-tests 106, store-sqlite 297; 0 failed.
Line / branch coverage: source-git 96.3/96.0, core 99.7/96.6, server 98.4/96.7, source-tests 100/97.6, checks 98.9/99.1,
store-tests 99.5/98.9, store-sqlite 98.0/98.9.

Interpretations: line ends are exactly those of the contract (Java `\R`). U+001C to U+001E, which `QuotedTest` also counts as line
ends, are not indented; the core has refused them in every text since the first stored version. Paths are indented as one joined list.
Coverage: examples/memory-store has tests but writes no coverage report (its build is as before).
