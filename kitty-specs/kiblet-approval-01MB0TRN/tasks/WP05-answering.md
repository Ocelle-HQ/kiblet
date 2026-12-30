---
work_package_id: WP05
title: 'Answering: approve, write, reject, withdraw'
dependencies: 
- WP04
requirement_refs:
- FR-004
- FR-005
- FR-006
- FR-007
- FR-008
- FR-010
- FR-012
- FR-013
- FR-016
- FR-017
- NFR-001
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T018
- T019
- T020
- T021
- T022
- T023
- T024
history:
- at: '2026-12-30T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
agent: claude
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/AnswerAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Written.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/StrictContent.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Repeats.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AnswerAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WriteAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/StrictContentTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RepeatsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AnswerRacesTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/FreshProofTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/RealPort.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/AnswerAddresses.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Written.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/StrictContent.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Repeats.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AnswerAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/WriteAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/StrictContentTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/RepeatsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AnswerRacesTest.java
role: implementer
tags: []
---

# WP05: Answering: approve, write, reject, withdraw

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; PD-2, PD-3, PD-5, PD-7, PD-9 (server), PD-11 to PD-13, PD-15 in [plan.md](../plan.md); R-8 in [research.md](../research.md); rows 2, 6 to 9, 11, *Write*, *Answered*, `shownPublic` and "Sent again" in [contracts/addresses.md](../contracts/addresses.md).

## Objective

The owner's yes counts for exactly the version that was on the screen, once, only with a sign-in and a fresh proof.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Subtasks

### T018: `StrictContent`

No converter. 6, 7 and 11 take `@RequestBody LongText` of issue 8 (7 and 11 also nothing), and `StrictContent` parses its text with a mapper of its own, inside `LongText.with(work)`. That call works once; over 16,384 bytes only two run at the same time in the whole server, and after 10 seconds without a place the answer is 503 `storage-failed`. So nothing in it waits for the store, and what leaves it is small: the way to `Content` and `TextRules.check` happen inside, the refusals come through unchanged, and the desk is called outside. `StrictContent` catches the exception of its JSON reader itself and makes it 400; let out, it would be 500. A byte order mark at the start is 400 too. Test both. The rules: unknown fields and double keys refused, also in a link; at most 2,000 tokens, also for short content; a list where an object belongs is 400; `shownPublic` and `allProjects` are only `true` or `false`, so `1`, `"true"` and `""` are 400.

Tests: 40,000 characters over text, reason, source and paths, each written as `\uXXXX`, with 49 links get in (the core keeps the source as a link, so 50 links and a source are 422 `too-many`); 262,145 bytes are 400; 2,001 tokens are 400; `Content-Type: application/example+json` is 415 and changes nothing; 7 without content and without `Content-Type` works; a text of 60,000 characters is 422 `too-long`, not 400; a held request to 7 whose sign-in ends is refused and nothing is stored; 16,385 bytes at another address stay 400, and unknown fields there stay ignored.

If `LongText` is not there when this package is due, stop and report. The orchestrator takes that class, its helper and its test from the branch of issue 8 only once they exist and are green without the agents' address. Leave `Connections` alone, issue 8 changes it. Repeat the trial of R-8 by hand with the packaged jar: as many requests as get a connection each hold back the last byte and then send it at the same moment, also while the store is held; with 256 MB, and with 1 GB while a source folder of 2,000 files is read. Numbers in the log.

`allProjects: false` beside `project` is the same as leaving it out. 7 and 11 also take empty content sent with `Content-Type: application/json`. `AgainstTheFile` does not notice data that is missing in a refusal: the tests of 2, 6, 7 and 11 look at `answer`, `newest`, `inForce` and `version` themselves.

### T019: Address 6

`FreshProofTest.theAddressesOfVersionsAndRecordsAskForAProof` expects 405 for this address since WP04, because only the reading exists. Now it is 404 again, as for the others: take the two lines about 405 out. `RealPort` decodes each chunk of an answer by itself and breaks a character that lies across two; collect the bytes first.

`Written` is the content and the way to `Content`. Which field may be null stands in the contract; each other one missing or null is 400: a test that takes a good request and leaves out each field in turn, also of a link. Refusals of the core name the field as it was sent.

### T020: Addresses 7, 8, 9, 11

7 may come without content. *Answered* with `public` from the preview. The version in the reply is the state now. At 7 and at 6, for a rule for one project: with `shownPublic: true` and the project public, `public` holds the preview and `publicApproval` is set. Left out: `publicApproval` is null, `appliesToPublicProject` is true, `public` is empty; the same if the project becomes public between look and yes. `shownPublic: true` for a private project is 409 `needs-separate-yes`, and nothing is stored.

