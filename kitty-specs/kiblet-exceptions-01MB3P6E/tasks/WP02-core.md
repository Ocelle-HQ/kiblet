---
work_package_id: WP02
title: Core
dependencies:
- WP01
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-011
- FR-012
- FR-014
- NFR-002
- NFR-004
- NFR-005
- C-001
- C-002
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
subtasks:
- T008
- T009
- T010
- T011
- T012
- T013
- T014
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Asked.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RequestState.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Exceptions.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/DriftAnswer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/AskAnswer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/GivenExceptions.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsOfAProjectTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsForTheOwnerTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionHistoriesTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Asked.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RequestState.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Exceptions.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/DriftAnswer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/AskAnswer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/GivenExceptions.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsOfAProjectTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsForTheOwnerTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionHistoriesTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Applying.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Cause.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/TextRulesTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problem.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: Core

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The core answers a drift report by the first row that fits, stores one request for a break, and lets only the owner answer it. A yes for one case never shows as allowed in another.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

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

Decisions: PD-3 to PD-5, PD-10. Contract: [core.md](../contracts/core.md), *Digest*, *ProjectDesk*, *OwnerDesk*; the refusals in [addresses.md](../contracts/addresses.md). Spec: FR-001 to FR-012, the states, the edge cases.

## Subtasks

### T008: Four questions for `Sight`

As PD-4. No other class reads the state of a `VisibleVersion`. Examples: a rule replaced through a version that the public project may not know of (nothing took its place); an own proposal that a newer one ended (row 4, private and public); two rules that replaced versions of one rule (the nearest, then the lowest identifier); a circle of replacements ends.

### T009: `Exceptions`: the answer to a drift report

Rows 1 to 5 with the lists and numbers of the contract. `wrong` of the report never changes a list (SC-003). An example for every row, for each limit of a list and one more, and for a no and then a yes for the same break: only the exception is shown. A yes for case 1, then a report for case 2: `allowed` is empty (issue 9, criterion 7).

### T010: `Exceptions`: a request

The digest and the order of the contract, one step after the other, each with an example that would answer otherwise if two steps changed places. Limits are counted in the change that stores. For a request that waits, one with a yes and one with a no in case 1: the same texts for another work, another place and another version are each stored (`Waits`), never `Already`. 3 that wait in case 1 do not make case 2 `Full`. The digest uses `Cause.fingerprint`, which becomes public; nothing else in `Cause` changes, and `CoreArchitectureTest` stays as it is.

### T011: `ProjectDesk`

`reportDrift`, `askException`, `exceptions`, `exception`, and `rulesFor` with the exceptions of the rules it gives. One call of the store for each. Identifiers of others, from before public and made-up ones: the same answer. The class comment says that the limits of a key count on. A report is `NEW` when only the version, only the work or only the place differs. It is `ALREADY` from another key of the project, with other outer white space, with `\r\n` for `\n`, and with white space of work and place that does not count (FR-002). After a new approved version, neither a report on it nor `rulesFor` shows the old exception (issue 9, criterion 8). The *Text rules* of the contract, in `TextRulesTest`: each length at the limit and one over; each character that ends a line, in work and in place; a blank text in each field, also a blank refutation (FR-012; issue 9, criterion 5).

### T012: `OwnerDesk`

Lists, one request with rule version and 5 others, yes, no, withdrawal, drift. The order of refusals as the contract. The door is asked again inside. A yes after a new version, a withdrawn or a replaced rule is refused; a version that only waits changes nothing. `AllowedTest` lists the new methods. A yes to a request from before its project became public is refused as ended, also when the project is private again.

### T013: Reasons with words, status and data

Five new `Reason` and five new `Field`, and with them `Words`, `Problem` and the three tests that list them all. The words for `TooManyWaiting` and `UnknownExceptionRequest` are those of [tools.md](../contracts/tools.md), letter by letter; no agent meets the other three. The five also join `NOT_BY_RULES` in `RandomHistories`, whose comment then says: about records of sources and about exceptions. The examples of T010 to T012 reach each of them. `Problem.unknownExceptionRequest()` stands beside `unknownReport()`, with its line in `ProblemsTest`; WP05 uses it.

### T014: Random histories

`ExceptionHistoriesTest` on `MemoryStore`, with the model of PD-10. It must reach every row, every outcome of a request and every state; a counter proves it. Fixed seeds, at most 5 seconds. Plants, each red: the place is not compared; an old yes counts for a new version; a request from before public counts. The model also says what each request must be answered. One more plant: an earlier request is found without its case. The made-up cases come in pairs (SC-003): one visible letter of work or of place changed, or another version, or a second project: the yes does not carry over; only white space that does not count: it does. One more plant: the work is not compared.

## Definition of Done

- [ ] No path in the core lets a check for case 2 show what was allowed for case 1 as allowed here.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Find a wrong pass, then a leak through a text, an order, a number or a refusal, then a way from an agent to a yes. Plant at least three mistakes and see the tests catch them.

## Activity Log

### java-jenny, WP02

**Files.** All owned files are done. One new file beside them: `ExceptionFixture.java` (test helper of the core), owned by no other package.

**Gates.** `verify` green with every task run again: 3:20 (main 3:42, after WP01 3:03). 0 failures.

