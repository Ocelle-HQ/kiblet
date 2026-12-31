---
work_package_id: WP06
title: The whole path
dependencies:
- WP04
- WP05
requirement_refs:
- FR-014
- FR-017
- FR-018
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- NFR-005
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
subtasks:
- T031
- T032
- T033
- T034
- T035
- T036
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/test/java/dev/ocelle/kiblet/server/
create_intent:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AtOnceTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AtOnceTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/Twins.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/TwinsTest.java
- docs/operating.md
- README.md
role: implementer
tags: []
tracker_refs: []
---

# WP06: The whole path

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

It is shown on the whole server that projects stay apart, that equal calls at once store one, and that the numbers hold. The guides lead from a fresh server to an exception.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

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

Decisions: PD-10 to PD-14. Spec: FR-014, FR-018, NFR-001 to NFR-004, SC-001 to SC-006, story 6.

## Subtasks

### T031: The twins

The story with four looks of PD-14, and one planted leak for each new tool. The hidden reports and requests are about a version that the shop gets too, and are stored through the desks, so they do not count for the limit of its key. A method of its own, which `repeatWhatIsHidden` and each of the four looks call, sends, letter by letter, the version, work, place and texts of one hidden report and one hidden request of the other project, and of the shop from before it became public, to `report_drift` and `request_exception`; the first time, both are answered as new. It sends every hidden identifier as `version` to both tools and as `request` to `get_exceptions`.

### T032: At once

SC-004 in 20 threads through the core on SQLite: 20 equal requests, 20 equal reports, 20 for one break with different reasons, 20 for one case with different breaks. And a yes and a no at once for one request: one is stored, the other is refused and told which.

### T033: Measurements

A throwaway program fills a database as NFR-002 says. A server with 256 MB starts and answers every question once. `get_rules` against the jar of `main`: at most 50 ms more. `verify` against `main`: at most 45 s more. Numbers, computer and commands go into the log. If one does not hold: hand back.

### T034: Guides

`docs/operating.md`: limits, a backup before the upgrade and how to go back, a restore brings back withdrawn exceptions, what a key's limit still counts after a project became public. `docs/agents.md`: two lines for the text of the team, a part *Exceptions*, limits, which tools change something. `README.md`: what is new, in a sentence or two.

### T035: With a real client

A real MCP client (one that worked in the table of T023 in `kitty-specs/kiblet-agents-01MB0V5J/tasks/WP06-apart-clients-guide.md`) against the packaged jar: report, ask, `get_exceptions`, yes by hand, report again, `get_rules`. An agent that sees only the tools gets three made-up tasks: a break with an exception, a second break at the same place, another pull request. Its answers go into the log, word for word where it goes wrong. Then start the jar on a copy of `kiblet-store-sqlite/src/test/resources/databases/main.sqlite`, with an owner and a key of that project made for this run, and call `get_rules`: the rule whose source has a line end is there (issue 21, criterion 3).

### T036: Every criterion

A table in the log: each criterion of issue 9 and of issue 21 with the test or the run that proves it.

## Definition of Done

- [ ] The four numbers are measured, not guessed.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Run the twins with a leak of your own. Check three numbers again. Follow each changed guide once.

## Activity Log

### Implementer run, WP06 (T031 to T036)
- Files: `agents/AtOnceTest.java` (new), `agents/Twins.java`, `agents/TwinsTest.java`, `docs/operating.md`, `README.md`, `docs/agents.md` (shared table), `agents/WindowTest.java` (asked for by the reviews). No `src/main` change, no existing assertion changed or removed.
- Red first, `:kiblet-server:test --tests ...`, each mutation taken out again:
  - planted leaks, one per new tool, all `Twins$Difference` (report_drift "stored already"; request_exception "20 requests that wait"; get_exceptions "Not yours").
  - in product code, the four looks: no public cut-off for requests (differs at get_rules); none for reports ("stored already"); replacement through a hidden link (differs at report_drift).
  - AtOnce with each look moved out of its change, 3 of 3 runs: `Waits=2` for equal requests and for other reasons, several `NEW` reports, yes and no `StoreFailed`; `Waits=4/5` for other breaks. 20 rounds, because one round passed by chance.
  - Window without `synchronized` on `take`: `expected: <2> but was: <20>`.
- T033, one computer: 4 processors (Xeon 2.10 GHz), 15 GB, Linux, Java 25.0.5. Nothing else ran while a time was taken.
  - Data, filled in 11 s by a scratch program through the store port: 3,000 approved rules for all, 10 projects with 125 longest proposals each (not Latin), 10,200 requests (20 waiting, 1,000 answered per project), 100,000 drift reports.
  - The `-Xmx256m`, longest-entry and client runs written here first used a jar built while the AtOnce plants were in: they do not count. New results below.
  - NFR-003: get_rules, both servers up, calls alternating, 200 pairs, 4 runs: lane minus main median +15, +14, +9, +5 ms (limit 50). Earlier runs in turn gave -3 to +53 ms: drift between runs.
  - NFR-004: `./gradlew --offline --no-daemon --rerun-tasks verify`, main (`git archive 1a93c75`) then lane: 209.9 s and 239.1 s (+29), 216.5 s and 255.6 s (+39); limit 45. For main without `checkOpenApiChanges` (no origin/main in an archive); `git init` in that scratch copy only, for `git ls-files`.
