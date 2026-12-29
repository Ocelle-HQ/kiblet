---
work_package_id: WP02
title: Adapter kit and example
dependencies:
- WP01
requirement_refs:
- FR-011
- FR-012
- FR-013
- FR-014
- NFR-001
- C-005
planning_base_branch: feat/kiblet-adapter
merge_target_branch: feat/kiblet-adapter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-adapter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-adapter unless the human explicitly redirects the landing branch.
subtasks:
- T006
- T007
- T008
- T009
history:
- at: '2026-12-29T08:10:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: examples/
create_intent:
- examples/memory-store/settings.gradle
- examples/memory-store/build.gradle
execution_mode: code_change
model: sonnet
owned_files:
- 'build.gradle'
- 'kiblet-core/build.gradle'
- 'kiblet-core/gradle.lockfile'
- 'examples/**'
role: implementer
tags: []
tracker_refs: []
---

# WP02: Adapter kit and example

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Branch Strategy

Planning and merge branch: `feat/kiblet-adapter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log, short.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code in the style of the files around it. No class, option or check beyond this file. Comments only where the reason is not visible.
- Only made-up names. No private paths, no email addresses, no names of tools or people behind this work.
- Plain, short English in messages, comments and pages.
- No git writes and no GitHub writes. Scratch files only in the folder that the dispatch message names. One build at a time. While you work, run only the tests you need; run `verify` at the end.

## Objective

One command gives an author all they need. An example outside the main build uses only that, and `verify` runs it.

## Subtasks

Decisions: PD-7, PD-8, PD-10, PD-12. What was tried: [research.md](../research.md), R-8 to R-10 and R-15.

### T006: `adapterKit`

- Root `build.gradle`: `maven-publish` for `kiblet-core` and `kiblet-store-tests`, into the folder `build/adapter-kit/libraries`. The task `adapterKit` (group `distribution`, with a description) empties `build/adapter-kit`, publishes both libraries and copies `kiblet-server.jar` into it. The emptying always comes before the publishing.
- `kiblet-core/build.gradle`: `java-library`, and Spring Boot's version list as `compileOnlyApi platform(...)`. The core still has no runtime dependency; say in one comment why the list is there. Write its lock file again with the README's command.
- One line in `subprojects`: every jar carries `META-INF/LICENSE` from the root folder.

### T007: The example

`examples/memory-store/`, package `com.example.memorystore`, a build of its own without a wrapper. The property `kibletKit` says where the kit is; the default is `../../build/adapter-kit`. The repository in the kit serves only the group `dev.ocelle.kiblet`. The core is `compileOnly`. Java 25.

- `ExampleStore` keeps the list of entries in memory and makes every view from it. It says in its comment that everything is gone when the process ends. It is written for a reader who wants to write a store: short methods, one idea each. It implements the port itself and does not use or copy `MemoryStore` of the test library.
- `ExampleAdapter`, name `example-memory`, announced in `META-INF/services`. When it opens, it logs a warning with SLF4J that everything is gone when the server ends. `slf4j-api` is `compileOnly` and has no version, so the build fails if the kit does not bring the version list.
- A `README.md` of a few lines: what it is, that it is not for real data, and a link to `docs/adapters.md`.

### T008: The example's tests

`MemoryStoreTest`, `MemoryRandomHistoriesTest`, `WrongStoreTest` and `ServerTest` as PD-8 says. The wrong store starts empty each time it is opened. `WrongStoreTest` asks that `everyKindOfActComesBackWithEveryFieldAfterOpeningAgain` is among the failed tests and that its message holds `history() has the wrong number`; it does not count the failures. `ServerTest` starts `kiblet-server.jar` of the kit with the example's jar in a temporary folder, port 0, waits for `Storage adapter in use: example-memory`, sees that no `kiblet.db` is made, and always stops the process. It takes no environment names that start with `KIBLET_`, `SERVER_` or `SPRING_` with it. The jar of the example and the server file are inputs of the test task. `-Pseed` reaches the tests.

### T009: The example in `verify`

One `GradleBuild` task for each `examples/*/settings.gradle`, after `adapterKit`, running `check`, and `verify` depends on it. It passes `-Pseed` on; a plain `GradleBuild` does not do that, `startParameter.projectProperties = gradle.startParameter.projectProperties` does (tried). No folder, no task. No file of the main build names the example.

## Definition of Done

- [ ] `./gradlew verify` passes, also a second time in a row, and the kit then holds one version of each library. The added time is in the Activity Log.
- [ ] In a copy of the repository: `verify` passes without `examples/`, and is red with a mistake planted in `ExampleStore` (one entry left out of a change).
- [ ] In a copy: with a mistake planted in `ExampleStore`, `verify -Pseed=7` fails in the example and names seed 7; a changed server file runs `ServerTest` again.
- [ ] The example, copied to an empty folder outside the repository with only the kit, builds and passes.
- [ ] `unzip -l` shows `META-INF/LICENSE` in the server file and both libraries.
- [ ] A search for `memory-store`, `memorystore` and `example-memory` outside `examples/`, `docs/`, `README.md` and `kitty-specs/` finds nothing.
- [ ] No other lock file and no line of `settings.gradle`, `sonar-project.properties` or `.github/` changed.

## Reviewer guidance

Read `ExampleStore` as someone who will copy it. Delete `examples/` in a copy. Look for a name of the example in the main build, for a second snapshot in the kit, and for a process that stays after a red run.

## Activity Log

- 2026-12-29T09:05Z WP02 implemented (java-jenny). Not committed.
  - Files: `build.gradle` (licence line, one block at the end), `kiblet-core/build.gradle` and its lock file (written with the README's command; only the Spring Boot version list, now also on `compileClasspath`), new `examples/memory-store/` (two build files, README, service entry, `History`, `ExampleStore`, `OwnerSide`, `ProjectSide`, `Projects`, `RuleBook`, `ExampleAdapter`, four tests). No other lock file, `settings.gradle`, Sonar file or workflow changed.
  - Red first: `gradlew -p examples/memory-store check` before the kit: "Could not find dev.ocelle.kiblet:kiblet-core:0.1.0-SNAPSHOT". With the kit and a stub store: shared tests and random histories fail with "UnsupportedOperationException: stub". Server jar before the licence line: no `META-INF/LICENSE`.
  - `verify`: green (87 s), and a second time (4 s). Tests: example 20/20 (16 shared, 2 random, wrong store 1, server 1); main build core 273, server 63, store-sqlite 159, store-tests 28, checks 140, no failure. Coverage line/branch: core 99.2/100, server 94.3/94.4, store-sqlite 98.2/99.5, store-tests 98.9/98.6, checks 98.9/99.1.
  - Added time (`--rerun-tasks --profile`, total 1 min 33 s): example build 7.7 s, kit under 0.2 s.

  | Definition of Done | Proof |
  |---|---|
  | `verify` twice, one version of each library | both green; the kit holds one core jar, one store-tests jar, the server file |
  | Copy without `examples/` | `verify` green, no example task |
  | Copy, one entry left out of a change | red: "20 tests completed, 5 failed", `:memory-store:test` |
  | Same with `-Pseed=7` | "a random history failed; repeat it with -Pseed=7"; without the mistake `-Pseed=7` is green |
  | Changed server file (a new resource) | unchanged run `:memory-store:test UP-TO-DATE`, then it runs again |
  | Example outside the repository with only the kit | `check -PkibletKit=<kit>` green |
  | `META-INF/LICENSE` | in the server file and both libraries (`unzip -l`) |
  | Search for the example's names | nothing outside `examples/`, `docs/`, `README.md`, `kitty-specs/` |

  - Other plants, each red: wrong store that keeps its history ("failed: []"); adapter renamed (ServerTest: no line "Storage adapter in use: example-memory", with the server's refusal); warning text changed ("no warning"); a failing test added to the shared tests (the example fails with it, so a changed kit library arrives). No server process left.
  - Interpretations: the kit repository is an `exclusiveContent`, so Kiblet's group comes from nowhere else; ServerTest also checks the warning of T007.
  - Open for WP03: the example's README links `docs/adapters.md`, which does not exist yet.
