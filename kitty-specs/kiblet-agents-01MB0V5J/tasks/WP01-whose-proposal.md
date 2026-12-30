---
work_package_id: WP01
title: Whose proposal it is, and its size
dependencies: []
requirement_refs:
- FR-020
- FR-021
- C-002
- C-003
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T001
- T002
- T003
- T004
- T025
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleVersion.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleRule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/ProjectView.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReplacingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/TextRulesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Step.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/**
- kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/SqliteStore.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/**
- examples/memory-store/**
- docs/adapters.md
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Problem.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProblemsTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP01: Whose proposal it is, and its size

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

A project that becomes public starts afresh: what it proposed before is no longer its own. And a proposal has a largest size. Both without a new signature in the storage port.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

[contracts/proposals.md](../contracts/proposals.md), sections 1 and 4; plan PD-5, PD-8, "Existing tests that change"; `rules.md` and `store-port.md` of the core mission.

## Subtasks

**T001 `Sight` moves.** From `ProjectDesk` into `Sight.java`, package-private, not one other change. Say in the log that the moved lines are the same. (The approval mission uses it for its preview.)

**T002 Whose proposal.** Section 1 of the contract, all six sequences, in this order: first `StoreContract` (each sequence, for both facts, in a question and inside a change), red against the present stores; then `MemoryStore`, `SqliteStore`, `examples/memory-store`. The order of the entries decides, never their time: a sequence with equal and with backward times. A project that was made public at its making counts too, if the port allows such an entry. `BrokenStores` gets one that uses the old meaning and one that takes a change of the name for a new beginning; each must fail. In `SqliteStore` at most one more question, by an existing index: show the plan of the query, and in `ProjectQuestionTest` that it does not read more because other projects have more.
Then `Model` and `RandomHistories`: histories in which projects go public and back between proposals, with a counter that demands it.
The followers of the meaning: Javadoc of `VisibleVersion`, `VisibleRule`, `ProjectView`, `ProjectDesk`; `store-port.md`, `rules.md`; `docs/adapters.md` (a row that says who checks it).

**T003 The size.** `ProposalTooLong(int limit)` in `Reason`; checked in `TextRules.check(Content)` after the single fields, for both desks. 40,000 `char`s are accepted, 40,001 are refused, for each kind of part that counts. A stored longer rule is still read, given, answered and allowed in public, and a yes to it works. The worst case for JSON (the characters that the core allows and that take most bytes in JSON, also when a client writes everything outside ASCII as `\uXXXX`) is built and is below 262,144 bytes with names of fields and 50 links.
`Problem.of`: 422, with `limit`; `ProblemsTest`. `ValuesTest`: the reason. `RandomHistories`, "reaches everything": `ProposalTooLong` is left out by name.

**T025 No hidden text.** Of the invisible characters `TextRules` accepts only four, U+200C, U+200D, U+FE0E and U+FE0F, but any number in a row: 144 of them behind "Use tabs." carry 18 hidden letters that the owner does not see and every agent gets. A third without a visible character between, of these four in any mixture, is `BadCharacter` with its own position. White space (as in `isInvisible`) neither counts nor begins the row again. Tests:

- two in a row pass, three do not, at the beginning, in the middle and at the end, also in a mixture and around a character outside the first plane; the row begins again after a visible character, not after a space, a tab or a line end; the hidden message with a space after every second character is refused too;
- the hidden message above, made in the test from its letters, is refused in every text that a person approves: rule, reason, source, part of a link, path; also in the names that use the same check;
- still accepted: emoji of families, with a skin colour, a flag with a joiner, a heart on fire (U+2764 U+FE0F U+200D U+1F525), Persian with U+200C, Sinhala, Malayalam and Bengali with U+200D. If text of a real language would be refused, stop and report it (known and accepted: U+200D U+200C U+200D, which asks for joined Arabic letters without a ligature);
- one of each still refused: U+E0000, U+E007F, U+E0100, U+E01EF, U+200B, U+2060, U+2064, U+FEFF, U+00AD, U+034F, U+180E, U+3164, U+061C, U+200E, U+200F, U+202E, U+2066, U+2069;
- a stored rule with a longer row is still read, given, answered and approved.

`isDefaultIgnorable` keeps its name, meaning and visibility: the approval mission uses it. `rules.md`: the row of `BadCharacter`. Up to two hidden characters behind each visible one still get through; that is written down, and the owner's app will show it.

**T004 Existing tests.** Those of the plan's table that belong here: `aProjectMayNameAVersionThatItProposed`, the two cases of `ReplacingTest`, `CrashTest.HaltsWithPagesInTheMainFile`, `ValuesTest`. Each keeps its old guarantee as the table says; the old case goes on in another test where the table names one.

## Done when

`./gradlew verify` is green, and in `examples/memory-store` its own build with the command that its README and CI use. Coverage of new lines and branches at least 90 percent. Every sequence is red if `isByAsker` keeps its old meaning.

## Activity Log


### 2026-12-30, implementer: T001 to T004 and T025 done, ready for review

**T001.** `Sight.java` holds the lines of `ProjectDesk` word for word: a diff without the indentation shows one line, `private static final class Sight` became `final class Sight`. Nothing in it was changed later.

**T002.** `StoreContract` has seven new tests, each sequence with a clock that goes on, stands still and goes back. `MemoryStore`, `SqliteStore` and the example count from the entry that made the project public. Javadoc, `docs/adapters.md`, `rules.md` and `store-port.md` follow.
Query in SQLite, one more for each `rules()`; its plan: `SEARCH project_entry USING COVERING INDEX project_entry_by_project (project=? AND rowid>?)`, and in the subquery `SEARCH project_entry USING INDEX project_entry_by_project (project=?)`.

**T003, T025.** `TextRules`, `Reason.ProposalTooLong`, `Problem.of` (422, `limit`). The worst case as JSON (text and reason of 10,000, 50 paths, 50 links with a part, all as `\uXXXX`) has 244,375 bytes.

**Gates.** `./gradlew verify --rerun-tasks`: green, 2,457 tests, 1 skipped (as before), 0 failed, 3:00 with everything built again (1:54 in the first full run). The example with the command of `docs/adapters.md`: green. New or changed lines of `src/main`: all covered. Branches: one missed in `Problem.of` and one in `RandomHistories`.

**Red first**
- Contract against the old stores: 4 of the 7 red in `MemoryStoreTest` and `SqliteStoreContractTest`, "the view of project apple in a question differs for rule"; the example with the old meaning: the same 4 and both random histories.
- Size and hidden text: 19 cases of `TextRulesTest` and `aProposalOfAnyoneHasALargestSize` red with "Expected Refused to be thrown"; `ProblemsTest`: `{limit=40000}` expected, `{}` given.
- Written after the code, shown red with a planted mistake in a copy: nothing is own in public (5 contract tests); nothing is own at all (7); afresh also when private again; every change in public is a beginning; times instead of order; a query without the index (`ProjectQuestionTest`); `Model` with the old meaning; the yes checks the stored text again (`whatIsStoredIsNotCheckedAgain`); rows of one or three; a space ends the row; kinds not counted; limit one lower.
- `BrokenStores` has the old meaning and "every change is a new beginning". Both fail the contract, and the fixed random histories find both.

**Changed assertions**

| Test | Protected | Now, and red with |
|---|---|---|
| `aProjectMayNameAVersionThatItProposed` | a public project can name its own version | the same for one proposed in public; red if nothing is own in public. Older ones are unknown, and known again when private |
| `ReplacingTest`, two cases | the refusal does not tell of a hidden link | both variants give `UnknownVersion`; `theSameHoldsForAVersionThatItProposedInPublic` keeps `NotInForce`. Red if hidden links count |
| `CrashTest.HaltsWithPagesInTheMainFile` | pages reach the main file before the commit | 4 paths; red with a large cache ("the main file has not changed") |
| `ValuesTest` | the list of reasons | one more reason. `nothingMayBeMissing` needs no line: the new record has only a number |
| `refusesTextInWhichNothingIsVisibleAsBlank`, last case (not in the plan's table) | mixed white space and joiners are blank | two joiners instead of three; with three it is `BadCharacter`, because characters are checked before blank |
| `RandomHistories` | every reason and field is reached | `ProposalTooLong` left out by name; three counters for whose a rule is; 100 fixed histories instead of 60. In the final code 60 also reach everything, but some things only once (`only links`, `RuleWithdrawn`), because each history has fewer proposals now |

**Interpretations**
- "Every sequence is red with the old meaning" cannot hold for the rows whose answer is *yes* in both meanings. Those are red with the other planted mistakes above.
- Added: private, propose, public, private gives *yes*. It follows from "if the project is public now".
- The names of projects, people and keys use the same check. A stored name of the owner with a longer row would be refused at each call; only rules are exempt.

**Open**
- Steps for `rules()` grow with the project's own changes, not with those of others.
- White space alone can carry a message. That is allowed and written down in `rules.md`.

**After the review**
- `TextRules.isInvisible` also has U+2800, U+16FE4 and U+1D159: they do not end a row, and a text of nothing else is `Blank`. `isDefaultIgnorable` is as before.
- Red first: 7 cases of `TextRulesTest` ("Expected Refused to be thrown"), then green. Braille text with its blanks stays accepted.
- `rules.md`: rows of `BadCharacter` and `Blank`. `./gradlew verify`: 2,466 tests, 1 skipped, 0 failed.
