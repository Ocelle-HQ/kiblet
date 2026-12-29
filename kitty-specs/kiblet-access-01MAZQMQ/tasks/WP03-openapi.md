---
work_package_id: WP03
title: The OpenAPI file and its check
dependencies: []
requirement_refs:
- FR-023
- FR-024
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T010
- T011
- T012
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: openapi/
create_intent:
- openapi/owner.yaml
- kiblet-checks/src/test/java/dev/ocelle/kiblet/checks/OpenApiCheckTest.java
execution_mode: code_change
model: sonnet
owned_files:
- openapi/**
- kiblet-checks/**
role: implementer
tags: []
tracker_refs: []
---

# WP03: The OpenAPI file and its check

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

One file describes the owner's door so well that an app can be written from it alone. A harmful change of it makes `verify` red, a harmless one passes.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decision: PD-10. Evidence: [research.md](../research.md) R-20 to R-22. Source of the file: [contracts/addresses.md](../contracts/addresses.md), every row. A working Gradle prototype with the checksums is named in the dispatch message.

### T010: `openapi/owner.yaml`

OpenAPI 3.1, only the owner's door. For each address: what it does in one or two sentences, content, success, each refusal of the table with an example, and whether it needs a sign-in or a fresh proof. One schema for problems; `code` is plain text with the list of codes in its description, never an `enum`. Every field that an answer always has is `required`. `example:`, not `examples:`, inside schemas (R-21). Bearer scheme for the sign-in; the sign-in address has `security: []`. A field `x-fresh-proof: true` marks the addresses that need the proof. The description on top tells a maker of an app: how to sign in, to keep the last sign-in as `earlier`, what `wait` means, to accept unknown codes and fields, and that the app's own web address must be named in `kiblet.origins`. Example secrets are visibly fake.

### T011: `oasdiff` in the build

In `kiblet-checks/build.gradle`: `oasdiff` 1.46.0 as a dependency from its GitHub release through an `ivy` repository that serves only this group, one file for each system, unpacked into the build folder. The SHA-256 of the archive is checked before anything runs; a wrong one stops the build. Two tasks in `check`:

- `validate --fail-on INFO openapi/owner.yaml`
- `breaking-files --fail-on ERR <old> openapi/owner.yaml`, where `<old>` is the file at `git merge-base origin/main HEAD`. Without a file there it passes and says so. Without `origin/main` (a copy without history) it fails with a sentence that says what to fetch. Never a silent pass for any other error of git.

`ci.yml` does not change: it already fetches the whole history.

### T012: Harmful and harmless changes

A parameterised test runs the same program with the arguments of the task on small made-up files. Take the arguments from one place, so that test and task cannot differ. Harmful, each red: address removed, method removed, new required field in the content, field removed from an answer, type of a field changed, a required answer field becomes optional, success status changed, a longest length made shorter. Harmless, each passes: new address, new optional field in the content, new field in an answer, new refusal, text of a description. Also: a file that is not valid, and an example that does not fit, are red.

## Definition of Done

- [ ] Each row of contracts/addresses.md is in the file, and nothing else.
- [ ] Red shown for: `--fail-on ERR` left out; a wrong checksum; a removed address against a scratch copy with two commits.
- [ ] `./gradlew verify` works offline after the first download.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Write down what an app maker would still have to ask after reading only the file. Compare every status, code and field with contracts/addresses.md.

## Activity Log

### 2026-12-29 - implementer (java-jenny): done, verify green

Files: `openapi/owner.yaml` (new), `kiblet-checks/build.gradle`, `kiblet-checks/gradle.lockfile` (written by Gradle), `kiblet-checks/src/test/java/dev/ocelle/kiblet/checks/OpenApiCheckTest.java` (new). Nothing outside the owned list.
`verify --rerun-tasks --offline`: green, 86 s. Tests / line / branch: core 273 / 99.2 / 100; store-tests 28 / 98.9 / 99.0; store-sqlite 155 / 98.1 / 99.5; server 17 / 97.5 / 95.0; checks 157 (17 new) / 98.9 / 99.1.
The first download of oasdiff came through Gradle from the release; all later runs were offline.

| Shown red | How | Decisive line |
|---|---|---|
| 8 harmful cases | `--fail-on ERR` left out | 157 tests, 8 failed (expected 1, was 0) |
| example that does not fit | `--fail-on INFO` left out | `anExampleThatDoesNotFitIsRed` failed: only `info example-violates-schema` |
| checksum | first digit of the expected sum changed | `The SHA-256 of ... is f426..., expected 0426...` |
| file check before the file existed | `validateOpenApi` | `openapi/owner.yaml: no such file or directory` |
| the real file | wrong types planted in examples | 4 x `example-violates-schema` |
| removed address | scratch copy, two commits, `/owner/proof` removed | `api-path-removed-without-deprecation ... POST /owner/proof` |
| no `origin/main` | same copy without the ref | `No common commit with origin/main ... Run "git fetch origin main"` |
| base blob or tree missing | object moved away in the copy | `Git cannot read openapi/owner.yaml of commit ...` |

Without the file on the base: passes with `new file, not in base ref, skipped` (also the state of this branch).

Regression coverage: no existing test or assertion changed or removed.

Interpretations and findings:
- oasdiff alone passes, as a new file, when git cannot give the base file (missing blob or tree). So the task first runs `git ls-tree` and `git cat-file -e`.
- The contract names no `code` for 405, 406 and 415. The file invents none: the top description names the three statuses. 404 `not-found` and 405 cannot come from a listed operation. WP05 chooses the codes; adding them to the file is harmless.
- `withdrawnAt` is always in the answer, `null` while not withdrawn (required, type string or null). WP07 must send it so.
- Limits in the file beyond the contract table: project name 10000 and 50 kinds (core `TextRules`), app and key name 100. Password length is only in the text, because a schema limit would suggest 400 or 422 where the answer is `wrong-password`.
- `DELETE .../keys/{key}` lists only `unknown-key`, as the table does. The contract's sentence on ill-formed identifiers also allows `unknown-project` there; WP07 should settle it.
- 422 answers that always carry `field` have their own flat schema (`FieldProblem`), as has `wait` (`WaitProblem`); no `allOf`.
- The build picks oasdiff for Linux (amd64, arm64) and macOS; Windows is not provided for.
