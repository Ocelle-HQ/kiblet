---
work_package_id: WP02
title: Core and server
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
- FR-009
- NFR-001
- NFR-002
- NFR-004
- C-001
- C-002
- C-003
- C-004
planning_base_branch: feat/kiblet-old-proposals
merge_target_branch: feat/kiblet-old-proposals
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-old-proposals. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-old-proposals unless the human explicitly redirects the landing branch.
subtasks:
- T008
- T009
- T010
- T011
- T012
- T013
- T014
history:
- at: '2026-12-31T01:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OldProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerReadsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OldProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerReadsTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Exceptions.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Look.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Preview.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/AllowedTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApprovalTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/SourceStoriesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/RecordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnProposalsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerDeskTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ProposalAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/RuleAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/VersionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Page.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/McpAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProposalAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RuleAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/LongProposalsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/SourceRunnerTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: Core and server

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

Every call reads only what [PD-2](../plan.md) names. A no makes room, the list of an agent is cut, a rule takes at most 200 versions from agents, and every other answer is that of `main`.

## Branch Strategy

Planning and merge branch: `feat/kiblet-old-proposals`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the same answers as `main`, nothing lost.
- A test that proves a criterion of an issue says so in a comment, such as `issue 18, criterion 4`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1 to PD-5, PD-8, PD-9, PD-10. Contract: [storage.md](../contracts/storage.md). Spec: all of it.

## Subtasks

### T008: The parts joined

`ProjectDesk` asks for what PD-2 names, each part once, and joins them: a rule once, and in it each version once. `Sight`, `ProposalRules` and `Exceptions` work on the joined list. `NewVersionsFromOwner` comes from `onlyForAsker`. The comment of `ProjectDesk` says what a reply reads now, in the words of PD-2, and admits nothing beyond them. It names the spec of this mission for the room, the cut and the 200 versions, which take the place of what the older contracts say; those files stay; the comments of `proposeRule`, `proposeVersion` and `proposals` say the new room, limit and cut. At the end `ProjectView.rules()` goes, from the port and from every implementation. `OldProposalsTest`: a store that notes the questions of its views shows for each call of an agent that it asks only those that PD-2 names.

### T009: Room

`checkRoom` counts own versions that the project sees as waiting (PD-4). PD-10, *Limits*. `OldProposalsTest`: a full project, all rejected, proposes again (issue 18, criterion 3); one just below the limit gives a new version of a waiting rule, which counts once; the same with a link to that rule; a new version that does not fit is refused although the old one would end; replaced and withdrawn ones do not count; a hidden yes that looks waiting counts.

### T010: The cut of the list

PD-3. PD-10, *Limits*. `OldProposalsTest`: 100 and 101 closed ones; one stored early and answered last; waiting and approved ones beside them, older and newer than all, more newer approved ones than one; in a public project a hidden yes that shows as ended, behind 100 newer ones, against the same version that ended without a yes; a rule whose newest proposal is cut has no line. `ProposalTools`: the first line and the note of FR-004, in every part of a long list. The desk has to say whether some are left out: a small record in place of the bare list. Tests that call `proposals()` or `ProposalTools.list` only follow the new type.

### T011: 200 versions

`TooManyVersions`, checked directly after `NewVersionsFromOwner`. The words: `Kiblet takes no more versions of this rule from an agent. Only the owner can add one.` with the way the other words end. PD-10, *Limits*. `OldProposalsTest`: the 200th is stored, the 201st refused; versions of the owner and closed ones count; a repeat, an unknown rule and one for all projects are answered as before; the owner adds number 201. A new version after a rejected one for all projects is refused as on `main`. The words of `TooMuchNotApproved` say that an answer makes room, a yes or a no; both reasons join the lists of the tests.

### T012: The owner's side

Each method of `OwnerDesk` reads what PD-2 names. A bulk no loads one rule after the other. New: `waitingProposals` with a filter, an order and how many, beside the one without arguments, which stays and reads `waiting(Consumer)`, and a method for the rules that ended, over `approved()`; both join the list in `AllowedTest`. The two addresses use them. Answers and pages stay byte for byte. `checkStore` asks for the projects and for a rule that does not exist. `OwnerReadsTest`: a store whose `OwnerView.rules()` and `history()` throw runs every method that `AllowedTest` lists, except `rules()` and `history()`, and `checkStore`; and `waitingProposals` holds no more than it was asked for.

