---
work_package_id: WP04
title: CI and instructions
dependencies:
- WP02
- WP03
requirement_refs:
- FR-010
- FR-011
- FR-012
- FR-013
- FR-014
- FR-015
- FR-016
- FR-017
- NFR-001
- NFR-002
- NFR-003
- NFR-004
- C-003
- C-006
planning_base_branch: feat/kiblet-base
merge_target_branch: feat/kiblet-base
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-base. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-base unless the human explicitly redirects the landing branch.
subtasks:
- T017
- T018
- T019
- T020
- T021
history:
- at: '2026-12-28T22:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: implementer-ivan
authoritative_surface: .github/
create_intent:
- .github/workflows/ci.yml
- .github/workflows/codeql.yml
- .github/dependabot.yml
execution_mode: code_change
model: opus
owned_files:
- .github/**
- README.md
role: implementer
tags: []
tracker_refs: []
---

# WP04: CI and instructions

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show implementer-ivan` and apply it. Then read, in this order: this file, `tasks.md` (Shared-file protocol, Hand-back points, Rulings), `plan.md`, and the parts of `spec.md` and `contracts/` named here.

## Objective

GitHub runs the same command as a computer, in one job, fast and honest. The README says how to build, test and start. Real runs prove it. (PD-7, PD-8)

## Branch Strategy

Planning and merge branch: `feat/kiblet-base`. Work only in the lane worktree that the claim prints; lanes come from `lanes.json`. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first. For every new check, first show it red for the right reason, then green. Put the command and the decisive output line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation named `Generated`.
- Plain, short code. Comments only where the reason is not visible in the code. No new dependency and no extra check beyond this file.
- Gradle: set `OC_SCRATCH` to the value in the dispatch message; `source $OC_SCRATCH/env.sh` sets Java 25. Add `--offline` once the downloads are cached. When Maven Central answers 429, use `$OC_SCRATCH/bin/retry-gradle.sh <dir> <log> <args>`; one build at a time per agent.
- No git writes and no GitHub writes.

## Subtasks

### T017: `ci.yml`

Exactly PD-8 and PD-7, pins from `research.md` R-2, each with its tag as a comment. Workflow name `CI`, job `verify` on `ubuntu-24.04`. Steps:

1. checkout, `persist-credentials: false`, `fetch-depth: 0`;
2. setup-java, temurin, `25.0.5+8`;
3. setup-gradle with `cache-read-only` and `cache-provider: basic`;
4. `./gradlew verify --no-daemon`;
5. `id: sonar`: `./gradlew :kiblet-checks:run --args=decide --no-daemon --quiet` with `SONAR_ENABLED: ${{ vars.SONAR_ENABLED }}` and `SONAR_TOKEN_PRESENT: ${{ secrets.SONAR_TOKEN != '' }}`;
6. scan action, only if `steps.sonar.outputs.analyse != 'false'` (a wiring mistake must be red, not skipped), with `SONAR_TOKEN`;
7. `./gradlew :kiblet-checks:run --args=gate --no-daemon --quiet`, same condition, with `SONAR_TOKEN`.

The token appears in steps 6 and 7 only. Nothing from the pull request (title, branch name) is put into a `run` line.

### T018: `codeql.yml` and `dependabot.yml`

CodeQL: name `CodeQL`, triggers, group and draft rule from PD-8, weekly on a quiet hour, `java-kotlin`, `build-mode: none`, `timeout-minutes: 12`, permissions `contents: read`, `actions: read`, `security-events: write` on the job. Dependabot: `gradle` and `github-actions` at `/`, weekly, one group each with pattern `*`.

### T019: README

Replace "Nothing is built yet" by the truth: a server that starts and answers a health request, no features yet. Short sections: Build and test (`./gradlew verify`, needs Java 25 and git), Start (`java -jar kiblet-server/build/libs/kiblet-server.jar`, health with `curl`), Settings (loopback by default, `--server.address`, `--server.port`, and one warning that there is no sign-in yet), Refresh the locks (command from WP01), Repeat a failed property test (`-Pseed`). Plain words, no plans or dates.

### T020: Local proof

Run `./gradlew verify` in a real fresh clone of the lane (`git clone` into the scratchpad, then copy your uncommitted `.github/` and `README.md` into it), start the jar, ask for health. Read both workflows with a YAML parser and compare them line by line with PD-7 and PD-8. **Hand-back point H-1**: report; the orchestrator commits, pushes and opens the draft pull request.

### T021: Trials on GitHub (done by the orchestrator)

The orchestrator pushes and records; you prepare the patch for each trial in the scratchpad and check afterwards that the log shows the right reason. One trial at a time, in this order, waiting for the result. You also write the text of the pull request description: this table with run links and decisive lines, both times, and what could not be proven. The orchestrator puts it there.

| Trial | Expected |
|---|---|
| draft run | green, under 5 minutes, no Sonar notice, CodeQL skipped |
| coverage below 90 percent | red, names module and counter |
| missing licence line | red, names file |
| suppression | red, names file |
| action pinned to a tag | red, names workflow |
| mark ready after the last revert, without a push (the ready run) | CI and CodeQL start for the same commit as the last draft run; green, under 12 minutes with CodeQL, notice and summary "Sonar did not run" with the reason that it is not enabled yet |
| `SONAR_ENABLED` written as `true` in the workflow, pull request ready | red in step `sonar`, token missing; scan and gate do not run |
| second push during a run, pull request ready | the CI run and the CodeQL run of the older commit are cancelled |

## Definition of Done

- [ ] Fresh clone: `./gradlew verify` green, the jar answers.
- [ ] Every row of the trial table has a run link and the decisive log line in the pull request description.
- [ ] The pull request description has the times of the draft and the ready run, elapsed, with CodeQL.
- [ ] The final tree contains none of the trials.
- [ ] The pull request description lists what could not be proven before the merge: runs on `main`, cache write, weekly run, Dependabot, a real Sonar analysis.

## Reviewer guidance

Check permissions, conditions and pins against PD-7 and PD-8 yourself, also what each step sees for a fork and for Dependabot. Open the run links and read the reason of each red run. Try the README commands literally.

## Activity Log

- 2026-12-28T22:30:00Z – system – Prompt created.
- 2026-12-28T23:26:06Z – opus (implementer-ivan) – T017 to T020 done, stopped at H-1. T021 is prepared, not run: no workflow has run on GitHub yet.
  - Files: `.github/workflows/ci.yml`, `.github/workflows/codeql.yml`, `.github/dependabot.yml`, `README.md`. All owned.
  - Fresh clone plus these files: `./gradlew verify --no-daemon` gives `BUILD SUCCESSFUL`, 176 tests, 0 failed, 0 skipped. The jar answers `{"groups":["liveness","readiness"],"status":"UP"}` with 200, by default and with `--server.address=127.0.0.1 --server.port=9090`. The README's lock command leaves the lock files unchanged; `verify -Pseed=42` passes.
  - Both workflows and `dependabot.yml`, read with a YAML parser, match PD-7 and PD-8 in all 21 compared points. `actionlint` 1.7.7 reports nothing. The five pins are the commits behind their tags (`git ls-remote`), and the inputs exist at the pinned commits.
  - Decision step with made-up event files and the workflow's own command: draft `analyse=false` without a notice; ready and not enabled: notice, summary, `analyse=false`; fork and Dependabot with `true`: notice, `analyse=false`; `true` without a token: exit 1, `::error::SONAR_TOKEN is missing, but SONAR_ENABLED is 'true'.`; `true` with a token: `analyse=true`. `--quiet` keeps the `::notice` and `::error` lines.
  - Red once each with `./gradlew verify --no-daemon` on a scratch copy:
    - Coverage: `Rule violated for bundle kiblet-core: lines covered ratio is 0.62, but expected minimum is 0.90`.
    - Licence: `KibletServer.java: the first line is not '// SPDX-License-Identifier: EUPL-1.2'`.
    - Suppression: `ProjectId.java: contains SuppressWarnings`.
    - Pin: `.github/workflows/ci.yml: 'actions/checkout@v7.0.1' is not pinned to a full commit`.
  - The patches for the second push and for `SONAR_ENABLED: true` keep `verify` green.
  - Regression coverage: no test or assertion was changed or removed.
- Trials on GitHub, run by the orchestrator: all rows of the trial table gave the planned result. Links, times and decisive lines are in pull request 10. The Sonar trial needed a second attempt, see the rulings in `tasks.md`.
