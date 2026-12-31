---
work_package_id: WP01
title: What an agent gets; following changes
dependencies: []
requirement_refs:
- FR-009
- FR-015
- C-002
- C-004
- C-005
- NFR-003
- NFR-004
- C-001
- C-003
- C-007
- C-008
planning_base_branch: feat/kiblet-charter
merge_target_branch: feat/kiblet-charter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-charter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-charter unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-charter-01MB4SAF
base_commit: c11c4dd8a843a17ecafd5a214c96b4ac09361108
created_at: '2026-12-31T02:25:05.998901+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
history:
- at: '2026-12-31T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/AgentGets.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AgentGetsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/AgentRulesAddress.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgentRulesAddressTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/follow/HeardStore.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/follow/Follower.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/HeardStoreTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/FollowerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/FollowArchitectureTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/AgentGets.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AgentGetsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/AgentRulesAddress.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgentRulesAddressTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/follow/HeardStore.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/follow/Follower.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/HeardStoreTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/FollowerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/follow/FollowArchitectureTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- openapi/owner.yaml
role: implementer
tags: []
tracker_refs: []
---

# WP01: What an agent gets; following changes

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The owner reads what an agent of a project gets, and how many rules are left out and why. Two small classes hear of each stored change and do work again until it succeeds; they know nothing about charters.

## Branch Strategy

