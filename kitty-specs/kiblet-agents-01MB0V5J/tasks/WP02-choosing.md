---
work_package_id: WP02
title: Which rules apply
dependencies:
- WP01
requirement_refs:
- FR-001
- FR-002
- FR-003
- NFR-005
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T005
- T006
- T007
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/src/main/java/dev/ocelle/kiblet/core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Work.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Applying.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/PathPattern.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/PathPatternTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApplyingTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Work.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Applying.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/PathPattern.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/PathPatternTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ApplyingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OneCallTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: Which rules apply

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

`ProjectDesk.rulesFor(Work)` says which rules apply to kinds of work and files, and never leaves one out in doubt.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

[contracts/choosing.md](../contracts/choosing.md) completely; the spec's "Which rules apply", FR-001 to FR-003; plan PD-1.

## Subtasks

**T005 `PathPattern`.** Section 3 word for word. The table there is the test: copy its rows in the same order, each with the number of its rule. (Not read from the file: the test must not depend on a mission's folder.) For each of the rules 1 to 7, the comma and the limit of 4,000 characters, one planted mistake that turns a row red.
The divided pattern is reused: once for each call, not for each file. No regular expression over the whole pattern, no recursion over parts, no time that grows faster than the product of the lengths. The worst-case test: 4,000 characters, 50 parts, 200 files of 1,000 characters, and one more of each; it fails only above ten seconds. Write the measured time into the log.

**T006 `Work` and `Applying`.** `Applying` holds the project's kinds, for each of the two lists what could not be used and why (as data, no sentences: the words are the server's), and the rules in the order of `rules()`. Section 1: each row of the table, each reason why a file cannot be used, the limits at their edge, the first three entries cut after 200 characters, never inside a character. A null list or null entry is refused like in the other values of the core.

**T007 `rulesFor`.** One question to the store; the filter runs after it. Every row of section 2, each with a rule that is given and one that is left out where the row allows it; a rule for all projects with a kind that this project does not have; a public project; `OneCallTest` gets its line. In `RandomHistories` a check: with nothing named `rulesFor` equals `rules()`; with something named, what is left out is exactly what a second, simple reading of section 2 in the test leaves out (without `PathPattern`: use rules and files where equality is enough).

## Done when

`./gradlew verify` is green, coverage of new code at least 90 percent, each planted mistake is in the log.

## Activity Log

- 2026-12-30, implementer (java-jenny), T005 to T007, lane worktree, not committed.
  - Files: new `Work`, `Applying`, `PathPattern`, `ApplyingTest`, `PathPatternTest`; changed `ProjectDesk` (`rulesFor`, private record `Gets`), `OneCallTest` (one line), `RandomHistories` (check of `rulesFor`).
  - `./gradlew verify`: BUILD SUCCESSFUL, 2,488 tests, 0 failed, 1 skipped. A full run took 1:59 and 1:50 (4 processors). New classes: all lines and branches covered (`PathPattern` 102 branches, `Applying` 52).
  - Red first: tests against stubs, `./gradlew :kiblet-core:test`: 1236 tests, 17 failed (all of `ApplyingTest` but the null and unknown-project tests, 4 of `PathPatternTest`). The `OneCallTest` line, the check in `RandomHistories` and rows added later are shown red by the plants below.
  - Planted mistakes, in a scratch copy, one at a time; green again after:
    - rule 1, `**` needs a part: table row `a*b.txt` / `axxbyb.txt` red.
    - rule 2, one part only at the top: table and further rows red.
    - rule 3, nothing below a folder: 8 tests red.
    - rule 4, no file is a folder: table red (`docs/a.md` / `docs/`).
    - rule 5, capitals differ: table and further rows red.
    - rule 6, such a part read as written: table and further rows red.
    - rule 7, only this part counts as `**`: table red.
    - comma not looked at: table red (`a,b/{x` among the further rows).
    - limit 4,001 still matched: `patternsOfMoreThan4000CharactersInAllMatchEveryFile` red.
    - `rulesFor` asks twice: `everyQuestionIsOneAsk` red, "expected 1 asks, was 2".
    - BD-1 as "kinds and files": 6 core tests red; both tests of `MemoryRandomHistoriesTest` red (`Work[kinds=[tests], files=[src, a*]]`).
  - Changed or removed assertions: none. Added only.
  - Worst case (`theWorstCaseEndsInTime`, one rule, 200 files): at the limits 315, 114 and 227 ms for the three kinds of pattern; one more of each at most 191 ms. The first matcher (character loop with backtracking) took 2.6 s for 50 patterns, above the 2 s of NFR-005; `fits` now looks for the texts between stars with `indexOf`: 0.2 to 0.4 s.
  - Compared with the planning trial of the matcher (not in the repository), 2 x 400,000 random pairs of one pattern and one file, run by hand: no pair where the trial matches and the Java does not. 1,865 pairs of the first run matched only in Java, all from the comma rule: the trial skips it when a `{` is not closed. With the trial's comma rule read as section 3 words it, both runs: 0 differences.
  - Interpretations:
    - Comma: between braces only if both `{` and `}` are there.
    - 1,000 characters of a file and the cut at 200 count code points, as the core's text limits do; the 4,000 of the patterns count UTF-16 units (matches every file sooner).
    - "Letter and colon" is any letter, not only A to Z (more files count as unusable, so more rules).
    - "The core's form" includes blank: a file of white space only cannot be used. It is judged by `TextRules.check` on a content with this one path, so `TextRules` is unchanged.
    - Entries are counted as sent, also repeated ones. A list over its limit reports only the limit.
- 2026-12-30, implementer, after review 1 (not committed): rows `conf.d/x/*.c` (`conf.d/` yes, `conf.d` no) red without `!path.equals(file) ||` ("rule 4: conf.d/x/*.c and conf.d/"); row `src/{a,b` red with `commas.peekLast()` ("rule comma: src/{a,b and other.txt"); both green on the unchanged code.
  - Files with white space around them or a colon and digits at the end are now unusable (`Applying`). Red first: `aFileWithSpaceAroundItOrALineNumberCannotBeUsed`, 1238 tests, 1 failed. `src/a:b.java` and `src/42` stay usable.
  - `./gradlew verify`: BUILD SUCCESSFUL, 2,507 tests, 0 failed, 1 skipped. Checked on the path without its final `/`, so `A.java:7/` is unusable too; no-break spaces count as white space.
