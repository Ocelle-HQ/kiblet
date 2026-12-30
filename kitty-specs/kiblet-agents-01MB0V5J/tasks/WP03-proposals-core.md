---
work_package_id: WP03
title: The same proposal once, its state, and the reasons after a yes
dependencies:
- WP02
requirement_refs:
- FR-007
- FR-009
- FR-010
- FR-011
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T008
- T009
- T010
- T011
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Limit.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnProposal.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalState.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnProposalsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Limit.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnProposal.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalState.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Records.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WaitingReport.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/GivenRuleTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RecordsTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/VisibleReport.java
- docs/sources.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: The same proposal once, its state, and the reasons after a yes

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

A project that proposes the same again gets the first one back. It sees how its proposals stand, and why a decision that a person let count was unclear.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

[contracts/proposals.md](../contracts/proposals.md), sections 2 and 3; the spec's FR-009, FR-010, FR-011, FR-007 and "The same proposal once"; plan PD-5 to PD-7 and "The reasons of a decision that a person let count"; tables 1 to 4 of `rules.md`.

## Subtasks

**T008 State and list.** `ProposalState` in one method, rows of section 2 in their order. `ProjectDesk.proposals()`: the newest proposal of the project for each rule, order as written, for a public project without its source and without links that it may not see. For a public project a hidden yes, a hidden withdrawal and "waiting" are not to be told apart, by nothing in the value.

**T009 The same proposal and the limit.** `proposeRule(Content, Limit)` and `proposeVersion(RuleId, Content, Limit)` with `OwnProposal`; the two old methods stay and use the same code. The order of section 3; every row of the table of sequences. The limit is asked just before storing: never for a repeat or a refusal; what it throws comes out unchanged and nothing is stored and no identifier is taken. 20 at once from 20 threads: one entry. What the comparison leaves out (CRLF, `strip()`) and what not (a space inside, order of kinds: a set).
Existing tests of `Unchanged` for a project: the three cases that must not confirm a guess (a waiting version of a person, a hidden version, a hidden link) keep their answer. The row `aLinkThatIsHiddenByNow…` as in the plan's table. For the owner nothing changes.

**T010 The model.** `Model` and `RandomHistories`: repeats, `proposals()`, the state, written from the contract without looking at the desk. Counters demand a repeat in each of the four states and one in a public project with a hidden yes. `rules.md`: tables 1 and 3 and the text for these. `OneCallTest`, `GivenRuleTest` (the new record).

**T011 The reasons after a yes.** As the plan's section says. `WaitingReport.Decision` gets `unclear`, a list of a small record `Why(kind, record, sentence)`; `record` is the number of the record that the sentence comes from, also when it is the record itself. `MANY` gives its kind only, without number and fingerprint. Tests of the plan's "Proof, core". In `docs/sources.md`: "After a yes, the project gets the reasons with their sentences: also a sentence of another record of the same source, and one that is no longer in the files, because Kiblet keeps a reason until it ends. Public projects get them too if the source is open to public projects." `VisibleReport` and `store-port.md` of the source mission still say that reasons never reach a project: correct both (the contract in the main checkout): never a question; reasons only of a decision that counts, in `WaitingReport`. Do not change `OwnerDesk`, the store or the port.

**From the review of WP02.** `Applying` refuses a file that ends in a colon and digits. The contract now says: a colon before a digit anywhere, or `#L` before a digit, so that `A.java:42-50` and `A.java#L42` do not silently miss a rule for `*.java`. Change this one check in `Applying` and its cases in `ApplyingTest`, test first; `src/a:b.java` and `src/C#/Lines.cs` stay usable.

## Done when

`./gradlew verify` is green, coverage of new code at least 90 percent. Planted and red: the stored state instead of the shown one; the limit before the repeat; reasons of a waiting decision.

## Activity Log

