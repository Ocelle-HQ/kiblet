---
work_package_id: WP05
title: Random histories against a second opinion
dependencies:
- WP03
- WP04
requirement_refs:
- FR-009
- FR-015
- FR-016
- FR-027
- NFR-003
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
subtasks:
- T020
- T021
- T022
- T023
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-store-tests/
create_intent:
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Step.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryRandomHistoriesTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/ModelTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/RandomHistoriesFailureTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteRandomHistoriesTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyRandomHistoriesTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/RandomHistories.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Model.java
- kiblet-store-tests/src/main/java/dev/ocelle/kiblet/store/tests/Step.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/MemoryRandomHistoriesTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/ModelTest.java
- kiblet-store-tests/src/test/java/dev/ocelle/kiblet/store/tests/RandomHistoriesFailureTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/SqliteRandomHistoriesTest.java
- kiblet-store-sqlite/src/test/java/dev/ocelle/kiblet/store/sqlite/WeeklyRandomHistoriesTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP05: Random histories against a second opinion

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

Thousands of random sequences, compared step by step with a small model that someone else wrote from the spec.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decision: PD-9, PD-11. **Do not read the source of the desks (`OwnerDesk`, `ProjectDesk`, `ProposalRules`) before `Model` is finished**; their public methods and Javadoc are enough. The model comes from the spec and [contracts/rules.md](../contracts/rules.md). When both disagree, decide by the spec, and report every case in the Activity Log.

### T020: `Model`

Plain collections, no store, written for reading, not for speed. It may call `TextRules`, which has its own table test, and every `Reason` is compared with `equals`. For each step it gives the expected answer or the expected `Reason`, and for each asker the expected rules.

### T021: `RandomHistories`

An abstract JUnit class like `StoreContract`, with the same `newPlace()`. It makes steps from a seed until at least 20 of them changed the store according to `Model`; refused steps come on top. The steps are: projects made and changed, proposals by persons and agents, for the owner and for projects, new versions with one field changed, links of each kind, both answers, withdrawals, permissions, wrong calls, hidden and made-up ids. It runs them through `Kiblet` and compares after each step with `Model`: the reply or refusal, the owner's rules and history, and every project's rules.

The twin run, the numbering of ids and times, the counters, fixed and fresh seeds, and `-Pseed` are described in PD-9; follow it to the letter. A failure prints the seed of that one sequence, the step, and expected against actual.

### T022: Runs

In `verify`: at least 200 sequences with fresh seeds and one run with a fixed seed, on `MemoryStore` and on SQLite; the SQLite run may use `/dev/shm` when it exists. Weekly: 20,000 on SQLite in a class with the tag `weekly`, which prints its number and fails below it (not with `-Pseed`).

### T023: Planted mistakes

On a scratch copy, plant these, one by one, and show that the random run finds each within the 200 sequences of `verify`: the five mistakes under Reviewer guidance in [WP03](WP03-desks.md), and one in a store. Then switch off the comparison with `Model` and show that the twin run alone finds a leak of another project's data. Repair the generator until this holds. The table goes into the Activity Log.

## Definition of Done

- [ ] 200 sequences of at least 20 changes on SQLite in `verify`; the time is in the Activity Log.
- [ ] A failing run repeats with its printed seed: shown with a planted mistake.
- [ ] One full `./gradlew weekly` of the random part on this machine, with number and time.
- [ ] `./gradlew verify` passes; the module reaches 90 percent with the fixed seed.

## Reviewer guidance

Check that `Model` does not mirror the desks. Repeat two mistakes of T023 and add one leak through a refusal. Look at the counters of the fixed run: is each kind of refusal really reached?

## Activity Log



**Files** (all owned, all new): `Model`, `Step`, `RandomHistories`; tests `ModelTest`, `RandomHistoriesFailureTest`, `MemoryRandomHistoriesTest`, `SqliteRandomHistoriesTest`, `WeeklyRandomHistoriesTest`.

**Gates** (4 CPUs, shared with other agents)

