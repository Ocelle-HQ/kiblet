---
work_package_id: WP05
title: The doors
dependencies:
- WP04
requirement_refs:
- FR-004
- FR-008
- FR-014
- FR-015
- FR-016
- FR-017
- FR-018
- FR-019
- FR-020
- FR-029
- NFR-001
- NFR-002
- C-001
- C-004
planning_base_branch: feat/kiblet-access
merge_target_branch: feat/kiblet-access
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-access. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-access unless the human explicitly redirects the landing branch.
subtasks:
- T017
- T018
- T019
- T020
- T021
- T022
- T023
history:
- at: '2026-12-29T08:30:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Doors.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Refusal.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Secrets.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Origins.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Desks.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/BadSetting.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/StoreHealth.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/AccessConfiguration.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Problems.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/AgentAddress.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/OneRefusalTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/OriginsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/SecretsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DesksTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/FreshProofTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/StoreHealthTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DoorsArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/TestAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessConfigurationTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AgentAddressTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Doors.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Refusal.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Secrets.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Origins.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/Desks.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/BadSetting.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/access/StoreHealth.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/AccessConfiguration.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/RefusedStartAnalyzer.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/owner/Problems.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/AgentAddress.java
- kiblet-server/src/main/resources/**
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/OneRefusalTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/OriginsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/SecretsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DesksTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/FreshProofTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/StoreHealthTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/DoorsArchitectureTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/access/TestAddresses.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/AccessConfigurationTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/KibletServerTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/StoreConfigurationTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/owner/ProblemsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/AgentAddressTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP05: The doors

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

Every address is closed until a rule opens it to the owner or to the agents of one project. Every refusal looks the same and comes before any code of the address.

## Branch Strategy

Planning and merge branch: `feat/kiblet-access`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where the promise depends on it: who may approve, refusals, secrets, files.
- Only made-up names in test data; secrets in tests are visibly fake or made at random. A test never waits for real time to pass: it sets the clock.
- A secret, password or fingerprint never appears in a log, an exception message or a `toString`.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. One build at a time. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes.

## Subtasks

Decisions: PD-4 to PD-9, PD-14, PD-18. Evidence, with traps found by running them: [research.md](../research.md) R-1 to R-16, R-24, R-25. Contract: [contracts/addresses.md](../contracts/addresses.md), above all "Order for one request" and the table of answers. This is the heart of the mission: a mistake here lets an agent approve.

There are no sign-ins and projects to make over the web yet. Tests put them into the stores, and use addresses of a test configuration (`TestAddresses`) behind the owner's door and with a proof. They are controllers nested in a `@TestConfiguration` class and come in with `@Import`; a controller at the top level of the test sources would be found by every test of the server and break `EveryAddressTest` and `OpenApiMatchesServerTest` later. The same holds for the address without a door in WP06.

### T017: Starter, access store, settings

`kiblet-server/build.gradle`: `spring-security-crypto` becomes `spring-boot-starter-security`; lock file written again (shared-file protocol). `AccessConfiguration`, beside `StoreConfiguration`: makes the `AccessStore` bean with `AccessFile`, takes the `Kiblet` bean as a parameter so that the rules store opens first, writes the full path into the log, and without an owner account one warning with the file and the command. It also makes the beans `InstantSource` (the system's clock), `Passwords` (strength 12) and `Waits`; everything in the server that needs a time takes that bean, and tests put `@Primary` beans in their place. WP06 and WP07 make no second one. `StoreConfiguration` does not change. The chains are loaded only in a web application (`@ConditionalOnWebApplication`), otherwise `StoreConfigurationTest` cannot start; no bean method may be called `doors` (it collides with the class). `RefusedStartAnalyzer` also knows `BadSetting`. A start refused by the rules database makes no access file. `application.properties`: every setting that PD-3, PD-4, PD-5, PD-8, PD-9 and PD-18 name.

### T018: `Secrets`, `Refusal`, `Problems`

`Secrets` makes keys and sign-ins (prefix and 32 random bytes) and their fingerprints. `Refusal` is the one answer, written at once, for all four places of R-3, and 503 `storage-failed` for `AuthenticationServiceException`. `Problems` answers for addresses: every code of the table, carried by one exception type of the server (status, code, data), the core's `Refused` by the name of its reason, `StoreFailed`, and Spring's own (400, 404, 405, 406, 415). Never a value that was sent. `proxy-setting` has a `detail` that names `kiblet.proxies`. A new kind of `Reason` without a rule must not become 500 silently: a test goes through all of them.

### T019: `Doors` and `Origins`

The two chains of PD-4 with the whole table of rules, also the lines for addresses that WP06 and WP07 add. The sign-in is open only while there is an owner account. `Origins` reads `kiblet.origins`; a wrong entry (`*`, `null`, a path, no scheme) stops the start with `BadSetting`. `OriginsTest`, over a real port: a named page gets the preflight answer, the same for an owner address that exists and one that does not, and can read 200, the refusal, and a 429 with `Retry-After` that a test address makes through `Problems`; there is no credentials header. Refused, each also with a good sign-in or key: `null`, empty, a page that is not named, the address the request was sent to unless it is named, and any `Origin` on health and on an agents' address. With an empty list there is no CORS header. TRACE goes to the firewall.

### T020: Fresh proof

PD-7. A test for each: no proof; 10 minutes less a millisecond; exactly 10 minutes (ended); a proof from the future; the proof of another sign-in; using it does not make it longer; a visitor without a sign-in gets the refusal, not `fresh-proof-needed`.

### T021: `Desks`, the agents' address, architecture

PD-14, `GET /agents/{project}`. The identity of an agent as in data-model.md. The rule compares the project of the key with the one in the address, then asks the core whether it exists. `DoorsArchitectureTest`: outside `server.access`, `StoreConfiguration` and `AccessConfiguration` nothing uses `Kiblet`; only `server.access`, `AccessConfiguration`, `Commands` and the owner's addresses use `AccessStore` or `SqliteAccessStore`. One public method of `server.access` gives the history name of a key; the list of keys uses it later.

### T022: `StoreHealth`

PD-18. Tests with a set clock: up; the rules store fails; the access file is gone; many requests in 10 seconds ask once; after 10 seconds it asks again and recovers; it asks once when it is made, so there is always a last answer; while a check runs, the others get the last answer, and `DOWN` once that check began more than 10 seconds ago; a check that does not succeed, whatever it throws, leaves `DOWN` and lets the next one ask (`finally`, no catch of `Throwable`); the answer is exactly `{"status":"UP"}` or `{"status":"DOWN"}`; `/actuator/health/liveness` and a slash at the end are refused.

### T023: `OneRefusalTest`, old tests

Over a real port, the complete answer (status, all headers but the date, bytes) is the same for every case of FR-017: no secret, wrong, expired, withdrawn, other project, project that does not exist, agent key on the owner's door, sign-in on the agents' door, ended sign-in, two headers, another scheme, secret in the address, address without a door, another method, TRACE, unusual ways to write an address, a broken form with POST, PUT, PATCH and DELETE, a foreign origin, a doubled one. Also without an account: a sign-in with good, broken and no content. With the access file removed: a key and a sign-in get 503. With counting stores, at the manager and the rule: each wrong secret with the prefix of a key (unknown, expired, withdrawn, other project) makes exactly one look-up of a key and no call of the rules store; a good key makes one look-up and one question for the project.

`KibletServerTest` changes as the readiness table in tasks.md says.

## Definition of Done

- [ ] Red shown for: the last rule open instead of closed; project not compared; origin filter after the secret; a named page let through to the agents' door; proof counted from the future; `Kiblet` used in an address (architecture test); each logger of PD-9 at its normal level.
- [ ] A key or sign-in is looked up by fingerprint only; no secret is compared or stored as text.
- [ ] Every setting in `application.properties` has a test that fails without it, or a line in the Activity Log why not.
- [ ] `./gradlew verify` passes, coverage at least 90 percent in each module.

## Reviewer guidance

You are an agent with a valid key for project A. Try to read or change anything of the owner, to give a proof, and to learn whether project B exists: methods, encodings, headers, content types, HTTP versions, errors, times. Then read the table of rules line by line in its order.

## Activity Log

### 2026-12-29 implementer (java-jenny): T017 to T023 done

**Files**: the owned list, `build.gradle` and `gradle.lockfile` of the server. New, not in the list: `access/Asker` (who asks: the owner or one key; it gives the history name), `access/Askers` (secret to visitor), `owner/Problem` (the one exception type), and for tests `RealPort` (server and plain text over a real port, also for WP06 and WP07), `QuietLogTest`, `WithoutOwnerTest`.

**`./gradlew --offline verify`**: green, 124 s. No failures, no skips. Tests: checks 140, core 307, server 217 (121), store-sqlite 245, store-tests 60. Coverage of the server: lines 98.0, branches 96.1 percent.

**Red**: the first runs found a refusal with its headers in another order (firewall, origin), and a Tomcat exception with the value of a form field in our own log. Otherwise the tests came with or after the code, so 68 mistakes were planted in a scratch copy, each run with the tests of this package. 67 were red. Among them:

| Planted | Red |
|---|---|
| last rule open | `OneRefusalTest`, `KibletServerTest` and others, 16 |
| project not compared; compared after the core was asked | `everyKeyWithARightBeginning...` and others |
| origin refused only without a secret; a named page let through to the agents' door | `everyOtherPageIsRefused...`; `healthAndTheAgentsDoor...` |
| proof from the future; 1 ms longer; proof asked before the owner; a line of the table missing | `FreshProofTest` |
| `Kiblet`, or the access store, in the agents' address | `DoorsArchitectureTest` |
| each of the 14 settings below `kiblet.origins` removed, among them the six loggers | one test each, or more |
| access file opened before the rules store | `aRefusedRulesDatabaseMakesNoAccessFile` |

Not red: `accessStore` without its parameter `Kiblet`, because Spring makes the rules store first anyway. The parameter stays, so that this does not rest on chance. Moving the origin chain to the end is red only because Spring then refuses to start; the plant in the table shows the order itself. `kiblet.origins=` has no test of its own: the code has the same default, the line is there for the reader.

**Regression coverage**: `theActuatorListPageIsOff` asks behind an opened door: with `discovery.enabled=true` 200 instead of 404. `anUnknownPath...`: with the last rule open 404 instead of 401. `healthIsUp`: exact now; without the probes setting red. `StoreConfigurationTest`: one more assertion, none changed.

**Where the frameworks differ from the plan**
- `POST /logout` with any `Authorization` header is answered by Spring Security with a redirect before the door. Logout is switched off.
- Tomcat's `InvalidParameterException` holds the value that was sent, and was a 500 for a stranger on health. Now 400, not logged.
- `DispatcherServlet` masks headers unless `spring.mvc.log-request-details=true`. The logger stays fixed; the test sets that too.
- From a named page Spring answers a real `HEAD`, `PATCH` or `OPTIONS` with its own 403, not only the preflight question. The same with and without a key. The contract names only the preflight.
- A named page cannot read the refusal of the firewall: it has no CORS headers.
- At `DEBUG` Spring Security logs addresses, so a secret that someone puts into an address is in that log.

**Interpretations**
- `management.health.defaults.enabled=false`: otherwise a full disk makes health `DOWN`, and our log does not say why.
- `Problems` also answers for the error page. A status without a code in the table is 400 or 500.
- An origin with the usual port or a capital letter stops the start, because no browser sends it so.
- An address that asks for the desk of the other visitor gives the refusal, not 500.
