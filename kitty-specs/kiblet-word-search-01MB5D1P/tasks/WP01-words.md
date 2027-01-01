---
work_package_id: WP01
title: Words and ranking
dependencies: []
requirement_refs:
- FR-005
- FR-008
- FR-009
- FR-012
- C-005
planning_base_branch: feat/kiblet-word-search
merge_target_branch: feat/kiblet-word-search
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-word-search. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-word-search unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-word-search-01MB5D1P
base_commit: fa9eb336d91f253dd85dd26147df31565f748d3e
created_at: '2026-12-31T07:04:26.377717+00:00'
subtasks:
- T001
- T002
- T003
- T004
history:
- at: '2026-12-31T07:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Words.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Question.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Ranking.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/package-info.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/WordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/QuestionTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/RankingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/FindingTest.java
- kiblet-core/src/test/resources/search/rules.txt
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Words.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Question.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/Ranking.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/search/package-info.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/WordsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/QuestionTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/RankingTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/search/FindingTest.java
- kiblet-core/src/test/resources/search/rules.txt
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/CoreArchitectureTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP01: Words and ranking

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The core turns any text into words and a question, and ranks what was found. Plain Java; nothing uses it yet.

## Branch Strategy

Planning and merge branch: `feat/kiblet-word-search`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: projects apart, the rule and its entry together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 28, criterion 4`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text. A list is never called "the same", only "may look alike".
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1, PD-2, PD-5. Contract: [search.md](../contracts/search.md), section *Words*. Research R-1 and R-3.

## Subtasks

### T001: Words

`Words.in` as the contract says. Tests: capitals and accents (`geïmporteerde`), `don't`, `C++`, `foo:bar`, `-x`, `C#`, empty, only signs, a zero-width joiner, an unpaired surrogate, Hindi, Korean, Chinese and Thai, ligatures and `İ`, a run of 1,000 letters, 40,000 characters, a line separator between words, a Japanese run of 300 letters with a match at its end, `Javaの設定`, `コーヒー`. Every word of random text has no ASCII character but small letters, digits, `+` and `#`, and is its own only word again.

### T002: Question

`Question.of`: at most 50 words in order, the beginning of a word, small words, and what matches. Tests: `lijst` and `lijsten` both ways, `import` finds `importeren`, `設` finds `設定`, three letters match only whole, `utf8` finds `utf8mb4`, `node` finds `nodes`, a singular beside its plural counts once, `not`, `no`, `niet`, `geen`, `never`, `nooit` are not small.

### T003: Ranking

`all` and `alike` with the measure of PD-5. Generic over what is found, so that issue 29 can use it. Tests for each half of the rule, that the best is one of those that share enough (one rare word against two that 200 rules have), for equal scores, for a question of one word, for one with only small words, and that one more word that nobody has changes nothing for a question that has two words already.

### T004: Finding among 200 rules

`rules.txt`: at least 200 made-up rules in Dutch and English, about a third with search words, and at least 20 questions with the rule that each must find. `FindingTest` goes over them with a simple index in memory: each is among the first ten (SC-003); an opposite can be found.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

