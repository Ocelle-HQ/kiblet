---
work_package_id: WP01
title: The interface file
dependencies: []
requirement_refs:
- FR-018
- FR-019
- FR-016
- C-003
- C-006
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
base_branch: kitty/mission-kiblet-approval-01MB0TRN
base_commit: 983d949e6aa7d5e954426d17ff6ad8bae3312cfb
created_at: '2026-12-30T00:50:47.144715+00:00'
subtasks:
- T001
- T002
- T003
- T004
agent: claude
history:
- at: '2026-12-30T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: openapi/
create_intent: []
execution_mode: code_change
model: sonnet
owned_files:
- openapi/owner.yaml
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Doors.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OpenApiMatchesServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/FreshProofAtRealAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/FreshProofTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgainstTheFile.java
role: implementer
tags: []
---

# WP01: The interface file

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; PD-7, PD-8, PD-12, PD-15 in [plan.md](../plan.md); all of [contracts/addresses.md](../contracts/addresses.md), the source of every name, status and code; the present `openapi/owner.yaml`, whose words and form you continue.

## Objective

The file describes all eighteen new addresses so completely that an app can be written from it now, before the server has them. The door already asks for a proof where the file says so.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP01 --agent claude`.

## Subtasks

### T001: All addresses in `openapi/owner.yaml`

Every row of the table, with `operationId`, a summary, a short description, content, success and each refusal with one example for each code (`AgainstTheFile` compares the codes with the examples). Shared schemas: `Version`, `Look`, `Answered`, `Write`, `Preview`, `Question`, `QuestionInList`, `Report`, the pages. Every field that is always there is `required`; one that can be `null` says so in its type. `limit`, `after` and the filters are query parameters. No `allOf`: each object is written whole, because the tests forbid every field that a schema does not name. Each new address has `x-planned: true`.

`newest`, `inForce` and `version` in a refusal are identifiers. `newest` with `already-answered` and `inForce` are always there, and `null` if there is none. The data of refusals (`answer`, `newest`, `inForce`, `version`, `kinds`, `yes`, `by`, `at`) stand in schemas of their own beside `FieldProblem`; the list of codes in `Problem.code` gets the new ones, also `proposal-too-long` with `limit` (built by issue 8).

### T002: What an app maker must know

In the descriptions, in plain words and only once each:

- a yes names exactly one version; there is no address that approves several;
- `shownPublic`: the table and what an empty `public` means;
- 6: every field must be sent, `rule: null` makes a new rule, the app makes the identifier, one for each thing the owner saves, and sends the same one again after a lost reply;
- 6, 7 and 11 refuse a field that this file does not name, and a key that is there twice; everywhere else the present sentence stays. 6, 7 and 11 take up to 262,144 bytes, all others 16,384. `shownPublic` and `allProjects` are only `true` or `false`. Change the shared `BadRequest` text so that it is true for both;
- sent again: what counts as a repeat;
- 401 or 403 can also come after a wait: the door is asked again before anything is stored;
- after 503: read the version or the question first, then decide;
- 14: a yes for a record without a file gives agents again only what they had by the last report, and `earlierText` must be on the screen;
- `failure` of a source and `reason` of a message name their values, and new ones can come. They are those of `Failure` and `FileFault` in `core.source`, written like every other value of this file: `not-reached`, `no-fields`;
- `x-planned: true` at the top of the file: this address is described and not there yet.

A yes to a rule is only called "approved". To a record: "treat as accepted".

### T003: The proof

Four lines more in `Doors.NEED_PROOF`: 6, 7, 11, 14. A line without an address opens nothing: show that an owner with and without proof gets 404 or 403 there, and everybody else the refusal. `FreshProofTest.theseNeedAProof` gets the written-out list of six.

### T004: Two exceptions, with a guard

`OpenApiMatchesServerTest`: an address of the file may be missing in the server only with `x-planned: true`; an address that the server has and that still carries the mark is red. `FreshProofAtRealAddressesTest` passes over planned addresses in both tests, and its count at the end still demands every other one. `OpenApiMatchesServerTest` also demands that every object in a 2xx answer lists all its properties in `required`, except the refusal in an item of address 2. That one is a schema of its own, `ItemProblem`: `type`, `title`, `status`, `code` required, and optional all data that 8 can give, also `answer` and `newest`.

`AgainstTheFile`: `placeOf` cuts off the query; `checkContent` passes over empty content if the file does not require any. `checkContent` becomes package-private. `OpenApiMatchesServerTest` calls it with empty content for address 7, and asks `GET /owner/projects?limit=1`.

## Definition of Done

- [ ] Every row, field, status and code of contracts/addresses.md is in the file, and nothing else.
- [ ] `checkOpenApiChanges` and `validateOpenApi` are green; nothing of issue 6's addresses changed except the text of `BadRequest` and the part about unknown fields.
- [ ] Red shown: mark removed from a planned address; mark on an address that exists; one proof line missing in `Doors`; one too many.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Write the requests of a small approving app from the file alone, without the contract, and list what you had to guess. Compare with contracts/addresses.md field by field. Look for a sentence that is not true for the server that the other packages will build.

## Activity Log

### WP01 implementation (java-jenny)

Files: `openapi/owner.yaml` (18 addresses, each `x-planned`), `Doors` (four proof lines), `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest`, `FreshProofTest`, `AgainstTheFile`. All owned.

`./gradlew --offline verify`: green, 117 s, `validateOpenApi` and `checkOpenApiChanges` included. Tests: checks 157, core 1155 (1 skipped), server 494, source-git 129, source-tests 20, store-sqlite 289, store-tests 96; 2340, no failure. Server coverage: 97.8 % lines, 95.6 % branches. No new compiler warning.

Red first (`:kiblet-server:test` on the three test classes, before the change of `Doors` and the helper): 4 of 15 red. Missing 403 for a version without proof; the list of six; marks of the file against `Doors`; empty content for address 7.

| Planted mistake, taken back | Red |
|---|---|
| mark removed from a planned address | `theFileAndTheServerHaveTheSameAddresses` |
| mark on an address that exists | the same |
| one proof line missing | `theseNeedAProof`, marks against `Doors`, 403 test |
| one proof line too many | `theseNeedAProof`, marks against `Doors` |
| field of a success not required (top level, nested) | `everyFieldOfASuccessIsRequired` |
| no exception for `ItemProblem` | the same |
| content of address 7 required in the file | `aQueryAndContentThatIsLeftOutAreAsTheFileSays` |
| helper skips any empty content | the same ("this content is required") |
| helper does not cut off the query | the same |
| proof test does not pass over planned | `theyWorkOnlyWithAProofThatWasGiven` |
| other test does not pass over planned | `noOtherAddressAsksForOne` |
| one address more passed over | its count |

Changed assertions: equality of file and server now leaves out marked addresses (both directions shown red above); the list of proof addresses is six (shown red above); the count of asked addresses leaves out marked ones (shown red above).

Interpretations:
1. An entry of `leftOut` is `{link, canAppear}`.
2. `differs` names fields of the content as *Version* names them; a change of reach can name `project`, `allProjects` or both.
3. In *Write*, `project` with `allProjects: false` passes the schema (only `allProjects: true` counts as the other choice); the text says to leave the other out.
4. Query `allProjects` and `ended`: "`true`, or leave it out"; `false` is not defined. A `limit` out of range is 400.
5. Address 2: an empty list is 400; a version named twice counts once (from contracts/core.md); 422 `bad-identifier` for a wrong form, also for `seen` in 14 and 15.
6. `bad-path` has no `field` in its example (the contract gives it none); the schema allows one.
7. Address 11 declares no request body.
8. `state`, `priority`, link `kind`, report `kind` and `stands` are closed lists; `failure` and `reason` are open.
9. `ItemProblem` has no `detail`.
10. The limit of 2,000 JSON tokens (PD-15) is not in the file: contracts/addresses.md does not name it.
11. The paragraph about 503 got one sentence, and the text of `limit` in *Problem* names `proposal-too-long`: two changes beside `BadRequest`, unknown fields and the list of codes.

### WP01 second round (java-jenny)

Only `openapi/owner.yaml`: review points 1 to 6, the two non-blocking ones and the app maker's sentences; no Java changed, no new address, field or code.
Green: `validateOpenApi`, `checkOpenApiChanges`, 212 examples against their schemas, 16 tests in `OpenApiMatchesServerTest`, the two proof tests and `OwnerClientTest`. No full `verify` (text only).
Address 2: an identifier of a wrong form is an unknown version (T021), so no 422 `bad-identifier` and no `format: uuid` there.
After 503 the file says for a question to send the same answer again, not to read it first (T002): an answered question is 404.

Round 3 (orchestrator): the three sentences of review 2 corrected (`links` 50, or 49 with a `source`; `inForce` among what a yes touches; "can get fewer links"), long lines wrapped. OpenAPI checks and the tests that read the file are green.