Planning and merge branch: `feat/kiblet-charter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- A test that proves a criterion says so in a comment, such as `issue 24, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- While you work, run only the tests you need. Before you begin and at the end run `./gradlew verify --rerun-tasks` and note both times (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-2, PD-6, PD-12. Contracts: [owner.md](../contracts/owner.md) (the first address), [following.md](../contracts/following.md). [data-model.md](../data-model.md): `AgentGets`, work of the follower. Neighbours: `ProjectDesk.rulesFor`, `RuleAddresses`, `VersionBody`, `Page`, `SourceRunner`.

## Subtasks

### T001: The question in the core

`OwnerDesk.whatAgentsGet(ProjectId, List<String>)` gives `AgentGets`, from one question to the store as that project. `Sight` counts the rules in force that it does not give; nothing else decides that. No exceptions are read. Random histories: the same rules in the same order as `ProjectDesk.rulesFor`, and given + both numbers = the rules of `OwnerDesk.rulesInForce()` for this project or for all (SC-009). `leftOutForKinds` is also checked alone: it is what `rulesFor` gives without kinds and not with these. With the sum this fixes both numbers. Cases of their own: a hidden version over a permitted one, a rule replaced by a hidden one, kinds that cannot be used, more than 50 kinds. `AllowedTest` and `OneCallTest` get the question.

### T002: Its address

`GET /owner/projects/{project}/agent-rules` as the contract says, with `source` in a field of its own, pages, and both numbers on every page. A test compares every field with the answer of `get_rules` for a private and a public project (issue 24, criterion 8). An agent gets the usual refusal. Each `kind` counts as it was sent: `kind=a,b` is one kind that cannot be used, as in `get_rules`, though Spring splits a single value at commas. A test sends `kind=a,b`. A mark of another project or of other kinds is 400.

### T003: `openapi/owner.yaml`

Additions only. Reuse the form of the content of a version. `EveryAddressTest` and `OpenApiMatchesServerTest` pass unchanged.

### T004: `HeardStore`

A store before another, with a listener. Test: each kind of writer; no call for a question, a refusal or a failed change; a call if the outcome is unknown; the listener is called after the change ended, so it may ask the store; what it throws reaches nobody; results and exceptions pass unchanged.

### T005: `Follower`

One daemon thread. Tests with short times, not with sleeps where a latch will do: turns; what comes during the work leads to one more; `changed` and `ask` cut a wait short and do not reset the row of waits; the row up to the longest, and back after a success; whatever is thrown, also an `OutOfMemoryError`, is a failure: the thread lives on and nothing reaches the handler of uncaught errors, which would end the server; the thread is named `follower`; before `start()`; `close()` does not wait and interrupts; `ended()`. The real times are constants that one test names. `FollowArchitectureTest`: no word about charters or HTTP.

## Definition of Done

- [ ] The test of T001 fails if `leftOutAsPublic` counts by `State.IN_FORCE` alone, and if a count is off by a hidden rule.
- [ ] `Follower` loses no `changed` that comes at the last moment of its work: a test holds the work open at its end.
- [ ] The contracts are kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.
- [ ] `./gradlew verify --rerun-tasks` ran before and after the package, on the same computer; the log has both times and says if something else was building. PD-12 gives this package 4 s; past that the log names the slowest new tests, and that is no hand-back. Only the 30 seconds in all are a limit for H-1.

## Reviewer guidance

Two commits, two parts. Part one: look for a second filter beside `Sight`. Part two: look for lost wake-ups, busy loops, and anything of a framework.

## Activity Log

### 2026-12-31, implementer: both parts are done

**Part one, T001 to T003**

- Core: `AgentGets` (new), `OwnerDesk.whatAgentsGet`, `Sight.notGiven`; `AgentGetsTest` (new), one entry more in `AllowedTest` and in `OneCallTest`.
- Server: `owner/AgentRulesAddress` and `AgentRulesAddressTest` (new); `openapi/owner.yaml`.
- By the shared-file table, `private` taken away and nothing else: `VersionBody.source`, `VersionBody.characters`, `ProjectAddresses.inAddress`. The new address needs the same source text, the same measure of a page and the same 404 for an identifier of a wrong form.

**Part two, T004 and T005**

- `follow/HeardStore`, `follow/Follower`; `HeardStoreTest`, `FollowerTest`, `FollowArchitectureTest` (all new).

**Red first**

- `./gradlew :kiblet-core:test --tests '*AgentGetsTest' --tests '*AllowedTest' --tests '*OneCallTest'` with a method that gave no rules and two zeros: 7 of 62 failed, such as `expected: <0 and 1> but was: <0 and 0>`, and `everyMethodOfTheDeskIsAChangeOrAQuestion` for the missing entry. `whatIsNotInForceHereIsNotLeftOut`, `exceptionsAreNotRead` and the new line of `OneCallTest` were green on that method; plants made them red (below).
- `./gradlew :kiblet-server:test --tests '*AgentRulesAddressTest' --tests '*OpenApiMatchesServerTest'` with the class written but not registered as an address: 404 `not-found` in the tests of the address.
- `./gradlew :kiblet-server:test --tests '*follow.*'` with a `HeardStore` that only passed calls on and a `Follower` that did nothing: the tests of the follower failed, such as `expected: <[a, z]> but was: <[null, null]>`. `HeardStoreTest` was seen red on its own, with a listener that is never called: the three tests that expect a call failed.

**Plants**, each put in, seen red, taken out

| Plant | Red |
|---|---|
| `notGiven` counts by `State.IN_FORCE` alone | `aHiddenVersionOverAPermittedOneIsLeftOut` `0 and 0`, was `0 and 1`; the histories, seed 1, step 1: `in all` |
| one hidden rule not counted | the histories, seed 1, step 11: `in all ==> expected: <2> but was: <1>`; three cases |
| rules that are not in force counted; hidden ones counted for kinds | `whatIsNotInForceHereIsNotLeftOut`; the histories: `left out for []` |
| exceptions given | `exceptionsAreNotRead` |
| kinds as `List<String>`, which Spring divides | `aKindWithACommaIsOneThatCannotBeUsed`: `false 1`, was `true 0` |
| the mark without kinds, without project | `aMarkOfAnotherProjectOrOtherKindsIsRefused`: 400, was 200 |
| source, links, paths, kinds left out; rule and version, text and reason swapped; `allProjects` turned | `everyFieldIsThatOfGetRules`, each |
| a number only on the first page; `kindsUsed` false if none was sent | `theNumbersAreTheSameOnEachPage`; `kindsThatCannotBeUsedAreSaidAndLeaveNothingOut` |
| each writer not told or told wrongly; every failure told; an unknown outcome not told; told before or inside the change; a question told; the error of the listener let through | the test of `HeardStoreTest` for it, each |
| what came during the work dropped at its end | `whatComesDuringTheWorkLeadsToOneMore`: `[z, a]`, was `[z, null]`; `noChangeIsLost` at change 3 |
| the notice given before the mark and outside the lock | only `noChangeIsLost`, at change 31 |
| always the first due key; only `RuntimeException` caught; `changed`, `ask` reset the waits; a success does not; no longest wait; no growth; no wait after a success, or that of a failure; `changed`, `ask` do not wake | the test of `FollowerTest` for it, each |
| an interrupt left for the next work; `close` does not interrupt; a start after `close`; `ended` says closed; another name; a field of `java.net.http` | the same |
| `close` waits 20 s; the thread is no daemon | both stayed green at first. Now `close` has a second, and the follower is started from a thread that is no daemon, as in the server; both red |

**Regression evidence.** Existing tests only got entries; no assertion changed. `AllowedTest`: red without the entry; with a question for the proof in `whatAgentsGet`, `readingNeedsNoLastQuestion` is red. `OneCallTest.everyQuestionIsOneAsk`: `2 asks, 0 changes` if it asks twice.

**`./gradlew verify --rerun-tasks`**: before 3:09 (measured by the orchestrator, nothing else building); after 3:10, green, with WP02 building on the same computer (load 9 on 4 processors), so the two times cannot be compared closely. 3,391 tests, 0 failures, 1 skipped (`RealRecordsTest`, which needs `-Precords`). Lines and branches: core 99.8 and 96.7, server 98.7 and 96.5; every other module at least 96. Every new line and branch is covered.

The 35 new tests take 7.3 s of test time in that run, more than the 4 s of PD-12. The slowest: the histories of `AgentGetsTest` 3.5 s, `FollowArchitectureTest` 1.7 s, `noChangeIsLost` 0.3 s. `FollowerTest` ran three more times alone, green.

**Choices**

- The histories are 20 with 40 steps and fixed seeds, as in `ExceptionHistoriesTest`.
- The answer of `get_rules` is asked over MCP; the test writes the text of the tool again from the fields of the address and compares it.
- The same kinds in another order are the same list, so their mark is accepted.
- `openapi/owner.yaml`: additions, and one sentence got two words: "Send each name once, except `kind`." Without them the file would contradict the new address.
- `Follower.start()` is meant to be called once; a second call would make a second thread. The contract does not name that case.
- `Follower.Times` has three times, so that a test can tell the wait after a success from those after failures.

### 2026-12-31, implementer: after the first review

All four findings are fixed, in `follow/HeardStore`, `follow/Follower`, `HeardStoreTest` and `FollowerTest`. Part one is unchanged.

| Finding | Fix | Red first |
|---|---|---|
| B-1 | `heard` notes when the function of the change has returned. The listener is also called for anything that is thrown after that, but not for a `StoreFailed` whose outcome is known | `aStoredChangeIsHeardWhateverIsThrownAfterIt`: `[OWNER, PROJECT, SOURCE]`, was `[]` |
| N-1 | `changed` goes over the index | no test: only too little memory at that moment shows it |
| N-2 | `start` does nothing the second time; this replaces the choice in the entry above | `aSecondStartMakesNoSecondThread`: the other key began while the first was held |
| N-3 | an interrupt during a wait only makes the loop look again | `anInterruptDuringAWaitDoesNotEndTheThread`: `ended()` was true |

- `whatTheChangeItselfThrowsAndAKnownFailureAreNotHeard` was green before the fix. Two plants made it red: a known failure told if the function had returned, and every error told.
- The first form of the test for N-3 was green on the old code, because the change could come before the end of the wait. It now waits until the interrupt was taken, and with the old behaviour put back it was red four times out of four.
- If memory runs out after the function returned and before the store commits, the listener is called for a change that was not stored. Kiblet cannot tell the two apart there; the call costs one more publication at most.

`./gradlew verify --rerun-tasks`: green, 2:49, with WP03 building on the same computer. 3,395 tests (4 more), 0 failures, 1 skipped as before. Lines and branches: core 99.8 and 96.7, server 98.7 and 96.5; nothing in `follow` is missed.
