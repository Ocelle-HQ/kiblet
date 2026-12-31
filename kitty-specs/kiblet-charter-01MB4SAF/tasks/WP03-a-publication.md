---
work_package_id: WP03
title: A publication
dependencies:
- WP02
requirement_refs:
- FR-003
- FR-008
- FR-010
- FR-011
- FR-012
- FR-016
- NFR-003
- NFR-004
- C-001
- C-003
- C-007
- C-008
planning_base_branch: feat/kiblet-charter
merge_target_branch: feat/kiblet-charter
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-charter. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-charter unless the human explicitly redirects the landing branch.
subtasks:
- T011
- T012
- T013
- T014
- T015
- T016
history:
- at: '2026-12-31T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterClient.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterLimits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterReason.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/Publication.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/StandIn.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterServiceContract.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/StandInTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/RealCharterTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/RealKindsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterClientTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PublicationTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterClient.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterLimits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterReason.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/Publication.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/StandIn.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterServiceContract.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/StandInTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/RealCharterTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/RealKindsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterClientTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/PublicationTest.java
- kiblet-server/build.gradle
role: implementer
tags: []
tracker_refs: []
---

# WP03: A publication

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

One publication makes the charter of one project right, or ends with one reason. Whatever the service does, Kiblet changes only its own, the token goes nowhere else, and the charter has all old or all new rules.

## Branch Strategy

