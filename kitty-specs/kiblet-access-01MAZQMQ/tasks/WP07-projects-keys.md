---
work_package_id: WP07
title: Projects and keys
dependencies:
- WP06
requirement_refs:
- FR-008
- FR-011
- FR-012
- FR-013
- FR-025
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T029
- T030
- T031
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ProjectAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/KeyAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProjectAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/KeyAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OpenApiMatchesServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OwnerClientTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/FreshProofAtRealAddressesTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/ProjectAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/KeyAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProjectAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/KeyAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OpenApiMatchesServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/OwnerClientTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/FreshProofAtRealAddressesTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP07: Projects and keys

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

The owner makes and changes projects and makes, lists and withdraws keys. The server does exactly what the OpenAPI file says.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP07 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-10, PD-13, PD-14, PD-17, BD-5. Contract: [contracts/addresses.md](../contracts/addresses.md). The rules for these addresses are already in `Doors`; if one is missing, stop and report.

### T029: Projects

The five addresses of the contract. Name and kinds go through `OwnerDesk.changeProject`, public and private through `setPublic`. Making a project private needs the fresh proof, making it public does not. Making a project: the order of PD-13 under one lock in the process: the identifier is free, left-over keys are withdrawn, the project is made. Tests: an old key of a removed database does not open a new project with the same identifier; an identifier that is taken changes no key; a store that fails after step 2 leaves no project; each refusal of the contract with its data; an identifier or kind of a wrong form gives `bad-identifier`, in the address `unknown-project`.

A form that was opened earlier: read the project, make it public, then send the old name and kinds. It stays public.

### T030: Keys

Make, list, withdraw. The end is a text with an offset, later than now, a year up to 9999. The key is in the answer of making it and nowhere else. Name: 100 code points, then `TextRules`. The list shows `project` and `nameInHistory`, which equals the name that the core gets for a request with this key. A withdrawn key is refused at the next request, and stays in the list. The list holds expired and withdrawn keys. A second withdrawal gives 204 and keeps the first time. Each refusal of the three rows has a test, among them `unknown-project` for the list and `unknown-key` for a key of another project. Key A works on project A, not on B, not after its end.

### T031: Server and file agree

`OpenApiMatchesServerTest`: method and path of the file and of the owner's door in both directions; the addresses with `x-fresh-proof` are those with the proof in `Doors`; each has `fresh-proof-needed` among its refusals. `OwnerClientTest`: a small client written from the file alone, reading paths and field names from it, signs in, gives a proof, makes a project and a key, and the key gets in (SC-005).

`FreshProofAtRealAddressesTest`, over a real port, with no sign-in and no proof put into a store by the test: for each address with `x-fresh-proof` in the file, sign in through `POST /owner/sign-ins` and call it: 403 `fresh-proof-needed`, and nothing changed. Give the proof through `POST /owner/proof` and call it again: it works. Every other address that needs a sign-in, except `POST /owner/proof`, is never answered `fresh-proof-needed` with the sign-in alone.

## Definition of Done

- [ ] Every answer in these tests is checked with `AgainstTheFile`.
- [ ] Red shown for: left-over keys not withdrawn; `setPublic(false)` without a proof; `provenAt` set at the sign-in; the rule with the proof for making a key removed; an address missing in the file; an address only in the file.
- [ ] The key text appears in exactly one answer.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Interrupt each action of PD-13 at each step and look what is open afterwards. Compare every refusal with the contract. Read the answer of the key list for anything that helps an attacker.

## Activity Log

### 2026-12-29T15:34Z implementer: WP07 done

Files: owner/ProjectAddresses, owner/KeyAddresses; tests ProjectAddressesTest, KeyAddressesTest, OpenApiMatchesServerTest, OwnerClientTest, FreshProofAtRealAddressesTest. Outside the owned list: Connections (ruling 24), AccessConfigurationTest (24), QuietLogTest (24), HeldTest (26), openapi/owner.yaml (25).
verify: green, 2 min 17 s. Tests: core 307, store-sqlite 245, store-tests 60, server 376 (was 343), checks 157, example adapter 20.
Red first: the new address tests before the two classes existed, 29 of 30 failed with 404 or unknown-project (the 30th reads only file and Doors, shown red below); http2StopsTheStart before the check, "nothing was thrown".

| Planted mistake | Red test |
|---|---|
| left-over keys not withdrawn | anOldKeyDoesNotOpen..., both aStoreThatFails... |
| project made before the withdrawal | both aStoreThatFails... |
| withdrawal before the identifier is free | anIdentifierThatIsTakenChangesNoKey |
| no shared lock | twoRequestsForTheSameIdentifierWithdrawOnlyOnce |
| no text check before the withdrawal | whatIsRefusedHasItsCodeAndItsData |
| private without proof / key without proof | FreshProofAtRealAddresses, OpenApiMatchesServer |
| provenAt set at the sign-in | theyWorkOnlyWithAProofThatWasGiven |
| address only in the server / only in the file | theFileAndTheServerHaveTheSameAddresses |
| x-fresh-proof missing in the file | theAddressesThatNeedAProof..., noOtherAddressAsksForOne |
| a change makes the project private | aFormThatWasOpenedEarlier... |
| end equal to now accepted; year 10000 accepted | theEndMustBeLaterThanNow; anEndThatIsNoTime... |
| key list oldest first; other spelling of a key id | theNewestKeyComesFirst...; thereIsNoOtherKeyInAProject |

Regression coverage, changed assertion: QuietLogTest turned HTTP/2 on and required HTTP_2 answers (no key in the log over HTTP/2). Ruling 24 forbids that start, so the property is gone and the answer must be HTTP_1_1. The path is now closed by http2StopsTheStart, seen red without the check. HeldTest: the clearing of ENTERED guards a race; no deterministic red for the clearing alone.
Interpretations:
- Making a project: form of identifiers, then text and limits (TextRules), then taken. Refused content changes no key.
- Making a key: name and end before the look for the project. The end must be in a year up to 9999 also in UTC.
- The kinds limit counts different kinds (ruling 4); the file's maxItems 50 is stricter than that for doubled kinds.
- Keys of a project that does not exist cannot be listed or withdrawn (ruling 3); they open nothing.

### 2026-12-29T16:19Z Review round 1

1. operations() takes HTTP methods, not operationId. 2. ask() checks the content of each request that goes well. 3. fresh-proof-needed only at marked addresses. 4. KeyAddresses.make takes no lock; the lock is a private field of ProjectAddresses (plan changed by the coordinator). 5. The three tests use AgainstTheFile.FILE. 6. owner.yaml: the two sentences; the 422 of makeKey is FieldProblem, with field: end.
Also: the unused coyote.http2 log level was taken out of application.properties (by the coordinator).
verify: green, 1 min 46 s, server 376.
Two requests succeed although the file does not allow them; they now go through sendWith and check(): a number as app name (SignInTest), 51 kinds of which two are the same (ProjectAddressesTest).

| Planted mistake | Before | Now red |
|---|---|---|
| address without operationId, only in the file | green | theFileAndTheServerHaveTheSameAddresses |
| kinds renamed in changeProject | green | aFormThatWasOpenedEarlier..., aProjectCanHaveNoKinds |
| end renamed under properties of makeKey | green | 10 tests, among them theKeyIsInOneAnswerOnly |
| fresh-proof-needed at an unmarked address | green | theAddressesThatNeedAProofAreThoseOfTheDoors |
| no lock (run again) | | twoRequestsForTheSameIdentifierWithdrawOnlyOnce |
