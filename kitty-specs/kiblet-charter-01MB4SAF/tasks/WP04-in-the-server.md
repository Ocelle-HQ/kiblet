---
work_package_id: WP04
title: In the server
dependencies:
- WP01
- WP03
requirement_refs:
- FR-001
- FR-002
- FR-007
- FR-013
- FR-014
- NFR-001
- NFR-002
- NFR-005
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
- T017
- T018
- T019
- T020
- T021
- T022
- T023
history:
- at: '2026-12-31T04:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterSettings.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/Charters.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/CharterAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterSettingsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/ChartersTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/CharterAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/CharterInServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedCharterTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/CharterSettings.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/charter/Charters.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/CharterAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/CharterSettingsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/charter/ChartersTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/CharterAddressesTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/CharterInServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedCharterTest.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/StoreConfiguration.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problem.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/SourceWiringTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/PackagedJarTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/NoReadableSecretTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP04: In the server

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points), and what *Read* names below.

## Objective

With three settings the charters follow by themselves and the owner sees how they stand. Without them nothing of it runs. No failure of the charter service slows an approval, `get_rules`, a start or a stop.

## Branch Strategy

Planning and merge branch: `feat/kiblet-charter`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the way of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible.
- A test that proves a criterion says so in a comment, such as `issue 24, criterion 7`. Only made-up names in test data.
- An existing test changes only as the plan's table *Existing tests that change* says; any other is a hand-back.
- While you work, run only the tests you need. Before you begin and at the end run `./gradlew verify --rerun-tasks` and note both times (PD-12).
- No git writes and no GitHub writes. Scratch files only in the folder of the dispatch message.

## Read

Decisions: PD-1, PD-7 to PD-10, PD-12. Contracts: [owner.md](../contracts/owner.md) (the charters), [following.md](../contracts/following.md), [publication.md](../contracts/publication.md) (answers and reasons). [data-model.md](../data-model.md): the table of states, every row. Spec: FR-001, FR-002, FR-007, FR-013, FR-014. Neighbours: `SourceSettings`, `SourceRunner`, `StoreConfiguration`, `BadSetting`.

## Subtasks

### T017: `CharterSettings`

`kiblet.charter.address`, `.token-file`, `.projects`. All of FR-002: missing, unknown, twice, under two spellings, a wrong identifier, both forms of the list of projects at once, numbered projects in two places of which Spring would use only one, `http` to another computer, user, query or fragment in the address. The message names the place and never the value. The token file is not read here.

### T018: `Charters`: the state

The table of states, row by row, with the lock as PD-9 says. Tests of the races: a change while a publication ends; several changes; projects that take turns.

- **Log.** It says when a failure begins, changes and ends. A test sees one line when a failure begins, one when its reason changes and one when it ends, each with the reason, and none when the same failure comes again.
- **Client and follower.** It makes both. After `too-large` it ends the client with `shutdownNow()`, and the next publication gets a new one, because the cause can be too little memory (PD-7). A test lets the store throw an `OutOfMemoryError`, once as it is and once as the cause of a `StoreFailed`: the state is `too-large`, and the next publication ends right, over a new connection.
- **Mark.** It keeps the mark of an upload for each project, gives it to each publication and takes it back; the case of T015 in which the rules go back runs once through `Charters`.

### T019: Wiring and stop

PD-10. `Follower.start()` can throw when the computer cannot make a thread: Kiblet still starts, and the log says it. The listener hears only the owner: with a charter that is up to date and a stand-in that then holds every call, a proposal of an agent leaves it up to date. A wrong setting ends the start before a database is made, and its value is not in the log (story 5.2). A publication that ends after the stop changes no state and logs nothing. Off: no thread, no class of `java.net.http`, no line in the log (issue 24, criterion 1). The stop within 10 seconds while a call hangs, also while a reading runs.

### T020: The addresses of the charters

`GET /owner/charters` and `POST /owner/charters/{project}/attempts`, with the file; additions only. During a long wait the POST brings a call to the stand-in within 2 seconds and answers 202 while that call hangs. 404 `unknown-charter` for a project that is not named, and with the add-on off.

