# Implementation Plan: Kiblet base: a small server that starts, and light CI

**Branch**: `feat/kiblet-base` | **Date**: 2026-12-28 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-base-01MAZB4B/spec.md`

## Summary

A Gradle build with three small modules, one command, and one CI job that runs that command. The core and the server are the product. The third module holds the repository rules and the Sonar logic as plain, tested Java, so that a fresh clone needs nothing but Java 25 and git.

## Technical Context

**Language/Version**: Java 25 (Temurin 25.0.5+8 in CI)
**Primary Dependencies**: Gradle 9.9.4, Spring Boot 4.2.1 (web MVC and actuator starters); tests: JUnit 6.1.3, ArchUnit 1.5.1 (`archunit-junit6`), JaCoCo 0.8.16; repository rules: SnakeYAML as Spring Boot brings it
**Storage**: none
**Testing**: JUnit, test first. Property tests with a seeded random generator. The packaged jar runs as a separate process.
**Target Platform**: Linux; developer machines with Java 25
**Project Type**: one Gradle build with three modules
**Performance Goals**: draft run under 5 minutes, ready run under 12, elapsed. Expected: about 1.5 minutes.
**Constraints**: loopback by default; no account and no tool besides Java 25 and git for `./gradlew verify`; read-only token; locked and pinned inputs
**Scale/Scope**: about 10 production classes, 2 workflows

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Core free of Spring, storage, I/O | Own module, no runtime dependency, allow list checked by ArchUnit (PD-3) | pass |
| Test first, 90 percent line and branch | Every module, no exclusions (PD-4) | pass |
| CI budget, one required job, cancel old runs | One job; CodeQL beside it (PD-8) | pass |
| SonarQube gate once configured | Honest notice now, strict later (PD-7) | pass |
| No blanket suppression | Repository rule (PD-5) | pass |
| Loopback only by default | PD-6 | pass |
| Public repository, no secrets to untrusted builds | PD-7, PD-8 | pass |

## Decisions

- **PD-1 Modules.** `kiblet-core`, `kiblet-server` (depends on the core), `kiblet-checks` (not shipped, nothing depends on it). Group and base package: `dev.ocelle.kiblet`. Shared settings live once in the root `build.gradle`; Groovy DSL, as in Pulse. All test tasks use `testLogging.exceptionFormat = 'full'`, so the log shows the message of a failed check.
- **PD-2 Locks.** `lockAllConfigurations()` in `LockMode.STRICT` for every module. The root `build.gradle` starts with `buildscript { dependencyLocking { lockMode = LockMode.STRICT }; configurations.classpath.resolutionStrategy.activateDependencyLocking() }`, because its class path carries the Spring Boot plugin; `buildscript-gradle.lockfile` is committed. A missing or outdated lock fails. The wrapper pins Gradle with `distributionSha256Sum`.
- **PD-3 Architecture rule.** One ArchUnit rule object in the core's tests, as the allow list in the spec. It is applied to the production classes, to a bad example that uses Spring, to one that uses a file, and to a good one. Spring is only on the test class path of the core, for the bad example. ArchUnit fails by default when a rule matches no class.
- **PD-4 Coverage.** JaCoCo, `LINE` and `BRANCH` at 0.90 per module. Gradle skips the check when a module has code but no coverage data, so an own small step fails in that case. No exclusions. JaCoCo silently drops code with an annotation named `Generated`; the repository rule treats that annotation as a suppression.
- **PD-5 Repository rules.** `RepositoryRules` takes a list of files and returns findings; a test runs it on the real repository, other tests on good and bad examples. Files come from `git ls-files -z --cached --others --exclude-standard`, run in the root folder that the build passes in. A list without `gradle/wrapper/gradle-wrapper.properties` is a finding, so a wrong folder cannot pass. Another listed file that no longer exists is skipped. New files count and lane worktrees do not. Workflows and local actions are read as YAML, not with text search: every `uses` must be a local path (`./`) or end in `@` and 40 hex digits. The rule builds its search words from parts, so that it does not find itself. This test task is never "up to date".
- **PD-6 Server.** `application.properties` sets `server.address=127.0.0.1`; `--server.address` or `SERVER_ADDRESS` changes it. Health is `/actuator/health`. Only health is exposed, and the actuator's list page is off. The jar is `kiblet-server/build/libs/kiblet-server.jar`. Tests: one starts the context through `main` on a random port; `PackagedJarTest` starts the jar with `java -jar` on port 0, reads the port from its log, asks for health on loopback, and expects a refused connection on every other address of the machine. A second start with `--server.address=<that address>` must answer there. Without such an address the test fails with a clear message. The test task depends on `bootJar` and has the jar as input. The test starts `${java.home}/bin/java` without inherited `SERVER_*`, `SPRING_*` and `MANAGEMENT_*` variables. It uses addresses of interfaces that are up, without link-local ones, and connects directly, without a proxy. It always stops the process, also on failure, and puts its output in the failure message. Waiting has a time limit.
- **PD-7 Sonar.** `kiblet-checks` has `SonarDecision` (pure), `SonarGate` (reads the result of exactly the submitted analysis) and a small command line. The workflow calls `./gradlew :kiblet-checks:run --args=...`; nothing is decided in YAML except "run this step if the decision says so". The condition is `steps.sonar.outputs.analyse != 'false'`, so a wiring mistake runs the scan and turns the job red instead of skipping it. The decision reads the event file that GitHub writes, the actor, the variable, and whether a token exists (a true or false value, never the token). See [contracts/sonar-decision.md](contracts/sonar-decision.md). The token is set only on the scan step and the gate step. Both are steps of the job `verify`, after the build. `:kiblet-checks:run` has `workingDir = rootDir`. Checkout uses `fetch-depth: 0`. The build writes JaCoCo XML reports. `sonar-project.properties` sets `sonar.projectKey=Ocelle-HQ_kiblet` and `sonar.organization=ocelle-hq` (the form Pulse uses; the maintainer creates the project with this key), names sources, tests, main and test class folders and the reports, and sets `sonar.qualitygate.wait=true` with a timeout of 240 seconds.
- **PD-8 Workflows.** `ci.yml` with the job `verify`, and `codeql.yml`. Both run on pull requests (`opened, synchronize, reopened, ready_for_review`) and on push to `main` only; `codeql.yml` also weekly. The CodeQL job has `if: ${{ !github.event.pull_request.draft }}`, `timeout-minutes: 12`, `languages: java-kotlin` and `build-mode: none`. Concurrency group: `${{ github.workflow }}-${{ github.event.pull_request.number || github.run_id }}` with `cancel-in-progress: true`, so a push cancels only older runs of the same workflow and pull request, never `main`. `verify` has `timeout-minutes: 12` and `contents: read`; only the CodeQL job adds `security-events: write`. `setup-gradle` has `cache-read-only: ${{ github.ref != 'refs/heads/main' }}` and `cache-provider: basic` (the open-source one); there is no other Gradle cache. `dependabot.yml`: `gradle` and `github-actions`, weekly, one group each. Pins are the commits behind the tags, not the tag objects.
- **PD-9 Seeds.** A small test helper runs a property many times with values from one random generator. Its seed is fresh for each run and is in the failure message. `-Pseed=<number>` sets it; the build passes it to the tests as a system property. A test proves both.

## Project Structure

```
settings.gradle, build.gradle, buildscript-gradle.lockfile, gradlew, gradlew.bat, gradle/wrapper/
sonar-project.properties
kiblet-core/      build.gradle, gradle.lockfile
  src/main/java/dev/ocelle/kiblet/core/ProjectId.java
  src/test/java/...    ProjectIdTest, Property helper and its test, CoreArchitectureTest, examples (good, bad)