- 2026-12-30, implementer (java-jenny), T008 to T011 and the check for line numbers, lane worktree, not committed.
  - Files: new `Limit`, `OwnProposal`, `ProposalState`, `OwnProposalsTest`; changed `ProjectDesk`, `Sight` (`has` is gone, nobody used it any more), `Records`, `WaitingReport` (`Decision.unclear`, `Why`), `VisibleReport` (comment), `Applying`, `docs/sources.md`; tests `ApplyingTest`, `GivenRuleTest`, `OneCallTest`, `ProjectDeskTest`, `RecordsTest`; `Step`, `Model`, `RandomHistories`. In the main checkout: `rules.md` of the core mission, `store-port.md` of the source mission.
  - `./gradlew verify --rerun-tasks`: BUILD SUCCESSFUL in 2:46 (4 processors, load 10), 2,493 tests in the modules, 0 failed, 1 skipped (as before). New lines of the core: 90 of 90 lines, 46 of 46 branches.
  - Red first, against stubs, `./gradlew :kiblet-core:test`: 1276 tests, 37 failed. For example `twentyAtOnceAreStoredOnce` "expected: <3> but was: <22>"; `whatTheLimitThrowsStopsTheProposal` "nothing was thrown"; `aSentenceOfAnotherSourceNeverShows` red because no reason came; `aFileWithSpaceAroundItOrALineNumberCannotBeUsed` red at `src/A.java:42-50`.
  - Planted mistakes, in a scratch copy, one at a time, all red:
    - the stored state instead of the shown one: 4 tests of `OwnProposalsTest`, both of `MemoryRandomHistoriesTest`.
    - the limit before the repeat: 14 tests (new rule), 11 (new version). Identifiers before the limit: 3.
    - reasons of a waiting decision: `onlyAYesGivesTheReasons…`, `aProjectSeesThatADecisionWaitsButNotWhy`. Of one left out: 2 tests.
    - a closed source is listed: 2. The number of too many reasons: 1. The own number for every sentence: 6.
    - what others proposed is compared too: 10. The rule compared as stored: 4. A hidden rule is a repeat: 14.
    - hidden links are shown: 6. The list has the oldest version: 3, proposals of others: 9.
    - no `strip`: 2. No CRLF: 1. `#L` not looked at: 1.
  - Changed assertions:
    - `ProjectDeskTest.whatTheProjectWasGiven…IsUnchanged` (now `…IsARepeat`), `aProjectThatBecomesPublicStartsAfresh` (one line), `unchangedDoesNotConfirm…` (now `aRepeatDoesNotConfirm…`, three). Protected: a repeat stores nothing, and a guess is not confirmed. Now: same answer and same history. The three guesses are still stored as new; red with "what others proposed" and "the rule compared as stored".
    - `aLinkThatIsHiddenByNow…` (now `aRepeatIsAnsweredBeforeItsLinksAndKindsAreChecked`), as in the plan's table; a new proposal with the hidden link is still refused in it. Red with "hidden links are shown".
    - The helpers `assertRuleKnown`, `assertVersionKnown`, `assertRuleHidden`, `assertVersionHidden` of `ProjectDeskTest` now send a new text each time and demand one new entry. With one text for all, a repeat would be answered before the link is looked at.
    - `ApplyingTest`: `src/a:42.java`, `src/1:2.c`, `1:2.c` were usable and are not, by the new text of the contract. `src/a:b.java` and `src/C#/Lines.cs` are.
    - `Model`: the row "Unchanged for a project" is replaced by the repeat.
  - Random histories: 150 with a fixed seed instead of 100 (2.7 s in memory), and two planned stories: a hidden yes that is proposed again, and an answer to a version whose rule was replaced. Without the second, `RuleReplaced` never came for four of five seeds once the numbers were drawn in another order. `Step` calls the methods with a limit, because only they say whether something was stored. Counts of the fixed seed were all above zero; the rarest are "own rule known again after a time in public" 2 and "known after a change in public" 3.
  - Interpretations:
    - The content of an `OwnProposal` has its links after table 2 for private projects too, also in the answer to a new proposal. So a link to a proposal that still waits is not in it. Showing it would tell a hidden yes.
    - What a project proposed is compared as it sent it, with a link that is hidden by now. What it gets is compared as it gets it.
    - `Why.record` is empty if there is no sentence (`STATUSES`, `NO_FILE`, `MANY`).
    - A repeat is not counted as a change of a random history.
    - `Sight.state` is a `switch` over the stored state, not five questions in a row; the rows of section 2 exclude each other, so the result is the same. `Model` has them row by row.
  - Open point: a file is gone, its text had changed since the last report, and a person says yes. Then the project gets the last report with its own words (as before), and its reasons are those of that report. So it is not told that the file is gone, nor a reason that came later. Nothing is told that should not be, but FR-007 read strictly asks for these reasons. Giving them changes four tests of `ReadingDeskTest`, which demand exactly the old report, and that file is in no package. If the text is the same, all reasons are given (`aYesToAMissingFileGivesThisAndWhatWasStillOpen`).
- 2026-12-30, implementer, after review 1 (not committed): the open point above is closed. `Records` takes `unclear` from the newest entry; everything else of the report stays as last reported. `yesGives` of a question is unchanged. `docs/sources.md` is true now without a change.
  - Other lists: a decision that is not in the newest entry gets the reasons of the whole record, as it stands like it. A report on the whole record gets those of every decision that counts, each once. A decision that is only in the newest entry adds nothing to another one. A point gets reasons only if it counts in the report and in the newest entry.
  - Red first: `./gradlew :kiblet-core:test`, 1279 tests, 12 failed: the sequence of the review (`aYesToAMissingFileWithNewerWordsGivesTheReasonsThatItWasAbout`), the three other new ones of `RecordsTest`, and 8 cases of `ReadingDeskTest`. One of the new ones (`whatAYesToAMissingFileLeavesOut…`) was red for a wrong example; corrected, it is red with the plant "also those left out".
  - Planted, each red: reasons of the last report 12, reasons of every decision 3, also those left out 10, only the whole record for a report without a list 1, a decision that waits in the report 6, a reason twice 1, a closed source 2.
  - Changed assertions:

    | Test of `ReadingDeskTest` | Protected | Now |
    |---|---|---|
    | `whatWasStillOpenIsAskedWithTheMissingFile` | agents get what the question showed | the same without `unclear`, and the exact reasons |
    | `aYesToAMissingFileDoesNotOfferWordsThatWereInQuestion`, `…GivesBackAlsoADecisionThatHadLeftTheText`, `…OffersNoOtherWordsAlsoIfADecisionIsLeftOut` | no other words are offered | the whole report without `unclear` equals the last one, and the exact reasons |
  - A limit: if a decision waited in the last report and is gone from the newest text, its reason belongs to the whole record since then. The person's yes was about it, so it shows at the decisions that count, never at the one that waits.
  - `./gradlew verify`: BUILD SUCCESSFUL in 2:05, 2,497 tests, 0 failed.