### T021: Every change follows

In the test process, with the stand-in (issue 24, criteria 2 and 5).

- **Projects.** A private and a public project are named and there; a third is named and is made only during the test; a fourth is not named. Each gets a rule of its own.
- **Only a heard change can do it.** All waits are one hour and nobody asks for an attempt. The first change comes after the first publications have ended.
- **Changes.** Approve, a new version, withdraw, also the last rule of a project (story 1.5), kinds change, public, private, public permission, a rule for all projects, the third project is made.
- **After each**, without a restart, the test waits until the stored pack of each named project that is there, unpacked, has the rules of that project's `get_rules` and no other, each with that text and version, and declares the kinds that the project has then.
- **Hidden.** A rule that the public project may not see, and that replaces nothing there, leads to no `PUT` for it. The test looks once that project is up to date again.
- **At the end** every upload is unpacked: no request has the identifier, the charter name or a word of a rule of the fourth project, and the same search finds a word of a named one.

### T022: Every failure

For each reason: the owner sees it, then the cause goes, and then it is *up to date* without a request for an attempt (SC-008). Also a failure of the store and too little memory. An approval takes at most 100 ms more with a service that is dead, hangs or drips (SC-004; issue 24, criterion 6).

Nothing gets out (SC-007; issue 24, criterion 10):

- For this search the whole log is at `TRACE`. In every failure the stand-in puts a made-up word into what Kiblet does not need to judge the answer (title, detail, messages of violations, the `Location` before its last part), and once each as an unknown `code` and as an unknown version.
- That word, the words of the rules and the token are in no line of the log, no answer and no error.
- The rules are made and approved at the desk, and the search calls no address of rules, because Spring logs what goes in and out of an address.

### T023: The packaged jar

`PackagedCharterTest`, with the real times and limits and one named project; it runs side by side with the other tests of the packaged jar.

1. From the start the stand-in holds every call. While they are held, an approval, `get_rules` and a new attempt are each answered within 10 seconds, long before the 30 of a call (SC-004). Then the calls go on. Once the charter is up to date, a change is there within 5 seconds with 100 rules (NFR-001). Then the stand-in holds again, one more change brings a call, and while it is held the test stops the process itself: red if it has not ended within 10 seconds, because `PackagedServer` kills it and says nothing (NFR-005).
2. A kill while an upload is held that was not stored; after a new start the charter has the new rules (story 1.4).

The start without settings that is there also looks for classes of `java.net.http` and, in a thread dump, for the thread `follower`. The same two searches find both in start 1. `PackagedServer` gets one method that hands the process to the check.

## Definition of Done

- [ ] `./gradlew verify --rerun-tasks`, with nothing else building, takes at most 30 seconds more than the time in [tasks.md](../tasks.md), *Time*, on the same computer; the log has both times. More is a hand-back (H-1).
- [ ] Each row of the table of states has a test that was red without it.
- [ ] The contracts are kept sentence by sentence; anything that cannot be kept was handed back.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.
- [ ] `./gradlew verify --rerun-tasks` ran before and after the package, on the same computer; the log has both times and says if something else was building. PD-12 gives this package 12 s; past that the log names the slowest new tests, and that is no hand-back. Only the 30 seconds in all are a limit for H-1.

## Reviewer guidance

Start with what can slow or stop Kiblet: locks, threads, the stop, too little memory. Then a wrong *up to date*. Then the token. Then settings that are half there.

## Activity Log

### 2026-12-31, implementer: done

**Files.** In `kiblet-server`, new main: `charter/CharterSettings`, `charter/Charters`, `owner/CharterAddresses`. Changed main: `StoreConfiguration`, `problem/Problem`. New tests: `charter/CharterSettingsTest`, `charter/ChartersTest`, `owner/CharterAddressesTest`, `owner/CharterAddressesOffTest`, `CharterWiringTest`, `CharterInServerTest`, `PackagedCharterTest`. Changed tests: `SourceWiringTest`, `problem/ProblemsTest`, `PackagedJarTest`, `NoReadableSecretTest`, `PackagedServer`, `charter/StandIn`. And `openapi/owner.yaml`, additions only.