### T021: Address 2

1 to 100 identifiers, one change of the core; `problem` is what 8 would give, also for a repeat (rejected already: `rejected: true`). A wrong form is an unknown version, given back as it was sent. 101 identifiers: 422 `too-many`, `field: versions`, `limit: 100`; none: 400; nothing is rejected then. One of three was overtaken: `rejected: false` with `not-newest`, the two others are rejected. Once by hand, with the data of T017: 100 rejections in under 1 second.

### T022: `Repeats`

The table "Sent again", one method for each row, only after a refusal of the core and never after a failed store. A test for each row: the same again, the same after the project, the rule or the version changed since, and the opposite, which is refused. The history has no new entry after a repeat. `AlreadyAllowed` of the core never gets out: at 11 it is the success of a repeat, also when two requests come at the same moment. The interface file does not know the code `already-allowed`.

### T023: Races, over a real port

A yes and a no at once: one counts, the other gets the answer that counted. The same write twice at once: one version. Look, an agent proposes, write: in force is what the owner wrote (SC-002). Look, an agent proposes, approve: refused, with the newest. No time limits. Sequences run one request after the other. The two at once are both sent while the store is held; either may win.

### T024: Proof

6, 7 and 11 join `FreshProofAtRealAddressesTest` with what each needs to succeed. Also a proof that is 10 minutes old, two yeses with one proof, and a yes that waits for the store while the proof runs out. After the proof ran out, the next yes works after a new one.

## Definition of Done

- [ ] `FreshProofAtRealAddressesTest`: no other request of the owner runs before the store is held.
- [ ] Each test that needs a public project makes it itself.
- [ ] Identifiers in the address and in the content go through `VersionAddresses.identifier` of WP04.
- [ ] A missing `priority` is 400 (the core takes a missing one as P0).
- [ ] Each code under "Own refusals" of these rows comes in a test.
- [ ] Rows 2, 6 to 9, 11 answer as the file says; their `x-planned` is gone.
- [ ] Red shown: `Repeats` without the comparison of the content; a repeat accepted after the opposite answer; a missing `rule` taken as null; an unknown field ignored; the token limit left out in the trial.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Be the attacker. Make something in force that the owner did not see: by overtaking, by a repeat, by a forgotten or misspelt field, by two apps, by a store that fails after storing, by a sign-in or proof that ended, by an agent's key. Then check that an honest app is never told that something was stored when it was not.

## Activity Log

### 2026-12-30 implementer (java-jenny): T018 to T024

- Files (lane): new `AnswerAddresses`, `Written`, `StrictContent`, `Repeats`; tests `AnswerAddressesTest` (19), `WriteAddressTest` (17), `StrictContentTest` (6), `RepeatsTest` (14), `AnswerRacesTest` (4). Changed: `FreshProofTest`, `RealPort`, `FreshProofAtRealAddressesTest` (3, one new), `openapi/owner.yaml` (six `x-planned` removed, nothing else). Not owned: `WithRules` (helpers for the new tests), `VersionAddresses` (`inAddress` is no longer private). `Doors`, `Problems`, `LongText`, `LongTexts`, `Connections`: untouched.
- Red first: before the classes were there, the tests of the addresses failed with 404 `not-found`, `FreshProofTest` on 404 against 405.
- `verify` in the lane: green, 124 s. Server: 613 tests. New classes: 100 percent of lines and branches.

| Planted in a copy, each alone | Red on |
|---|---|
| `Repeats`: content, rule, first of its rule, proposer, yes, or `shownPublic` not compared | 200 where 409 `version-exists` or `already-answered` belongs |
| yes accepted after a no; no after a yes; any ended version as withdrawn; ended version without the approval for public projects | 200 where 409 belongs |
| `AlreadyAllowed` let out; a replaced version with the approval refused | repeat of 11 |
| a failed store taken for a repeat | `StoreFailed` expected, nothing thrown |
| `public` without the approval, or of a version that ended meanwhile; the refusal of the preview let out | `public`, or 200 |
| missing `rule` taken as null; unknown field ignored; key twice; no type of a boolean or a text; exception of the reader let out; both reaches; other priority taken as P0; `part` or `rule` in the wrong link | 200, 404 or 500 where 400 belongs |
| no token limit | 2,001 tokens expected 400 |
| content of 11 not looked at; 101 at once; one named twice listed twice; loose identifier; text checked only by the desk | the assertion of each |
| 6, 7 or 11 without a line in `Doors`; proof of 11 minutes; door not asked inside the change | 200 where 403 belongs |
| `RealPort` decodes each chunk alone | text of the largest rule |

