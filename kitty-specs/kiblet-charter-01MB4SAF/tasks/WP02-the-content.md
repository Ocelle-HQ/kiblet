---
work_package_id: WP02
title: The content of a charter
dependencies: []
requirement_refs:
- FR-004
- FR-005
- FR-006
- FR-018
- NFR-003
- NFR-004
- C-001
- C-003
- C-007
- C-008
planning_base_branch: feat/kiblet-charter
merge_target_branch: feat/kiblet-charter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-charter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-charter unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
- T010
history:
- at: '2026-12-31T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleText.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackContent.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackArchive.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackVersion.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackContentTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackArchiveTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackVersionTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/ComparisonTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AskedRules.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleText.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackContent.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackArchive.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/PackVersion.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackContentTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackArchiveTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PackVersionTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/ComparisonTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AskedRules.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RuleTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RuleToolsTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: The content of a charter

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

From the identifier of a project, its kinds, the rules that it gets and a number comes the archive of its pack. It has exactly these rules, and nothing shows that another one exists.

## Branch Strategy

Planning and merge branch: `feat/kiblet-charter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- A test that proves a criterion says so in a comment, such as `issue 24, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- While you work, run only the tests you need. Before you begin and at the end run `./gradlew verify --rerun-tasks` and note both times (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1, PD-4, PD-5, PD-14. Contract: [pack.md](../contracts/pack.md). Research: R-1 to R-6, R-9. Neighbours: `RuleTools.shown`, `Values`, `agents/TwinsTest`, `RandomHistories` of the core tests for the way of random tests.

## Subtasks

### T006: `RuleText`

`RuleTools.shown` and what it needs moves to a public final class; `RuleTools` and `ProposalTools` call it. No letter of an answer changes. `RuleToolsTest` changes only in the name that it calls.

### T007: `PackContent`

Name, `pack_id`, files, identifiers, title, conditions as the contract says. JSON in ASCII with the Jackson that is there. The same input gives the same bytes, whatever the order of sets. Kinds with two hyphens are not declared, and a rule that names one has no condition. Above 32 MiB in all files it stops while it makes them and gives an empty `Optional`; WP03 makes `too-large` of it. `intent` keeps the empty line with which `RuleText.shown` begins.

### T008: `PackArchive`

A writer for `tar.gz`: only plain files, paths up to 255 characters with the prefix field, fixed times, owners and rights. A test unpacks it with the `tar` of the system or with a reader of its own. The same files, given in another order, give the same bytes. A test reads the time, owner and rights of each entry and the time of the gzip header as fixed values.

### T009: `PackVersion`

Digest, comparison with a stored version, next number, and the five higher ones for a number that was used. If there is no next number, it gives an empty `Optional`; WP03 makes `refused` of it. A clock behind the stored number still gives a higher one. A table of stored forms: own form, `2.5rc1.dev3`, `9999!1.0`, `v9`, `V10.0-RC1`, white space, zeros at the front, 60 digits, no number, more than 1,000 characters, an edited copy with a new number and the old digest.

### T010: The comparison

PD-14, all four items. The rules come through the desk of the project and `get_rules` through `AskedRules`. Item 2 begins with the set: the rules in the files are those that the test's own list says the project gets. Words and identifiers are searched in paths and contents, in capitals and small letters. Twins are the same `tar.gz`, byte for byte. Also counted: a waiting, a rejected and an ended proposal, a withdrawn rule, an exception, a rule of another project, a change to public and one to private. The leaks and losses are planted in the unpacked files, one for each field; each must fail at the item that is meant to find it. This is the test of issue 24, criteria 3, 4 and 5.

`CharterArchitectureTest`: over the production classes, as `DoorsArchitectureTest`, `charter` uses no `Kiblet`, no `OwnerDesk` and no `Store`; of `core.store` only `StoreFailed`, and of `ProjectDesk` only `rulesFor`.

## Definition of Done

- [ ] Each planted leak and each planted loss was seen red; the log lists them.
- [ ] The counters of PD-14 and T010 are above zero in every run, with the seed in the message.
- [ ] The contracts are kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.
- [ ] `./gradlew verify --rerun-tasks` ran before and after the package, on the same computer; the log has both times and says if something else was building. PD-12 gives this package 6 s; past that the log names the slowest new tests, and that is no hand-back. Only the 30 seconds in all are a limit for H-1.

## Reviewer guidance

Only hidden rules at first: try to find a field, a file name, an order, a size or a version that tells of something left out. Plant one leak of your own. Then the bytes against the contract; send one archive to the real service if it runs.

## Activity Log


### 2026-12-31, implementer (java-jenny): done, for review

**Files.** Main: `agents/RuleText` (new), `agents/RuleTools`, `agents/ProposalTools`, `charter/PackContent`, `charter/PackArchive`, `charter/PackVersion` (new). Tests: `agents/RuleToolsTest` (the name that it calls), `agents/AskedRules`, `charter/PackContentTest`, `PackArchiveTest`, `PackVersionTest`, `ComparisonTest`, `CharterArchitectureTest` (new). One file beside the owned ones: `charter/OwnList` in the tests, the list of what the comparison did and its twin, so that `ComparisonTest` holds only the checks. No other package owns it.

**Red first.** `./gradlew :kiblet-server:test --tests '*.charter.*'` with classes that only gave empty values: 52 tests, 50 failed, such as `expected: <kiblet-shop> but was: <>` and `expected: <Optional[3.1767139200000]> but was: <Optional[]>`. The other two compare two orders of the same input, so an empty class passes them; they were seen red without the sorting (below). `ComparisonTest` and `CharterArchitectureTest` were written after the classes they look at, so they did not start red: they were green at once, except one test whose own story was wrong (the shop became public after the exception, which ends it). Each was then seen red by the mistakes below.

**`RuleToolsTest`.** The assertion protects that no line of a value looks like another line of the answer. With `Rule:` not indented in `RuleText`, `everyValueOfARuleIsIndentedAfterEveryLineEnd` failed at the assertion on `RuleText.shown` (and three others failed); with the indent back, all 243 tests of `agents` passed.

**Mistakes put into the classes for a moment, and where each failed**

| Mistake | Failed |
|---|---|
| condition for a rule with paths; with an undeclared kind | item 2, the condition; `PackContentTest` |
| kinds with two hyphens declared; kinds not sorted | item 2, `facets.yaml`; `PackContentTest` |
| title without its mark; cut inside a character | item 2, title; `PackContentTest` |
| no last line; no part for the project in the identifier | item 1 |
| `RuleText` without the source; without "For all projects." | item 2, the text (item 1 cannot see it: `get_rules` changes too) |
| `Sight` gives a public project the source, a hidden contradiction, a hidden replacement | item 2, the text |
| `Sight` ignores the permission | item 2, the files |
| the number of all rules as white space in a file (put into the test) | item 3, in the random histories |
| `AskedRules` reads one part | the count of the rules |
| archive in the order given; another time; another group; no prefix | `PackArchiveTest`, one or two tests each |
| length of the version not counted; does not stop | `PackContentTest`, one test each |
| clock behind; epoch taken as number; white space or `v` stays; digest without paths | `PackVersionTest` |
| a class in `charter` with `Kiblet`, `OwnerDesk`, `Store`, a view, `proposals()`, `ProjectDesk::reports` | all three tests of `CharterArchitectureTest`, each naming its two; `rulesFor` and `StoreFailed` passed |

**Leaks and losses planted in the unpacked files** (they stay in `ComparisonTest`; each must fail at every item named)

- Items 1 and 2: a hidden rule, a rule lost; for priority, identifier of the rule, identifier of the version, number, text, reason, "for all projects", kinds, paths, source, whole replacement, replacement of a part and contradiction one leak and one loss each (the source two leaks: in public, and of a hidden rule in private); an exception shown, the line about exceptions lost.
- Item 2: title, condition, declared kinds one leak and one loss each; a condition for a rule that has paths; a field with a hidden word in capitals; a hidden identifier in a path. Two more tests try the search alone (words and identifiers, both cases, content and path) and the choice of kinds alone.
- Item 3: the number of all rules in the version; a rule lost because it has an exception.

**Counters.** 200 histories in each run, all situations above zero, the seed in the message; `-Pseed` repeats a whole run. The rarest, a hidden version over a permitted one, came up in about 11 of 100 histories. One run with 5,000 histories was green.

**The real services.** 0.2.0 and 0.3.0 took 15 uploads each: `registered`, the stored version exactly the one sent, also for `2.5rc1.dev3`, `9999!1.0`, 60 digits, `v9` and `V10.0-RC1` and the next number over each; 3,000 rules of 9,000 characters; an empty pack; two packs that share rules in one activation. Each `intent` came back letter by letter, with its first empty line, emoji, CRLF and an empty first line of the text. All names began with `zz-wp02-` and were removed. For that only the name in `pack.yaml` was changed from `kiblet-...`.

**Time.** `./gradlew verify --rerun-tasks`: 3:20, before 3:09. WP01 was building and testing beside it, so the difference is not only this package. Green, 3,457 tests with those of the example. Lines and branches: server 98.5 and 96.5 percent, every module 96 or more (the four classes: all branches; the only lines without a test are failures that Java cannot produce here). The 101 tests of `charter` take 6.3 s by themselves, 0.3 more than the share. Slowest: `thirtyTwoMebibytesFitAndOneByteMoreDoesNot` 2.1 s, `theCharterSaysWhatGetRulesSaysAndNothingElse` 1.9 s, reading the classes for `CharterArchitectureTest` 1.3 s, `itStopsWhenItIsTooMuch` 0.5 s.

**Choices**

- `PackContent.of(project, kinds, rules, number)` makes everything for one number. To compare with a stored pack, make it with `PackVersion.numberOf(stored)` and compare the whole version. So the limit is exact and an edited copy cannot fit.
- The paths in the digest are those of the table of `pack.md`, without the name of the pack before them.
- `9999!1.0` has Kiblet's own form, so by `pack.md` the next is `9999!1.<ms>`. R-2 of the research tried `9999!2.<ms>`; both services take the first one too.
- `5!` and `5!abc` have an epoch and no number after it, so there is no next number.
- The five higher numbers each add to the number that was refused first, not to each other.
- `facets.yaml` needs words that the contract does not name: the title "Kind of work", one fixed description, and each kind as its own title.