Not in the list of the package: `CharterWiringTest` (T019, T021: the wiring without a server, so it needs no start of Spring), `CharterAddressesOffTest` (another server than the other class), and in `StandIn` two public methods (`drips`, `unpacked`) for tests outside its package.

**Red first**

- `CharterSettingsTest` with a reader that always gives nothing: `expected: <BadSetting> but was: <NoSuchElementException>`.
- `ChartersTest` with a `Charters` whose states never move, which says and starts nothing: 18 of 20 red, each at its own state, for example `expected: <token-refused since 1200> but was: <pending since 1000 at least>`. The other two are red with a plant: `whatEndsAfterTheStopChangesNothingAndIsNotSaid` when an end after the stop counts, `withoutSettingsThereIsNothing` when `isOn` is always true.
- `CharterAddressesTest`, `CharterAddressesOffTest`, `OpenApiMatchesServerTest`, `EveryAddressTest`: `GET /owner/charters is not in the file`.
- `CharterWiringTest`, `CharterInServerTest` and `PackagedCharterTest` came after the code and were green once their own mistakes were out. The plants show that they can be red.

**Plants**, each taken out again. Red at the meant assertion unless it says otherwise:

| Plant | Red |
|---|---|
| `isChanged` is cleared after the publication; or not looked at after it | the rows with a change in between; `upToDateIsNeverSaidTooEarly` (round 50); `theProjectsTakeTurnsAndTheLastRulesWin` |
| "written" not looked at; the old "since" lost; pending again is since now; the last change instead of the first; an end after a failure not since now; first failure since now; the same failure since now; pending hides a failure | the rows of `ChartersTest` |
| an end after the stop counts | `whatEndsAfterTheStopChangesNothingAndIsNotSaid` |
| the mark is not kept; one mark for all projects | `anUploadThatArrivesLateDoesNotWin` |
| one client for all publications | `afterTooLittleMemoryTheNextPublicationHasANewClient`, both |
| the failure is said again and again | `theLogSaysWhenAFailureBeginsChangesAndEnds` |
| a start catches exceptions only | the `OutOfMemoryError` ends the test run itself, so no single test is named |
| every writer is heard; nobody is | `aProposalOfAnAgentLeavesItUpToDate`; `everyChangeOfTheOwnerFollowsByItself` |
| charters are not closed; the store is closed under a publication | **green at first.** `CharterWiringTest` now looks that the thread ends, and has a case in which only the publication waits for the store. Both red now |
| always an upload; kinds not declared; rules of another project | `everyChangeOfTheOwnerFollowsByItself` |
| a lock during a publication | `anApprovalIsNotSlowerWithAServiceThatIsDeadHangsOrDrips` |
| answer of the service, token or rules in the log at `TRACE`; the value of a setting in its message; a failure of the store as `other` | `CharterInServerTest` |
| the attempt does nothing; is done by the request; every project is taken; always `on` | `CharterAddressesTest`, `CharterAddressesOffTest` |
| the start, a change or the stop waits for a publication; charters are not started | `PackagedCharterTest` |
| a thread, a client or a log line without settings | `PackagedJarTest` |
| two spellings; `http` to any host; unknown names; a list and numbers; a value of its own; a user in the address | `CharterSettingsTest` |

The check for a log line without settings was wrong at first: it found the name of the folder of the jar. It now looks for `Charter`, which is in the name of each class.

**Existing tests.** No assertion was changed or taken away. `SourceWiringTest`: the constructor has two more arguments. `ProblemsTest`: one more line. `PackagedJarTest`: three more assertions and options in a start that was there. `NoReadableSecretTest`: `GET /owner/charters` is one more good request; the broken ones take each address by themselves. `PackagedServer`: `withProcess`, which `whileRunning` now uses.

**Choices**

