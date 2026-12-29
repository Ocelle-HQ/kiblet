# Tasks: Kiblet base

Four work packages. WP02 and WP03 run in parallel after WP01; WP04 joins them.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Wrapper and modules | WP01 | |
| T002 | Root build with coverage gate and `verify` | WP01 | |
| T003 | Lock files | WP01 | |
| T004 | `ProjectId` | WP01 | |
| T005 | Property test helper with a seed | WP01 | |
| T006 | Architecture rule with bad and good examples | WP01 | |
| T007 | Server module build | WP02 | [P] |
| T008 | Start class and settings | WP02 | |
| T009 | Start through `main` | WP02 | |
| T010 | Packaged jar as a process, loopback test | WP02 | |
| T011 | Checks module build | WP03 | [P] |
| T012 | Repository rules | WP03 | |
| T013 | Rules on the real repository | WP03 | |
| T014 | Sonar decision | WP03 | |
| T015 | Sonar gate | WP03 | |
| T016 | Sonar command and properties | WP03 | |
| T017 | CI workflow | WP04 | |
| T018 | CodeQL and Dependabot | WP04 | |
| T019 | README | WP04 | |
| T020 | Local proof | WP04 | |
| T021 | Trials on GitHub | WP04 | |

## Work Packages

### WP01: Build and core

**Goal**: `./gradlew verify` passes and protects the core. **Priority**: P1. **Independent test**: planted mistakes on a scratch copy.
**Prompt**: [tasks/WP01-build-and-core.md](tasks/WP01-build-and-core.md). **Subtasks**: T001 to T006.
**Dependencies**: none

### WP02: Server that stays on loopback

**Goal**: one jar that starts, answers and stays on loopback. **Priority**: P1. **Independent test**: start the jar.
**Prompt**: [tasks/WP02-server.md](tasks/WP02-server.md). **Subtasks**: T007 to T010.
**Dependencies**: Depends on WP01

### WP03: Repository rules and Sonar logic

**Goal**: rules and Sonar decisions as tested code. **Priority**: P1. **Independent test**: bad and good examples, the decision table.
**Prompt**: [tasks/WP03-checks-and-sonar-logic.md](tasks/WP03-checks-and-sonar-logic.md). **Subtasks**: T011 to T016.
**Dependencies**: Depends on WP01

### WP04: CI and instructions

**Goal**: the same command on GitHub, proven by real runs. **Priority**: P1. **Independent test**: the trial table.
**Prompt**: [tasks/WP04-ci-and-readme.md](tasks/WP04-ci-and-readme.md). **Subtasks**: T017 to T021.
**Dependencies**: Depends on WP02, WP03

## Shared-file protocol

| File | Owner | Others | Allowed edit |
|---|---|---|---|
| `kiblet-server/build.gradle`, `kiblet-server/gradle.lockfile` | WP02 | WP01 | create the minimal version |
| `kiblet-checks/build.gradle`, `kiblet-checks/gradle.lockfile` | WP03 | WP01 | create the minimal version |
| `build.gradle`, `settings.gradle`, `buildscript-gradle.lockfile` | WP01 | WP02, WP03, WP04 | only a fix that the package cannot do without, reported first |

Lock files are never merged by hand: after a merge they are written again.

## Hand-back points

- **H-1** (WP04, T020): stop before anything is pushed. The orchestrator commits, merges the lane into `feat/kiblet-base`, pushes that branch and opens the draft.
- **H-2** (WP04, T021): the orchestrator pushes each trial to `feat/kiblet-base` as one commit, waits, sends the run link back, then reverts it and pushes the revert before the next step. At the end it puts WP04's description text into the pull request.

## Orchestration rules

- Agents write no git and no GitHub state. The orchestrator commits after a scope check and a key check, and merges lanes: WP01 into WP02 and WP03, then both into WP04.
- `feat/kiblet-base` is pushed after each finished phase and whenever approved work is on it. Exception: WP04 is pushed there before its review (H-1, H-2), because the review needs the runs. No other branch is pushed.
- The history is folded at the end: one planning commit, then one per work package. Every commit is signed off. The tree stays identical.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | sonnet | java-jenny | well specified, mechanisms already tried |
| WP02 | sonnet | java-jenny | well specified |
| WP03 | opus | java-jenny | guards that must not fail open |
| WP04 | opus | implementer-ivan | CI |
| reviews | opus | reviewer-renata | every package |

## Operator steps (not work packages, nothing waits for them)

1. Before the first merge if possible: a rule on `main` that asks for a pull request and the `verify` check.
2. After CodeQL has run once: make it required too.
3. After the merge, enable Sonar. The SonarQube Cloud project `Ocelle-HQ_kiblet` and a `SONAR_TOKEN` that this repository can see exist already. In the project, set the main branch to `main` (it is `master` now) and put `Number of issues on new code = 0` in its gate. Then set the variable `SONAR_ENABLED` to `true`. The first run on `main` after that is red, because SonarQube Cloud has no gate result yet. Run that job again.

## Follow-ups after the merge

Look once at: the first run on `main` and its cache write, the first weekly CodeQL run, the first Dependabot pull requests.

When Sonar is enabled: give the scan the library files (`sonar.java.libraries`, `sonar.java.test.libraries`). Without them it can miss some issues.

## Rulings

- **`ProcessHandle` is refused in the core too.** It reaches processes, so it falls under the intent of the allow list.
- **The reviewer in the event log.** It names "user" for WP01 and WP02, because no reviewer was passed. The review agent did both reviews.
- **The trial "Sonar on, no token" ran a real analysis.** The issue lists the token as a later step, and nobody checked whether one exists. The repository can see one, so the scan ran and SonarQube Cloud created the project. The trial was reverted at once and repeated with the token flag set to `false`, which gave the planned result. Nothing was changed or deleted on SonarQube Cloud. The maintainer decided on 29 December 2026 that the project stays.
- **The `baseline-tests.json` files show a failed pytest run.** Spec Kitty tried pytest, got no report and recorded one failure. No test of this project ran in it, and the project does not use pytest.
- **Accept runs with `--lenient`.** Spec Kitty expects `src/`, `tests/` and `docs/` at the top. A Gradle build with three modules has them per module.
- **The two findings of the real Sonar analysis are fixed in this mission**, in `kiblet-checks`.

## Readiness

**Regression coverage**: no test exists yet, so none changes. Not applicable.

**Handoff**

| Edge | Merged into | Start ref of the next | How to verify |
|---|---|---|---|
| WP01 to WP02 | lane of WP02 | lane branch of WP01, approved | `git merge-base --is-ancestor <WP01 lane> HEAD`; `ProjectId.java` exists |
| WP01 to WP03 | lane of WP03 | lane branch of WP01, approved | same |
| WP02 and WP03 to WP04 | lane of WP04 | both lane branches, approved | same for both; `./gradlew verify` green before any edit |

No red interval is planned: every package ends with a green `./gradlew verify`. Trials are red on purpose, one commit each, and are gone in the final tree.

**Probes**: done during planning, see `research.md` R-1. What remains open is only visible on GitHub and is in the trial table of WP04 (owner: the orchestrator; stop condition: a result other than the one in the table, or red for another reason, sends the package back).