- Gates: `verify` green, 3358 tests, 1 skipped. Line/branch %: checks 98.9/99.1, core 99.8/96.7, server 98.6/96.4, source-git 96.3/96.0, source-tests 100/97.6, store-sqlite 98.1/99.0, store-tests 99.5/98.8.
- Guides: upgrade and go-back steps followed with both jars; the old jar refuses the new database ("has layout 3 ... knows only up to 2").
- T035, copy of `main.sqlite` (issue 21): both rules given; for the project made private again the source shows as `Source: docs/adr/0001-logs.md` / `  decision 1`.

| Criterion | Proof |
|---|---|
| 9.1 report in force stored, send back | ExceptionsOfAProjectTest.aReportIsStoredAsWrittenWithTheKeyAndTheTime; ExceptionToolsTest.aBreakOfARuleInForceGoesBack |
| 9.2 proposed, rejected, withdrawn do not count | ExceptionToolsTest.aProposalDoesNotCount, aVersionThatCountedBeforeLeadsToWhatCountsNow; ExceptionsTest.anOwnProposalHasTheStateThatTheProjectSees |
| 9.3 old version gives the one in force | ExceptionsTest.anOldVersionLeadsToTheOneThatCounts |
| 9.4 hidden rule as made up | ExceptionsTest.aPublicProjectIsNotLedThroughAHiddenRule; TwinsTest.whatIsHiddenChangesNoAnswer |
| 9.5 no reason or case refused | ExceptionToolsTest.aMistakeInTheArgumentsSaysWhatItMeans, aTextThatIsRefusedLeavesTheRuleInForce; ToolListTest |
| 9.6 waiting, rejected never shown as exception | RuleToolsTest.theExceptionsOfARuleStandBehindIt, whatIsNoExceptionNowIsNotThere |
| 9.7 yes for case 1 not for case 2 | ExceptionsTest.anExceptionForCase1AllowsNothingInCase2; ExceptionHistoriesTest; client run, third task |
| 9.8 new version, old exception not shown | ExceptionsOfAProjectTest.anExceptionEndsWithItsVersion |
| 9.9 no agent key answers | ExceptionAddressesTest.anAgentKeyIsRefusedAtAllSix; EveryAddressTest; ToolListTest |
| 9.10 project B sees nothing, no count | ExceptionsOfAProjectTest.anotherProjectLearnsNothing; TwinsTest four looks |
| 9.11 crash leaves waiting or complete | ExceptionRecordsCrashTest |
| 9.12 OpenAPI breaks nobody | checkOpenApiChanges in verify; ApprovingAppTest; RepeatsTest |
| 9.13 run of issue 1 from a fresh server | the run of the epic, recorded in reviews/epic-run.md (not written by this package) |
| 21.1 no value looks like a rule | RuleToolsTest.noLineOfAValueLooksLikeARuleOrLikeKiblet, everyValueOfARuleIsIndentedAfterEveryLineEnd, aKindOfWorkWithALineEndCannotExist |
| 21.2 the same for texts of an exception | TextsOfAgentsTest.whatAnAgentWroteStandsOnlyInQuotedLines |
| 21.3 stored rule still given | run on the copy of main.sqlite above, by hand; UpgradeTest shows the same for what the owner reads |

### After review cycle 1 and the run of the epic
- Jar rebuilt from the lane with no plant (`git diff`: src/main differs only in ExceptionTools, the F6 words). The first runs used a jar with planted errors; these replace them. My get_rules times (+15, +14, +9, +5 ms) and the first run on main.sqlite also used that jar and were not repeated by me; the reviewer repeated both with a clean jar, and both hold.
  - `-Xmx256m`, 2 runs each, lane and main on its own full database, every tool and owner list, no OutOfMemoryError. Peak resident: lane 495 and 489 MB, main 449 and 490 MB (reviewer, lane: 502). get_rules all parts: lane 113 in 63 and 61 s, main 104 in 55 and 59 s.
  - Longest entry, 128,404 characters: 1, 4, 8, 20 calls all answered, slowest 11.7 s, peak 448 MB (reviewer: 14.6 s, 420 MB).
  - SDK 1.32.3: eight tools; report "Send the work back"; request waits; yes by hand 200; report again shows what was allowed; get_rules shows the exception.
  - Agent, three fresh sessions: allowed break "let pass"; second break at the same place "send back"; other pull request "send back".
  - Not repeated, mine / reviewer: get_rules lane minus main +15,+14,+9,+5 / +16,+28,+23,0 ms; verify main 210,217 / 213,220 s, lane before review 239,256 / 233,258 s.
- Twins compare the error mark. Plant "same words without it" for a stored version in the public project only: 14 of 77 red; without comparing the mark 1. The new planted leak is red only with the comparison.
- get_proposals is in the four looks (one line): red with its answer turned round, green without the line. `.limit(20)`; the shop's 20 waiting requests are now filled after its other hidden items, so those are among the first. The reviewer found that 20 left out the last of 26 identifiers; it is `.limit(30)` now.
- F6: `request_exception` for an unknown version ends "ask again" (red first). Changed assertion in `anUnknownVersionIsNoPass`: it protects that the answer is no pass and says what next; "report again" for a request fails it. contracts/tools.md still says "the words above".
- Guides F1-F5, F7, F8, F10, F11; F9 left (would not be shorter). Tried: piped read; withdrawal without proof 200, approval 403; `--allowedTools` line (a tool not named is refused); Ctrl+C and start reads the settings; new commit seen after 300 s; repeat "stored already", one entry.
- F11: an agent tool asks `server/discover`, gets -32601, then goes on with `initialize`.
- Gates: `verify` green, 246 s (one run), 3359 tests, 1 skipped. Line/branch %: as above, store-tests branch 98.9.
