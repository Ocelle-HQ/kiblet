---
work_package_id: WP01
title: Short exceptions
dependencies: []
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- C-001
- C-002
- C-003
planning_base_branch: feat/kiblet-short-exceptions
merge_target_branch: feat/kiblet-short-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-short-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-short-exceptions unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-short-exceptions-01MBB8ER
base_commit: 00f4aaeffa3a5220cf9bac14120c4cb3ea46e815
created_at: '2027-01-02T14:35:57.016575+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
- T007
history: []
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AllowedCaseTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Applying.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/GivenExceptions.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Exceptions.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/DriftAnswer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/ProjectDesk.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionsOfAProjectTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ExceptionHistoriesTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ExceptionTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Words.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Parts.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RuleToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ExceptionToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TextsOfAgentsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/WordsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/PartsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/OtherProjectTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AllowedCaseTest.java
- kiblet-server/src/test/resources/agents/tools.json
- docs/agents.md
role: implementer
tags: []
tracker_refs: []
---

# WP01: Short exceptions

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read this file, [spec.md](../spec.md), [plan.md](../plan.md), [contracts/tools.md](../contracts/tools.md), and in [tasks.md](../tasks.md) the hand-back points and the table of tests that change.

## Objective

`get_rules` gives a number behind a rule instead of up to ten cases. An agent whose case was allowed still finds it, however it asks. The check of a character is cheap.

## Branch Strategy

