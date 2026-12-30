---
work_package_id: WP05
title: Owner's addresses
dependencies:
- WP02
requirement_refs:
- FR-007
- FR-008
- FR-009
- FR-013
- FR-018
- NFR-004
- NFR-005
- C-004
- C-005
- C-006
- C-007
planning_base_branch: feat/kiblet-exceptions
merge_target_branch: feat/kiblet-exceptions
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-exceptions. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-exceptions unless the human explicitly redirects the landing branch.
subtasks:
- T026
- T027
- T028
- T029
- T030
history:
- at: '2026-12-30T15:20:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ExceptionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ExceptionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/DriftAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ExceptionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/DriftAddressesTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ExceptionAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ExceptionBody.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/DriftAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ExceptionAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/DriftAddressesTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Repeats.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Page.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Doors.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RepeatsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/PageTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/FreshProofAtRealAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ApprovingAppTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/FreshProofTest.java
- openapi/owner.yaml
- docs/approving-app.md
- docs/access.md
role: implementer
tags: []
tracker_refs: []
---

# WP05: Owner's addresses

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

The owner sees requests and drift reports and says yes, no or withdraws. A yes needs the fresh proof. The guides say what must be on the screen before it.

## Branch Strategy

Planning and merge branch: `feat/kiblet-exceptions`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- Strict where the promise depends on it: a check that passes work wrongly, projects apart, a yes without the owner.
- A test that proves a criterion of an issue says so in a comment, such as `issue 9, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- Gradle with Java 25 as the dispatch message says. While you work, run only the tests you need. At the end run `./gradlew verify` and note its time before and after (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decision: PD-7. Contract: [addresses.md](../contracts/addresses.md). Spec: FR-007 to FR-009, FR-018. Neighbours: `ProposalAddresses`, `ReportAddresses`, `VersionBody`.

## Subtasks

### T026: Look at requests

Addresses 1 and 2 with all fields of the contract. No refutation is `null`, never an empty text. Pages stay right while requests come in and are answered. `hiddenCharacters` comes from `HiddenCharacters.in`. With a joiner (U+200D) between two letters in one field at a time: the one request names exactly that field (`work`, `place`, `wrong`, `reason`, `sideEffects`, `refutation`). Its entry in the list and in `others` names it if it is `work`, `place` or `wrong`, and is empty for the other three.

### T027: Yes, no, withdrawal

Addresses 3 to 5 and the table *Sent again*. The approval joins the addresses that need the proof; `FreshProofTest` lists seven. A test with an agent key at all six addresses: refused as everywhere (issue 9, criterion 9).

### T028: Drift reports

Address 6. The store cuts the page; `Page` gets a second way in and keeps its place marks. The same example for `hiddenCharacters` of a drift report.

### T029: `openapi/owner.yaml`

Additions only; every answer is checked against the file. `ApprovingAppTest` gets one new test method: the app lists a request, looks at it, gives the proof and says yes. The other lines stay as they are: WP03 changes one of them in its own lane. `./gradlew checkOpenApiChanges` or the name it has here stays green (issue 9, criterion 12).

### T030: Guides for the owner

`docs/approving-app.md`: what must be on the screen before this yes, what a yes covers, say no to a name that could fit other work, a place wider than needed or a text that could mean more than one break. `docs/access.md`: look and answer by hand with `curl`, what a leaked sign-in can do, the list to look at after a leak, a key that fills the 20 places, a new key when a project becomes public. Every command was run.

## Definition of Done

- [ ] A yes without a fresh proof is refused at the real address.
- [ ] The contract is kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module; its time is noted.

## Reviewer guidance

Follow the guide by hand. Look for a yes without a proof, and for a field that an app could show wrongly.

## Activity Log

### Implementation (java-jenny)

- New: `server/owner/ExceptionAddresses`, `DriftAddresses`, `ExceptionBody`; tests `ExceptionAddressesTest` (11), `DriftAddressesTest` (3).
- Changed: `Page` (`newestFirst`), `Repeats` (three rows), `Doors` (approval in `NEED_PROOF`), `openapi/owner.yaml` (additions), both guides.
- Tests added to: `PageTest`, `RepeatsTest`, `ApprovingAppTest` (one new method), and helper `WithRules` (`asked`, `texts`).
- Red first: `:kiblet-server:test --tests` for the new and changed classes, before the addresses: "GET /owner/exceptions... is not in the file", `theseNeedAProof` expected seven, `PageTest` `UnsupportedOperationException` (stub).
- Plants, each red, then taken out: approval not in `NEED_PROOF` (5 tests, "expected 403 fresh-proof-needed but was 200"); hidden names always empty (2); refutation as "" (2); places counted from the newest (first survived, test made stronger, then red).
- `./gradlew verify`: green, 6:23 with another agent running Gradle (given baseline after WP02: 3:12 alone). Not comparable; NFR-004 to be measured alone. New test classes: 3.8 s of test time.
- OpenAPI: `validateOpenApi` no findings; `checkOpenApiChanges` no breaking changes.
- Coverage line / branch: core 99.8 / 96.7, server 98.5 / 96.3, store-sqlite 98.1 / 99.0, store-tests 99.5 / 98.7, source-git 96.3 / 96.0, source-tests 100 / 97.6, checks 98.9 / 99.1.
- Changed assertions: `FreshProofTest.theseNeedAProof`: list of addresses that need a proof, one longer. Protects: an address needing a proof that does not ask; the plant above fails on it.
- `FreshProofAtRealAddressesTest`: content line and prepared request for the approval; `state` also reads the exceptions list; held-store list one longer. `proposeRule` content moved into a helper, same values. All old checks stay; the plant fails on it.
- Interpreted: a withdrawal of a yes that ended and was not withdrawn is `exception-ended` (order of the core).
- Interpreted: drift for an unknown or malformed `project` is an empty page.
- Interpreted: the three answers read `{}` as `public-approval` does (up to 262,144 bytes); the file says so.
- Guides: commands run against a server from this lane, made-up data. Requests and the drift report were stored by a throwaway program through the core (server stopped), as this lane has no agent tools for them. Ids were picked by script, not typed at `read`.
- Not proven here: the guides name the limit of 20 requests per key in 24 hours, which the agent tools package (WP04) enforces; it is not in this lane.
- Not run by hand: `exception-ended`, `exception-not-approved`, 404 rows (covered by tests); the key steps for a public project.

### Review round 1 (java-jenny)

- `docs/access.md`: paging with `next` for the three lists. `openapi/owner.yaml`: `rejectException` example `"yes": true`. `docs/approving-app.md`: items 3 and 6.
- `ExceptionAddressesTest`: exact `askedAt`, `answer.at`, `withdrawn.at` against the stored ones, made to differ; `state=waiting` empty for an ended request; a mark of one project refused for another. Each of the four plants red, then taken out.
- `:kiblet-server:check`, `validateOpenApi`, `checkOpenApiChanges`: green (2:05). No whole `verify`.
