---
work_package_id: WP02
title: The core
dependencies: []
requirement_refs:
- C-001
- C-002
- C-004
- FR-003
- FR-006
- FR-007
- FR-009
- FR-010
- FR-013
- FR-023
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
- T033
history:
- !!omap
  - at: '2026-12-30T01:00:00Z'
  - actor: system
  - action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Look.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/HiddenCharacters.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Preview.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/ApprovalSteps.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Kiblet.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Look.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/HiddenCharacters.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Preview.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Sight.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProposalRules.java
- kiblet-core/src/test/java/**
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Step.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/ApprovalSteps.java
- kiblet-store-tests/src/test/java/**
role: implementer
tags: []
tracker_refs: []
---

# WP02: The core

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; [contracts/core.md](../contracts/core.md), word by word; PD-1 to PD-5, PD-9 (core), PD-11 in [plan.md](../plan.md); R-1, R-4, R-5 and the trial of the preview in [research.md](../research.md); the comment of `OwnerDesk`.

## Objective

The core can store a text and its yes in one step, says what a yes would do, and shows what public projects would get. A desk of the owner can ask a last question inside each change.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Subtasks

### T006: One approval, three ways

The body of `yes(VersionId)` becomes one private method. `yes(version)`, `yes(version, shownPublic)` and `writeAndApprove` all use it. `writeAndApprove` adds the acts Proposed, Approved and, with `shownPublic`, AllowedInPublic in one change; order of refusals as in the contract. The comment of the class says "exactly one entry": say what is true now.

Examples as tests: each refusal and its order; a version that waits, also one with the same text, does not stop it and becomes outdated; an identifier that is taken, also by a version of another rule; an agent's new version between look and yes; `shownPublic` for a private project, for all projects, and for a rule with a version for another project; a store that fails at the second and at the third act leaves nothing. `yes(v, true)` gives `NeedsSeparateYes` only after every refusal of `yes(v)`.

### T007: `no` for many, `look`

As in the contract. `no(List)` reads once and makes one change; nothing rejected means nothing added. `look` also works for versions that do not wait: then `ends` and `outdates` are empty. A whole replacement that is no longer possible ends nothing and is only in `linked`. `linked` also for a link to a part and for `contradicts`.

`HiddenCharacters` as at the end of contracts/core.md, with a test for each of its sentences and for each character that `TextRules` accepts though a screen does not show it.

### T008: `preview`

Before T006, alone: `Sight` moves from `ProjectDesk` into `Sight.java`, package-private, without one other change. **Hand-back point**: stop and report, so that it becomes a commit of its own. If the file is there already, use it. Nothing here changes `Sight` later.

`preview` builds the rules as they are right after the yes and the approval for public projects, turns them into what a project sees, and runs `Sight` on it. Copy none of its logic. One question to the store. A public project made later is a project of its own in the grouping. Each case of `canAppear` has an example, also: a link to a rule for another project, to a version that waits, that is in force without approval for public projects, that was replaced, and to the version's own old one. Also a rule for a private project, and a waiting version whose whole replacement is no longer possible: a preview, no refusal.

### T009: Random histories

Issue 8 changes `Step`, `Model` and `RandomHistories` too. So the comparison of the preview goes into a new file `ApprovalSteps.java` beside them, which gets what it needs as arguments. Choosing the new steps stays in the private `Generator`, in new methods at its end. The old lines get only the calls, the new records stand at the end of `Step`.

New steps: write and approve (new rule, new version, with and without `shownPublic`, right and stale version in force, taken identifier), yes with `shownPublic`, no for many. `Model` plays them by its own means and never calls the code of the core for it. After each step, in the state before it: the preview of a version in force that this step approves for public projects, and of a waiting version that is approved and allowed at once, equals what every public project gets afterwards, also one made after it. A rule that no step may break: what became in force is exactly the content that the step named.

`historiesWithAFixedSeedReachEverything` demands: each new reason, each new step accepted, a preview compared for a waiting version, for one in force and for one that replaces another as a whole, a link left out with `canAppear` true and one with false. `askerOf` and the comparison without the steps of others must stay sharp. `OneCallTest` and `ValuesTest` get the new methods and reasons.

### T033: `Kiblet.forOwner(owner, allowed)`

`allowed` runs first inside every change of the desk, also `dealtWith` and `answer`, which call the store themselves, and not for reading. What it throws goes on unchanged and nothing is stored: a test for each method of `OwnerDesk` that changes something, written so that a new method cannot be forgotten.

## Definition of Done

- [ ] Signatures, order of refusals and results as in contracts/core.md; the storage port, the layouts and `SqliteStore` are untouched.
- [ ] `Problem.of` and `ProblemsTest` have `version-exists` and `needs-separate-yes` (409), where the files are today; nothing else in the server changes.
- [ ] Red shown: the preview taken from the state before the yes; `Sight` with one filter left out; the check of `shownPublic` against one version only; `allowed` called outside the change; one act of the three left out.
- [ ] 2,000 random histories once by hand on the store in memory and on SQLite, number of preview comparisons in the log.
- [ ] `kiblet-core` has no new dependency.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Try to get a content in force that no step named, to approve for public projects without the words, and to make the preview differ from what a project gets. Check that `Model` does not use what it tests.

## Activity Log

### WP02 implementation (java-jenny)

Files, core: `OwnerDesk`, `Kiblet`, `Reason`; new `Look`, `Preview`; `Sight` moved before, in a commit of its own. Tests: new `ApprovalTest`, `LookTest`, `PreviewTest`, `AllowedTest`; changed `OneCallTest`, `ValuesTest`. Store tests: `Step`, `Model`, `RandomHistories`; new `ApprovalSteps`. Server: `Problem`, `ProblemsTest`, two reasons each. `ProposalRules` did not have to change. Storage port, layouts, `SqliteStore` and the dependencies of the core are untouched.

`./gradlew --offline verify`: green, 114 s (111 s in the run before). Tests: checks 157, core 1223 (1 skipped, as before: it needs a system property), server 491, source-git 129, source-tests 20, store-sqlite 289, store-tests 96, example 44; 2449, no failure. Coverage, lines and branches: core 99.7 and 96.1 %, store-tests 99.5 and 99.2 %, server 97.8 and 95.6 %. No new compiler warning.

Red first: with the new methods as stubs, 67 of 128 tests in the six core test classes were red (`expected: <3> but was: <1>`, `nothing was thrown`, `expected: <1> but was: <0>` for the last question). `ValuesTest` and the random histories were written with the code there and shown red by a planted mistake. `ProblemsTest`: `expected: <409 version-exists {}> but was: <422 version-exists {}>`.

2,000 random histories with fresh seeds, once by hand in a copy that prints the counts, no difference:

| Store | Seconds | Previews compared: in force | waited | of these, replaces another | Links left out, can appear: yes / no |
|---|---|---|---|---|---|
| memory | 13 | 4,396 | 2,539 | 146 | 310 / 1,507 |
| SQLite | 73 | 4,445 | 2,569 | 158 | 345 / 1,434 |

Planted mistakes, each in a copy outside the repository:

| Mistake | Red |
|---|---|
| preview from the state before the yes | `PreviewTest` (2), random histories ("the preview for") |
| `Sight` without the filter for the public permission; without the one for `contradicts` | `PreviewTest`, `ProjectDeskTest`, random histories |
| preview with the sight of a private project | `PreviewTest`, random histories |
| no entry for a project made later | `PreviewTest`, random histories |
| `canAppear` also for a version elsewhere | `PreviewTest` (2) |
| `shownPublic` compares one version only | `aRuleWithAVersionForSomethingElseNeedsASeparateYes`, random histories |
| `NeedsSeparateYes` before the replacements | the two tests of the order, random histories |
| `allowed` outside the change | `theQuestionIsAskedOnceInsideTheChange` ("asked outside the change") |
| act AllowedInPublic left out; act Approved left out | `ApprovalTest`, random histories |
| proposal and yes in two changes | `aStoreThatFailsAtAnyActLeavesNothing`, `OneCallTest`, `AllowedTest`, random histories |
| taken identifier not looked for; seen version not compared; waiting text is `Unchanged` | `ApprovalTest`, random histories |
| `no` for many stops at the first refusal | `ApprovalTest`, random histories |
| `look`: ends for a version that does not wait; ends a version no longer in force | `LookTest` |
| core and model approve the newest version instead of the named one | `ApprovalTest`, random histories ("what came into force") |
| generator: writing for others counted as own; tied to the compared project; `no` for many left out when only one is of others | comparison without the steps of others |

Changed assertions:

| Assertion | It protects | Red with |
|---|---|---|
| `theReasonsAreThoseOfTheContract`, two more | no reason gets in unseen | the old list against the new code |
| `nothingMayBeMissing`, new records | no null in a value | `Preview` that takes a missing list ("constructor 64") |
| `OneCallTest`, new methods | one call of the store | two changes, above |
| `historiesWithAFixedSeedReachEverything`, more names | each new step and preview happens | the generator without the new steps: all new names missing |
| `ProblemsTest`, two more | each reason has its answer | above |

Interpretations:
1. `linked` holds every version that a link names, also those in `ends`. For a contradicted rule it is the one in force, else the newest, as `others` in contracts/addresses.md. `inForce` of a version in force is itself.
2. The entry for a public project made later has an empty set of projects, and is there only if no named project gets the same.
3. "Its own old one" is the version that the yes replaces as a whole. A link to the own rule is refused, so it has no case.
4. `writeAndApprove` takes an identifier for a new rule also if the yes in the same change is then refused; the comment in `Kiblet` says so.
5. Where the two versions of a whole replacement apply cannot change after the proposal, so `look` only asks whether the old one is still in force.
6. `writeAndApprove` has no preview to compare, because its text is not stored before.

For the merge with issue 8: `FIXED_SEED` is 3 instead of 1. The new steps change what a seed draws, and with 1 no yes met a rule that was withdrawn while the version waited. Nothing that the test demands was taken out. More steps from issue 8 draw differently again; if `never happened` names a rare refusal then, another seed is needed.

### WP02 second round (java-jenny)

- `Preview`: a rule for all projects also names each private project that would get something else than a public project made later. "Something else" is the whole entry, so also a link that can appear only there.
- New: `HiddenCharacters` and its test. `TextRules` is unchanged. The null check of `allowed` stays and has a test; `look` says what it cannot show. For SonarQube, one call in the lambda in `ApprovalTest`, and an assertion in `readingNeedsNoLastQuestion` (red with the question asked in `look`).
- `ApprovalSteps.compare` makes each private project public in the copy and works out from `rules()` and the links who has to be named. New name in `EVERYTHING`: "preview for all that names a private project".
- Red first: both new examples of `PreviewTest`, and `HiddenCharactersTest` against a stub.
- Planted in a copy, all red in the end: 6 in `Preview`, 20 in `HiddenCharacters`, the null check removed. Two were green at first: "joiner after any character that follows a pictograph" showed a missing case, now in the test; "order of the store" was planted wrongly (it sorted the memory store by chance) and is red when planted right.
- `./gradlew --offline verify`: green, 102 s; 2,465 tests, no failure, 1 skipped as before. `Preview`, `HiddenCharacters`, `Look`: every line and branch covered; `ApprovalSteps`: every line, 95 of 97 branches. SonarQube itself was not run here.
- 2,000 fresh random histories, no difference. Memory, 11 s: 7,015 previews compared, 64 named a private project in a rule for all. SQLite, 65 s: 6,883 and 68.
- For the merge with issue 8: the 60 histories with the fixed seed reach the new name only once. If it is missing after the merge, take 120 histories, not only another seed.
- Addition: `HiddenCharacters` also names control characters, separators, blank signs, and an unusual space beside another space or a tab. Red first: 22 of 83 cases. 20 planted mistakes in a copy, all red. One old case, four kinds of space in a row "do not count", went against the new contract; single spaces took its place, and rows are now tested as counted.
- `./gradlew --offline verify`: green, 95 s; 2,495 tests, no failure, 1 skipped as before; every line and branch of the class covered. After it only a comment was wrapped; the tests of core and checks were run again, green.
