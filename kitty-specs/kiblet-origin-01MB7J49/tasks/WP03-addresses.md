---
work_package_id: WP03
title: "The owner's addresses"
dependencies:
- WP02
requirement_refs:
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-011
- FR-012
- FR-016
- NFR-003
- C-002
- C-004
- C-006
planning_base_branch: feat/kiblet-origin
merge_target_branch: feat/kiblet-origin
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-origin. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-origin unless the human explicitly redirects the landing branch.
subtasks:
- T015
- T016
- T017
- T018
- T019
history:
- at: '2027-01-01T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Overview.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OverviewRule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OverviewItem.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OverviewTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapPage.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapGuideTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Overview.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OverviewRule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OverviewItem.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OverviewTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/MapPage.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/MapGuideTest.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/OwnerDesk.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/OwnerReadsTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Page.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problem.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/PageTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/EveryAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OpenApiMatchesServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgainstTheFile.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WithRecords.java
- docs/approving-app.md
role: implementer
tags: []
tracker_refs: []
---

# WP03: The owner's addresses

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The owner goes from everything to one rule and its records over nine addresses, in a few small answers. No agent can.

## Branch Strategy

Planning and merge branch: `feat/kiblet-origin`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. CI also fails on any new finding of the static analysis: no long methods, no deep nesting, no doubled code.
- Strict where the promise depends on it: projects apart, the rule and its link together, nothing lost.
- A test that proves a criterion of the issue says so in a comment, such as `issue 32, criterion 2`; the criteria are numbered in the order of the issue. Only made-up names in test data.
- A test among your `owned_files` may get new cases. An existing assertion changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Plain short English in every text.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` once and note its time.
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions PD-6, PD-8, PD-9, PD-10. Contract: [map.md](../contracts/map.md), section *Addresses*. Specification: User Story 3, FR-005 to FR-012, "How things are counted". What WP01 and WP02 left; `SearchAddresses`, `DriftAddresses`, `ReportAddresses` as models.

## Subtasks

### T015: The desk

Methods of `OwnerDesk` that only read, each in one transaction: the numbers and identifiers from `map`, then the texts of the part one by one with `now` and `newest`. The title, the decisions and the link come from `Records`; the link is made by the first source in the settings that reads the place, also if the entry is under another name. Of a text only its beginning is kept, cut at a code point. `AllowedTest` names the methods. Tests: what an item and a rule show for each row of "What the link survives" and for a record that waits, was left out, is a draft or has no file; a source with a new name that was not read yet; an ended rule; the last text of a record whose source was removed.

### T016: The addresses

Nine, as the contract says, with the choice read in one place, and the value for the next part made from the key of the last entry. `bad-request` for every wrong choice that the contract names; `unknown-rule` and `unknown-item`. There is no new `Reason`: the desk gives an empty answer for what it does not know, and the address throws a `Problem`, as for an unknown key. `ProblemsTest` gets the line for `unknown-item`. A part is also cut by size as the other lists.

### T017: The interface file

Every address with schemas that are closed and have all fields required, an example each, the order of each list, `upTo` with what it means after a restore and that a change of the settings does not move it, the errors, and the section "How things are counted" in the words of the specification. It only adds.

### T018: Tests at the door

Against the interface file; an agent's key at each address gets the usual refusal (issue 32's criterion for it); every kind of special character in a title, a text and a source; each list read to its end in parts of 1 while a rule is withdrawn in between; the numbers against `PlainCount` on a small `MadeUp`, on a server of its own with an empty database and the sources of `MadeUp` in its settings.

### T019: The guide

`docs/approving-app.md` leads from the first address to one rule and its record, says what to draw from which answer, in a sentence of its own that a repeat stores no link, so that a record whose rule was there before stays in the list of items without a rule although it has one, and when to read again (`upTo`). The example of step 3, which shows a whole `Version`, gets `madeFrom`. `MapGuideTest` follows the guide step by step.

## Done when

Every subtask has its tests, `./gradlew verify` is green, and the Activity Log names each new test with its red and its green run.

## Activity Log

### 2027-01-01, java-jenny: T015 to T019 are done

**Files.** All of `create_intent`, and of the other `owned_files` `OwnerDesk`, `OwnerReadsTest`, `Page`, `OpenApiMatchesServerTest`, `AgainstTheFile` (one method is now package-private), `WithRecords`, `Problem`, `ProblemsTest`, `docs/approving-app.md`. Owned and not needed: `PageTest` and `EveryAddressTest`, which take in the new addresses by themselves. By the shared-file protocol: `openapi/owner.yaml`, `Records` (an item as its newest entry says), `AllowedTest` (the nine methods of the desk), `docs/sources.md` (two sentences: what the overview keeps when a source changes). Outside both lists: the new `MapNumbersTest` beside the others, because its server has other data than that of `MapAddressesTest`.

**Gate.** `./gradlew verify`: green in 5:00, 4,913 tests, 0 failures, 1 skipped, which was skipped before too. After that one test got sharper (see below), and `verify` was green again in 2:38, with the unchanged modules from Gradle's cache. The new tests take about 21 seconds: `MapNumbersTest` 13, `MapAddressesTest` 7, the others under 1.

**Red first.** The core against empty stubs of `OverviewRule.of` and `Records.item`, `./gradlew :kiblet-core:test --tests '*OverviewTest' --tests '*AllowedTest' --tests '*OwnerReadsTest'`: 15 of 100 red, such as `aRuleHasItsItems...` expected [2, 1] but was [0, 0], and `theOverviewReadsOnly...` expected [map, newest, newest, projects] but was [map, projects]. `MapGuideTest` without the new section of the guide: `Index 0 out of bounds`, no request to follow. Not red first: `whatThereIsNotIsEmpty` and `theRulesOfAChoiceAndTheNumbersComeInParts` in the core, the new cases of `AllowedTest`, and all of `MapAddressesTest`, `MapNumbersTest`, the line in `ProblemsTest` and the example test, because the code was there. Those of the server and the two of the core were seen red only by the faults below; the cases of `AllowedTest` were not seen red.

**Planted faults**, in a scratch copy; each was noticed by the test that is meant for it.

- Core: items, clashes or rules of something unknown are an empty list (3); an item without rules is unknown; the next part begins at the start; a beginning cut inside a character; the whole text in a list; the link of the first source; every rule is current.
- Choice: `kind` with `noKind`, `project` with `allProjects`, `by=project` with a project, `by=kind` with a kind, no `by`, an unknown `itemKind`, `noKind=false` as a choice.
- Marks: without the choice or the list for `rules`, and without the rule for the items of a rule (the other lists were not tried here: see "After the first review"); made-up places (2); one entry too few asked for.
- Answers: no end by size, every project exists, `upTo` fixed (2), `saidBy` the wrong way round, the two numbers of held items changed over, `total` of everything, identifiers read leniently, the wrong code, texts changed (2), no `source`, a wrong list of items without a rule.
- File: a field not required, an example without a field.
- Agents: the door open for `/owner/map` **and** the desk given to an agent. The open door alone is not noticed, because the desk still gives the usual refusal: there are two guards.

Two faults were not noticed at first: a mark that does not know its list, and `noKind=false`. The two tests were made sharper, and then saw them. No existing assertion was changed.

**Times over HTTP**, the packaged server with `-Xmx256m`, 2,500 rules and 50,000 records, 31 sources, `limit=100`. Slowest of 20 after one call, in ms:

| Address | C, many kinds | D, many clashes | H, different kinds |
|---|---|---|---|
| groups by project / by kind | 467 / 371 | 276 / 258 | 368 / 497 |
| connections by project: first, middle, near the end | 282, 358, 368 | 298, 278, 266 | 397 (there are none) |
| connections by kind: first, middle, near the end | 413, 472, 449 | 280 (one page) | 489, 499, 590 |
| rules | 378 | 291 | 432 |
| one rule | 319 | 223 | 377 |
| items of a rule (200) | 388 | 216 | 363 |
| clashes of a rule (8, 83, 8) | 331 | 248 | 335 |
| items without a rule | 415 | 189 | 339 |
| one item | 396 | 162 | 471 |
| rules of an item | 378 | 236 | 371 |
| rules of an item without any | 652 | 366 | 603 |

An earlier run of H on a busier machine had 762 for the last line. **The very first request after a start of the server took 996, 917 and 966 ms**, and every other first call at most 562. The last line takes twice as long because an empty list asks a second time whether there is such an item.

**Interpretations.**

- One rule and one item are wrapped: `{"rule": …, "upTo", "isNewest"}` and `{"item": …, "upTo", "isNewest"}`.
- A value that cannot be a project or a kind is `bad-request`; one that could be and is unknown gives zeros. `allProjects=false` and `noKind=false` are as if left out, as in the other lists.
- `sourceIsCut` is `false` without a source. Titles are whole, and only the size of a page limits them.
- The link is made by the first source in the settings that reads the place.
- `MapNumbersTest` gives the sources of `MadeUp` to Kiblet directly and not in the settings of the server as T018 says: the server would try to fetch them from the network.
- The marks for a part hold a hash of the choice, so one for another list or choice is `bad-request`.

### 2027-01-01, java-jenny: After the first review

**Files.** `MapBody`, `MapAddressesTest`, `MapNumbersTest`, `OpenApiMatchesServerTest`, `docs/approving-app.md`. All owned, but for `MapNumbersTest`, as above.

**Gate.** `./gradlew verify`, once: green in 2:35 with the unchanged modules from Gradle's cache, 4,919 tests, 0 failures, 1 skipped as before.

**B1.** The lists in parts of 1 now belong to other rules than the one that is withdrawn, no expected rest may be empty, and the reading ends after as many parts as expected. Connections by project are new there.

**B2.** All over HTTP:

- `theMarkOfEachListIsRefusedByEachOther`: 17 lists, each mark at each list, also of another `by`, choice, rule and item.
- `everyAnswerSaysTheSameChangeAndANewOneMovesIt`: `upTo` and `isNewest` of all nine addresses.
- `whatIsShortSaysTheSameAsTheWholeAnswer`: each field "as in `Version`" against `/owner/versions/{version}`, for a P0 rule of a public project and a rule for all; `decisions` against `/owner/reports`.
- `aPartOfRulesAndOfClashesEndsWhenItsTextsAreTooLong`.
- `MapNumbersTest` has one source less in the settings than in its data, so some items have no `link`.

**A mistake in the code, found by this.** The size of a part of rules did not count the name of the project, which can have 10,000 characters and comes with each version. Without it, 100 rules stay below 800,000 characters, so the end by size could never come. `MapBody.ShortRule.characters` counts it now.

**B3, N1 to N4** are in the guide. N5 stays as it is.

**The contract and the schemas, sentence by sentence.** Without a test were also: `allProjects` of a group of one project, and a text in the list of items without a rule (now in `MapNumbersTest`); `null` for no source (in the test of the short form); the query of each address in the file, the table of "How things are counted" and the sentence on new kinds (two new tests in `OpenApiMatchesServerTest`). Not testable today: `record` is `null` for another kind, and `isNewest` is `false`, because neither can happen yet.

**Planted faults**, in a scratch copy: the 14 that had stayed green are all red now, and so are 11 new ones for the points above (no `allProjects`, an empty source, the text of a free item, decisions cut short, connections and rules of an item that start again, no project name in the size, `isNewest` of one rule, and three in the file). The new tests were written after the code, so they were seen red only by these.

**Changed assertions**, only in this package's own tests: the groups in `MapNumbersTest` are compared as whole JSON and no longer by three of their fields. The withdrawal is checked by the number of rules, one less, and no longer by "another list". In parts of 1, groups by project are read for one kind, and items without a rule for one project, to have fewer requests; the whole lists are compared in the other two tests. Three more faults for this are red too: groups and items without a rule that start again, and every project exists.

**Time.** The test of the parts takes 1.3 s and took 3.2; `MapNumbersTest` alone takes about 4 s with the new test and took 4.8 without it. The 13 s above were measured while all modules ran at once; that was not measured again.