| What | Result |
|---|---|
| `./gradlew --offline verify` | green, 39 s in all |
| Random part in `verify` | SQLite 11 to 13 s (200 fresh) and 5 s (60 fixed); memory about 1 s each |
| `./gradlew --offline weekly` | green, `20000 random histories of at least 20 changes`, 17 min 20 s |
| Coverage of `kiblet-store-tests` | 98.8 % lines, 98.6 % branches; 98.7 % and 98.0 % with the fixed runs and only one fresh history (`-Pseed=1`); 39 tests |

**Red first**

- `:kiblet-store-tests:test --tests '*ModelTest'` against an empty `Model`: `10 tests completed, 10 failed`, for example `expected: <NotAPerson[]> but was: <done>`.
- `--tests '*MemoryRandom*'`, first run: `the waiting proposals ==> expected: ...` (see differences). Then the counters: `never happened ==> expected: <[]> but was: <[refused RuleWithdrawn]>`, later `[refused RuleReplaced, only reach]`. The generator was changed until nothing was missing.
- `*FailureTest` on a scratch copy: without the seed in the message `AssertionFailedError: a random history failed; sorry`; with the seed ignored `expected: <2> but was: <400>`.

**Repeating by seed.** Mistake 5 planted, SQLite: `repeat it with -Pseed=-4345250849982100866`, `step 39 of 47: AnswerVersion`. A new process with that `-Pseed` failed at the same step with the same call.

**Differences between `Model` and the desks: one.** Order of `waitingProposals()`. `Model` took the priority of the rule's version in force, the desk that of the waiting version it lists. PD-2 says only "by priority, then rule id", and each entry shows one version, so the desk is right as I read it; `Model` was corrected, with an example written first. The Javadoc of `OwnerDesk` ("a rule has the priority of its version in force") can be read the other way and could say this. No fault of the desks was found.

**Planted mistakes** (scratch copy, 2,000 fresh histories each on `MemoryStore`; the last column is the chance that 200 histories miss it)

| Mistake | Found in | Missed by 200 |
|---|---|---|
| Replacing checked only at the proposal | 77 | 0.04 % |
| Public filter forgotten: source | 196 | under 0.01 % |
| Public filter forgotten: `replaces` | 79 | 0.03 % |
| Public filter forgotten: `contradicts` | 72 | 0.07 % |
| An outdated version answered | 761 | under 0.01 % |
| Permission kept for the next version | 424 | under 0.01 % |
| Waiting version of a replaced rule left alive | 49 | 0.7 % |
| Memory store loses `REPLACED` | 1,409 | under 0.01 % |
| SQLite store loses the part of a link | run once in `verify` form | found by both runs |
| Extra: "Unchanged" confirms a waiting text of the owner | 28 | 6 % |
| Extra: a hidden kept link is not checked (ruling 4) | 0, also 0 in 60,000 | never found |
| Twin run alone: store gives a project all rules | 1,033 | under 0.01 % |
| Twin run alone: refusal tells of a hidden rule | 49 | 0.7 % |
| Twin run alone: refusal tells of a hidden version in a link | 57 | 0.3 % |

Before the generator was tuned, four of these rows (replacing at the yes, `replaces`, `contradicts`, waiting version alive) were missed by 200 histories with a chance of 2.5 to 10 %. The case of ruling 4 needs about ten fitting changes in a row; the random runs never reach it. Two examples in `ModelTest` prove it for `Model` (third round), those in `ReplacingTest` for the desks.

**Interpretations**

- One compared project for each history, drawn from the seed. All three projects take turns.
- PD-9 leaves out every step made for another project. A rule for all projects that another project proposed is therefore never approved while the twin run would miss it. It is approved in histories where its proposer is the compared project, and the others are then checked against `Model`.
- After a refused step, `rulesInForce()` and `waitingProposals()` are not asked again: `rules()` and `history()` have just shown that nothing changed.
- The weekly run cannot end below its number without failing: it counts the finished histories, asserts the number, and a failure ends it.
- `ReachNotCovered` at a yes is not asked for. `project()` is not compared (ruling 1).
- `Model` was written from the contracts, the public signatures and the Javadoc. The script that dropped the bodies also printed the names of private helpers and their one-line comments. No body was read before `Model` passed its tests and the first random run.

**Second round, asked for by the coordinator before the review**

