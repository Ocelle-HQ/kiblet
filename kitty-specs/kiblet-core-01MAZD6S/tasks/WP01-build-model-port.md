---
work_package_id: WP01
title: Build, model and port
dependencies: []
requirement_refs:
- FR-002
- FR-003
- FR-006
- FR-010
- FR-014
- C-001
- C-002
- C-003
- C-005
planning_base_branch: feat/kiblet-core
merge_target_branch: feat/kiblet-core
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-core. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-core unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-core-01MAZD6S
base_commit: c95f5d87e4d9b1f10bd52fced75662ee662c2d5d
created_at: '2026-12-29T01:08:04.058279+00:00'
subtasks:
- T001
- T002
- T003
- T004
- T005
history:
- at: '2026-12-29T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-store-tests/build.gradle
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Answer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Content.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Identity.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Link.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Owner.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Priority.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Project.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/PublicPermission.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reach.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Refused.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Rule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RuleId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/State.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Version.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/VersionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WorkKind.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/TextRulesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
execution_mode: code_change
model: sonnet
owned_files:
- settings.gradle
- build.gradle
- buildscript-gradle.lockfile
- .gitignore
- kiblet-core/build.gradle
- kiblet-store-tests/build.gradle
- '*/gradle.lockfile'
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Answer.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Content.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Identity.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Link.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Owner.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Priority.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Project.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/PublicPermission.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reach.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Reason.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Refused.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Rule.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/RuleId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/State.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/TextRules.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/Version.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/VersionId.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/WorkKind.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/**
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/TextRulesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/ValuesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/store/**
role: implementer
tags: []
tracker_refs: []
---

# WP01: Build, model and port

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

The build knows all five modules. The core has its words, its text rules and the storage port, without any behaviour of the desks.

## Branch Strategy

Planning and merge branch: `feat/kiblet-core`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what the issue asks. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: approval, projects apart, transactions, files.
- Only made-up names and rules in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time per agent. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

### T001: Build

Add `kiblet-store-tests` and `kiblet-store-sqlite` to `settings.gradle`. Create their `build.gradle` and extend the others:

| Module | Dependencies |
|---|---|
| `kiblet-store-tests` | `java-library`; `api platform(SpringBootPlugin.BOM_COORDINATES)`, `api project(':kiblet-core')`, `api 'org.junit.jupiter:junit-jupiter-api'`; `testImplementation 'org.junit.platform:junit-platform-testkit'` |
| `kiblet-store-sqlite` | `implementation project(':kiblet-core')`, `implementation 'org.xerial:sqlite-jdbc:3.55.0.0'`; `testImplementation project(':kiblet-store-tests')` |
| `kiblet-core` | `testImplementation project(':kiblet-store-tests')` |
| `kiblet-server` | `implementation project(':kiblet-store-sqlite')`; manifest of `bootJar`: `Enable-Native-Access: ALL-UNNAMED` |

- `test` of `kiblet-store-sqlite` leaves out the tag `weekly`. A task `weekly` in that module runs only that tag, with the same seed property, output shown, never up to date. A root task `weekly` depends on it.
- The strict lock files of all five modules are written again. `sqlite-jdbc` must be 3.55.0.0 in the two that name it (`kiblet-store-sqlite`, `kiblet-server`), not the older version of Spring Boot's list.
- `.gitignore`: `*.db-journal`, `*.db.lock`, `*.db.new`, `*.db.new-journal`.
- README, "For developers": only the lock command and the list of modules (allowance, see tasks.md).
- Do not add the new folders to `sonar-project.properties`: `RepositoryTest` accepts only folders that hold Java files.

### T002: Values

As in [data-model.md](../data-model.md) and the model types of [contracts/store-port.md](../contracts/store-port.md). Records, sealed interfaces and enums. Constructors check only what can never change: not null, a known kind, the form of an identifier (`WorkKind` has the form of `ProjectId`), `Owner` only from a person, no repeated entry kept. Lists and sets are copied and cannot be changed. `Content` compares kinds and paths without order and repetition; links count with their order (FR-004: every difference in links is a difference). Priority is `P0` or `P2`, and `P0` when none is given.

### T003: Refusals

`Refused` is an exception with one sealed `Reason` as data: exactly the records of section 5 of [contracts/rules.md](../contracts/rules.md). The constructor of `Owner` throws `Refused` with `NotAPerson`. The message of a `Refused` is short and fit for a log, and holds no text of a rule.

### T004: `TextRules`

FR-006, FR-001 and FR-002 for text: refuses with field, position of the first bad character and code point; at most 10,000 characters (code points; say so in the refusal), at most 50 entries in a list, no text blank. Public methods check a whole `Content`, `Project` and `Identity`, in the order of section 5 of rules.md. File paths: relative, `/` as separator, no empty, `.` or `..` part. One small table of `Default_Ignorable_Code_Point` for the Unicode version of Java 25, with its source named in a comment. The table test compares count and edges with values taken from the Unicode data file, written into the test by hand.

### T005: Port

Exactly the types of [contracts/store-port.md](../contracts/store-port.md), with the sentences as Javadoc where they belong. `Act.effects()` follows the table there. An act that names one version twice with different states cannot be made.

## Definition of Done

- [ ] `./gradlew verify` passes with two empty modules; each module that has code reaches 90 percent.
- [ ] `./gradlew :kiblet-store-sqlite:dependencies --configuration runtimeClasspath` shows 3.55.0.0; the server's runtime class path too.
- [ ] `CoreArchitectureTest` is unchanged and green.
- [ ] Red shown once: an invisible character at the last position, a list of 51, a carriage return without a line feed, text with an unpaired surrogate.

## Reviewer guidance

Compare each type with the contract by name and field. Try U+180E, U+E0001, U+3164, U+200D, U+FE0F and a lone surrogate. Check that no constructor applies a rule that could become stricter later.

## Activity Log


- 2026-12-29 implementer (java-jenny): T001 to T005 done in the lane; not committed.
  - Files: `settings.gradle`, `build.gradle` (root `weekly`), `.gitignore`, `README.md`, `kiblet-core/build.gradle`, `kiblet-server/build.gradle` and `gradle.lockfile`, both new modules (`build.gradle`, `gradle.lockfile`), 18 model files in `core/`, 11 in `core/store/`, tests `TextRulesTest`, `ValuesTest`, `store/PortTest`.
  - Red first: `./gradlew --offline :kiblet-core:test` against types without checks: "117 tests completed, 67 failed", among them invisible character at the last position, list of 51, carriage return without line feed, unpaired surrogate ("Expected ... Refused to be thrown, but nothing was thrown").
  - Green: `./gradlew --offline clean verify` successful, 15 s. Core 121 tests, lines 221/221, branches 63/63; server 5 tests; checks 140 tests. `CoreArchitectureTest` unchanged. `sqlite-jdbc` 3.55.0.0 on both runtime class paths. `weekly` runs (no tests yet).
  - Table of ignorable code points (Unicode 16.0.0, 17 ranges, 4174 code points): unicode.org is not reachable here; the ranges are those of the npm package `@unicode/unicode-16.0.0` 2.1.1, which is generated from the Unicode Character Database.
  - Interpretations: the act records are nested in `Act`; names the contracts leave open are `Identity.Kind`, `Project.isPublic`, `value()` of the ids and `WorkKind`, `Reach.OneProject(project)`, `Link.ComesFrom(text)`, `Replaces(version, part)`, `Contradicts(rule)`; a backslash in a path is an ordinary character.
- 2026-12-29 implementer (java-jenny): review round 1 fixed in the lane; not committed.
  - B-1: `junit-platform-testkit` was missing from the cache, so the lock command printed `FAILED`, wrote no test lock state for `kiblet-store-tests` and still succeeded. Downloaded it online into the shared Gradle home and ran the lock command again (no `FAILED`); only that lock file changed. Locks did not bring the jar itself, so every resolvable class path of all projects was then resolved, online and again offline. In a scratch copy, a test with `EngineTestKit` and a test that opens the SQLite driver pass with `--offline`. The other lock files needed no change.
  - N-1, N-2, N-5: examples added (51 paths with a bad one, U+FFFA, a backslash, `C:/x`). N-3: both comments now say that the ranges come from the npm package. N-4: the other records of `Reason` refuse null; red first: "constructor 33 ==> Expected java.lang.NullPointerException to be thrown".
  - Interpretation, completed: a drive prefix such as `C:/x` is accepted, like a backslash.
  - Green: `./gradlew --offline clean verify` successful, 16 s; core 125 tests.