- PD-9 speaks of a count of changes. `Charters` keeps instead whether a change came since the publication began, and when the first one did, as data-model.md puts it. That tells the same.
- A publication is said to be right for the rules that it read. If a change came after it began, the charter is pending again since that change, also if the publication happened to read it.
- `other` cannot be reached by anything that a service does, so the test interrupts the thread.
- Too little memory is tested in `ChartersTest`, with a store that throws, and not at the addresses.
- A wrong setting names the place and never the value. An unknown name is not shown either: it can be a token in the wrong place.
- `on` is in quotes in `owner.yaml`: older YAML reads it as true.

**Real services**, once, by hand, with the packaged jar, real times and 100 rules: with 0.2.0 and with 0.3.0 the charter was up to date about 1.1 s after the start, and about 0.6 s after an approval. The pack and the activation of it are removed from both (404 afterwards).

**`./gradlew verify --rerun-tasks`**, directly after each other, no other Gradle build running (the two charter services were up, idle):

| | Time | Tests |
|---|---|---|
| main | 2:39 | 3289, 0 failures, 1 skipped |
| lane before this package (measured by the coordinator) | 3:02 | 3606 |
| lane with this package | 3:00 | 3709, 0 failures, 1 skipped |

So 21 s more than main, with 30 as the limit. Slowest new classes, side by side with others: `PackagedCharterTest` 42 s (three starts of the jar; alone 11 s), `CharterInServerTest` 13 s (alone 8 s, most of it the server), `CharterWiringTest` 10 s (alone 4 s, 3 of them the time that a stop waits for a store in use).

Lines / branches in percent: core 99.8 / 96.7, server 98.7 / 97.0, source-git 96.3 / 96.0, source-tests 100 / 97.6, checks 98.9 / 99.1, store-tests 99.5 / 98.9, store-sqlite 98.1 / 99.0. `Charters`, `CharterSettings` and `CharterAddresses` have every line and branch.

### 2026-12-31, implementer: six repairs after the approval

**Files**, in `kiblet-server`: main `charter/CharterSettings`, `charter/Charters`, `charter/Publication`; test `CharterInServerTest`, `CharterWiringTest`, `charter/CharterSettingsTest`, `charter/ChartersTest`, `charter/PublicationTest`.

| Point | What | Red |
|---|---|---|
| 1 | `ChartersTest.said` takes the lines of `shop` only | with a line about another project put in: 4 tests, for example `expected: <[]> but was: <[Charter of orchard: ...]>`; green with the new search |
| 2 | numbers of `projects` in two places are a wrong setting | `numbersInTwoPlacesAreRefused`: `nothing was thrown` |
| 3 | `closesWithin(10)` in both `finally` | with a stop that waits for ever: `TimeoutException` in both, no hanging run |
| 4 | `aChangeIsNotedBeforeAPublicationIsDue` | with the follower called first: not up to date within 5 s |
| 5 | the log names the class of what ended it as `other` | `theLogNamesTheClassOfAnotherFailureAndNotItsText`, before the code; without the class, and with its text, also `whatFailsInKibletHasItsReasonAndNothingIsAsked` |
| 6 | an approval may be slow for a moment | with a publication inside the approval, and with a lock during a publication: not fulfilled within 20 s |

To 1: the other new tests that read the log look for lines or words that only they make. To 4: with the right order the test needs 0.3 s and cannot be red because of a slow computer unless a publication takes 5 s. To 5: `End` has a fourth part, and a constructor without it, so that no other test changes. If the HTTP client of Java itself throws something unknown, `CharterClient` has already turned it into `other` without its cause, and the log says `other` alone.

The new test classes and `PublicationTest` together, ten times: ten times green, 19 to 22 s.

**`./gradlew verify --rerun-tasks`**, no other Gradle build: 3712 tests, 0 failures, 1 skipped, twice. In this order: lane 3:17, main 2:37, lane 3:10. **That is 40 and 33 s more than main, so over the 30 s**; the first entry had 21 s (3:00 and 2:39). These repairs add less than a second by themselves, so the 3:00 was a fast run. Slowest classes of the mission in the last run, side by side with others: `PackagedCharterTest` 27 s, `PublicationTest` 22 s, `CharterInServerTest` 18 s, `CharterWiringTest` 11 s. Coverage of the server in lines / branches: 98.7 / 97.0; the others as before, store-tests 99.5 / 98.7.
