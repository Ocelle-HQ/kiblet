---
work_package_id: WP03
title: 'The desks: approval, projects apart'
dependencies:
- WP02
requirement_refs:
- FR-001
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-011
- FR-012
- FR-013
- FR-014
- FR-015
- FR-016
- FR-017
- FR-018
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T010
- T011
- T012
- T013
- T014
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/GivenRule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Proposal.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReplacingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/GivenRuleTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/DeskFixture.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/GivenRule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Proposal.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/KibletTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ProjectDeskTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ReplacingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/GivenRuleTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/DeskFixture.java
role: implementer
tags: []
tracker_refs: []
---

# WP03: The desks: approval, projects apart

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

The promise itself: only a version that a person approved counts, and a project learns nothing it may not know.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Read [contracts/rules.md](../contracts/rules.md) line by line; it decides every case and every order of checks. PD-2 to PD-5 and PD-16 say how. Build on the port only; tests use `MemoryStore`, fixed times and fixed ids.

### T010: `Kiblet`

Built from a `Store`, an `InstantSource` and a `Supplier<UUID>`. `forProject(ProjectId, Identity)` and `forOwner(Identity)` are the only ways in. `forOwner` first makes the `Owner`, which refuses an identity that is not a person. Both ways in then check the name of the identity. Neither calls the store. Times are cut to milliseconds. Text is checked before the transaction; every other check runs inside it, and so does the reading of the clock's result into the entry.

`OneCallTest` puts a `Store` around `MemoryStore`. It counts calls, and just before it hands on a `change` it can run one other change on the inner store.

1. Every question of both desks makes one `ask` and no `change`. Every change makes one `change` and no `ask`. `forProject` and `forOwner` make no call.
2. The desk is made first, then the other change lands. The desk answers as if the other came first, and its own change leaves no entry:

| Call | Lands just before | Refusal |
|---|---|---|
| yes to version 1 | another yes to version 1 | `AlreadyAnswered` with that answer |
| yes to version 1 | version 2 is proposed | `NotNewest` |
| yes to a version that replaces V as a whole | V is withdrawn | `NotInForce` with V |
| withdraw version 1 | a yes to version 2 | `NotTheVersionInForce` with version 2 |
| a project proposes a new version | the owner proposes one for all projects | `NewVersionsFromOwner` |
| make a project | the same project is made | `ProjectExists` |

### T011 and T012: `OwnerDesk`

Changes: make a project, change a project (name, public or not, kinds), propose a rule, propose a version, say yes, say no, withdraw, allow in public. Making a project takes identifier, name and kinds; it is private. Taking a kind off the list changes no rule that names it: a fixed example. Questions: projects, rules in force, waiting proposals, all rules, one rule, history. Each change that names a version names it by `VersionId`.

A yes writes one `Approved` with everything that follows: the version of the same rule that was in force is replaced; a version that is replaced as a whole is replaced, and the waiting version of that other rule becomes outdated. The limits of replacing are checked at the proposal and again at the yes. A kept link is not checked again (rules.md, "A link that is kept").

### T013: `ProjectDesk`, questions

Returns `GivenRule` in the order priority, rule id. Private and public filter, links after table 2 of rules.md. A dropped link leaves no trace. A second question, `project()`, returns only the asker's own `Project` (ruling 1 in tasks.md). A question for an unknown project is refused with `UnknownProject`; a fixed example has rules for all projects in the store.

### T014: `ProjectDesk`, proposals

Table 1 in its exact order, then table 4, then "Unchanged" as a project may know it. Every refusal holds only what table 1 allows.

The desks take `Content`. `ProposalRules` holds the checks that both desks share; leave it out if it does not help.

## Definition of Done

- [ ] Every row of tables 1 to 4, of "does not wait", "a link that is kept" and "Unchanged" has a fixed example. The Activity Log maps row to test.
- [ ] `GivenRuleTest` walks the parts of `GivenRule` and `Proposal` by reflection and fails for an `Identity`, a time, a `State` or a position in the history.
- [ ] `OneCallTest` is red when one desk method checks in `ask` and writes in `change`: shown once for the yes.
- [ ] One table of examples puts U+200B into each text a caller can hand over. Text, reason, path, source and replaced part: in a new rule and in a new version, through both desks. Project name: when a project is made and when it is changed. Name of the identity: through `forProject` and `forOwner`. Each gives `BadCharacter` with that field and position, and nothing is stored.
- [ ] Same refusal for hidden and made-up ids is checked as equality of the whole `Reason`, except for the id that was sent.
- [ ] `./gradlew verify` passes; the branches of the desks are covered by fixed examples.