Planning and merge branch: `feat/kiblet-charter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- A test that proves a criterion says so in a comment, such as `issue 24, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- While you work, run only the tests you need. Before you begin and at the end run `./gradlew verify --rerun-tasks` and note both times (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-7, PD-8, PD-11, PD-12. Contract: [publication.md](../contracts/publication.md), all of it. Research: R-2, R-3, R-10 to R-12. Spec: FR-010 to FR-013.

## Subtasks

### T011: `CharterReason` and `CharterClient`

The reasons are the list of the specification, with its words. The client as PD-8 says. Tests against a small server: a redirect, a `Location` to another host, a link, a drip that never ends, an answer that is too long, no connection, a broken TLS, a proxy of Java set for `http`, an address with a path. No exception and no log line has the token, also with a token file of two lines or a character that cannot be sent. One LF or CRLF at the end of the token file is allowed and not sent; any other character that is not visible, also a space, is `token-file`.

### T012: The stand-in and its contract

`StandIn` keeps packs and activations as the real one does in what Kiblet uses, and can do what PD-11 lists. `CharterServiceContract` says what Kiblet relies on; `StandInTest` runs it in `verify`, `RealCharterTest` has the tag `charter`. The contract also has: a pack without rules is accepted; after the pack changed, the activation is still replaced with the `revision` that was read before, and the `ETag` that was read before gets 412. Each run uses a new made-up project, so it can run again on the same service.

### T013: `charterTest`

A Gradle task for the tag, with `-Pcharter` and `-PcharterToken`; it says what is missing if they are not there. It runs each time, also if no file changed. `test` leaves the tag out. `verify`, coverage and lock files stay as they are.

### T014: `Publication`

The steps and the table of the contract, row by row, each with a test. It gets the mark of an upload whose end was not seen, and gives back: right or a `CharterReason`, whether it wrote anything, and the mark ([data-model.md](../data-model.md); versions: [pack.md](../contracts/pack.md)). Tests beyond the rows:

- **What is sent.** The stand-in keeps every request. A test compares each with what is expected: method, path, the headers that the client sets, and as body a pack or `{"schemaVersion":2,"packs":[{"packId":"<name>"}]}`. So, apart from the pack, nothing holds more of Kiblet's data than the name, the revision and the token (PD-14). None is a `DELETE`.
- **When it writes.** A right charter gets no `PUT`; nor does it after a hidden rule that replaces nothing that the project gets, a waiting or rejected proposal, an exception or a rule of another project. Put back are: a pack that is `modified`, one with other content and a higher version, and an activation that holds more than the pack.
- **What is read each time.** Between two publications the token file gets another token, and the second sends it. Then a rule changes and the service becomes 0.4.0: the end is `version-not-supported` and no `PUT` is sent. The same for 0.20.0.

### T015: Cut everywhere

A test counts the calls of a publication for: first publication, changed rules, a repair, a missing activation. For each call it once cuts before the call and once loses the answer. After each: all old or all new rules, or none yet; the next publication ends right (SC-005; issue 24, criterion 7). Also: never finished, success without storing, 412 twice, a number that was used, content that only the service finds too large (`expanded_too_large`), and an upload that is stored late: rules A are published; the upload of B is lost and held; the rules go back to A; the next publication writes A again; then the held upload gets 412. Without the mark B is stored, and that is red. An interrupt during a call, or between two questions about a registration, ends the publication at once and cancels the call.

### T016: Only its own, and kinds

A pack and an activation of somebody else are byte for byte the same afterwards, in every row of the table; a service that is down is never `name-taken` (SC-010; issue 24, criterion 9). For each of the four writes (make and replace, pack and activation) something foreign comes there after Kiblet's read: it stays byte for byte, and the end is `name-taken`.

`RealKindsTest` (tag `charter`) is all of SC-003. It publishes with `Publication` from the desk of a project, under new made-up identifiers, and reads with `include=body`: each form of rule, each choice of declared kinds, also none, and one text with quotes, line ends, emoji and lines like YAML. Every rule that `get_rules` gives for the same kinds comes with its whole text and is not marked as one that does not fit. A kind that is not declared is refused, and the same read without kinds gives every rule. One activation names the packs of two projects that share a rule (issue 24, criterion 4).

## Definition of Done

- [ ] `./gradlew charterTest` passed against 0.2.0 and 0.3.0; the log has both lines. The dispatch message says where they run.
- [ ] Each row of the two tables of the contract, and each sentence outside them that names an end, has a test that was red without it; so has a `Location` whose last part has not the form of an identifier (`bad-answer`).
- [ ] The contracts are kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.
- [ ] `./gradlew verify --rerun-tasks` ran before and after the package, on the same computer; the log has both times and says if something else was building. PD-12 gives this package 8 s; past that the log names the slowest new tests, and that is no hand-back. Only the 30 seconds in all are a limit for H-1.

## Reviewer guidance

Two commits: client with stand-in; publication. Run `charterTest` against both versions. Try to send the token elsewhere and to make Kiblet write over something foreign. Look for a path in which a failure ends as right.

## Activity Log

### 2026-12-31, implementer: T011 to T016 done, ready for review

**Files, part one** (T011 to T013), in `kiblet-server`: `build.gradle`; main `CharterReason`, `CharterLimits`, `CharterClient`; test `CharterClientTest`, `StandIn`, `CharterServiceContract`, `StandInTest`, `RealCharterTest`. **Part two** (T014 to T016): main `Publication`; test `PublicationTest`, `RealKindsTest`. No existing test changed. In `build.gradle`: `test` leaves the tag `charter` out, the new task `charterTest`, and one comment that was no longer true (which classes run side by side).

**`charterTest`**, all of the tag:

- 0.2.0: `RealCharterTest` tests=15 failures=0, `RealKindsTest` tests=3 failures=0, BUILD SUCCESSFUL in 18s
- 0.3.0: `RealCharterTest` tests=15 failures=0, `RealKindsTest` tests=3 failures=0, BUILD SUCCESSFUL in 17s
- without properties: `charterTest needs -Pcharter=<address of a charter service> and -PcharterToken=<path of the file with its token>`; with one of them it names the other. After these runs only the line break of this message in `build.gradle` changed.

**`./gradlew verify --rerun-tasks`**: before 3:09 (tasks.md), after 2:52, same computer, 4 processors. During the last run no other Gradle build ran (looked every 10 s); for the 3:09 this is not known here, so the difference is no gain of this package. 3559 tests, 0 failures, 1 skipped (in `kiblet-core`, not new). Lines / branches in percent: core 99.8 / 96.7, server 98.6 / 96.7, source-git 96.3 / 96.0, source-tests 100 / 97.6, checks 98.9 / 99.1, store-tests 99.5 / 98.9, store-sqlite 98.1 / 99.0. In `charter` one branch of `Publication` and two of `CharterClient` are not reached.

The share of 8 s: `PublicationTest` alone needs 5.3 to 5.7 s of real time (four tests side by side), `CharterClientTest` 1 to 2 s, `StandInTest` about 1 s, so it is about at the share. In the whole build, with everything at once, the slowest is `moreThanThirtyTwoMebibytesAreNotSent` (4 to 6 s alone, 15 s there: it makes 32 MiB of rules), then `[3] story = REPAIR` (4 s there).

**Red first**

- `StandInTest` with a stand-in that answers 500 to everything: 15 of 15 failed, `expected: <200> but was: <500>`.
- `PublicationTest` with an empty `Publication`: 101 of 108 failed. The other 7 expect only "right"; plants below make them red.
- `CharterClientTest` and `RealKindsTest` were written after what they test. They were seen red only with plants.

**Plants**, one at a time, each taken out again. All were seen red in the end:

- Client, 15: follows redirects, uses the proxy of Java, limit only as Java has it (ends with the headers), no limit for all calls, pause without limit, answers of any length, one byte too few, token stripped, any token, no HTTP as `unreachable`, no limit to connect, call goes on after an interrupt, slash at the end stays, message with the cause, empty client.
- Publication, 59: the reasons that it gives, the rows of the table, each part of the condition of "right", foreign pack or activation not seen, no condition, each read-back left out, one more or no second look, the mark not counted, lost, kept or restored wrongly, any `Location`, any revision, any version, 50 questions, `hasWritten`, an interrupt that is forgotten, writes always. Without the mark: `anUploadThatArrivesLateDoesNotWin`, `expected: <[PUT /api/v1/packs/kiblet-shop]> but was: <[]>`.
- Two of them were green at first: the mark that stays after a success, and 60 instead of 50 questions. For the first, `whatIsNotRightAfterItSucceededIsABadAnswer` now looks at the whole end. The second is seen since the test of the interrupt waits until the seldom questions have begun. Both are red now.
- `RealKindsTest`, 6, against 0.3.0 only: a condition although the rule has paths, rule names without the project (`expected: <201> but was: <422>` for the activation with two packs), text stripped, conditions on the wrong rules, a kind with two hyphens declared, an activation that names another pack.

**By hand**, because it cannot be made over HTTP: with the folder of its pack moved away, both versions answer 500 `pack_unreadable` to the `GET` of the activation, 404 to that of the pack and 412 to `If-None-Match: *`; after the pack is made again the activation is 200. So the row "cannot read it" is tested with the stand-in only.

**Found**

- Java repeats a `GET` by itself, without a word, when the connection ends before the first byte. So one cut `GET` is healed, and `StandIn.faultAt` cuts the repeat too. A `PUT` is not repeated.
- `context` gives a rule that does not fit too, with `applicability.outcome` `inapplicable`; without kinds it is `undetermined`. `RealKindsTest` looks at that.

**Choices**

- **The order of step 7.** The pack is read back directly after its upload and not after the activation. With a service that says `succeeded` and stores nothing, the write of the activation got 422 first, so the end was `refused` where the table says `bad-answer`. Everything that was written is still read back.
- The mark also stays after an answer that says nothing about the upload (5xx, 429, 3xx, 202 without an identifier), as from a proxy, and after a `PUT` that got no connection. At worst that is one more write.
- `hasWritten` is also true if an end was not seen.
- Versions are exactly `0.2.<digits>` and `0.3.<digits>`: 0.3.0-rc1 is `version-not-supported`. No `serviceVersion` is `bad-answer`.
- Each publication has its own `HttpClient`: too little memory can end one.
- When the 2 minutes end during the search for a number, the reason is `too-slow` (first row that fits).
- An unknown word as state of a registration is asked again until the time is over. 50 questions come often, then seldom.
- An interrupt ends as `other`, and the thread stays interrupted.

**Services**: everything that the tests and the tries made there was removed.

### 2026-12-31, implementer: the first review, repaired

**Files**, in `kiblet-server`: main `CharterClient`, `Publication`; test `CharterClientTest`, `PublicationTest`, `StandIn`.

**Red first**, each before its repair and green after it:

| Point | Test | Red |
|---|---|---|
| 1, proxy with `HTTP://` | `overHttpAProxyOfJavaIsNotUsed`, now with `http` and `HTTP` | `expected: <200> but was: <404>` |
| 2, 404 drops the mark | `anUploadThatArrivesLateDoesNotWinAfterA404` | `expected: <[A.]> but was: <[A., B.]>` |
| 3, 407 to `CONNECT` | `overHttpsAProxyThatRefusesIsAnAnswerAndDoesNotGetTheToken`: 407 without a body, which the table calls `bad-answer` | `argument "content" is null` |
| 4, `hasWritten` | `aLostAnswerToTheActivationCanHaveWritten`, and five answers of `aRefusedWriteHasItsReason` | `hasWritten=true` expected, `false` was |
| 7, order in the stand-in | `whatComesAfterTheUploadWasAcceptedIsNotWrittenOver` | `REFUSED` expected, `NAME_TAKEN` was |

**More than the review said, to 2.** If the 404 comes and the next upload is lost too, its mark ("there was no pack") took the place of the older one, and the next `GET` of A dropped it: the same wrong "right". Now an older mark stays when an upload begins. The second case of the same test was red (`Mark[revision=Optional.empty]` instead of the revision of A).

**The others.** 4: an activation follows the rule of the pack: true if the answer is lost or says nothing (`bad-answer`); after a refusal it is what it was before the call. The assertion of `aRefusedWriteHasItsReason` that said `false` for each of them changed with it. 5: the rules go directly into the `MemoryStore`; `PublicationTest` alone takes 2.9 s instead of 5.3 to 5.7 s. 6: `afterThePublicationNoThreadOfItsClientIsLeft`; `isOwn` is gone where the pack is read back. 7: the order is read in the code of both versions, which is the same there: size, identifier, the same content, used number, condition, higher number, dependencies. 8 is for WP05.

**Plants**, all red in the end: `close()` does nothing; proxy by small letters only; any scheme uses the proxy; no body; 404 drops the mark; the newest mark counts; a lost activation is not written; a refused one is; what was written before is forgotten; too much is `refused`; the pack not read back, or without its state; the mark does not count, or stays after a success. Three were green at first. Two got an assertion (`HTTPS`; `hasWritten` after a second 412 of the activation). The third showed a needless condition, which is gone.

**`charterTest`**: 0.2.0 and 0.3.0 each `RealCharterTest` tests=15 failures=0, `RealKindsTest` tests=3 failures=0, BUILD SUCCESSFUL in 18s. Nothing of it is left there.

**`./gradlew verify --rerun-tasks`**: passed twice, 3:15 and 3:19, with no other Gradle build. That is slower than the 2:52 of the first entry and the 2:55 of the review. The reason is not known: the only new tests are 8 short ones, `PublicationTest` is faster than before, and no class of this package stands out. 3567 tests, 0 failures, 1 skipped. Lines / branches in percent: core 99.8 / 96.7, server 98.6 / 96.8, source-git 96.3 / 96.0, source-tests 100 / 97.6, checks 98.9 / 99.1, store-tests 99.5 / 98.7, store-sqlite 98.1 / 99.0.