- 2026-12-31, implementer, T001 to T004 done, not committed.
  - **Files.** Owned: `Words`, `Question`, `Ranking`, `WordsTest`, `QuestionTest`, `RankingTest`, `FindingTest`, `search/rules.txt`, `CoreArchitectureTest`. By the shared-file table: `TextRules.isDefaultIgnorable` is public. No `package-info.java`: no other package has one.
  - **Gate.** `./gradlew verify`: BUILD SUCCESSFUL in 2m 23s, 3,499 tests, 0 failures. Of these 116 are in `core.search` and 6 in `CoreArchitectureTest`. Coverage of `core.search`: 99 of 99 lines, 88 of 89 branches.
  - **Red, then green.** `./gradlew :kiblet-core:test --tests '*core.search*' --tests '*CoreArchitectureTest'` against empty classes: `121 tests completed, 94 failed`, for example `expected: <[both]> but was: <null>`; with the code: `BUILD SUCCESSFUL`. 51 planted mistakes, one at a time, on a copy of the classes: each made at least one test fail, and without them all 116 pass. They also turned red what passed against the empty classes:
    - `everyWordOfRandomTextIsItsOwnOnlyWord`: `_` taken for a letter.
    - `doesNotFindWhatItDoesNotPromise`: short words as beginnings.
    - `whatChangesTheMeaningIsNotSmall`: `not` in the list of small words.
    - `aWordThatNobodyHasChangesNothingBesideTwoOthers`: every asked word needed.
  - **Finding.** 204 rules, 75 with search words, 30 questions, each rule among the first ten. In the first run 6 of the 30 missed. The search words of those six rules were then made richer; no question and no code was changed for it. So the list shows what search words are for, not how well three or four of them do.
  - **Regression coverage, `CoreArchitectureTest`.** No assertion was changed or removed; the rule allows two classes more. Guarantee: the core uses only itself and pure Java. The old test fails on the new code (`theCoreFollowsTheRule`: Architecture Violation), so the change is needed. Planted: all of `java.text` allowed; the new `writingNumbersForACountryIsRefused` fails with `Expected java.lang.AssertionError to be thrown, but nothing was thrown`; without the plant all 6 pass.
  - **Speed** (by hand, `-Xmx256m`, warm, median). `Words.in` on 20,000 characters: Latin 0.7 ms, with accents 0.9, Cyrillic 1.8, Chinese 2.3, Korean 3.7. `Ranking` with 50 words that each find 3,000 rules: 3.5 ms.
  - **Also by hand.** For every code point of Unicode, each word that `Words.in` gives is its own only word.
  - **Interpretations.**
    - `Question.Word` has one text and says whether it is a beginning: a beginning also finds the word itself.
    - `Ranking` takes the question and a function that finds one word. So a store cannot mix up the words, and small ones are not even asked.
    - If a small word and another have the same beginning (`worden`, `words`), they count as not small.
    - Digits, `+` and `#` belong to the scripts with spaces: `第3章` is `第`, `3`, `章`.
    - The small words are only articles, prepositions and helping verbs, as the contract says. So `and`, `en`, `that` and `dat` count, and `without` and `zonder` are left out of the list on purpose.

- 2026-12-31, implementer, changes of review round 1 done, not committed.
  - **Files.** `Words`, `Ranking` (comment only), `WordsTest`, `QuestionTest`, `RankingTest`; all owned.
  - **Gate.** `./gradlew verify`: BUILD SUCCESSFUL in 2m 28s, 3,506 tests, 0 failures; 123 of them in `core.search`.
  - **Issue 1, time.** Small letters one character at a time, `ς` as `σ`. `aTextOf40000CharactersTakesNoLongTime` (`Σ.` and `Σ'`) was red before: `execution timed out after 5000 ms`.
  - **Issue 2, surrogates.** Half a pair becomes a space before the marks go. The new case in `whatNobodySeesDoesNotSplitAWordAndWhatIsBrokenDoes` was red before: `expected: <[one, two]> but was: <[one𝐀two]>`. By hand: 1.5 million random texts with many halves and marks, and every code point, give no word that is not its own only word.
  - **Issue 3, weight.** `aWordThatFourHaveIsStillWorthFourTenths`. The code was right, so it is red only with `1 / n` planted: `expected: <[best, common]> but was: <[best]>`.
  - **Small points.** `containsKey` stays, with a case for a word after the fiftieth; without the condition it fails (`isSmall`). `Ranking` says that no two things share a number. The long line in `QuestionTest` is wrapped.
  - **Regression coverage.** One assertion changed: `ΟΔΟΣ οδος` in `aWordIsPlainAndComesOnce` now gives `οδοσ`, not `οδος`. Guarantee: capital and small Greek letters give one word. Command: `./gradlew :kiblet-core:test --tests '*core.search*'`. Planted on a copy of the classes: `ς` kept, `expected: <[οδοσ]> but was: <[οδοσ, οδος]>`; small letters left out, `but was: <[ΟΔΟΣ, οδοσ]>`. Without the plants it passes.