### T013: Random histories

`Model` stays: it judges from all versions as `main` does, and no history is long enough for the room, the cut or 200 versions. The comparison with `Parts` from WP01 stays. `TooManyVersions` joins `TOO_BIG`. `compareWithoutOthers` is the first half of SC-002; it stays.

### T014: The twins

One more story in the way of the others (SC-004): both servers have the shop, public, with 101 closed proposals and a rule with 200 versions. Before the 101, one server has a proposal with a hidden yes that shows as ended; the other has the same one, ended without a yes. Only the first has another project that is at its limit and has 101 rejected proposals for all projects. Every tool of an agent gives the same on both, also the note and the refusal of version 201, and `report_drift` with the identifier of a hidden one. Fill it through the store or the core, not over the port: `verify` must stay fast. A planted leak (the cut by the stored state) proves that the twins can fail.

## Definition of Done

- [ ] Every answer that is not of FR-002, FR-004 or FR-005 is that of `main`; the random histories compare them.
- [ ] No call of an agent reads more than PD-2 names, and no method of the owner reads all rules; tests show both.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Look for an answer that differs from `main`, and for one that tells of a hidden yes or of another project: by the cut, a count, an order, a refusal or what is read. Run the jar of `main` and this one on the same database and compare.

## Activity Log

### WP02, implementer java-jenny, 2026-12-31

**Files.** New: `OwnProposals.java` (the small record of T010), `OldProposalsTest`, `OwnerReadsTest`, `WatchedStore` (test helper of both, not in the list of the package). Changed in the core: `ProjectDesk`, `Sight`, `OwnerDesk`, `Kiblet`, `Reason`, comment of `ProposalRules`. In the server: `ProposalTools`, `Words`, `Page`, `ProposalAddresses`, `RuleAddresses`, `VersionBody`. `ProjectView.rules()` is gone from the port, `SqliteStore`, `MemoryStore`, the example, `AdapterJar` and `BrokenStores`. Tests: `AllowedTest`, `KibletTest`, `ValuesTest`, `OwnProposalsTest`, `ProjectDeskTest`, `ProposalToolsTest`, `RecordToolsTest`, `McpAddressTest`, `Twins`, `TwinsTest`, `WordsTest`, `ProblemsTest`, `LongProposalsTest`, `RandomHistories`. No git writes.

**Gates.** `./gradlew verify` once, green, 3:17. What had not changed since the runs before was not run again, so this was no run from a clean state.

| Module | Tests | Failed | Skipped | Line | Branch |
|---|---|---|---|---|---|
| checks | 157 | 0 | 0 | 98.9 | 99.1 |
| core | 1658 | 0 | 1 | 99.8 | 96.8 |
| server | 911 | 0 | 0 | 98.6 | 96.5 |
| source-git | 129 | 0 | 0 | 96.3 | 96.0 |
| source-tests | 21 | 0 | 0 | 100.0 | 97.6 |
| store-sqlite | 350 | 0 | 0 | 98.3 | 99.4 |
| store-tests | 156 | 0 | 0 | 99.5 | 98.7 |
| example | 70 | 0 | 0 | | |

**Time on B**, project "quiet", `-Xmx256m`, one run on a machine that was not quiet, median in s:

| | main | now |
|---|---|---|
| get_rules | 1.088 | 0.018 |
| get_proposals | 1.174 | 0.016 |
| the same proposal again | 1.048 | 0.014 |
| a new proposal | 1.050 | 0.023 |
| the owner's list of proposals | 0.502 | 0.016 |
| the owner's list of rules | 0.499 | 0.025 |

**The same answers.** The jar of main and this one, each on its own copy of the same database. On C (1255 waiting) 74 answers, none different when the times of the answers are left out: up to 16 pages of the waiting list, with and without a filter, rules, ended rules in pages of 2, versions, previews, rejections, withdrawals, and an agent's `get_rules`, `get_proposals`, `report_drift` and a repeat. A smaller set of calls on B gave the same result. No project there is public, and nothing there is over a limit.