- Changed assertions: `FreshProofTest` expects 404 for all four again. It protects that with a proof the request gets behind the door; without the address it was red (405), without the line in `Doors` it is red on the 403. `FreshProofAtRealAddressesTest`: the same assertions with more state, and new ones for a proof of 10 minutes and a second yes with one proof.
- Trial with the packaged jar, all requests of 262,144 bytes, last byte held back, then sent at the same moment. Nothing ran out of memory, and the server answered afterwards each time.

| Memory | Content | Requests | Answers |
|---|---|---|---|
| 256 MB | one long text; escaped text; 87,000 empty links | 341 each | all 422; all 422; all 400; at most 1.1 s |
| 256 MB, store held for 5 s | one long text; empty links | 341 each | all 422; all 400; at most 1.3 s |
| 256 MB, store free, and held for 5 s | the largest rule | 341 each | all 200, 103 s and 110 s |
| 1 GB, 2,000 files being read | one long text; escaped text; empty links | 682 each | all 422; all 422; all 400; at most 1.3 s |
| 1 GB, 2,000 files being read | the largest rule | 682 | all 200, 353 s |
| 256 MB, token limit left out | 87,000 empty links | 341 | all 400, 3.9 s in place of 0.6 s |

- **The last row is not red:** without the token limit the server no longer ends, because `LongText` lets only two be parsed at a time. The limit is shown red in `StrictContentTest` only.
- The largest rules take long because each change and each answer reads all rules of the store, one after the other.
- When the client of the trial gave up after 240 s, the server logged "A request failed" 65 times. With a client that waits there was none. I take it for the closed connections; the cause was not looked at.
- Speed, once, SQLite, 3,000 rules of 3 versions: 100 rejections 142 to 155 ms, the first time 462 ms; a yes 280 to 436 ms; a write 448 to 518 ms.
- **Not in a test:** `reach-not-covered` at 7. The core checks it at the proposal, and neither reach changes afterwards, so I found no way to get it at a yes. It is tested at 6.
- Interpretations: an identifier or kind of a wrong form in the content is 422 `bad-identifier` with its field, in a link `rule` or `version` (contract of issue 6). `project: null` beside `allProjects: true` is 400. A repeat of 6 also needs the yes to be stored, which the table does not say: a version that the owner only proposed is `version-exists`. The source is the first link of the content. In 2, one text that is sent twice gives one item; the same identifier in small and capital letters gives two.

### 2026-12-30 implementer (java-jenny): fixes after review and attack

- New: `Utf8Answers` in `server` and `Utf8AnswersTest` (2). It passes over the charset in `Accept` at every address. An unknown charset stays 406 and nothing is stored. Red before: 500 at a write that was stored.
- `Problems.other`: no ERROR line for a connection that the visitor closed. It looks for `ClientAbortException` of Tomcat in the causes, and not at `DisconnectedClientHelper`: that also goes by the words "broken pipe" and "connection reset by peer" and by any `EOFException`, so it would hide a lost database connection of a storage adapter that lets such an exception out. The answer stays 500. `ProblemsTest` (1 new) is red before, and red with the helper. With the packaged jar and 12 ways to close: 9 of them gave an ERROR line before, none now; the log has no other line about them.
- `openapi/owner.yaml`: one sentence at 422 of address 6. `validateOpenApi` and `checkOpenApiChanges` are green. 199 links answer 400 in `WriteAddressTest`.
- Removed, after a mistake planted without them was red in another test: `theAnswerShowsTheStateAsItIsNow` (refusal of the preview let out: four of `RepeatsTest`; ended version shown: `aVersionThatEndsWhileTheAnswerIsMadeIsShownAsEnded`), `aYesAfterANoIsNoRepeat` (`aVersionThatDoesNotWaitGetsNoYes`), `aNoAfterAYesIsNoRepeat` (three in `AnswerAddressesTest` and `AnswerRacesTest`).
- `aNewRuleIsInForceAsItWasWritten` notices when the source is not the first link; shown red. `StrictContentTest` uses `assertTrue`, `assertFalse` and `assertNull`.
- `verify`: green, 90 s, 613 server tests. After it one unused import went out of `RepeatsTest`; that test was green again.
