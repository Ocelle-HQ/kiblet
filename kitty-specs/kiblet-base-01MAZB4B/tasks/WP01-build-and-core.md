---
work_package_id: WP01
title: Build and core
dependencies: []
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-006
- FR-007
- NFR-005
- C-001
- C-002
planning_base_branch: feat/kiblet-base
merge_target_branch: feat/kiblet-base
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-base. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-base unless the human explicitly redirects the landing branch.
subtasks:
- T001
- T002
- T003
- T004
- T005
- T006
history:
- at: '2026-12-28T22:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- settings.gradle
- build.gradle
- buildscript-gradle.lockfile
- gradlew
- gradlew.bat
- gradle/wrapper/gradle-wrapper.properties
- kiblet-core/build.gradle
execution_mode: code_change
model: sonnet
owned_files:
- settings.gradle
- build.gradle
- buildscript-gradle.lockfile
- gradlew
- gradlew.bat
- gradle/**
- kiblet-core/**
role: implementer
tags: []
tracker_refs: []
---

# WP01: Build and core

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, `tasks.md` (Shared-file protocol, Hand-back points, Rulings), `plan.md`, and the parts of `spec.md` and `contracts/` named here.

## Objective

A fresh clone with Java 25 runs `./gradlew verify` and it passes. The build has three modules, locked versions and a coverage gate. The core holds `ProjectId` and an architecture rule that catches Spring and I/O. (PD-1 to PD-4, PD-9)

## Branch Strategy

Planning and merge branch: `feat/kiblet-base`. Work only in the lane worktree that the claim prints; lanes come from `lanes.json`. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Rules for every subtask

- Test first. For every new check, first show it red for the right reason, then green. Put the command and the decisive output line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation named `Generated`.
- Plain, short code. Comments only where the reason is not visible in the code. No new dependency and no extra check beyond this file.
- Gradle: set `OC_SCRATCH` to the value in the dispatch message; `source $OC_SCRATCH/env.sh` sets Java 25. Add `--offline` once the downloads are cached. When Maven Central answers 429, use `$OC_SCRATCH/bin/retry-gradle.sh <dir> <log> <args>`; one build at a time per agent.
- No git writes and no GitHub writes.

## Subtasks

### T001: Gradle wrapper and modules

- Gradle 9.9.4 wrapper: `gradlew` (executable), `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`, `gradle-wrapper.properties` with `distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`, `-bin` distribution, `validateDistributionUrl=true`. Generate it with `gradle wrapper --gradle-version 9.9.4 --distribution-type bin --gradle-distribution-sha256-sum <sum>`.
- Compare the checksum with a second official source if one is reachable. If none is, say so in the log; do not claim it.
- `settings.gradle`: `rootProject.name = 'kiblet'`, include `kiblet-core`, `kiblet-server`, `kiblet-checks`.
- Minimal `kiblet-server/build.gradle` and `kiblet-checks/build.gradle` (recorded allowance, see Shared-file protocol): only what lets the empty module resolve and lock. WP02 and WP03 fill them.

### T002: Root build

`build.gradle` in Groovy:

- Starts with the `buildscript` block of PD-2 (strict lock of the plugin class path), then `plugins { id 'org.springframework.boot' version '4.2.1' apply false }`.
- For all: group `dev.ocelle.kiblet`, version `0.1.0-SNAPSHOT`, `mavenCentral()`.
- For each module: `java`, `jacoco` (`toolVersion = '0.8.16'`), toolchain 25, UTF-8, `lockAllConfigurations()` with `LockMode.STRICT`, Spring Boot's version list as `platform(SpringBootPlugin.BOM_COORDINATES)` for the **test** configurations of the core (its main configurations stay empty) and for all configurations of the other modules, JUnit Jupiter and the platform launcher. The core's tests also get `com.tngtech.archunit:archunit-junit6:1.5.1` and `org.springframework:spring-context` for T006.
- Tests: `useJUnitPlatform()`, `exceptionFormat = 'full'`, and the `seed` property passed on when `-Pseed` is given (PD-9).
- JaCoCo: XML report on; verification with `LINE` and `BRANCH` at `0.90`; own step per module that fails when the module has compiled main classes but no execution data (Gradle skips the verification then).
- `verify` at the root depends on `check` of every module. `check` depends on the report, the verification and the own step.
- Archives reproducible (`preserveFileTimestamps = false`, `reproducibleFileOrder = true`).

### T003: Locks

Create `buildscript-gradle.lockfile` and one `gradle.lockfile` per module with `./gradlew :kiblet-core:dependencies :kiblet-server:dependencies :kiblet-checks:dependencies --write-locks`. It resolves every configuration, also JaCoCo's own; `verify --write-locks` writes no lock for an empty module. All four files must exist. Write the command in the log; WP04 puts it in the README.

### T004: `ProjectId`

`dev.ocelle.kiblet.core.ProjectId`, a record with `value`, as in `data-model.md`. Tests first:

- accepted: `a`, `7`, `kiblet`, `a-b`, `a--b`, 63 characters;
- refused: missing value, empty, 64 characters, `-a`, `a-`, `A`, `a_b`, `a b`, `ä`, a non-ASCII digit, a trailing newline;
- the message states the rule and does not repeat the refused text; equal text means equal identifier and equal hash code.

### T005: Property tests with a seed

A small test helper in the core's tests runs a property many times (1000) with values from one `java.util.random.RandomGenerator`. A failure message contains `seed=<number>` and how to repeat it (`-Pseed=`), and keeps the original failure as cause. Tests of the helper: a property that always fails shows its seed; the same seed gives the same values. Properties for `ProjectId`: every generated valid text is accepted and kept unchanged; every text with one character outside the allowed set is refused; equal texts are equal.

### T006: Architecture rule

`CoreArchitectureTest` with **one** rule object: classes depend only on `dev.ocelle.kiblet.core..`, and on the packages in the spec's assumption: exactly `java.lang`, `java.lang.annotation`, `java.lang.invoke`, `java.lang.runtime`, `java.util`, `java.util.concurrent..`, `java.util.function`, `java.util.regex`, `java.util.stream`, `java.time..`, `java.math`; and not on `ProcessBuilder`, `Process`, `Runtime`, `Formatter`.

- Applied to the production classes only (test classes excluded by location, not by name).
- Applied to examples in the core's **test** sources, in their own package: `bad` with one Spring class and one class that reads a file, `good` with one plain class. The bad ones must fail, and the message must name the class and the Spring or `java` type. The good one must pass. The examples live below `dev.ocelle.kiblet.core`, so the rule itself does not forbid them.

## Definition of Done

- [ ] `./gradlew verify` passes in the lane, and in a copy without `build/` and `.gradle/`.
- [ ] Shown red once each on a scratch copy, with the output line: Spring in the core's main classes; a file read in the core's main classes; coverage below 90 percent for lines and for branches; a module with code and no tests; the lock of `kiblet-core` deleted; `buildscript-gradle.lockfile` deleted; a dependency that is not in the lock; `-Pseed` repeats a failing case.
- [ ] No runtime dependency in the core (`./gradlew :kiblet-core:dependencies --configuration runtimeClasspath` is empty).
- [ ] Test counts and coverage per module are in the log.

## Reviewer guidance

Repeat at least the architecture, coverage, no-tests and lock proofs yourself on a scratch copy. Weaken the rule (allow `java..`) and see the file example catch it. Check that the examples cannot leak into the production jar.

## Activity Log

- 2026-12-28T22:30:00Z – system – Prompt created.
- 2026-12-28T22:55:00Z – sonnet (java-jenny) – WP01 implemented in the lane; nothing committed.

  **Files.** Owned: `settings.gradle`, `build.gradle`, `buildscript-gradle.lockfile`, `gradlew`, `gradlew.bat`, `gradle/wrapper/` (jar, properties), `kiblet-core/` (`build.gradle`, `gradle.lockfile`, `ProjectId`, tests `ProjectIdTest`, `ProjectIdPropertyTest`, `Property`, `PropertyTest`, `CoreArchitectureTest`, examples `bad/SpringBean`, `bad/ReadsFile`, `good/Plain`). Allowance: `build.gradle` (one comment line) and `gradle.lockfile` in `kiblet-server` and `kiblet-checks`.

  **Wrapper checksums (T001).** Source of both values: <https://services.gradle.org/versions/all>, entry 9.9.4. Distribution `b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b` equals `checksum` there and `sha256sum` of the downloaded zip. `sha256sum gradle/wrapper/gradle-wrapper.jar` is `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8` and equals `wrapperChecksum`. The list is served by the same host as the zip, so this is not an independent publisher.

  **Lock command (T003).** `./gradlew :kiblet-core:dependencies :kiblet-server:dependencies :kiblet-checks:dependencies --write-locks` (writes all four files).

  **Gates.** `./gradlew verify` passes in the lane (also with `--rerun-tasks`) and in a copy without `build/` and `.gradle/`. `:kiblet-core:dependencies --configuration runtimeClasspath`: `No dependencies`. The core jar holds only `ProjectId.class`.
  Tests in `kiblet-core`: 30 run, 0 failed, 0 skipped (`ProjectIdTest` 19, `ProjectIdPropertyTest` 3, `PropertyTest` 4, `CoreArchitectureTest` 4). Coverage: lines 5/5, branches 4/4. `kiblet-server` and `kiblet-checks`: no code, no tests.

  **Red first.** Before `ProjectId` existed, `verify` failed in `compileTestJava` with `error: cannot find symbol ... class ProjectId` (12 errors).
  Each plant below was made on a scratch copy and run with `./gradlew --offline verify` unless noted.
  - Spring, file read and `ProcessBuilder` in core main (three classes; `spring-context` added as `implementation` and locks rewritten): `theCoreFollowsTheRule() FAILED`, `Class <...LeakSpring> is annotated with <org.springframework.stereotype.Component>`, `Method <...LeakFile.read(java.nio.file.Path)> calls method <java.nio.file.Files.readString(...)>`, `Method <...LeakProcess.run()> calls constructor <java.lang.ProcessBuilder.<init>(...)>`.
  - Rule weakened with `java..`: `readingAFileIsRefused() FAILED ... Expected java.lang.AssertionError to be thrown`.
  - Untested lines: `Rule violated for bundle kiblet-core: lines covered ratio is 0.38, but expected minimum is 0.90`.
  - Untested branches, lines all run: `branches covered ratio is 0.62, but expected minimum is 0.90`.
  - Code and no tests in `kiblet-server`: `:kiblet-server:checkCoverageData: the module has code but no coverage data. Add tests.`
  - Core tests deleted after a green run, without `clean`: same message for `:kiblet-core`.
  - `kiblet-core/gradle.lockfile` deleted: `Locking strict mode: Configuration ':kiblet-core:compileClasspath' is locked but does not have lock state.`
  - `buildscript-gradle.lockfile` deleted: `Locking strict mode: Configuration 'classpath' is locked but does not have lock state.`
  - `testImplementation 'org.ow2.asm:asm:9.11.1'` added: `Resolved 'org.ow2.asm:asm:9.11.1' which is not part of the dependency lock state`.
  - `-Pseed` (`ProjectId` made to refuse a leading `q`, `:kiblet-core:test`): a fresh run failed `in run 104 with seed=-2930854761341228665`; two runs with `-Pseed=-2930854761341228665` failed in run 104 again.

  **Regression coverage.** No test existed before, so no assertion was changed or removed.

  **Interpretations.**
  - Spring Boot's version list: `testImplementation` in every module, plus `implementation` outside the core.
  - The architecture tests are plain `@Test` methods calling `rule.check`; each bad example is checked on its own.
  - The server's dependency on the core is left to WP02.

  **Open.** `java.lang.ProcessHandle` also reaches processes and passes the rule, because the spec names exactly four excluded classes.

- Review round 1 – sonnet (java-jenny). Changed `CoreArchitectureTest`, `Property`, `PropertyTest`; nothing committed. The orchestrator had added `ProcessHandle` to the refused classes, which closes the open point above.
  - The rule now imports the module's production classes by location (`ProjectId.class` code source), not the package `dev.ocelle.kiblet.core`. Scratch copy with a covered `dev.ocelle.kiblet.storage.Store` calling `Files.readString`: `verify` was `BUILD SUCCESSFUL` with the old import; with the new one `theCoreFollowsTheRule() FAILED`, `Method <dev.ocelle.kiblet.storage.Store.read(java.nio.file.Path)> calls method <java.nio.file.Files.readString(java.nio.file.Path)>`.
  - `Property` catches `RuntimeException | Error`. New test `anErrorShowsItsSeedToo` failed first: `expected: <java.lang.AssertionError> but was: <java.lang.StackOverflowError>`.
  - Regression coverage: no assertion changed or removed. The import change widens what `theCoreFollowsTheRule` checks.
  - `./gradlew verify --offline --rerun-tasks` passes in the lane: 31 tests, 0 failed, 0 skipped.
- Follow-up from the pre-merge squad: `IO` and `System.Logger` are refused in the core. A planted class was green before and red after, for example `calls method <java.lang.IO.println(java.lang.Object)>`.
