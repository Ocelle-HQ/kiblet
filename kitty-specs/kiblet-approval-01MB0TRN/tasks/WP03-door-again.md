---
work_package_id: WP03
title: 'The door is asked again'
dependencies: 
- WP01
- WP02
requirement_refs:
- FR-016
- FR-017
- C-003
planning_base_branch: feat/kiblet-approval
merge_target_branch: feat/kiblet-approval
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-approval. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-approval unless the human explicitly redirects the landing branch.
subtasks:
- T005
- T010
- T011
- T034
history:
- at: '2026-12-30T01:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
agent: claude
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/DoorAgain.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problem.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/Problems.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ServerWithProjects.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Desks.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/AfterContent.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Askers.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/DoorAgain.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/problem/**
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Problem.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Problems.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/problem/**
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ServerWithProjects.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/HeldTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DesksTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/OneRefusalTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/RealPort.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/TestAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DoorsArchitectureTest.java
- docs/access.md
role: implementer
tags: []
---

# WP03: The door is asked again

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file; [tasks.md](../tasks.md), from "Rules for every package" to its end; PD-7, PD-11, PD-16 and "What the merge changed" in [plan.md](../plan.md); the columns "Own refusals" and the part "Sent again" in [contracts/addresses.md](../contracts/addresses.md); `AfterContent`, `Desks`, `Doors`, `HeldTest`.

## Objective

No change of the owner begins to be stored after the sign-in or the proof has ended. The server has one answer for each reason of the core, and the tests of the next packages have a server with sources.

## Branch Strategy

Planning and merge branch: `feat/kiblet-approval`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Subtasks

### T005: `Problem` and `Problems` move

First of all, alone: both classes and `ProblemsTest` go to the package `server.problem`, with the imports that follow and what has to be public for that. No other change. **Hand-back point**: stop and report, so that it becomes a commit of its own. After it, `DoorsArchitectureTest` gets `slices().matching("dev.ocelle.kiblet.server.(*)..").should().beFreeOfCycles()`; show it red on the state before the move.

### T010: The door is asked again

`askAgain` moves out of `AfterContent` into `DoorAgain`. `Desks` gives the owner's desk with it. In `Doors` only `desks(...)` changes: it hands on an `ObjectProvider<DoorAgain>`, because the door is built with `Desks`. `DesksTest` and `OneRefusalTest` make `Desks` themselves and follow; what they assert stays.

`TestAddresses`: `ENTERED` counts `/owner/**`. `RealPort` gets `whileTheStoreIsHeld(request, content, secret, change)`: it holds the store, waits for `ENTERED`, sleeps 500 ms as `HeldTest` does today, runs the change, lets go and gives the answer. `HeldTest` and WP05 use it. The first case is the one of `docs/access.md`: a project is made private while `new-password` runs: 401, and the project is still public. Then: the sign-in was ended, 12 hours are over: 401; only the proof ran out: 403 `fresh-proof-needed`; the access file is away: 503. Nothing is stored in any of them.

PD-11 names what this does not cover: a commit that waits for a reader. One test with a plain reader shows that such a change is stored, so that nobody believes more. No sleep here: the change is at its commit as soon as a new reader with `busy_timeout` 0 is refused as busy. Only then the sign-in ends and the first reader lets go. In `docs/access.md`, step 2 of the part about the password then says: "Look also at which projects are public. A change that was already being written while you set the password can still have happened, at most some seconds later, for example while a backup ran."

### T011: Answers for the reasons

`Problem.of(Reason)`: status and data for each reason as contracts/addresses.md gives them. Also `unknownRule`, `unknownVersion`, `unknownQuestion`, `unknownReport` for an identifier of a wrong form in an address. For address 2: `content()` becomes public, and `public static Problem tooMany(String field, int limit)` is new. `ProblemsTest` lists every reason; the statuses that change are those in the plan, "Existing tests that change".

### T034: A test server with sources

`@ServerWithProjects` in `server.owner` (tests) is an annotation with one `@TestPropertySource`: `made-up.server=projects`, `kiblet.source-copies=build/tmp/source-copies`, and two sources with an address where nothing is: `team` (`/made-up/team`, branch `main`, folder `adr`, project `all`, every `1000d`) and `own` (the same with `/made-up/own` and project `test`). It takes the place of `@TestPropertySource(properties = "made-up.server=projects")` in `KeyAddressesTest`, `OpenApiMatchesServerTest`, `FreshProofAtRealAddressesTest`, `OwnerClientTest` and `ProjectAddressesTest`; nothing else in them changes. Every new server test of WP04 to WP07 uses it. All must have the same settings, or a further server starts: the number of servers before and after goes into the log.

## Definition of Done

- [ ] Red shown: `DoorAgain` not called; called before the change instead of inside it; one status of `Problem.of` as it was; a circle between packages.
- [ ] No further server starts in the tests than before.
- [ ] `docs/access.md` promises nothing that the test with the reader contradicts.
- [ ] The general part of "Done" in tasks.md.

## Reviewer guidance

Try to store a yes or another change after the sign-in ended while the store was held, over every address of the owner that changes something. Look for a lock taken the other way round, and for a bean that is built too early. Check that the move of `Problem` changed no behaviour.

## Activity Log

### WP03 (java-jenny)

- T005: `Problem`, `Problems` and `ProblemsTest` moved, a commit of its own; only package and import lines differ.
- New: `DoorAgain`, `ServerWithProjects`. Changed: `AfterContent`, `Desks`, `Doors` (only `desks`), `Problem`, `docs/access.md` (one sentence); tests `HeldTest`, `RealPort`, `TestAddresses`, `DesksTest`, `OneRefusalTest`, `DoorsArchitectureTest`, `ProblemsTest`, and the annotation of the five classes in T034.
- `./gradlew --offline verify`: green, 107 s; 2,500 tests, no failure, 1 skipped as before. Server: 499 tests (494 before). After it only the comment above `HeldTest` was changed; `HeldTest` ran again three times, green.
- Servers that the tests start in their own process: 9 before, 9 after.
- Coverage: every line of `DoorAgain`, `Desks`, `AfterContent`, `Doors` and `Problem`; branches 5 of 6, 24 of 26, none, 2 of 2, 58 of 60. SonarQube itself was not run here.

Red first: the three tests of a change that waited, without `DoorAgain` in `Desks` (204 instead of 401, 403 and 503); `ProblemsTest` with the new list against the old `Problem`; the rule about circles on the state before the move (`access` and `owner`).

Planted in a copy, all red:

| Mistake | Red |
|---|---|
| the door asked before the change, not inside it | the three tests of a change that waited |
| the answer of the rule not looked at | `aChangeThatWaitedIsNotStoredAfterItsProofHasRunOut`, `aProofCanRunOut` |
| the store begins a change with `BEGIN EXCLUSIVE` | `aChangeThatIsBeingWrittenIsStored` |
| status as it was, one at a time: unknown rule and version, not in force, not the version in force, already answered, not newest, rule withdrawn, rule replaced | `everyReasonOfTheCoreHasItsAnswer` |
| data left out: `version` of `reach-not-covered`, `inForce` that is null, one of the `kinds` | the same |
| `limit` of `tooMany` left out; another status for each of the four `unknown...` | `everyCodeOfTheServerHasItsAnswer` |

Changed assertions and helpers:

| What | It protects | Red with |
|---|---|---|
| `ProblemsTest`, the list of reasons | each reason has its answer | above |
| `aSignInThatEndsWhileTheStoreIsHeldMakesNoKey` uses `whileTheStoreIsHeld`; what it asserts stays | no key after the proof ended | the time of the proof not compared when the key is stored: 201 |
| `ENTERED` counts `/owner/**` | `contentCanTurnOutToBeEmpty` | the door not asked for empty content: 200 |

Interpretations:
1. `HeldTest` uses `@ServerWithProjects`: it makes projects now, and `OneRefusalTest` counts those of the usual server.
2. The test with the reader first waits until both sources have failed once. Those readings write too, and could be taken for the change.
3. `already-allowed` stays 422 without data: the contract names no refusal for it, because it is a repeat of address 11.
4. `inForce` and `newest` are always there, `null` if there is none, as the file says. `version-exists` carries no data. Its entry and that of `needs-separate-yes` fit the contract and are unchanged.
5. `DesksTest` and `OneRefusalTest` give `Desks` an empty provider: they only ask `isOpenTo`, which never needs the door again.
6. Making a project first withdraws old keys of its identifier, outside of the change. If the door then says no, that stays: it only takes away.

### WP03 after the review (java-jenny)

- `whileTheStoreIsHeld` no longer sleeps. It repeats a dump of all threads until one thread of a request has both `OwnerDesk` and `SqliteStore` in its stack, for at most a minute. Both, because the first reading of a source uses the store too. `until` moved from `HeldTest` to `RealPort` and says what did not happen.
- Planted: making a project private is refused before it gets to the store. Now red after a minute, "the request did not get to the store"; with the old sleep the same mistake stayed green.
- `Askers.owner` reads the account first, then the sign-in, then the clock. `aSignInThatEndsWhileTheAccountIsReadIsRefused` in `OneRefusalTest` was red before (nobody was refused), and is red with the clock read first. No new server.
- `Problem.of`: `Map.of` in place of the `TreeMap`. `everyReasonOfTheCoreHasItsAnswer` compares status, code and data as values and no longer as text; the list is the same. Planted again, one at a time, all red: the 8 statuses, `version` left out, `inForce` left out when null, one of the `kinds` left out, `approved` turned round, a wrong `position`.
- `./gradlew --offline verify`: green, 73 s; 2,501 tests, no failure, 1 skipped as before; server 500 tests, 9 servers as before. `HeldTest` three more times: green.