kiblet-server/    build.gradle, gradle.lockfile
  src/main/java/dev/ocelle/kiblet/server/KibletServer.java, src/main/resources/application.properties
  src/test/java/...    KibletServerTest, PackagedJarTest
kiblet-checks/    build.gradle, gradle.lockfile
  src/main/java/dev/ocelle/kiblet/checks/   RepositoryRules, SonarDecision, SonarGate, SonarCommand
  src/test/java/...
.github/workflows/ci.yml, .github/workflows/codeql.yml, .github/dependabot.yml
README.md (build, test, start, refresh the locks)
```

**Structure Decision**: three modules. Rules in Java instead of Pulse's Python, because the issue promises that Java 25 is enough and because the rules then have tests and coverage of their own.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| Module `kiblet-checks` | Rules and Sonar logic need tests with good and bad examples | Python or shell needs more tools on a fresh clone; code in `build.gradle` has no tests |

## Implementation Concern Map

### IC-01: Build and core

- **Purpose**: the build every other concern uses, and the first real type.
- **Requirements**: FR-001, FR-002, FR-003, FR-006, FR-007, NFR-005, C-001, C-002
- **Surfaces**: root build files, `settings.gradle` with all three modules, `gradle/`, `kiblet-core/`, and a minimal `build.gradle` in each other module
- **Depends on**: none
- **Risks**: Java 25 with JaCoCo and ArchUnit; proven first (research R-1).

### IC-02: Server

- **Purpose**: one jar that starts, answers health and stays on loopback.
- **Requirements**: FR-004, FR-005, FR-009
- **Surfaces**: `kiblet-server/`
- **Depends on**: IC-01
- **Risks**: left-over processes, port collisions, proxies on the developer machine.

### IC-03: Repository rules and Sonar logic

- **Purpose**: the checks that no library offers, with proof that they catch what they claim.
- **Requirements**: FR-008, FR-015, FR-016, NFR-004
- **Surfaces**: `kiblet-checks/`, `sonar-project.properties`
- **Depends on**: IC-01; independent of IC-02
- **Risks**: real SonarQube answers cannot be tried; a local stand-in server gives the answers that the public interface documents.

### IC-04: CI and instructions

- **Purpose**: run the same command on GitHub, and tell people how to use it.
- **Requirements**: FR-010 to FR-017, NFR-001 to NFR-004, C-006, C-007, SC-002 to SC-005
- **Surfaces**: `.github/`, `README.md`
- **Depends on**: IC-02, IC-03
- **Risks**: only real runs prove it. Open the draft first. Push the four planted mistakes one at a time and wait for each red run; then try the second push. Record the links, the draft and ready times with CodeQL, and the green summary with the notice. `SONAR_ENABLED=true` without a token is proven by the test of row 5 in the Sonar contract; one more trial commit writes `true` in place of the variable to show the red job, so no setting changes. The history fold then removes the trials and leaves only signed-off commits, also those Spec Kitty made.

## What can only be seen after the merge

Runs on `main`, the cache write, the weekly CodeQL run and Dependabot's pull requests. Review checks their configuration before the merge, and the pull request says so.