- **Threads.** `RandomHistories` runs its histories on as many threads as processors, at most four. The first failure ends the run: a thread finishes the history it is in and starts no other. The Javadoc of `newPlace()` says that several threads call it. `SqliteRandomHistoriesTest` has one folder for each thread. The numbers of histories are the same.
- **Red first:** the new test in `RandomHistoriesFailureTest` against the old loop: `the histories run one after the other ==> expected: <true> but was: <false>`. It also checks that each thread stops at the first failure.
- **Same histories:** the fixed run prints exactly the counters that it printed on one thread, on both stores.
- **Repeating by seed:** mistake 5 planted again, SQLite, four threads: `-Pseed=6680719071370671063`, `step 41 of 42`. Two new processes with that seed failed at the same step with the same call and the same first line of the comparison.
- **`OwnerDesk`** (WP03's file, Javadoc only): an entry of a list has the priority of the version it shows.

The machine was not quiet: other agents used it, load 7 to 11 on 4 CPUs. The times before were taken at a load of about 2 to 6, so the gain on a quiet machine should be larger.

| What | One thread | Four threads |
|---|---|---|
| SQLite in `verify`, 200 fresh | 11 to 13 s | 6.9 s |
| SQLite in `verify`, 60 fixed | 5 s | 3.3 s |
| Memory in `verify`, each run | about 1 s | about 1 s |
| `verify` in all | 39 s | 51 s, slowed by the load; green |
| `weekly`, 20,000 histories | 17 min 20 s | 8 min 24 s; green |

**Third round, after review 1**

- **B1.** `ModelTest` has both cases of ruling 4: the old version was never allowed in public, and the version that had the link was never allowed. Both expect `NotInForce(old)`. Shown on a scratch copy of `Model.isKept`: without the whole condition both fail (`12 tests completed, 2 failed`), without one half only its own example fails (`1 failed` each), always with `expected: <NotInForce[...]> but was: <Proposal[...]>`. The earlier test is now `aPublicProjectMayNotNameItsOldVersionOnceItsRuleIsHidden`, which is row 7b. The sentence above about ruling 4 is corrected.
- **N1.** `Model` says "only a person" itself and no longer uses `Owner`. With the check removed from `Owner`, the comparison finds it in 971 of 2,000 histories.
- **N2.** In 20 % of its new versions a project proposes exactly the newest stored content. Still at least 20 changes. The generator draws differently now, so a seed from an earlier round gives another history. The fixed run still reaches everything, with the same counters on both stores; the rarest are `RuleReplaced` 2, `RuleWithdrawn` 2 and `only links` 3.
- **N3.** The Javadoc of `histories()` names the 200 and says that a subclass may ask for more.

The mistakes of T023 measured again with this generator, 2,000 histories each. This replaces the numbers of the table above; the SQLite row was not run again.

| Mistake | Found in | Missed by 200 |
|---|---|---|
| Replacing checked only at the proposal | 91 | under 0.01 % |
| Public filter forgotten: source | 186 | under 0.01 % |
| Public filter forgotten: `replaces` | 66 | 0.1 % |
| Public filter forgotten: `contradicts` | 80 | 0.03 % |
| An outdated version answered | 758 | under 0.01 % |
| Permission kept for the next version | 457 | under 0.01 % |
| Waiting version of a replaced rule left alive | 61 | 0.2 % |
| Memory store loses `REPLACED` | 1,427 | under 0.01 % |
| Extra: "Unchanged" confirms a waiting text of the owner | 47 | 0.9 % |
| Extra: a hidden kept link is not checked (ruling 4) | 0 | never found |
| Twin run alone: store gives a project all rules | 996 | under 0.01 % |
| Twin run alone: refusal tells of a hidden rule | 54 | 0.4 % |
| Twin run alone: refusal tells of a hidden version in a link | 88 | 0.01 % |

Gates: `./gradlew --offline verify --rerun-tasks` green, 39 s at load 2 to 3. In it, SQLite 4.7 s (200 fresh) and 2.2 s (60 fixed), memory 0.7 s and 0.6 s. 42 tests in `kiblet-store-tests`; coverage with `-Pseed=1` 98.5 % lines, 99.0 % branches. The weekly run was not repeated, as agreed.
