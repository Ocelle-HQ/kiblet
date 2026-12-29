---
work_package_id: WP03
title: Repository rules and Sonar logic
dependencies:
- WP01
requirement_refs:
- FR-008
- FR-015
- FR-016
- NFR-004
planning_base_branch: feat/kiblet-base
merge_target_branch: feat/kiblet-base
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-base. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-base unless the human explicitly redirects the landing branch.
subtasks:
- T011
- T012
- T013
- T014
- T015
- T016
history:
- at: '2026-12-28T22:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-checks/
create_intent:
- sonar-project.properties
- kiblet-checks/src/main/java/dev/ocelle/kiblet/checks/RepositoryRules.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-checks/**
- sonar-project.properties
role: implementer
tags: []
tracker_refs: []
---

# WP03: Repository rules and Sonar logic

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, `tasks.md` (Shared-file protocol, Hand-back points, Rulings), `plan.md`, and the parts of `spec.md` and `contracts/` named here.

## Objective

`verify` fails for a missing licence line, a suppression, an action that is not pinned, or a wrapper without checksum. The Sonar decision and the Sonar gate exist as tested code that the workflow only calls. (PD-5, PD-7, `contracts/sonar-decision.md`)

## Branch Strategy

Planning and merge branch: `feat/kiblet-base`. Work only in the lane worktree that the claim prints; lanes come from `lanes.json`. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first. For every new check, first show it red for the right reason, then green. Put the command and the decisive output line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation named `Generated`.
- Plain, short code. Comments only where the reason is not visible in the code. No new dependency and no extra check beyond this file.
- Gradle: set `OC_SCRATCH` to the value in the dispatch message; `source $OC_SCRATCH/env.sh` sets Java 25. Add `--offline` once the downloads are cached. When Maven Central answers 429, use `$OC_SCRATCH/bin/retry-gradle.sh <dir> <log> <args>`; one build at a time per agent.
- No git writes and no GitHub writes.

## Subtasks

### T011: Module build

`kiblet-checks/build.gradle`: `application` plugin with the main class `dev.ocelle.kiblet.checks.SonarCommand`, SnakeYAML with the version from Spring Boot's list, `run { workingDir = rootDir }`. The root folder goes to the tests as a system property. The test task is never up to date (`outputs.upToDateWhen { false }`). Refresh the lock file.

### T012: `RepositoryRules`

Input: root folder and a list of relative paths. Output: a list of findings, each `path: what is wrong`. Rules:

| Files | Finding when |
|---|---|
| `*.java` | the first line is not exactly `// SPDX-License-Identifier: EUPL-1.2`; the text contains `SuppressWarnings` or `NOSONAR`; an annotation named `Generated` is used, also with its package in front |
| `.github/workflows/*.yml`, `*.yaml`, and every `action.yml`, `action.yaml` | any `uses` value at any depth does not start with `./` and does not end in `@` plus 40 lower-case hex digits; the file is not readable YAML |
| `gradle/wrapper/gradle-wrapper.properties` | it is not in the list; it has no `distributionSha256Sum` of 64 hex digits |

Read YAML with SnakeYAML's safe constructor and walk maps and lists. The search words in this class and its tests are built from parts, so that the rule does not find itself.

Tests first, each with a bad example next to a good one, in temporary folders. Include: `@java.lang.SuppressWarnings`, `uses` in quotes, in flow style (`{uses: ...}`), with spaces before the colon, a comment that contains `uses:`, a short hash, a tag, a branch, an upper-case hash, a reusable workflow at job level, a tag in a `.yaml` workflow and in a nested `action.yml` and `action.yaml`.

### T013: The real repository

A test lists the files with `git ls-files -z --cached --others --exclude-standard` in the root folder and expects no finding. A deleted file that git still lists is skipped. If git fails, the test fails with git's message.

### T014: `SonarDecision`

A pure function for the table in `contracts/sonar-decision.md`, rows from top to bottom. Input: event name, event JSON (SnakeYAML reads JSON), actor, repository, `SONAR_ENABLED`, `SONAR_TOKEN_PRESENT`. Fields: `pull_request.draft`, `pull_request.head.repo.full_name` (`repo` is null when the head repository is deleted), `pull_request.user.login`; the test events have this shape. Test every row with its reason, and the combinations: draft or ready; own branch, fork, deleted head repository; author Dependabot, actor Dependabot, a person's push to a Dependabot branch; variable missing, `true`, `TRUE`, `false`; token yes or no; push to `main`; unknown event; broken event file; a pull request text with U+0092, which is decided like any other. SnakeYAML refuses U+007F to U+009F, so replace them with a space before reading.

### T015: `SonarGate`

Reads `.scannerwork/report-task.txt`, asks `api/ce/task` for the analysis of that task and `api/qualitygates/project_status` for its gate, at `https://sonarcloud.io`. The address can be changed only through the constructor, for tests; never through the environment, so the token cannot be sent elsewhere. Passes only as the contract says. Time limits on every request. No redirect is followed. Tests use the JDK's `HttpServer`: passed gate with zero issues; then red cases that each differ from it in one thing only: gate status not `OK`; condition status not `OK`; value not `0`; condition missing; task without analysis; answer that is not JSON; HTTP 401 and 500; a redirect (its target gets no request); missing report file. No output or exception contains the token.

### T016: `SonarCommand` and `sonar-project.properties`

- `decide`: reads `GITHUB_EVENT_NAME`, `GITHUB_EVENT_PATH`, `GITHUB_ACTOR`, `GITHUB_REPOSITORY`, `SONAR_ENABLED`, `SONAR_TOKEN_PRESENT`; appends `analyse=true|false` to `GITHUB_OUTPUT`; for a notice prints `::notice title=Sonar did not run::<reason>` and appends a line starting with "Sonar did not run" to `GITHUB_STEP_SUMMARY`; for an error prints `::error::<reason>` and ends with a code other than 0.
- `gate`: runs `SonarGate` with `SONAR_TOKEN`; a missing token is an error.
- Anything else is an error. `main` stays so small that the coverage gate passes without exclusions; the tests call the command with a map of variables and temporary files.
- `sonar-project.properties` as in PD-7, for all three modules.

## Definition of Done

- [ ] `./gradlew verify` passes; coverage of the module is at least 90 percent, without exclusions.
- [ ] Shown red once each on a scratch copy of the real repository, naming the file: a missing licence line, a suppression, a `Generated` annotation, an action pinned to a tag, a wrapper without checksum.
- [ ] `./gradlew :kiblet-checks:run --args=decide` tried by hand with made-up event files: draft, notice, error and analyse; exit codes and written files are in the log.
- [ ] Every row of the decision table has a test that names the row.

## Reviewer guidance

This is the security-relevant package. Try to make a rule miss a bad file and to make the decision green when it must be red. Remove each condition in `SonarDecision` once and see a test fail. Look for any way the token reaches output, an exception or another host.

## Activity Log

- 2026-12-28T22:30:00Z – system – Prompt created.
- Implementation – opus (java-jenny). Nothing committed.
  **Files.** `kiblet-checks/build.gradle`, `kiblet-checks/gradle.lockfile` (one line: `snakeyaml:2.7`); new `RepositoryRules`, `SonarDecision`, `SonarGate`, `SonarCommand` and the small helper `Json`; tests `RepositoryRulesTest`, `RepositoryTest`, `SonarDecisionTest`, `SonarGateTest`, `SonarCommandTest`, and the stand-in server `FakeSonar`; `sonar-project.properties`. Nothing outside the owned files.

  **Gates.** `./gradlew verify --offline --rerun-tasks` passes in the lane. `kiblet-checks`: 138 tests, 0 failed, 0 skipped (`RepositoryRulesTest` 49, `RepositoryTest` 1, `SonarDecisionTest` 41, `SonarGateTest` 33, `SonarCommandTest` 14). Coverage: lines 192 of 194, branches 109 of 112, no exclusion. The two lines without coverage are `main`.

  **Red first.** With stubs that always pass, `:kiblet-checks:test` gave `138 tests completed, 133 failed`. The other five expect a pass.
  Plants on a scratch copy of the repository, each with `./gradlew --offline verify`; each time only `theRepositoryFollowsItsRules() FAILED`, and green again after the restore:
  - licence line removed: `kiblet-core/.../ProjectId.java: the first line is not '// SPDX-License-Identifier: EUPL-1.2'`
  - suppression added: `kiblet-core/.../ProjectId.java: contains SuppressWarnings`
  - `@javax.annotation.processing.Generated("x")` added: `kiblet-core/.../ProjectId.java: uses an annotation that hides code from the coverage check`
  - `actions/checkout@v7.0.1`: `.github/workflows/ci.yml: 'actions/checkout@v7.0.1' is not pinned to a full commit`
  - checksum removed: `gradle/wrapper/gradle-wrapper.properties: has no distributionSha256Sum of 64 hex digits`
  - no git repository: `git ls-files failed: fatal: not a git repository`

  **Mutations.** 31 changes on the scratch copy, one at a time, each red on a test for that behaviour: every condition of `SonarDecision`, and the main ones of `SonarGate`, `Json`, `RepositoryRules` and `SonarCommand`. The test task also runs again with `--build-cache`.

  **By hand** (`./gradlew --offline :kiblet-checks:run --args=decide --no-daemon --quiet`, made-up event files):
  - draft: exit 0, `analyse=false`, no notice, empty summary
  - ready, not enabled: exit 0, `analyse=false`, `::notice title=Sonar did not run::Sonar is not enabled yet. ...`, summary `Sonar did not run: Sonar is not enabled yet. ...`
  - deleted head repository, enabled: exit 0, `analyse=false`, notice that it cannot receive the token, same text in the summary
  - enabled without token: exit 1, `::error::SONAR_TOKEN is missing, but SONAR_ENABLED is 'true'.`, nothing written
  - broken event file: exit 1, `::error::The event file or a GitHub variable cannot be used: not a JSON object.`, nothing written
  - enabled with token: exit 0, `analyse=true`
  - `gate` without token, `gate` without report file, no argument: exit 1 with `::error::`

  **Regression coverage.** This module had no test before, so no assertion was changed or removed.

  **Interpretations.**
  - After an error `decide` writes no `analyse` line. An empty value is not `false`, so the workflow condition cannot turn an error into a silent skip.
  - A missing `GITHUB_ACTOR`, `GITHUB_REPOSITORY` or needed event field is an error, not an untrusted pull request, which would be green. Only `head.repo` may be missing or null. A draft is decided before these are read.
  - Every push counts as `main`, because the workflow starts only for pushes to `main`.
  - The annotation rule covers every annotation whose name contains the word, because JaCoCo drops those too (from memory).
  - Unicode escapes in Java are decoded before the search. Equal YAML keys and the YAML type `!!pairs` are findings, because they could hide a `uses`.
  - Besides U+007F to U+009F, `Json` replaces U+2028, U+2029, U+FFFE and U+FFFF, and reads `\/`: valid JSON that SnakeYAML refuses or splits.
  - The time limit covers the whole answer. The limit of the JDK request ends with the headers.

  **Not proven.** The formats of GitHub's event file and of SonarQube Cloud's answers come from the prompt, Pulse's script and memory. No real event and no real analysis was tried. `sonar-project.properties` was not read by a scanner; it names `kiblet-server` folders that exist only after WP02 is merged.

- Review round 1 – opus (java-jenny). Changed `RepositoryRules`, `Json`, `RepositoryRulesTest`, `SonarGateTest`; nothing committed.
  - Every YAML node that is not a map, a list or a plain value (text, number, true or false, date, empty) is now a finding, so `!!set` cannot hide a `uses`. New example `!!set {uses: someone/action@v1}` failed first: `[] ==> expected: <1> but was: <0>`. The good workflow example now also has empty values, numbers, a date and a boolean.
  - `Json` also catches `IllegalArgumentException`. The new answer with `!!float` and the token failed first: `SonarQube Cloud gave an unexpected answer: For input string: "made-up-token"`.
  - Plant on a scratch copy, `- !!set {uses: someone/a@v1}` in `ci.yml`, `./gradlew --offline verify`: `theRepositoryFollowsItsRules() FAILED`, `.github/workflows/ci.yml: contains a YAML type that is not checked`. The copy without the plant was green.
  - Regression coverage: no assertion changed or removed; examples were only added.
  - `./gradlew verify --offline` passes in the lane: 140 tests in `kiblet-checks`, 0 failed, 0 skipped; lines 193 of 195, branches 119 of 122.
- Follow-up after approval: two Sonar findings, opus (java-jenny).
  - S2142: `SonarGate` sets the interrupt flag again. The new test failed first with `expected: <true> but was: <false>`.
  - S8786: `AnnotationSearch` replaces the annotation regex and reads the text once. 80,000 times `@/*` took 50 s before and 1 ms now. On 3,000,000 random texts without unusual characters it gave the same answers as the regex. The review found that they differ on `€` in names and on a form feed in `//` comments, where the new code follows Java.
  - `./gradlew verify` on the whole tree passes: 177 tests, 0 failed, 0 skipped.
- Second follow-up: two unicode forms that hid an annotation, found in the review of WP04, opus (java-jenny).
  - `JavaText` decodes escapes as the compiler does and drops ignorable characters from names. The examples `@Gen\u0000erated`, `@/* \\u002a/ */Generated` and `SuppressWarnings` with a soft hyphen failed first: `[] ==> expected: <1> but was: <0>`.
  - `JavaText` and the compiler's own reader agreed on 1,000,000 random texts.
- Third follow-up, from the re-check: a file with half of a surrogate pair is refused, because the compiler reads the escapes after it in its own way. The example failed first: `[] ==> expected: <1> but was: <0>`. `./gradlew verify` passes: 177 tests, 0 failed, 0 skipped.