## Reviewer guidance

This is the heart. Read the code against rules.md without the tests first. Then plant these five mistakes on a scratch copy and see a fixed example fail for each: replacing checked only at the proposal; the public filter forgotten on one kind of link; an outdated version answered; the permission kept for the next version; the waiting version of a replaced rule left alive.

## Activity Log



**Files**: the 13 of `owned_files`, no other.

**Counts**: core 263 tests, 138 of them new (one came after the first green). Core coverage: 535 of 535 lines, 203 of 203 branches, all from fixed examples. `./gradlew --offline verify` green, 23 s with a warm daemon.

**Red first**: the tests ran against desks that only write and check nothing: `./gradlew --offline :kiblet-core:test --tests '*Desk*' --tests '*KibletTest' --tests '*OneCall*' --tests '*Replacing*' --tests '*GivenRule*'`: `137 tests completed, 122 failed`, 80 of them `Expected dev.ocelle.kiblet.core.Refused to be thrown, but nothing was thrown`, the others wrong states, numbers and lists. The 15 that passed describe what such desks do right too (for example `aNoReplacesNothing`) or the walk of `GivenRuleTest`, whose own check on bad records proves that it can fail.

**Planted on a scratch copy**, each seen failing:

| Mistake | Fails |
|---|---|
| replacing checked only at the proposal | `theLimitsAreCheckedAgainAtTheYes` and 4 more |
| public filter forgotten on source, `contradicts`, `replaces` (three runs) | `onlyAPrivateProjectGetsTheSource`; `aContradictionIsGivenOnlyWithTheOtherRule`; `aReplacedVersionIsGivenOnlyIfItIsOrWasInForceForTheProject` |
| outdated version answered | `anOutdatedVersionNamesTheNewest` and 4 more |
| permission kept for the next version | `aPublicProjectGetsOnlyWhatAPersonReleased` |
| waiting version of a replaced rule left alive | `aYesWritesEverythingThatFollowsInOneEntry`, `aVersionThatWaitedWhileItsRuleWasReplacedSaysSo` |
| yes checks in `ask`, writes in `change` | `OneCallTest`: `everyChangeIsOneChange`, `ofTwoYesesToOneVersionTheSecondIsToldTheFirst`, `aYesAfterANewProposalIsToldTheNewest`, `aYesToAReplacementAfterTheWithdrawalIsRefused` |

24 more changes of single conditions and orders. One survived and got a test (links before `Unchanged`, now `aLinkThatIsHiddenByNow...`). Two cannot be told apart: `OwnRule` before or after `Unchanged`, because stored content never links to its own rule.

**Row to test** (O `OwnerDeskTest`, P `ProjectDeskTest`, R `ReplacingTest`, K `KibletTest`, C `OneCallTest`)

