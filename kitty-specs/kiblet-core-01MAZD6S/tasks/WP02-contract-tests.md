---
work_package_id: WP02
title: Contract tests and a store in memory
dependencies:
- WP01
requirement_refs:
- FR-018
- FR-019
- FR-020
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-tests/
create_intent:
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Samples.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryStoreTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
execution_mode: code_change
model: sonnet
owned_files:
- sonar-project.properties
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/StoreContract.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/MemoryStore.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Samples.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryStoreTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStoresTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/BrokenStores.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: Contract tests and a store in memory

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

A library that says what a store must do, proves it with a store in memory, and notices seven kinds of broken stores.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

### T006: `StoreContract`

An abstract JUnit class. The adapter implements one method, `protected abstract Supplier<Store> newPlace()`: a new empty place; each `get()` opens the store at that place, so a second `get()` after closing finds the same data. Write at least one test for each sentence marked *shared* in [contracts/store-port.md](../contracts/store-port.md), named after what it proves. In particular:

- Every kind of act, stored and read back after opening again: every field of every entry, every effect, every kind of link, text at its limits (10,000 characters, tab, line feed, U+200D, a character outside the basic plane). Times go back once in this history; the order added and the states do not change.
- A change that throws after one `add` and after several: nothing is stored, and exactly that exception arrives.
- Two changes at once: the first waits inside its function, with a time limit, while the second starts. The second may not run its function before the first is stored, and each function runs once.
- One moment: a question that reads twice, with a change between by another thread, sees the same both times. The change may wait or not; the test must work for both.
- `ProjectView`: projects A and B, one public, rules for A, B and all, a rule moved from B to A, versions left out; all three yes-or-no facts, each true and false.
- Calls inside calls and after closing are refused. Orders are not checked except for `history()`.

Every history the contract writes is one the desks could make: an entry names only projects, rules and versions added before it, the numbers of a rule are 1, 2, 3, and a version gets one answer and one permission at most. A store may refuse any other history. Text is the exception (sentence 8): text that the desks refuse today, such as U+200B or 10,001 characters, comes back as given. Not an unpaired surrogate, which SQLite changes.

Tests never sleep as proof and have time limits. A failure says what is wrong in words.

### T007: `MemoryStore`

Keeps the list of entries and builds every view from it. It returns projects, rules and versions in reverse order, so that a core that forgets to sort fails. It says in its Javadoc that it keeps nothing after the process ends. It is also what the core's own tests use. A place is an object that holds the entries.

### T008: Broken stores

Each wraps or changes `MemoryStore` as little as possible: forgets the history; keeps half a change after an exception; forgets links; mixes projects; loses an effect; answers one question from two moments; runs two changes at once. `BrokenStoresTest` runs `StoreContract` against each with `junit-platform-testkit` and checks which tests failed and why, not only that some did. The contract run against a broken store must not be picked up as a normal test of the module.

### T009: Sonar

Add both folders of this module to `sonar-project.properties`: sources, tests, binaries, test binaries, coverage report.

## Definition of Done

- [ ] `./gradlew verify` passes; the module reaches 90 percent.
- [ ] A table in the Activity Log: each shared sentence, its tests, and the broken store or planted mistake that makes them red.
- [ ] Each of the seven broken stores fails for its named reason, in under 10 seconds together.

## Reviewer guidance

Weaken `MemoryStore` in ways the seven do not cover (wrong number, time cut to seconds, permission kept for a newer version, `firstProposedByAsker` from the newest version) and see whether the contract notices. Run the two tests with threads 200 times.

## Activity Log


### Implementation (java-jenny)

Files: new in `kiblet-store-tests/src`: `StoreContract`, `MemoryStore`, `Samples` (main), `MemoryStoreTest`, `BrokenStores`, `BrokenStoresTest` (test). Changed: `sonar-project.properties`. No build file or lock file changed.

Gates: `./gradlew --offline verify --rerun-tasks` green in 25 s. Module: 97.5 % lines, 100 % branches. 16 contract tests, 1 more for the reverse order, 7 for the broken stores (7.0 s together). Gradle also lists the 16 tests of the disabled broken-store class as skipped. `MemoryStoreTest` and `BrokenStoresTest` run 100 times in one JVM: 0 failures.

Red first:
- `:kiblet-store-tests:test` with a `MemoryStore` that only throws: `17 tests completed, 17 failed` (`UnsupportedOperationException: not built yet`).
- `:kiblet-store-tests:test` with empty expectations in `BrokenStoresTest`: all 7 failed with `other tests failed:` and the tests of their own sentence.
- `:kiblet-checks:test` before T009: `sonarKnowsEverySourceFolder() FAILED`, the two new folders missing.