**Red first.** `OldProposalsTest`, `OwnerReadsTest`, `KibletTest`, `AllowedTest`, `ValuesTest` with the new types and the old behaviour: 38 of 168 red, such as `expected: <[approved[]]> but was: <[rules[]]>`, `refused: TooMuchNotApproved`, `it reads everything: rules`, and no refusal of version 201. The new tests of the server (words, note, twins) were written after the code; for them there are only the plants below.

**Plants, all taken out.** Red in the tests named:
- cut by the stored state: `aHiddenYesThatShowsAsEndedIsCutAsOneWithoutAYes`, and both tests of the new story in `TwinsTest`
- the newest proposal that was read makes the line: `aRuleWhoseNewestProposalIsCutHasNoLine`
- `settled` asked without the approved ones: `waitingAndApprovedOnesAreAlwaysListedAndDoNotCount`
- the room counts all without a yes, or counts by the stored state: `OwnProposalsTest`, `OldProposalsTest`
- 199 and 201 versions: `OldProposalsTest`; 201 also `TwinsTest`
- the digest alone makes a repeat: `aClosedProposalWithTheSameDigestAndAnotherContentIsNoRepeat` (the open point of WP01)
- parts not joined; no version or rule of a link; drift without the named version; the owner without `now()`: `OwnProposalsTest`, `ProjectDeskTest`, `ExceptionsTest`, `ReplacingTest`, `LookTest`, `PreviewTest`
- all waiting ones kept in memory: `OwnerReadsTest`; a number in the first line of a cut list: `ProposalToolsTest`

**Mistakes found.** `aRuleWhoseNewestProposalIsCutHasNoLine` was green with its plant: the newest proposal was cut but still read. It now also goes on until the store does not give it.

**Changed assertions.**
- `OwnProposalsTest`: `onlyAnApprovalMakesRoom` and `aRejectionOrANewerVersionMakesNoRoom` became `whatNoLongerWaitsMakesRoom`. They protected what counts for the room, which FR-002 changes. If all without a yes count: `refused: TooMuchNotApproved`.
- `LongProposalsTest`: a rejection makes room now, and an approval still does. If approved ones count, or if closed ones are read and count: `refused: TooMuchNotApproved`. An own text of the owner still makes no room.
- `KibletTest`: the check of the store fails if `rule` fails. If it asks only for the projects: `Expected StoreFailed to be thrown`.
- `TwinsTest`: the planted leak over the whole view asks the owner's view, as the project's has no `rules()`. It is still found.
- `BrokenStores`: only the overrides of `rules()` went. Every store is still noticed.
- `RandomHistories`: `TooManyVersions` is in `TOO_BIG`, and no list may leave some out.
- The other tests only follow the new type or have the new reason in their lists.

**Interpretations.**
- `newestOfAsker` alone decides whether a rule has a line. No desk can store a proposal for another project, so there is no special case.
- No answer of the owner says anything about 200 versions, as ruled; the guide of WP03 does.
- The note: "Rules were proposed for this project. Of each, the newest proposal is here, but older rejected and ended ones are not listed."

**Open points.**
- The preview of the owner reads `approved()` because PD-2 says so. Without it no test of the core is red, and by reading the code I found no answer that needs it: a preview shows one version and its links, and those are read apart. It could go.
- The time on B was measured once.

### WP02, after review 1 (implementer java-jenny)

- B1: the first line of a cut list says "Rules were proposed for this project, and not all are here: older rejected and ended ones are not listed. Of each rule here, this is the newest proposal." This takes the place of the note under *Interpretations*. `aListInWhichARuleHasNoLineSaysSoAndNamesNoNumberOfAll` shows a rule that is in no part of the list. Red first with the old words, as was the new story in `TwinsTest`. The marker in `Twins` is now the part that both first lines share.
- N1: the preview of the owner no longer reads `approved()`. `OwnerReadsTest.aPreviewDoesNotReadTheOtherApprovedRules`, red first: `it reads too much: approved`. The open point above is closed.
- N2: the comment of `ProjectDesk` names `TooManyVersions` among the exceptions.
- N3: `whatWasReplacedOrWithdrawnTakesNoRoom` is gone; `OwnProposalsTest.whatNoLongerWaitsMakesRoom` has both cases.

`./gradlew verify` once, green, 4:05: core 1658 tests (1 skipped), server 911. After it only line breaks changed, in that comment and in one call of `TwinsTest`; the tests of the core, `TwinsTest` and the checks ran again, green.
