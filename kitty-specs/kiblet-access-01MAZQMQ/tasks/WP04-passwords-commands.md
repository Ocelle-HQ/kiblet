---
work_package_id: WP04
title: Passwords and commands
dependencies:
- WP02
requirement_refs:
- FR-001
- FR-002
- FR-003
- FR-009
- FR-010
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T013
- T014
- T015
- T016
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Passwords.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Secret.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Waits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/AccessFile.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/Terminal.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/PasswordsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/WaitsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessFileTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessCommandsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Passwords.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Secret.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Waits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/AccessFile.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/Terminal.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/Commands.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/KibletServer.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/BadFileName.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/PasswordsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/WaitsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessFileTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessCommandsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/CommandsTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP04: Passwords and commands

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

The owner account is made, and its password changed, only by a command on a real terminal. Wrong passwords are slowed down for each place, without locking anyone out for others.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP04 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-3, PD-12, PD-15, PD-16. Messages: [contracts/commands.md](../contracts/commands.md). No address yet: this package has no web code.

### T013: `Passwords` and `Secret`

`Secret` holds text from a person or an app; `toString` shows nothing. `Passwords`: NFC, then 15 characters (code points) to 72 bytes of UTF-8, checked before making **and** before comparing; `BCryptPasswordEncoder` with strength 12 from outside as a number, 4 in tests. A password that breaks the rule never matches, and no hash is computed for it. Tests: 14 and 15 characters, 72 and 73 bytes, a letter with an accent in both Unicode forms, two passwords that differ only after byte 72.

### T014: `Waits`

As FR-009, FR-010 and data-model.md "Only in memory". A place is a value of one of two kinds: a network address or a sign-in. `Waits` says for a place: go, or wait this long. Going takes a free check (two for addresses, two for sign-ins), counts the attempt before the check, and is given back in a `finally`, with right or wrong. For one place one check at a time. No free check, or one running: a short wait, and it does not count. Giving a check back as wrong says whether a wait began by it. `Waits`, the place and its answers are public: `AccessConfiguration` (WP05) and `SignInAddresses` (WP06) use them from other packages. The clock comes from outside. A wait that began in the future does not count. At most 10,000 addresses, the oldest goes first; sign-ins are not counted in this limit.

`WaitsTest`, with a set clock: the 5th wrong one starts 1 second, then doubling up to 15 minutes; an attempt during the wait changes nothing; the right password sets back only its own place; 10,001 addresses; the clock goes back; two threads for one place; a check that throws gives everything back; someone at one address who never stops for 24 hours leaves another address and a sign-in untouched.

### T015: `AccessFile` and `Terminal`

`AccessFile` turns the settings `kiblet.access-file` and `kiblet.database` into the path: the default is made from the name of the database file, as contracts/commands.md says. Tests: `kiblet.db`, `prod.db`, a name without `.db`, a name in another folder, a relative name, a set value. `Terminal` is a small interface (is there one, ask, ask hidden); the real one is `System.console()` and counts only when `isTerminal()`.

### T016: The two commands

They join `Commands`; `backup` and `restore` stay as they are. Arguments: none, or settings that begin with `--`; anything else is wrong use (exit 2, five lines). Settings are read as the server reads them, by a Spring application without web server and beans. Both check terminal, name and password before they open the file. `new-password` first looks whether the file is there and makes none. On POSIX the number of the running account is compared with the owner of an existing file. That number comes from outside, like the terminal, so that a test can give another one. Every case of the table in contracts/commands.md has a test with the message, exit 1 and an unchanged folder (for a newer or foreign file and for left-over files the empty lock file beside it may be new, as for the rules database; every other refusal comes before the lock and makes nothing); a name of 100 characters passes, 101 does not, and one with nothing visible is refused.

`new-password` with two different entries, and any refusal, leaves hash, sign-ins and keys as they are. A success ends all sign-ins and keeps every key.

## Definition of Done

- [ ] Red shown for: the check for 72 bytes left out when comparing; NFC left out; the attempt counted after the check; the semaphore not given back; the command going on without a terminal.
- [ ] `CommandsTest` keeps every assertion for `backup` and `restore`.
- [ ] No password reaches a message, a log or an argument.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

Try to claim the account or set a password without a terminal, through a pipe, through settings, or with a second process. Try to make `Waits` forget a wait, wait for ever, or lose a semaphore.

