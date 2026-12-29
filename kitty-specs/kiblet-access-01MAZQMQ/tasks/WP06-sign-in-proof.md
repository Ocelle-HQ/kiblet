---
work_package_id: WP06
title: Signing in and the fresh proof
dependencies:
- WP03
- WP05
requirement_refs:
- FR-005
- FR-006
- FR-007
- FR-008
- FR-009
- FR-010
- FR-016
- FR-018
- FR-027
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T024
- T025
- T026
- T027
- T028
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Visitors.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Proxies.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SignInAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/ProxyTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/SignInTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/LockOutTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/EveryAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgainstTheFile.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Visitors.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Proxies.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/SignInAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/ProxyTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/SignInTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/LockOutTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/EveryAddressTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/AgainstTheFile.java
role: implementer
tags: []
tracker_refs: []
---

# WP06: Signing in and the fresh proof

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

An app signs in, sees and ends sign-ins, and proves the owner again. Someone who guesses cannot keep a known app out, and a wrong proxy setting is noticed.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP06 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-3, PD-7, PD-8, PD-16, BD-6. Spec: FR-005 to FR-010, FR-027. Contract: [contracts/addresses.md](../contracts/addresses.md). The part on known apps and forwarded addresses gets a security review of its own, of text and code: nobody has read its last text again. If a sentence there is wrong or cannot be kept, stop and report.

### T024: `Visitors` and `Proxies`

PD-8. `Proxies` reads `kiblet.proxies`, configures `RemoteIpValve`, and puts a small valve of our own before it that marks a request with a forwarded header which Kiblet does not use. Trial code that showed the right result in each case is named in the dispatch message; write it anew in the style of this repository. `Visitors` makes the place. The named networks are the valve's `internalProxies` and replace its default, which trusts every private network; `trustedProxies` stays empty. `ProxyTest`: every case that PD-8 names; with one named proxy, the header `203.0.113.9, 10.0.0.7` from it gives the place 10.0.0.7; two forwarded addresses of one /64 share one wait, an address of the next /64 does not.

### T025: Sign in, list, end

`POST /owner/sign-ins`, `GET /owner/sign-ins`, `DELETE /owner/sign-ins/{signIn}`. Order: `proxy-setting`, form of the content, name of the app (100 code points, then `TextRules`), `Waits`, password, `addSignIn` with the checked hash. 12 hours, not made longer by use. If the password was changed during the check: `wrong-password`. An ended or expired sign-in is refused at the next request. The list holds only sign-ins whose end is later than now, and `current` marks the asking one; `SignInTest` moves the clock past the end of one of two and lists. When a wait begins for loopback or for an address that `kiblet.proxies` names, one warning in the log names the setting and `X-Forwarded-For`; a test reads the log. The answer `proxy-setting` has a `detail` that names `kiblet.proxies`. 1 MB of JSON without a length header gives 400 `bad-request` and takes no check; a multipart upload of 2 MB gets 415 like a small one, because it is not unpacked. A sign-in can end itself and others.

### T026: Give a proof

`POST /owner/proof`. The place is the sign-in. The proof counts from the moment the password was entered, that is when the request came in, not when the check was done. If the sign-in ended meanwhile: the refusal.

### T027: A known app gets in

PD-16: `earlier` in the content of the sign-in. An unknown, broken or forgotten one changes nothing, and no answer or header says so. `LockOutTest`, with the clock of the test: every sentence of PD-16 and FR-010, among them: one address guesses for 24 hours without a pause, and a known app with an ended `earlier` signs in at any moment at the first attempt, also after `new-password` and after a restart; without `earlier` it gets `wait`; a stolen earlier sign-in makes only its own place wait; a flood that keeps both open checks busy does not reach a known app; 127.0.0.1 and 127.0.0.2 share one wait; a stranger floods while the owner signs in from another address and gives a proof.

### T028: Every address, and answers against the file

`EveryAddressTest` as PD-5 says, with its controls and with an address without a door in a test configuration. `AgainstTheFile` checks a real answer against `openapi/owner.yaml` with closed schemas; every test of an address in this package and in WP07 uses it.

## Definition of Done

- [ ] Red shown for: `earlier` counted at the address; the check of a known app taken from the open pool; proof dated after the check; mark of the valve ignored; the valve's default list of private networks left in place; sign-in added although the hash changed; an owner address without a rule.
- [ ] No test sleeps; the whole package adds less than 20 seconds to `verify`.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