Planning and merge branch: `feat/kiblet-short-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- SonarQube refuses any new finding. Short, plain code in the way of its neighbours. Comments only where the reason is not visible. Plain English.
- The words are those of the contract, to the letter. An existing test changes only as the table in tasks.md says.
- While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.

## Subtasks

### T001 The core counts and chooses

- `Applying.exceptions()` becomes `Map<VersionId, Integer>`; `GivenExceptions` goes away.
- `DriftAnswer.InForce`: `nearby` and `others` in place of `moreElsewhere`, as the contract defines them. Same version, approved now.
- `ProjectDesk.exceptionsThatCount(version, work, place)`, each optional. Work and place are compared with the methods of `Case`, not with new ones. The newest first. Its comment says what it refuses.
- Tests: each row of the contract; an order with more than 100; the model of `ExceptionHistoriesTest` also works out the numbers, *nearby*, *others* and the three filters.

### T002 The check of a character

- `Words.visible` uses `TextRules.isRefused`, `isDefaultIgnorable` and `isInvisible` (PD-4). The map, `kindOf` and `isRefused` of `Words` go away as far as nothing needs them. Nothing static and nothing that outlives the call takes their place.
- Test: every code point, once as `c + "x"` and once between joiners as `"\u200d\u200d" + c + "\u200dx"`, compared with what `TextRules.check` says about these texts, as the old code asked. Show that the test fails if any one of the three predicates is left out.

### T003 `get_rules` and `report_drift`

- The sentences of the contract, in the singular too. The beginning stands in every part if any rule of the whole answer has an exception, and never otherwise. Without exceptions both tools answer as before, character for character.
- Tests: whole answers. `get_rules` is the same for short and for the longest texts (`issue 25, criterion 1`). At most 150 characters behind a rule and 700 at the beginning. The longest answers to a drift report stay within 1,200, built from withdrawn requests, which have the longest word, and with a number of four digits put in for each `<n>` and `<k>`, as the contract counts.

### T004 `get_exceptions` and the parts of an answer

- The three arguments of the contract, `tools.json` with them, the words for an empty answer and for the newest 100.
- `Parts` makes an entry when it needs it, and does not join all of them (PD-5). `Parts.of` keeps its form; the value for the next part stays as it is: `PartsTest` passes unchanged.
- Tests: each argument alone and together; a made-up version, one of another project, an ended one, a text that is no identifier, and another spelling give the same words; an old one after more than 100 requests; the longest work, place and wrong in characters of two units: each entry whole, each part at most 24,000 characters.

### T005 Projects apart, and the sessions of agents

- `Twins` and `TwinsTest` as PD-6 says (`issue 25, criterion 3`). A leak must not hide because the shop has nothing of its own, so in both servers:
  - in a story of its own, after the shop became public, the shop has approved exceptions from the same rule for all projects, before and after those of the other project; the four looks of today keep every assertion. It has more than 10 for one case, some *nearby*, some *others*, and enough for two parts of `get_exceptions` without and with each filter;
  - the hidden ones, those of the other project and those from before the shop became public, lie at the same case, at the same place for other work, for the same work at another place, and elsewhere;
  - asked are `get_rules`, `report_drift` and `get_exceptions` with each argument alone and all together, every part, also with the values of the hidden ones.
  - Planted leaks that must be found: the number of `get_rules`, *nearby* and *others*, and each of the three filters.
- `OtherProjectTest` counts the text arguments of all tools: three more.
- `AllowedCaseTest` (`issue 25, criterion 2`): agents that read `get_rules` without arguments and then make only the calls that the words name. Each finds its exception: same spelling; same spelling and beyond the newest 10 of its case; other place; other work; both other; both other while something else is allowed for the exact case; both other while more than 10 are allowed for the exact case; older than 100 requests and written in another way; may only read; an old break. The test reads from the last answer the name of the next tool and each argument that the answer names, so it fails if a sentence no longer names them; the arguments of `report_drift` come from its description in `tools.json`. Show it red without NEARBY and without OTHERS.

### T006 The guide

- `docs/agents.md`: the lines about `get_rules` and about an exception that stays behind its rule are no longer true, nor is the line that the answer for an allowed break begins with "Send the work back, unless". Say what an agent sees, how it finds its case, the three arguments, that another spelling must be looked for, that an agent can miss the sentence, and that thousands of exceptions at one file make a case hard to find. Short.

### T007 The measurements

- With a program that is not committed: the shapes S1 to S7 of research.md, size and time, before (`main` at `eaae581`) and after; the longest Chinese texts against short Latin ones (NFR-002); one drift report and `get_exceptions` with only the version, 5,000 of the longest; four of these calls at once over the port of the packaged server with `-Xmx256m`, a SQLite file and full-length texts of different characters outside the first plane, which need the most memory (NFR-004); the character check alone, old and new. Put the tables in the Activity Log, with the machine and what was not measured. The orchestrator moves them to research.md.

## Definition of Done

- Every requirement of the front matter has a test or a number in the log.
- `./gradlew verify` is green; no file beyond the list.

## Reviewer guidance

Play an agent whose case was allowed, with histories of your own. Look for a sentence that reads as a pass. Plant a number of another project. Count the longest answers yourself.

## Activity Log

### java-jenny: implementation, 2027-01-02

**Open, hand-back H-1: NFR-002 is not met.** With every stored text at full length, `get_rules` takes 2.8 times as long as with short Latin texts (about 112 ms against 40 ms; at most 2 is asked). The time is spent in `rulesFor` alone (103 to 117 ms against 38 ms): the store reads 5,000 requests with their texts, only to count them. A count without the texts needs the storage port, which this package may not change. Nothing was chosen.

**Files changed**

- Core: `Applying`, `DriftAnswer`, `Exceptions`, `ProjectDesk`, `TextRules`; `GivenExceptions` deleted. Tests: `ExceptionsTest`, `ExceptionsOfAProjectTest`, `ExceptionHistoriesTest`, `ValuesTest`.
- Server: `ExceptionTools`, `Parts`, `RuleTools`, `Words`. Tests: `ExceptionToolsTest`, `RuleToolsTest`, `TextsOfAgentsTest`, `WordsTest`, `OtherProjectTest`, `Twins`, `TwinsTest`, new `AllowedCaseTest`, `tools.json`. `PartsTest`, `ToolListTest`, `QuotedTest` unchanged.
- `docs/agents.md`.

**Gates**

`./gradlew verify` from the lane: `BUILD SUCCESSFUL in 5m 20s`, 70 actionable tasks (41 executed, 29 up to date), ended 16:17:05 UTC. Tests failed 0: checks 157, core 2223, server 1483, source-git 129, source-tests 21, store-sqlite 494, store-tests 308. The Sonar analysis was not run.

**Red first**

- Core, with stubs: 104 tests, 9 failed, each on an assertion about counts, `nearby`/`others` or the new list.
- Server, before the words were written: 302 agent tests, 25 failed on the missing sentences, numbers, arguments and their count.
- `AllowedCaseTest` with the line for what is nearby removed: 2 fail. With the line for the others removed: 3 fail.
- Twins: six planted leaks (number of `get_rules`, nearby, others, filter by version, work, place) each end in a `Difference`.
- `WordsTest.everyCharacterIsShownAsTheCoreJudgesIt` passes on the old `Words` and fails with each of the three predicates left out.

**Regression evidence for changed assertions** (each regression put in on a copy, the named test failed on the intended assertion, restored)

| What was protected | Regression put in | Failed |
|---|---|---|
| exceptions newest first | list reversed | `ExceptionsOfAProjectTest`, 3 tests |
| only what counts now | every state counted | `rulesComeWithTheirExceptionsAndNothingElse` |
| the others beyond 10 are counted | count capped at 10 | `moreThanAHundred...` |
| what is not shown at this place | nearby counts those shown; forgets the place; others counts all | `ExceptionsTest` and `ExceptionHistoriesTest`, each |
| whole drift answers | other-work list, "n more" of the asked list dropped; "more" one short; "only these" said wrongly | `ExceptionToolsTest`, each |
| each part within its limit | entry lengths not added | `PartsTest`, `aLongListComesInParts` |
| the sentence behind the rule, in the same entry | left out; capped at 10; as its own entry | `RuleToolsTest`, each |
| agent text only in quoted lines | a line with `> ` behind a rule; a work unquoted in the list | `TextsOfAgentsTest` |
| longest drift answer | sentence lengthened | `it has 1232` |
| an identifier of another project is like a made-up one | SQLite reads requests of all projects | `OtherProjectTest`, at `get_exceptions request` |

`ValuesTest` lost one line with the deleted record; there is nothing left for it to protect. In `OtherProjectTest` only the number of calls grew, by the three new arguments.

**Measurements**

One machine, 4 CPUs, 15 GB, Java 25, SQLite file. 100 rules, 5,000 approved requests (S7: 100). Before is `eaae581`. Characters and parts of the whole `get_rules` answer; ms for the first part, median of 5.

| Shape | Before: characters / parts / ms | After: characters / parts / ms |
|---|---|---|
| no requests | 44,352 / 3 / 4 | 44,352 / 3 / 4 |
| S1 short, spread | 218,020 / 12 / 51 | 60,331 / 3 / 47 |
| S2 one rule | 46,083 / 3 / 41 | 46,275 / 3 / 43 |
| S3 longest Latin | 861,547 / 50 / 85 | 60,331 / 3 / 42 |
| S4 longest Chinese | 861,547 / 50 / 8,274 | 60,331 / 3 / 86 |
| S5 one file | 207,680 / 12 / 58 | 60,331 / 3 / 40 |
| S6 one file, longest | 861,547 / 50 / 6,916 | 60,331 / 3 / 92 |
| S7 one for each rule | 96,784 / 5 / 5 | 60,131 / 3 / 7 |

NFR-002, median of 31 after 20 warm-up calls, three rounds:

| Texts | `get_rules` ms | of it `rulesFor` ms |
|---|---|---|
| short Latin | 38 to 40 | 38 |
| longest Chinese work and place, short wrong | 87 to 91 | 81 to 84 |
| all longest Chinese | 104 to 114 | 103 to 117 |

Longest texts outside the first plane, all 5,000 on one rule:

| | Before | After |
|---|---|---|
| one drift report | 232 ms (88 characters) | 348 to 520 ms (435 characters) |
| first part of `get_exceptions` | 1,738 ms (newest 100) | 1,203 ms (all 5,000 of the version) |

NFR-004: packaged server, `-Xmx256m`, that file. Four `get_exceptions` with only the version at once, three times: all answered, 0.7 to 1.3 s each, no `OutOfMemoryError`, health up afterwards, peak resident memory of the process 489 MB.

Character check alone, 6,000,000 code points of long Chinese texts: old 65,192 ms; the three predicates as they were 9,583 ms; with the loop below 571 ms.

Not measured: a walk through all parts of the longest list (7 entries in the first part, so some hundred parts, each building all entries again); four drift reports at once; another machine.

**Interpretations and choices**

1. Beyond PD-4: `TextRules.isDefaultIgnorable` is now a plain loop over the ordered ranges, not a stream. With the stream one part of the longest list took 10,205 ms (1,203 ms now). Old and new compared for every code point: no difference (4,174 ignorable). 48 core tests fail when a bound is off by one.
2. The two new lines at the head of `get_exceptions` stand as lines of their own before the sentence about `> `.
3. With `request`, the arguments `version`, `work` and `place` are not looked at. A `version` that is no identifier gives the answer for "nothing fits".
4. "There is 1 more for this work and place, and n others" goes on with "they allow nothing".
5. A single exception for other work at the same place is reached by its identifier, as the other-work list says. The line "Not shown" comes only when more are there than that list shows.
6. The new look of `TwinsTest` does not replay requests and reports: the replay runs into the limit of 3 waiting requests, and the four older looks cover it.

### java-jenny: round 2 after review, 2027-01-02

**Files changed:** `kiblet-core` `Exceptions.java` and `ExceptionsOfAProjectTest.java`. Both points of the review are done.

1. `thatCount` brings the named work and place into their compared form once, with `comparedWork()` and `comparedPlace()`. No new comparing rule, no new limit.
2. `inForce` brings the case of the report, and of each request of the version, into the compared form once. It reads about as before, with a small record of a request and its compared case.

**Gates:** `./gradlew verify` from the lane: `BUILD SUCCESSFUL in 4m 26s`, 70 actionable tasks (38 executed, 32 up to date), ended 16:49:44 UTC. Tests failed 0: checks 157, core 2224, server 1483, source-git 129, source-tests 21, store-sqlite 494, store-tests 308.

**Test:** no existing assertion changed. There was no test with a very long `work` and `place`; new is `aVeryLongWorkAndPlaceAreComparedAsShortOnesAre` (rows of white space around and, in the work, inside; inside a place a row stays as it is). The answers do not change, so it passes before and after. With the named texts left as written (regression put in on a copy) it fails, as does `theExceptionsThatCountFitAllThatIsGiven`; restored.

**Measured** on the packaged server over the port, `-Xmx256m`, SQLite file, same machine as round 1. `work` and `place` are `"ab "` 16,600 times; 5,000 exceptions with short texts over 100 rules. Three rounds each, ms. "Meanwhile" is `get_rules` of another project, without rules, slowest call of the round (alone: 8 ms).

| `get_exceptions` with | At once | Call before | Call after | Meanwhile before | Meanwhile after |
|---|---|---|---|---|---|
| long work | 1 | 3,539 to 4,340 | 36 to 62 | 3,515 to 4,313 | 13 to 35 |
| long work | 4 | 15,492 to 17,092 | 135 to 183 | 8,125 to 17,065 | 97 to 106 |
| long place | 1 | 91 to 105 | 35 to 50 | 64 to 80 | 9 to 25 |
| long place | 4 | 325 to 354 | 121 to 135 | 297 to 322 | 90 to 104 |

Drift report, 5,000 requests with the longest texts on one rule, median of 31, two runs each: before 244 and 246 ms, after 125 and 123 ms.

"Before" is the jar of the round 1 code. Not run: the Sonar analysis, CI, the other measurements of round 1 (NFR-002, the shapes, NFR-004 again), a second machine.