Shared sentences (planted = a mistake put into a copy of `MemoryStore`; every one made the named tests red):

| Sentence | Tests | Broken store or planted mistake |
|---|---|---|
| 1 whole or nothing, same exception | the three `...ThatThrows...StoresNothing` | keeps half a change |
| 2 seen later, also after reopening | `aStoredChangeIsSeenByEveryLaterCall...` | forgets the history |
| 4 one after the other, once, reads its own | `aChangeReadsWhatItHasAdded...`, `aChangeOfTheOwnerSeesStatesAndAnswers...`, the two `...RunOneAfterTheOther`, the write after a throw in two `...ThatThrows...` | runs two changes at once; planted: project changes not locked, owner change shows every version as waiting, no owner change after a failed one |
| 5 one moment | the two `everythingOneQuestion...` | answers from two moments |
| 6 view of a project, in a question and in a change | `aProjectSeesOnlyVersionsForIt...` | mixes projects; planted: permission kept for a newer version, `firstProposedByAsker` from the newest version, `everInForce` from visible versions or current state, left out never reported, proposed by asker lost, rule without a visible version listed; only in a change: rules of all projects, nothing left out, `project()` empty, another project |
| 7 views from the entries | `everyKindOfAct...`, `aProjectSeesItself...`, `aChangeOfTheOwnerSeesStatesAndAnswers...` | forgets links, loses an effect; planted: wrong number, state by newest time, history sorted by time, answer also for replaced, project from first entry, first owner as every owner, one of two replaced or outdated kept (stored act, or state only), permission given by the proposer |
| 8 text and milliseconds | `everyKindOfAct...`, `textThatTheCoreRefusesToday...` | planted: time cut to seconds, text trimmed, priority lost, link order reversed |
| 9 nested, closed, other thread | `aCallFromInsideACall...`, `aCallAfterClosing...`, `aCallFromAnotherThread...` | planted: nested not refused, closed not checked, other thread refused |

Interpretations:
- A call that may be held back (second change, change during a question) is waited for 200 ms. A correct store passes at any speed; a longer wait would push the seven broken stores towards 10 s.
- The broken-store class is enabled only while `BrokenStoresTest` runs it, so no build change is needed.
- Six broken stores wrap `MemoryStore`; the one that runs two changes at once is a `MemoryStore` with a lock that never waits, through a package-private constructor of `Place`.
- The history of `everyKindOfAct...` keeps the three rules of the task about names, numbers and answers, not every check of the desks on reach.

### Review round 1

Changed: `StoreContract`, `BrokenStoresTest`, `kiblet-store-tests/build.gradle`. `MemoryStore` unchanged.

- B1: a project's view and `project()` are compared in a question and in a change; a new test reads states and answers inside an owner's change, before and after its own approval.
- B2, N5: the history of `everyKindOfAct...` has one approval with two replaced and two outdated versions; a part replaces nothing, and every whole replacement covers the reach.
- N1: the test of calls after closing opens the store again, so only one `close()` is made on a closed store.
- N2: another person allows the public version. N3: a change follows one that threw, for the owner and for a project.
- N4: the exclude line in `build.gradle`; `@EnabledIf` removed. No test is skipped.

Red first: `:kiblet-store-tests:test` after the new assertions, before the expected failures of `BrokenStoresTest` were updated: `25 tests completed, 3 failed`.
The nine missed mistakes of the review, planted again in a copy of `MemoryStore` (the two "only one kept" in both forms): every one red, "no owner change after a failed one" in the form that outlasts opening again. A store whose second `close()` throws: green.
`MemoryStoreTest` and `BrokenStoresTest` 20 times: 0 failures. `verify --rerun-tasks` green in 24 s; module 97.7 % lines, 100 % branches; 18 and 7 tests (7.0 s for the broken stores), 0 skipped. This replaces the counts above, the remark on skipped tests and the last two interpretations about the enabled class and the reach.

### Review round 2

Changed: `StoreContract` only.
- R1: the test of an owner's change that throws after several acts makes the next change on the same open store. A copy of `MemoryStore` that refuses owner changes after a failed one until it is opened again: `18 tests completed, 1 failed` (`anOwnerChangeThatThrowsAfterSeveralActsStoresNothing`). The same test in the one-act case stays, since `BrokenStoresTest` expects it.
- R2: versions 22 and 23 of `everyKindOfAct...` have different texts.
`verify --rerun-tasks` green.