| Row | Test |
|---|---|
| 1.1 text | K `refusesACharacterThatNobodyCanSee`; before the store: C `textIsCheckedBeforeTheStoreIsCalled` |
| 1.2 project exists | P `anUnknownProjectGetsNothingAndProposesNothing` |
| 1.3, 1.4 reach | P `aNewRuleIsForThisProjectOrForAll`; `aNewVersionIsForThisProjectAlone` |
| 1.5, 7a rules | P `aRuleOfAnotherProjectIsUnknown`, `aRuleThatOnlySomeoneElseProposedIsUnknown`, `aRuleThatWasInForceAndIsNoLongerGivenIsUnknown`, `aPublicProjectMayNotNameItsOwnRuleWithoutAPermission`, `aProjectMayNameARuleThatItGetsOrProposedFirst` |
| 1.6 | P `newVersionsOfARuleForAllProjectsComeFromTheOwner`, `newVersionsOfARuleThatAppliedElsewhereComeFromTheOwner` |
| 1.7b versions | P `aVersionThatTheProjectDoesNotGetIsUnknown`, `aProjectMayNameAVersionThatItGets`, `...ThatALinkItGetsNames`, `...ThatItProposed` |
| 1, order of 7 | P `contradictionsAreCheckedBeforeReplacementsAndBothBeforeTheRest` |
| 2, three rows, private and public | P `onlyAPrivateProjectGetsTheSource`, `aContradictionIsGivenOnlyWithTheOtherRule`, `aReplacedVersionIsGivenOnlyIfItIsOrWasInForceForTheProject`, `aWholeReplacementFollowsTheSameRule` |
| 3 | `GivenRule`: P `aProjectGetsItsRulesInForceAndThoseForAllProjects`, `rulesAreSortedByPriorityThenRule`; `Proposal`: P `aProposalWaitsForTheOwner`; never holds: `GivenRuleTest` |
| 4 new rule | O `aRuleForAnUnknownProjectIsRefusedBeforeItsKinds`, `aKindThatTheProjectDoesNotHaveIsRefusedBeforeTheLinks`, `aRuleForAllProjectsNamesAnyKind`, `aLinkToSomethingUnknownIsRefused`, `theFirstUnknownLinkIsNamed...`; R `onlyAVersionInForceCanBeReplaced`, `aReplacementAppliesWhereverTheOldRuleDoes`, `eachLinkIsCheckedForBothBeforeTheNext` |
| 4 new version | O `aNewVersionOfAnUnknownRuleIsRefused`, `theContentOfTheWaitingVersionOrTheOneInForceIsUnchanged`, `aLinkToTheOwnRuleIsRefused`, `theOwnRuleIsCheckedBefore...`, `aNewVersionIsThenCheckedAsANewRule`; P `theChecksForEveryoneFollowInTheirOrder` |
| 4 yes, no | O `anUnknownVersionIsRefused`; R `theLimitsAreCheckedAgainAtTheYes` |
| 4 withdraw | O `onlyTheVersionInForceCanBeWithdrawn` |
| 4 allow in public | O `onlyAVersionInForceCanBeAllowedInPublic`, `aVersionIsAllowedInPublicOnce` |
| 4 projects | O `aProjectIsMadeOnce`, `anUnknownProjectCannotBeChanged` |
| does not wait | O `anAnsweredVersionNamesItsAnswer`, `...AlsoNamesTheNewest`, `anAnswerIsNamedBeforeTheWithdrawal`, `anOutdatedVersionNamesTheNewest`, `aNewerVersionIsNamedBeforeTheWithdrawal`, `aVersionThatWaitedDuringTheWithdrawalSaysSo`, `aVersionThatWaitedWhileItsRuleWasReplacedSaysSo` |
| a link that is kept | R, the seven tests below "A link that is kept" |
| Unchanged | O as above; P `whatTheProjectWasGivenOrProposedItselfIsUnchanged`, `unchangedDoesNotConfirmAGuessOf...` `AWaitingText`, `AHiddenSource`, `ADroppedLink` |

**Interpretations** (none changes what the contracts say)

1. `rulesInForce()` and `waitingProposals()` return `Rule` with only the one version in question; `rules()` and `rule(id)` have all versions.
2. The owner's `rules()` is sorted by priority; a rule with several versions has the priority of the version in force, else of the newest.
3. "Then rule id" is the order of `UUID.compareTo`, which is signed and not the order of the text. Projects are sorted by the text of their identifier.
4. `rule(id)` for an unknown rule is refused with `UnknownRule`.
5. Ids are taken inside the transaction after all checks: for a new rule first the rule, then the version. A refused proposal takes none.
6. Changing a project to what it already is is accepted and makes an entry; no table refuses it.
7. The check of kinds follows where the rule applies, not for the asker: a project that proposes a rule for all projects may name any kind.
8. `ReachNotCovered` at a yes is checked but cannot happen today, because where a version applies never changes and the proposal checked it.

**Round 2, after the review** (rulings 4 and 5)

Changed: `OwnerDesk`, `ProjectDesk`, `ProposalRules`, `KibletTest`, `ReplacingTest`. Core 269 tests (6 more), 537 of 537 lines, 203 of 203 branches. `./gradlew --offline verify` green, about 30 s.

- B1: for a project, a kept link comes only from an approved version that it may know of, and only if table 2 gives it. One rule for private and public. The owner's proposals and yes are as before. Fixed examples, each run with and without the hidden link: R `aPublicProjectGetsTheSameAnswerWithAndWithoutALinkToAVersionThatIsNotReleased` and `...ALinkOfAVersionThatWasNotReleased`. What stays allowed: R `aPublicProjectMayKeepALinkThatItGets`.
- N1: both desks sort rules by the text of the identifier: K `bothDesksSortRulesByTheTextOfTheIdentifier`. This replaces interpretation 3.
- N2, N3: Javadoc of both desks.

Red first, `./gradlew --offline :kiblet-core:test`: `269 tests completed, 3 failed`: the sorting example, and both new pairs only where the link is there (`Expected dev.ocelle.kiblet.core.Refused to be thrown, but nothing was thrown`). Planted afterwards, each fails an example: either half of the B1 filter left out, nothing kept for the project, for the owner's proposal or at the yes, the old order in either desk.