You guess passwords and never stop, from the owner's address, from many addresses, and from the computer of the proxy. Can you keep a known app out, get more guesses than FR-009 allows, or learn anything from an answer? Then: you hold a stolen sign-in.

## Activity Log

### 2026-12-29 implementer (java-jenny): T024 to T028 done

**Files**: the owned list. New beside it: `access/Names` (the name rule of PD-14 for apps and keys, for WP07 too). Files of WP05 and WP04: `Doors` (`PROOF_COUNTS` is public), `Secret` (a plain text in JSON), `application.properties` (`kiblet.proxies`, two cookie loggers). Tests: `RealPort` (the owner has a real password), `TestAddresses` (one address that reads cookies), `ProblemsTest` and `QuietLogTest` (a secret is sent as a text; all assertions stay), `QuietLogTest` also signs in, gives a proof and sends a malformed cookie, `AccessConfigurationTest` (a wrong proxy stops the start).

**`./gradlew --offline verify`**: green, 131 s (WP05: 124 s). No failures, no skips. Tests: checks 157, core 307, server 305, store-sqlite 245, store-tests 60. Coverage of the server: lines 98.4, branches 96.3 percent. No test sleeps.

**Red**: the tests came with the code; the test of the log was red first for the second cookie logger. 45 mistakes planted in a scratch copy, one at a time, run with the five test classes of this package. 44 were red there; `Secret.toString` is held by `PasswordsTest`, which was not in that run.

| Planted | Red |
|---|---|
| `earlier` counted at the address | `LockOutTest`, 7 tests |
| check of a known app from the open pool | `aFloodThatKeepsTheOpenChecksBusy...` |
| proof dated after the check | `aProofCountsFromTheMoment...` |
| mark of the valve ignored | `ProxyTest`, `aProxyThatIsNotSetUpIsAnsweredFirst` |
| the valve's own list of private networks | `ProxyTest`, `LockOutTest` |
| sign-in given although the hash changed | `aPasswordThatWasChangedMeanwhileIsWrong` |
| no rule for the owner's door | `EveryAddressTest`, and others |
| an unknown `earlier` is a place of its own; content read before the proxy is looked at | `anUnknownEarlierSignIn...`; `aProxyThatIsNotSetUp...` |
| each cookie logger removed | `noSecretGetsIntoTheLog` |

Three mistakes in the tests came out this way and are repaired: a loop that never ended with the first plant, two classes that share a server and the count of loopback, and a cookie that did not reach the first logger. The plants they touched ran again.

**For WP07**: `EveryAddressTest` takes the addresses from the running server and has no list to extend: a new one is red if it is missing in the file, in the wrong package, or closed to a good sign-in. `AgainstTheFile.ask` sends a request and checks the answer; `operations()` gives method and address of everything in the file, for the comparison in the other direction.

**Where the frameworks differ from the plan**
- `RemoteIpValve` looks up a name that stands in `X-Forwarded-For` (`InetAddress.getByName`), when it comes to that entry. Only a named proxy, or someone at its address, can cause it. `Kiblet` itself looks up nothing.
- The valve does not know a named proxy that is written with a port. Then its visitors share its place.
- Tomcat has two loggers with values of cookies, not one: `parser.Cookie` at the usual level, `Rfc6265CookieProcessor` at `DEBUG`.
- 406 comes after the code of the address ran: a sign-in with the right password and an unusable `Accept` was stored, but nobody got its secret. Changed by ruling 17, see the end.

**Interpretations**
- A wrong password for a sign-in that ended meanwhile is `wrong-password`; the refusal is for a right one.
- One warning for each wait that begins, not one for each start of the server.

Afterwards, rulings 16 and 17: a network with the length 0 stops the start, and `produces` gives 406 before a check; both tests were red first, `EveryAddressTest` asks it of every owner address with an answer, `Secret.toString` planted is red in `PasswordsTest`, `verify` green (server 311 tests; 77 s, with other modules taken from the last run).

### 2026-12-29 implementer (java-jenny): Review round 1

**`./gradlew --offline verify`**: green, 80 s (other modules partly from the last run). Server 335 tests, no failures, no skips; lines 98.4, branches 95.6 percent.

- **Ruling 18**: `access/AfterContent`, for every address that takes its content as `@RequestBody`. `HeldTest` waits for a signal of the server, not for time. An address without content needs nothing: the rule is asked just before it. Content that cannot be parsed is 400, also if the sign-in ended meanwhile; no code of the address runs. A store that fails at the second look is 503 (`Problems` leaves it to the doors).
- **Ruling 19**: virtual threads, and `KibletServer` sets `jdk.virtualThreadScheduler.parallelism` to 200 unless the operator set it. Longest answer of health / an agent in ms, packaged jar, wrong passwords without a pause for 20 s:

| Processors | Platform threads | Virtual, default | Virtual, 200 |
|---|---|---|---|
| 1 | 68 / 62 | 1722 / 1722 | 77 / 53 |
| 2 | 24 / 27 | 824 / 826 | 22 / 30 |

- Access file locked for 8 s, ten requests with a key: whatever needs the file waits the 8 s with each kind of thread, health too. A request without a secret: at most 25 ms with platform threads, 8 s with virtual ones by default, at most 24 ms with 200. `PackagedJarTest` holds this with one processor.
- **Ruling 20**: `Visitors` reads the header. The two header settings of `server.tomcat.remoteip` stop the start, and so does `server.forward-headers-strategy` other than `none`, which does the same. The other settings of `remoteip` do nothing without a header and are not refused.
- HTTP/2 logger, one warning in 10 minutes, `Names` in `Commands`, test helpers in `AgainstTheFile`, which now also checks `code` and `status`.
- `app` still takes `true` as a text: refusing it needs a bean of its own.

**Red**: with the code from before, 49 of 124 tests were red (one of them, `anAnswerThatIsNotInTheFileIsNoticed`, by a mistake in the test itself, repaired). Green on the old code, so shown by a planted mistake: password changed during the check with `earlier`, HTTP/2 logger, a number as a password. 14 mistakes planted in all, each red.

### 2026-12-29 implementer (java-jenny): Review round 2

**`./gradlew --offline verify`**: green, 83 s (other modules partly from the last run). Server 343 tests, no failures, no skips; lines 98.5, branches 95.7 percent.

**Ruling 21.** A held request of 1 byte costs 148 KB that stay after a collection (1,000 held, heap of 2 GB): eight buffers of Tomcat of 8 to 16 KB each, 90 KB together, 8 KB of Jackson, 28 KB for the stack of its thread. No single setting causes most of it, so none was lowered. `Connections` allows one connection per 512 KB of heap, at most 8,192; `server.tomcat.max-connections` wins.

The content limit is 16,384 bytes. 65,536 did not survive: content with thousands of different short field names needs much more memory than one long text, and at 256 MB the server did not answer within 30 seconds after the end, on one and on two processors, once without any `OutOfMemoryError` in the log.

Packaged jar with 16,384; twice as many connections try, whoever is thrown out comes again, for 15 s. Seconds until health / a sign-in is answered after all are closed, with one processor (serial collector) and with two:

| Heap | One long text | Many field names | 250 KB sent | 250 KB, no door |
|---|---|---|---|---|
| 256 MB | 1.1 / 1.4, 1.1 / 1.4 | 3.2 / 3.5, 1.4 / 1.7 | 0 / 0.3, 0 / 0.3 | 0 / 0.3, 0 / 0.3 |
| 512 MB | 1.6 / 1.9, 1.6 / 2.0 | 2.8 / 3.1, 1.9 / 2.2 | 0 / 0.3, 0.1 / 0.4 | 0 / 0.3, 0 / 0.3 |
| 2 GB | 2.2 / 4.4, 0.3 / 4.6 | 7.1 / 7.4, 0.4 / 2.5 | 1.0 / 1.3, 0.1 / 0.5 | 0.1 / 0.4, 0 / 0.4 |

No `OutOfMemoryError` in any of them, nor at 256 MB with 7 KB of headers more (4.4 / 4.7 at most) or with content in UTF-16. While all connections are held, nobody is answered. Content that is too long is refused and closed, so it never holds all of them. With 2 GB and two processors not all were held at the end either: Tomcat closes a silent connection after 20 s.

**Ruling 22.** `AfterContent` also for empty content. `EveryAddressTest` knows the kinds of parameters; a functional route was noticed before, now a test shows it.

**Ruling 23.** Stop with 50 held requests: 7.2 s (32.2 s with 30 s). The rules database and its lock are closed after 5.0 s, while the process still runs; both files are sound. The access file is closed after each call.

**Placeholder.** One message. It names the setting where Kiblet reads it; elsewhere Spring does not always say which one it is. For some settings Spring Boot has its own message, which shows the value.

**Red**: the tests for empty content and for the placeholder were red first. The other new ones, and `ProblemsTest`, whose lengths follow the new limit: 16 mistakes planted, one at a time, each red.
