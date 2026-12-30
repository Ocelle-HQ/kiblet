---
work_package_id: WP01
title: Core, port and build
dependencies: []
requirement_refs:
- FR-011
- FR-012
- FR-013
- FR-015
- FR-029
- C-002
- C-003
- C-005
- C-009
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-access-01MAZQMQ
base_commit: 685d2931d0bd383072c717f92325219f67b11e42
created_at: '2026-12-29T08:20:14.738405+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/access/AccessStore.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/access/OwnerAccount.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/access/SignIn.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/access/AgentKey.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/access/Fingerprint.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/access/AccessValuesTest.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/AccessStoreContract.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryAccessStore.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryAccessStoreTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/**
- kiblet-store-tests/**
- kiblet-server/build.gradle
- kiblet-server/gradle.lockfile
role: implementer
tags: []
tracker_refs: []
---

# WP01: Core, port and build

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

The core has two actions for a project and can be asked whether its store answers. The access port exists with a shared test suite. The libraries of the later packages are locked.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-1, PD-14, PD-17, PD-18. Port: [contracts/access-port.md](../contracts/access-port.md), word for word. Values: [data-model.md](../data-model.md).

### T001: Two actions for a project

`OwnerDesk.changeProject(ProjectId id, String name, Set<WorkKind> kinds)` and `OwnerDesk.setPublic(ProjectId id, boolean isPublic)` replace `changeProject(Project)`. Both decide inside one change: they read the project there, take the part they do not set from it, and add `Act.ProjectChanged` with the whole project, also when nothing differs. First text and limits (only `changeProject`), then `UnknownProject`. The Javadoc says what each leaves alone; the old warning about earlier reads goes, because the split removes its reason. The storage port, `Act` and the layout do not change.

Tests: each call leaves the other part as it is; a project made public between an owner's read and the `changeProject` that follows stays public; an unknown project is refused by both. Existing tests keep their assertions (readiness table in tasks.md). `DeskFixture.setPublic` calls the new method. `OneCallTest` counts both.

Random histories: `Step.ChangeProject` holds identifier, name and kinds; a new `Step.SetPublic` holds identifier and boolean. `Model` follows the same sentences on its own, without calling the core. `RandomHistories` makes both steps about as often as it made one, and `isOfOthers` knows both. Planted once: a `changeProject` that resets public to false must be noticed by the random histories.

### T002: `Kiblet.checkStore`

`public void checkStore()`: asks the store once, as an owner, for all projects and all rules, and throws away the answer. A store that fails throws `StoreFailed`. Nothing is written, no entry in the history. Javadoc: what it finds and what not (FR-029). Tests with a store that fails, and one ask counted in `OneCallTest`.

### T003: The access port and its values

Package `dev.ocelle.kiblet.core.access`, as in the contract. Constructors check not null. `Fingerprint` accepts exactly 64 lower-case hexadecimal digits. `toString` of `OwnerAccount` leaves the hash out, `toString` of `Fingerprint` leaves the value out. The sentences of the contract go into the Javadoc of the port. No word about SQLite.

### T004: `AccessStoreContract` and a store in memory

`AccessStoreContract` in the main sources of `kiblet-store-tests`, in the style of `StoreContract`: an adapter's test extends it and says how to open, and open again, the same data. One test or more for each shared sentence, with these among them: `newPassword` changes no key; `addSignIn` and `prove` with an old hash give false and change nothing; a doubled fingerprint gives `StoreFailed` with a known outcome, also against an ended sign-in; `addSignIn` removes sign-ins that ended and forgets earlier ones after 90 days, on both sides of the limit; `earlierSignIn` still knows a sign-in after its end, after `endSignIn` and after `newPassword`, while `signIn` and `signIns` do not; the first time of withdrawal stays; `withdrawKeys` leaves other projects alone; times to the millisecond.

Calls at the same moment: four threads call `makeOwner`, exactly one gets true.

`MemoryAccessStore` (maps, one lock) and `MemoryAccessStoreTest` in the test sources. No broken stores.

### T005: Libraries of the server

`kiblet-server/build.gradle`: `implementation 'org.springframework.security:spring-security-crypto'` (**not** the security starter: it would close every address before the doors exist), and for tests `com.networknt:json-schema-validator:3.0.9`, `com.tngtech.archunit:archunit-junit6:1.5.1` and `org.springframework.boot:spring-boot-starter-webmvc-test` only if a later package cannot do without it. The task `test` gets `inputs.files(rootProject.file('openapi/owner.yaml'))`, because later tests read it; `files`, because it is not there yet. Lock files with `--write-locks`. If the validator needs another version of a library than Spring Boot's list, stop and report.

## Definition of Done

- [ ] `AccessStoreContract` passes on the store in memory; each shared sentence has a test.
- [ ] Red shown for: `changeProject` that resets public; `setPublic` that resets the name; `newPassword` that keeps sign-ins; `addSignIn` that ignores the hash; 90 days off by one.
- [ ] No existing assertion lost (regression coverage in the Activity Log).
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Read the contract sentence by sentence against the suite: could an adapter break a sentence and stay green? Does any new public type in the core know storage, SQLite or Spring?

## Activity Log

### 2026-12-29 implementer (java-jenny): T001 to T005 done

**Files** (all owned): core `OwnerDesk`, `Kiblet`; new `core/access/` (`AccessStore`, `OwnerAccount`, `SignIn`, `AgentKey`, `Fingerprint`) and `AccessValuesTest`; tests `OwnerDeskTest`, `KibletTest`, `OneCallTest`, `ProjectDeskTest`, `DeskFixture`; store-tests `Step`, `Model`, `RandomHistories`, new `AccessStoreContract`, `MemoryAccessStore`, `MemoryAccessStoreTest`; server `build.gradle`, `gradle.lockfile`.

**`./gradlew --offline clean verify`**: green, 88 s (from clean). No failures, no skips. Coverage line/branch in percent:

| Module | Tests (before) | Line | Branch |
|---|---|---|---|
| checks | 140 (140) | 98.9 | 99.1 |
| core | 307 (273) | 99.8 | 100 |
| server | 17 (17) | 97.5 | 95.0 |
| store-sqlite | 155 (155) | 98.1 | 99.5 |
| store-tests | 53 (28) | 99.1 | 98.7 |

**Red first** (new calls and types: compile errors "cannot find symbol" before the code; then planted mistakes, each restored):

| Planted | Red |
|---|---|
| `changeProject` resets public | random histories (step `ChangeProject`, "the projects"), 2 core tests |
| `setPublic` resets the name | 2 core tests |
| `checkStore` reads projects only | `aStoreThatFailsToReadProjectsOrRulesFailsTheCheck` |
| `newPassword` keeps sign-ins | `aNewPasswordEndsEverySignIn` |
| `addSignIn` ignores the hash | `aSignInWithAnOldHashChangesNothing` |
| forgets at exactly 90 days; 89; 91 | `anEarlierSignInIsForgottenOnly...` |
| 13 more in the memory store (removal limit, proof hash and scope, earlier sign-ins lost, keys lost, fingerprints, withdrawal, `makeOwner` without lock) | at least one suite test each |

**Regression coverage**: `aProjectCanBeChanged` became two cases (name and kinds keep public; public keeps name and kinds); both plants above are what it protected. `anUnknownProjectCannotBeChanged` asks both calls. All other old tests changed the call only, assertions unchanged.

**Libraries**: no conflict with Spring Boot's list. The validator asks for Jackson 3.1.8 and gets the list's 3.1.9; `itu` and `snakeyaml-engine` are not in the list. `spring-boot-starter-webmvc-test` not added: no later package names a need.

**Interpretations**
- "about as often": `SetPublic` has its own 5 percent, `ChangeProject` keeps its 5; new-rule proposals go from 12 to 7 percent. Taking the share from answers or `AllowInPublic` left `RuleReplaced` unreached with the fixed seeds.
- Sentence 5 "after its end": the store reads no clock, so a sign-in is gone from `signIn` once `addSignIn` removed it, not before.
- Sentence 6: at most one key and at most one sign-in. The suite does not ask whether a key and a sign-in may share a fingerprint.
- `checkStore` asks as a person named `Kiblet`; nothing is stored, so the name appears nowhere.

### 2026-12-29 Review round 1

Changed: `AccessStoreContract`, `RandomHistories`. `clean verify` green, 72 s: checks 140, core 307, server 17, sqlite 155, store-tests 60 (was 53); no failures, no skips.

Each broken store was built from `MemoryAccessStore` in a scratch copy:

| Broken store | Red test |
|---|---|
| `addSignIn` checks the hash, yields, writes | `noSignInOrProofWithTheOldHashOutlivesANewPasswordAtTheSameMoment`, 20 of 20 runs (20 of 20 on one CPU) |
| `prove` checks, yields, writes back the row it read | the same, 20 of 20 (20 of 20 on one CPU) |
| keeps the earlier record of a running sign-in; looks for taken fingerprints only among earlier ones; both | `anEarlierSignInIsForgottenOnly...` |
| `withdrawKey` withdraws every key of the project | `withdrawingAKeyLeavesTheOtherKeysOfItsProjectAlone` |
| owner remembered per open store | `whatOneOpenStoreChangesAnotherThatWasOpenBeforeSees` |
| removals of `newPassword`, of `addSignIn`, come back on opening | `whatWasRemovedStaysRemovedAfterOpeningAgain` |
| `prove` refuses after the end; keeps the later proof | `theStoreJudgesNoProof` |
| compares only the first or the last 16 digits | `aFingerprintIsComparedAsAWhole` |
| a key and a sign-in may not share a fingerprint | `aKeyAndASignInMayShareAFingerprint` |

The right store: 0 red in 20 runs of the race test (also on one CPU), 0.14 s for the whole suite. The 18 mistakes of the first round are still red.

- Race: 200 rounds, no setting for adapters. Time on a file store is not measured; WP02 sees it. Limit: with no yield between check and write (a few instructions) the memory store was caught only 9 and 12 times of 20, and never on one CPU; more rounds did not make that reliable. A store with two transactions has a far wider gap.
- Fingerprints are now 64 varied digits.
- Random histories: 3 percent `ChangeProject`, 2 percent `SetPublic`, new rules 12 percent again. The fixed-seed test is green, so every act, refusal, state and field is reached (`RuleReplaced` 2, `RuleWithdrawn` 1). `changeProject` resetting public is still red there.
