# Implementation Plan: Kiblet access: separate doors for the owner and the agents

**Branch**: `feat/kiblet-access` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-access-01MAZQMQ/spec.md`

**Condition**: compared with the core as it landed on `main` (1b82bd4). PD-1, PD-2, PD-12, PD-14, PD-17 and PD-18 follow from that.

## Summary

Spring Security guards every address with one short table of rules, closed at its end. Owner and agents send random secrets that Kiblet knows only by fingerprint. Accounts, sign-ins and keys live in an access file of their own, behind a small port. The owner account is made and its password changed only by a command on a real terminal. One OpenAPI file describes the owner's door, and the build checks it.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1, Spring Security 7.2.1
**Primary Dependencies**: new in the server: `spring-boot-starter-security`. For tests and build: see "Supply chain" in [research.md](research.md)
**Storage**: a second SQLite file with the core's settings (rollback journal, `synchronous=EXTRA`)
**Testing**: as in the core: JUnit, clock set by the test, real port for the doors, child processes for crash and simultaneous claims
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: under 1 ms more for a request with a secret; a password check about 0.3 s
**Constraints**: loopback by default; `verify` grows by at most 90 seconds
**Scale/Scope**: one owner, some apps, hundreds of keys, a few requests a second

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| No agent key can approve | PD-4, PD-5; the core refuses too | pass |
| Core free of Spring, storage, I/O; access through a port | PD-1 | pass |
| Test first, one shared suite per port, 90 percent | PD-1, PD-11 | pass |
| Projects apart, nothing revealed | PD-5 | pass |
| CI budget | PD-10, PD-11 | pass |
| Public repository | made-up names; example secrets are visibly fake | pass |

## Decisions

- **PD-1 Where things live.** The port `AccessStore` and its values in the core, package `core.access`: [contracts/access-port.md](contracts/access-port.md). The adapter `SqliteAccessStore` in `kiblet-store-sqlite`, because it uses that module's layout, file and opening code. The shared suite in `kiblet-store-tests`. Doors, passwords, addresses and commands in `kiblet-server`: packages `server.access` (secrets, passwords, rules, desks), `server.owner` and `server.agents` (addresses). Not in the storage port: an outside adapter for rules would have to store passwords; the history guard of the rules database allows no row that changes; and a backup would bring withdrawn keys back (BD-4).
- **PD-2 The access file.** Setting `kiblet.access-file`; default and messages in [contracts/commands.md](contracts/commands.md). It does not matter which adapter holds the rules, or whether that is SQLite at all; the default folder and name only use the text of the setting `kiblet.database`. The server opens it after the rules store, so a start that is refused there makes no access file. Opening follows the core's steps (real path, left-over files, header, settings read back, layout), with two things that the caller of `Database` chooses: the application mark, and how the lock is used (kept, and refused at once when taken, as for the rules; or only while opening, waiting up to 10 seconds, so that a command can work beside the server). `Layout` already takes its list of files. Messages name the file they are about. `checkHeader`, `lock` and `connect` are also called by `Backup` and `Restore`, which keep the rules' mark. Waiting covers both parts of the lock: the set of this process (`Lock.HELD`), which refuses at once today, and the lock on the file. The plain header is read only before this process opens its first connection to the file, because closing a second handle drops SQLite's locks; the class remembers the paths it has checked, so a second store in one process does not read it again. Every later call reads mark and number through SQLite. `Layout.shipped` gets the name of the folder, and `listLayoutFiles` writes a list for each of the two. `AccessConfiguration` takes the `Kiblet` bean as a parameter, so Spring opens the rules store first. After that each call has its own connection, opened without `CREATE`, one transaction, closed at the end (R-17 to R-19). Changes use `BEGIN IMMEDIATE`. So a command's change counts at the next request, there is no broken connection to repair, and a failed `COMMIT` with an unknown outcome is read from the file by the next call. A call that finds another layout number fails with `StoreFailed`.
- **PD-3 Passwords.** `Passwords` checks length and form, brings the text to NFC, and uses Spring's `BCryptPasswordEncoder`, strength 12. BCrypt needs no further library; Argon2 and scrypt would add Bouncy Castle. The upper limit of 72 bytes is BCrypt's, and is checked before making and before comparing (R-13). `Waits` counts attempts for a place as FR-009 says, with a clock from outside; own code of about 80 lines, because Spring Security has nothing for it. Two checks at once for signing in, two for proofs and for an `earlier` sign-in, by two semaphores. `spring.jackson.factory.constraints.read.max-document-length=16384` (measured: with 65,536 a flood used up a small heap): longer JSON gives 400 `bad-request` while it is read, before a password check is taken. A test sends 1 MB without a length header. `spring.servlet.multipart.enabled=false`: Kiblet takes no files, so a stranger's upload is not unpacked. The limit counts for every address; a later mission that needs longer content raises it. Tests use strength 4.
- **PD-4 Two filter chains.** The first refuses origins (PD-6). The second holds the table of rules, in this order: error dispatch open; health; `POST /owner/sign-ins` (open only while there is an owner account: the rule asks the access store, so without one it is the refusal before the content is read); the addresses that need a fresh proof; `/owner/**` for the owner; `/agents/{project}/**` for the key of that project; everything else denied. Spring's `AuthenticationFilter` with a converter that takes exactly one `Authorization: Bearer` header, and a manager that looks up the fingerprint in the table its prefix names. It leaves the sign-in and health alone (R-15). Stateless, no cookie. CSRF protection stays on for every request without an `Authorization` header except the sign-in, with a repository that keeps nothing (R-6); such a request is refused anyway. `spring.mvc.formcontent.filter.enabled=false` in `application.properties`, and both chains use a `CsrfTokenRequestAttributeHandler` whose `resolveCsrfTokenValue` returns null, so nothing reads the content before the door. `OneRefusalTest` sends a broken form with POST, PUT, PATCH and DELETE, without a key and with a wrong one. `spring.autoconfigure.exclude=org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration`, so that no "generated security password" stands in the log; a test looks for it.
- **PD-5 One refusal, closed by default.** One class `Refusal` writes the fixed answer for all four places (R-3), at once and without looking at the reason. The project in the address is compared in the rule of the address, with the variable of the same match (R-4). Only then `ProjectDesk.project()` is asked, and `UnknownProject` is the refusal. `EveryAddressTest` lists all addresses from the running server (R-11), fails for a kind of address it does not know, for one outside the doors, and for one of the owner's that is missing in the OpenAPI file, and sends an agent key to each owner address and a sign-in to each agents' address. A test configuration adds an address without a door and shows that the test notices it and that it is closed. Static files are switched off. Tomcat hands TRACE on (`setAllowTrace(true)`), so that the firewall refuses it like everything else; `OneRefusalTest` sends it with and without a key. The manager and the rule turn `StoreFailed` into Spring's `AuthenticationServiceException`, and `Refusal` answers that one with 503 `storage-failed`. A password check that ends with an exception gives its place and its semaphore back (`finally`). A test removes the access file and sends a key, a sign-in and a password.

  Controls in `EveryAddressTest`: the same key gets 200 on its own `/agents/{project}`, the same sign-in gets 200 on `GET /owner/sign-ins`, and no owner request with a sign-in and a fresh proof gets `refused`.
- **PD-6 Origins and CORS.** The sign-in travels in a header that only the app's own code can set, never in a cookie, so an app on any address works and no foreign page can use it. `kiblet.origins` is read at start. The first chain refuses each request with an `Origin` that is not in the list, a doubled one, and any on health or the agents' door. Spring's CORS support answers named pages: methods `GET`, `POST`, `PUT`, `DELETE`, headers `Authorization` and `Content-Type`, readable `Retry-After`, no credentials. It is configured only when the list is not empty (R-3).
- **PD-7 Fresh proof.** The time of the proof is stored with the sign-in. The manager hands it to Spring Security as its password factor, but not when it lies in the future (R-10). Spring's `AllRequiredFactorsAuthorizationManager` with 10 minutes and our clock decides. An address that needs a proof is one line in the table; the order "owner first, then proof" keeps the refusal for everyone else. `OpenApiMatchesServerTest` compares these addresses with the ones that have `fresh-proof-needed` in the OpenAPI file, so issue 7 cannot forget one in one of the two places.
- **PD-8 Behind a proxy.** Kiblet reads each entry of `kiblet.proxies` itself: an address (an IPv4 address in four dotted parts, or an IPv6 address, read with `InetAddress.ofLiteral`, so no name look-up), with or without a prefix length; anything else stops the start with `BadSetting`, which `RefusedStartAnalyzer` shows without a stack trace, as for `kiblet.origins`. `Visitors` finds the visitor itself, when an address asks for one: from the sender, and only for a named sender from `X-Forwarded-For`, read from the right: the first entry that is not a named proxy. An entry may have a port; one that is no address ends the search, and all of them share one place. No name is looked up. Tomcat's own `RemoteIpValve` was tried first and left out: it looks up names, does not know a named proxy with a port, trusts every private network by default, and changes the request for everybody. If the operator switches it on (`server.tomcat.remoteip.remote-ip-header` or `.protocol-header`, or `server.forward-headers-strategy`), Kiblet does not start, because then a visitor could choose its address. A network that visitors can come from must not be named: the search would go past them to what they wrote; so the guide and contracts/commands.md ask for a proxy that replaces the header. `ProxyTest`: two entries without a prefix, an IPv6 proxy, a forwarded address with a port, a forged header sent directly and through the proxy, and `10.1/16` stops the start. Spring Boot's own setting is fixed to `none`: by default it switches itself on in some clouds, and then trusts every private network (R-12). A place is the IPv4 address, or the first 64 bits of an IPv6 address; all loopback addresses (`InetAddress.isLoopbackAddress`) are one place, because a program on this computer can choose any of them. `LockOutTest`: attempts from 127.0.0.1 and 127.0.0.2 share one wait.

  *Who is believed.* Only a sender named in the setting. With a proxy on the same computer that is `127.0.0.1`, so a program there can forge addresses too: it can then guess as fast as the two shared checks allow, about 6 a second, and make any address wait. It cannot touch an app that sends an earlier sign-in. *If the setting is forgotten*, all visitors are one place. A proxy that sends the header is noticed: if `X-Forwarded-For` or `Forwarded` is there, and not both the sender is named and `X-Forwarded-For` has a value, `Visitors` answers `proxy-setting` before the content is read. `ProxyTest`: setting empty; setting with another address; only `Forwarded`; empty header; all refused, no attempt counted. A header with only named proxies is accepted. A proxy that sends no header cannot be refused. When a wait begins for loopback, or for an address that the setting names, one warning in the log names the setting and the header, at most one in 10 minutes.
- **PD-16 A known app gets the owner in.** The owner and someone who guesses from the same address look the same, so no length of the wait helps: one attempt after each wait begins the next. Only something that the other one does not have can tell them apart. So a sign-in may carry `earlier`. Then the place is that sign-in, the same as for its proof, and the check comes from the pool of the proofs, so a flood on the open pool does not reach it. A stolen sign-in can make only this place wait; only someone who holds it and also guesses from the owner's address can still block that app; without `earlier` the address counts as before. `LockOutTest`: one address guesses without a pause for 24 hours of the test's clock; the owner signs in at any moment with an ended `earlier`, also after `new-password` and after a restart; without it the answer is `wait`. What stays (BD-6) is an app that never signed in: from the same address as someone who does not stop, or from any address while someone fills the open checks from many addresses, real or forged by a program on the proxy's computer. In the first case the owner can sign in from another address. In both, stopping the program or blocking its sender ends it; signing in once with each app beforehand avoids it. `new-password` clears no wait: the next attempts would begin it again at once.
- **PD-9 Secrets stay secret.** Passwords and secrets have a type `Secret` whose `toString` shows nothing. They have no validation annotations. Our own error handler answers with codes and never with a value that was sent. The loggers named in R-14 are fixed in `application.properties` so that the level of the whole log does not reach them: Spring's `web.servlet.mvc` and `web.method.HandlerMethod` to `ERROR`, `DispatcherServlet` to `INFO`, Tomcat's `Http11InputBuffer` to `INFO`, and `org.apache.coyote.http11.Http11Processor` and `org.apache.tomcat.util.http.Parameters` to `WARN`. A test runs all requests, also broken ones (among them a password sent as a form and as multipart, a header line with a space before the colon, and one with a control character), with the whole log at `TRACE`, and searches log, answers, both database files and a backup for each password, key and sign-in.
- **PD-10 OpenAPI.** `openapi/owner.yaml`, version 3.1, written by hand from [contracts/addresses.md](contracts/addresses.md). `kiblet-checks` gets `oasdiff` through Gradle with a fixed checksum. Two tasks in its `check`: `validate --fail-on INFO`, and `breaking-files --fail-on ERR` against the file at `git merge-base origin/main HEAD`; without a file there it passes. So `./gradlew verify` is the same on a computer and in CI, and `ci.yml` does not change. A parameterised test runs the same program on small made-up files: every harmful change must be red, every harmless one pass (SC-006). This test uses the arguments of the task. In the file, every field that an answer always has is `required`, and `code` is plain text, never an `enum`. In the server, each address test checks the real answer against the file (R-22). `OpenApiMatchesServerTest` compares method and path of the file and of the owner's door in both directions, and the addresses that need a proof. `OwnerClientTest` is a client written from the file alone (SC-005).
- **PD-11 Tests and time.** Port suite, clock and rule tests are fast. One Spring context per configuration (no origins, origins and proxies, trace log). Two tests with child processes: four claims at once, and a kill inside each kind of change, with the core's tools. Expected in `verify`: 30 to 50 seconds more; above 90 seconds I ask first.

  Tests that the tasks must name: IC-01 contract: `newPassword` changes no key. IC-04 `WaitsTest`: a wait that began in the future does not count. IC-05 `OneRefusalTest`: complete answers for all cases of FR-017; without an account a sign-in with good, broken and no content gives the refusal. IC-06 `LockOutTest`: a stranger floods, the owner signs in and gives a proof (US6-2, US6-3); `ProxyTest` (FR-027). IC-08, with the packaged jar: after `new-password` an old key still works; after restoring an older backup a withdrawn key stays refused and the access file has the same bytes.

  On Linux one test (IC-08) runs the packaged jar under `script`, which gives a real terminal, and types only after each question: `make-owner`, sign in, `new-password`. The output does not hold the password.
- **PD-12 Commands.** `make-owner` and `new-password` join `Commands`, which so far takes exactly three arguments: these two take none, or settings that begin with `--`. The settings are read by a Spring application without web server and without beans, so that they mean the same as for the server. Input goes through a small interface; the real one is `System.console()`, and it counts only when `isTerminal()` is true. On POSIX the number of the running account (`UnixSystem`) is compared with the owner of an existing file. `new-password` first looks whether the file is there and makes none. Both commands check terminal, name and password before they open the file.
- **PD-13 Two stores, no common transaction.** A project is in the rules store, its keys in the access file. The access part makes projects one after the other, under one lock in the process (a key needs a project that exists, so making keys needs no lock), in an order in which each failure leaves something harmless:

  | Action | Order | If the second step fails |
  |---|---|---|
  | Make a project | 1. the identifier is free; 2. withdraw left-over keys; 3. make the project | after 2: no project, some keys of a project that does not exist are withdrawn; try again. If the store cannot say whether 3 happened, the answer is 503, and the rules store refuses every call until the server is started again; then the list of projects tells |
  | Make a key | 1. the project exists; 2. store the key | no key; the answer is an error and shows no key |
  | A stored key whose answer was lost | | the key is in the list, nobody knows its text; withdraw it |

  A key without a project is refused (PD-5), and a project without a key is only closed to agents. So neither half opens anything.
- **PD-14 Who asked.** Code behind the doors gets `OwnerDesk` or `ProjectDesk` as a parameter; `Desks` makes it from the visitor that Spring Security holds, and throws for the other kind. Name of the owner, of an app and of a key: at most 100 code points, checked in `server.access` with the answer `too-long` and limit 100, then `TextRules.check`. Tests with 100 and 101 for each. An architecture test with ArchUnit, as in the core: outside `server.access`, `StoreConfiguration` and `AccessConfiguration` nothing uses `Kiblet`; only `server.access`, `AccessConfiguration`, `Commands` and the owner's addresses use the access store. Identities as in [data-model.md](data-model.md).
- **PD-15 Claiming.** There is no request that makes the account, so it does not matter who can reach the server, or when. Whoever runs the command as the account of the server could change the file directly; the terminal stops accidents, not an agent under the same account. The guide says so first, and shows a separate account and a container. A new password leaves `passwordSetAt`, which each sign-in shows.
- **PD-17 Two actions in the core.** `OwnerDesk.changeProject(Project)` becomes `changeProject(ProjectId, String name, Set<WorkKind> kinds)` and `setPublic(ProjectId, boolean)`. Each reads the other part inside its own transaction and writes the whole project as before (`Act.ProjectChanged`), so the storage port, the layout and stored histories stay as they are. The random histories get the two steps too.
- **PD-18 Health asks.** `Kiblet.checkStore()` reads all projects and rules once and throws `StoreFailed`. `StoreHealth` in the server calls it and `AccessStore.owner()`, keeps the answer for 10 seconds of the clock, and lets one request at a time ask while others get the last answer; so neither a flood nor a slow store costs more than that (R-24). It asks once when it is made. Reading a large source holds the rules store for many seconds, which is no failure: the request that began the check waits 3 seconds at most and then gets the last answer, and only a check that runs for more than 60 seconds means `DOWN`. A check that does not succeed leaves `DOWN`. A change between up and down writes one line into the log with the cause. No details, no components, and `management.endpoint.health.probes.enabled=false` (R-25): the answer is `{"status":"UP"}` or `{"status":"DOWN"}` with 503. Only this exact address is open, nothing below it.

**Own security code added while building (C-001)**, each because Spring Security or Tomcat has no part for it: `Visitors` and `Proxies` (believe only the last address that a named proxy wrote; ruling 20), `AfterContent` (asks the door again when slow content has arrived; ruling 18), `Askers` (makes the visitor from the secret with both stores), `Connections` (as many connections as the memory carries; ruling 21), `Waits` (waiting times and shared checks; PD-3, PD-16).

## Project Structure

```
kiblet-core/.../core/                   OwnerDesk, Kiblet: PD-17, PD-18
kiblet-core/.../core/access/            AccessStore, OwnerAccount, SignIn, AgentKey, Fingerprint
kiblet-store-tests/                     main: AccessStoreContract; test: MemoryAccessStore (maps, one lock), MemoryAccessStoreTest (runs the contract)
kiblet-store-sqlite/.../store/sqlite/   SqliteAccessStore; parameters in Database and Layout; access-layout/0001-access.sql
kiblet-server/.../server/
  access/   Doors (both chains), Refusal, Secret, Secrets, Passwords, Waits, Visitors, Desks, Origins, Proxies, BadSetting, StoreHealth
  owner/    SignInAddresses, ProjectAddresses, KeyAddresses, Problems
  agents/   AgentAddress
  Commands, Terminal, AccessFile (setting to path), AccessConfiguration (makes the access store, beside StoreConfiguration)
openapi/owner.yaml
docs/access.md
```

**Shared files with the other missions**

| File | Change here | Also changed by |
|---|---|---|
| `kiblet-server/build.gradle`, `gradle.lockfile` of all modules | dependencies; lock files are written again, never merged by hand | issues 4 and 5 |
| `application.properties` | loggers, static files off, forwarded headers off | issues 4 and 5 may add settings |
| `Commands` and its usage text, `KibletServer` | two commands | issue 4 perhaps |
| `StoreConfiguration` | not changed; the access store is made after its store | issue 4 changes it |
| `RefusedStartAnalyzer` | one more exception | issue 4 perhaps |
| `OwnerDesk`, `Kiblet` in the core; `Step`, `Model`, `RandomHistories` in `kiblet-store-tests` | PD-17, PD-18 | issues 4 and 5 use them |
| `Backup`, `Restore` | they name the rules' mark | issue 5 perhaps |
| the folder of `kiblet.database` | a successful start makes the access file, also with another adapter | issue 4: "no SQLite database is made" can only mean the file of `kiblet.database` |
| `Database`, `Layout`, the build's list of layout files in `kiblet-store-sqlite` | two parameters in `Database`, a second folder | issue 5 adds a layout file only |
| the rest of `kiblet-core` and `kiblet-store-tests` | new files only | issues 4 and 5 |
| `docs/adapters.md` | if issue 4 is merged first: the name of the access file | issue 4 |
| `KibletServerTest` | two answers change from 404 to 401 | |
| `kiblet-checks/build.gradle`, `README.md`, `docs/operating.md` | `oasdiff`; sections on access | issues 4 and 5 add their parts to the documents |

**Database changes**: none in the rules database, no layout number taken. Whoever merges last merges main and runs `verify`.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| A second port and file | BD-4; outside adapters; changing rows | One file would bring back withdrawn keys and break the history guard |
| Own `Waits` | FR-009, FR-010 | Nothing in Spring; one count for all visitors would let a stranger lock the owner out |
| A chain only for origins | R-8 | Spring's CORS filter trusts a page that uses Kiblet's own address |
| `oasdiff` from GitHub | 19 of 19 | The Java tool misses changes in 3.1 and brings 55 jars |

## Implementation Concern Map

Eight concerns, one work package each. Order: 01; then 02 and 03 together; then 04, 05, 06, 07, 08.

| Concern | Only owner of | Depends on | Requirements |
|---|---|---|---|
| IC-01 Core, port and build | `core/access` and its tests; PD-17 and `checkStore` in `OwnerDesk` and `Kiblet` with their tests, `Step`, `Model`, `RandomHistories`; `AccessStoreContract`, `MemoryAccessStore`, `MemoryAccessStoreTest`; build and lock files of core, `kiblet-store-tests` and server, as far as they change. The server gets `spring-security-crypto` and the test libraries, **not yet the starter** | none | FR-011 (two actions), FR-012, FR-013 (stored form), FR-015 (identifier), C-002, C-003, C-005, C-009 |
| IC-02 Access file | `SqliteAccessStore`, layout, changes in `Database`, `Layout`, `Backup` and `Restore`, `kiblet-store-sqlite/build.gradle` (the list of the second layout folder), crash and claim tests | 01 | FR-001 (once), FR-003 (one change), FR-022, FR-028, NFR-003, NFR-004 |
| IC-03 OpenAPI file and its check | `openapi/owner.yaml` whole, from contracts/addresses.md; build and lock file of `kiblet-checks`, `oasdiff` tasks, test with made-up files | none | FR-023, FR-024, SC-006 |
| IC-04 Passwords and commands | `Passwords`, `Waits`, `Secret`, `Commands`, `Terminal`, `AccessFile`, `KibletServer` | 02 | FR-001 to FR-003, FR-009, FR-010 |
| IC-05 Doors | `Doors` with the whole table of rules, also the lines for addresses that come later; `Refusal`, `Secrets`, `Origins`, `Desks`, `AccessConfiguration`, `AgentAddress`, `StoreHealth`, `BadSetting`, `RefusedStartAnalyzer`, `application.properties`, `KibletServerTest`, `OneRefusalTest`, the architecture test; `Problems` with every code of contracts/addresses.md, carried by one exception type of the server (status, code, data), so that IC-06 and IC-07 add no handler | 04 | FR-004, FR-014 to FR-020, FR-029, NFR-001, NFR-002, C-001, C-004 |
| IC-06 Signing in and proof | `SignInAddresses`, `Visitors`, `Proxies` (a configuration of its own), `EveryAddressTest`, the helper that checks an answer against the file | 03, 05 | FR-005 to FR-010, FR-016, FR-018, FR-027 |
| IC-07 Projects and keys | `ProjectAddresses`, `KeyAddresses`, order of PD-13, `OpenApiMatchesServerTest`, `OwnerClientTest` | 06 | FR-008, FR-011 to FR-013, FR-025, SC-005 |
| IC-08 Guide and whole server | `docs/access.md`, `docs/operating.md`, `README.md`, secrets test, `PackagedJarTest` | 07 | FR-004, FR-021, FR-022, FR-026, NFR-005, SC-001 to SC-004 |

Every package: NFR-006, C-006, C-007, C-008.

One named hand-over: IC-05 replaces `spring-security-crypto` by `spring-boot-starter-security` in the server's build file and writes its lock file again, together with the chains. The starter alone closes every address and would turn `KibletServerTest` red. A later change of `openapi/owner.yaml` is asked for in the review and named.

IC-05 and IC-06 are the heart: Opus writes them, another Opus reviews them, and one more review looks only at security. The part on known apps and forwarded addresses (PD-8, PD-16) gets a security review of its own on Opus, of the text and the code, because nobody has read its last text. IC-05 tests the owner's door and the codes of `Problems` with an address of a test configuration, and puts sign-ins into the store itself. In the test of a removed access file (PD-5), IC-05 sends a key and a sign-in, IC-06 the password.

The guide (IC-08) also says: the folder of `kiblet.database` must be writable, or `kiblet.access-file` set; and if 503 `storage-failed` does not go away, start the server again. A program that guesses without a pause from the owner's own address, or with invented ones, can keep out an app that never signed in, for as long as it runs; apps that are signed in or signed in before are not touched. So sign in once with each app before agents get access, and what to do otherwise (PD-16). For a proxy: `kiblet.proxies`, and for nginx the line `proxy_set_header X-Forwarded-For $remote_addr;`, with the reason: without it nginx hands on what the visitor wrote, and Kiblet would believe it.

## Existing tests that change

| Test | Now | Then | The guarantee stays because |
|---|---|---|---|
| `KibletServerTest.theActuatorListPageIsOff`, `anUnknownPathIsNotFound` | 404 | 401 `refused` | closed by default is stronger. That the list page is off is checked again with the owner's sign-in and the door opened in a test configuration |
| `Commands`, wrong use | three usage lines | five | wrong use still gives exit 2 and makes nothing |

| Core tests that call `changeProject` (`OwnerDeskTest`, `KibletTest`, `OneCallTest`, `ProjectDeskTest`, `DeskFixture`) and the step of the random histories | one call changes all three | two calls | each guarantee is asked of the call that now has it; new: an earlier read of the project cannot undo a change of the other call |
| `docs/operating.md`, "the three ways to call Kiblet" | three | five | text only |

## What can only be seen after the merge

That a later change of the OpenAPI file is compared with the one on `main`: here there is none yet. The check is shown in this pull request with the made-up files, and once by hand with two commits on a scratch copy.