| Module | Tests | Skipped | Lines % | Branches % |
|---|---|---|---|---|
| checks | 157 | 0 | 98.9 | 99.1 |
| core | 1604 | 1 (as in WP01) | 99.8 | 96.7 |
| server | 827 | 0 | 98.4 | 96.6 |
| source-git | 129 | 0 | 96.3 | 96.0 |
| source-tests | 21 | 0 | 100.0 | 97.6 |
| store-sqlite | 329 | 0 | 98.1 | 99.0 |
| store-tests | 146 | 0 | 99.5 | 98.9 |

**Red first.** With stubs, `:kiblet-core:test` for the new and changed classes: 88 of 340 red, as `expected: <ENDED> but was: <WAITING>`. The tests that were green there were seen red with a plant, except `onlyAPersonCanBeTheOwnerWhoAnswers`: older code already refuses that. `ExceptionHistoriesTest` came after the code and was seen red only with plants.

**Histories.** 40 seeds, 60 steps, about 2 s alone, 3.3 s in the last `verify`. The first form took 4 s alone but 19 s in `verify`, so it was cut. Counters prove every row, outcome and state. Rare ones: `Full` once, a request repeated after its withdrawal 5 times.

**Plants, all red, all taken out** (files compared by checksum).
- T014, each red in the histories and in examples: place, work or version not compared; an old yes for a new version; from before public counts (project, owner); an earlier request found without its case.
- T010: same words before same break; a no blocks a new reason; three counted without the case; 4 for a case; 21 for a project; limit asked first; digest without lengths.
- Rows: another project's requests; a no shown beside its yes; `elsewhere` beside `allowed` or of another version; `wrong` of the report used; a stranger's proposal as own.
- Owner: yes or withdrawal of an ended one; ended before answered; no door inside; a yes that changes a rule.
- Red only in examples, not in the histories: replacements through hidden versions, highest identifier, circle, the owner's other requests, line ends in work, U+001C to U+001E.
- One plant was green at first: the owner was shown the newest version, not the one asked about. A test was added and is red with it.

**Changed assertions.** The exact lists in `AllowedTest`, `ValuesTest`, `WordsTest` and `ProblemsTest` got the new entries and stay exact. `stored()` in `AllowedTest` also has the requests. `TextRulesTest` got three characters. They protect that nobody adds a method, reason or field unseen: one more reason, two fields changed places, no door, a wrong word or status are each red. No assertion was removed or made weaker.

**Interpretations.**
- Texts are checked in the order of `Reason.Field`: for a request REASON, WORK, PLACE, WRONG, SIDE_EFFECTS, REFUTATION.
- `Applying.exceptions` has only versions with an exception. `OwnerDesk.drift` for an unknown project is an empty list.
- WP04: `Asked` has the persons, times and answer of a request; an agent must not be shown them.
- WP05: `Asked` has no rule. Take it from `rules()`, read after `exceptions()`. `Asked.ForOwner` has it.

**Open.**
- `Kiblet.java` (not owned) says when identifiers are taken; a stored request now takes one too.
- By the contract (row 4 as `get_proposals`): a public project whose older own proposal got a hidden yes, and that has a newer version, is told WAITING where it would be told ENDED without the yes. `propose_rule` did so before this package. Not changed.

**Public signatures** (package `dev.ocelle.kiblet.core`).
- `ProjectDesk`: `DriftAnswer reportDrift(VersionId, Case, String wrong, Predicate<Identity> mayStore)`; `AskAnswer askException(VersionId, Case, String wrong, RequestTexts, Consumer<Identity> limit)`; `List<Asked> exceptions()`; `Asked.WithTexts exception(ExceptionId)`; `rulesFor(Work)` gives `Applying` with `Map<VersionId, GivenExceptions> exceptions()`
- `OwnerDesk`: `List<Asked> exceptions()`; `Asked.ForOwner exception(ExceptionId)`; `void yes(ExceptionId)`, `no(ExceptionId)`, `withdraw(ExceptionId)`; `List<StoredDrift> drift(Optional<ProjectId>, Optional<Long> before, int most)`
- `Asked(ExceptionRequest request, RequestState state)`; `Asked.WithTexts(Asked asked, RequestTexts texts)`; `Asked.ForOwner(Asked asked, RequestTexts texts, RuleId rule, Version version, List<Asked> others, int more)`
- `RequestState`: WAITING, APPROVED, REJECTED, WITHDRAWN, ENDED. `GivenExceptions(List<ExceptionRequest> newest10, int others)`
- `DriftAnswer`: `InForce(allowed, moreAllowed, asked, moreAsked, elsewhere, moreElsewhere, Stored stored)`, `CountedBefore(Optional<Current> current)`, `OwnProposal(ProposalState state, Optional<Current> current)`, `Unknown()`; `Current(RuleId rule, VersionId version, int number)`; `Stored`: NEW, ALREADY, NOT_LIMIT
- `AskAnswer`: `Waits(ExceptionId id)`, `Already(Asked asked)`, `Full(List<Asked> waiting)`, `NotGiven(DriftAnswer answer)`
- `Reason`: `UnknownExceptionRequest(request)`, `ExceptionAnswered(answer, withdrawn)`, `ExceptionEnded(request)`, `ExceptionNotApproved(request)`, `TooManyWaiting(limit)`. `Problem.unknownExceptionRequest()` in the server. `Cause.fingerprint(String)`