## Activity Log


### 2026-12-29 implementer (java-jenny): T013 to T016 done

**Files**: as in the owned list. No file outside it.

**`./gradlew --offline verify`**: green, 89 s. No failures, no skips. Tests: checks 140, core 307, server 71 (17), store-sqlite 241, store-tests 60. Coverage of the server: lines 96.3, branches 94.1 percent.

**Red first**: the tests did not compile before the code ("cannot find symbol"). `aNewPasswordNeedsAnAccountInTheFile` then found that a change without an owner still wrote to the file; the command now asks for the owner first. Planted in a scratch copy, each run with the tests of this package:

| Planted | Red |
|---|---|
| 72 bytes, or the whole rule, not checked when comparing | `whatComesAfterByte72IsNotOverlooked`, `noHashIsComputed...` |
| NFC left out | `bothUnicodeFormsOfALetterAreOnePassword` |
| attempt counted after the check; semaphore not given back | `aCheckThatThrowsGivesEverythingBackAndStaysCounted` |
| place not given back; running place not noticed | `ofTwoThreadsForOnePlaceOneChecks` and others |
| running place forgotten by the limit, or by the 24 hours | `aPlaceWhoseCheckRunsIsNotForgotten` |
| one pool for both kinds | `twoChecksForAddressesAndTwoForSignInsRunAtOnce` |
| no limit; oldest by first attempt | `of10001Addresses...` |
| wait of the future counts; wait begins with the check; nothing forgotten after 24 hours | one test each |
| goes on without a terminal; a pipe is a terminal | `withoutATerminalNothingIsAsked`, `theRealTerminalIsNoPipe` |
| `new-password` makes the file; account, or the two entries, not compared; name of 101; word taken as a setting | at least one test each |

**By hand with the jar on a real terminal**: both commands work, passwords are not shown; refused through a pipe, at the end of the input, for a second owner and for a file of another account; the setting as an environment variable counts; at `logging.level.root=TRACE` no password in the output.

**Regression coverage**: `CommandsTest` keeps every assertion for `backup` and `restore`. The usage has five lines, exit 2 and nothing made stay; with `backup` accepting another number of names it is red.

**Interpretations**
- `Waits.attempt(place, check)` runs the check itself, so a caller cannot forget to give it back.
- A check that ends with an exception gives its place and its semaphore back but stays counted, because an attempt counts before the check.
- The wait begins when the check ends. "The oldest" address is the one with the oldest attempt. A place whose check runs is never forgotten.
- An empty `kiblet.access-file` counts as not set.
- That there is an owner already, or none in the file, is only seen after opening. If someone deleted the lock file, these two refusals make it again.
- If `spring.main.web-application-type` is set by hand, the commands end with the message of Spring and change nothing.

### 2026-12-29 implementer (java-jenny): Review round 1

`clean verify` green, 86 s. Tests: server 79 (71), the others as before. Coverage of the server: lines 96.4, branches 94.1 percent.

| Change | Red first or planted |
|---|---|
| A name or password with U+FFFD is refused before the file is opened, before every other rule, with the remedy; in contracts/commands.md | `whatTheTerminalCouldNotReadIsRefused`: it was accepted |
| More than 1,000 `char` is refused before the Unicode form | `aFarTooLongPassword...`: over the limit of 4 s |
| A password allowed before stays allowed: 24 letters of 4 parts each, 96 `char`, fit into 72 bytes | limit planted at 90: `aPasswordOfLettersInParts...` |
| Strength 12 asserted; waits rounded up above 1 second | strength 4 and rounding down planted: one test each |
| A setting that cannot be resolved is one line and exit 1 | both commands: `PlaceholderResolutionException` |
| An empty file name is refused by `BadFileName.path`, so the server, the commands, `backup` and `restore` say the same. An empty `kiblet.access-file` still counts as not set | `anEmptyNameOfTheDatabaseIsRefused` |

By hand, packaged jar on a real terminal: with no `LANG` and `LC_ALL`, the name `Zoë`, a password with `ä` and 8 Cyrillic letters are each refused and no file is made. With `LC_ALL=C.UTF-8` the first two work and the third is too short.

Left as they are: unpaired surrogates, and the log file that `logging.file.name` makes also for a refused command.
