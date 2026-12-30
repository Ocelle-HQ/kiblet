# Tasks: Kiblet access

Eight work packages: WP01 and WP03 first, side by side; then WP02 (after WP01), then WP04, WP05, WP06, WP07, WP08.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | Two actions for a project, in the core and the random histories | WP01 | [P] |
| T002 | `Kiblet.checkStore` | WP01 |  |
| T003 | The access port and its values | WP01 |  |
| T004 | `AccessStoreContract` and a store in memory | WP01 |  |
| T005 | Libraries and lock files of the server | WP01 |  |
| T006 | `Database`: mark, short lock, header once | WP02 |  |
| T007 | `Layout`: two folders, the first access layout | WP02 |  |
| T008 | `SqliteAccessStore` | WP02 |  |
| T009 | Claims at once, kills, failures | WP02 |  |
| T010 | `openapi/owner.yaml` | WP03 | [P] |
| T011 | `oasdiff` in the build | WP03 |  |
| T012 | Harmful and harmless changes | WP03 |  |
| T013 | `Passwords` and `Secret` | WP04 |  |
| T014 | `Waits` | WP04 |  |
| T015 | `AccessFile` and `Terminal` | WP04 |  |
| T016 | `make-owner` and `new-password` | WP04 |  |
| T017 | Security starter, access store as a bean, settings | WP05 |  |
| T018 | `Secrets`, `Refusal`, `Problems` | WP05 |  |
| T019 | `Doors` and `Origins` | WP05 |  |
| T020 | Fresh proof as a rule | WP05 |  |
| T021 | `Desks`, the agents' address, the architecture test | WP05 |  |
| T022 | `StoreHealth` | WP05 |  |
| T023 | `OneRefusalTest` and the changed old tests | WP05 |  |
| T024 | `Visitors`, `Proxies` | WP06 |  |
| T025 | Sign in, list, end | WP06 |  |
| T026 | Give a proof | WP06 |  |
| T027 | A known app gets in | WP06 |  |
| T028 | `EveryAddressTest` and answers against the file | WP06 |  |
| T029 | Projects | WP07 |  |
| T030 | Keys | WP07 |  |
| T031 | Server and file agree; a client from the file | WP07 |  |
| T032 | `docs/access.md` | WP08 |  |
| T033 | `docs/operating.md`, `README.md` | WP08 |  |
| T034 | No secret in readable form | WP08 |  |
| T035 | The packaged jar | WP08 |  |

## Work Packages

### WP01: Core, port and build

**Goal**: The core has two actions for a project and can be asked whether its store answers. The access port exists with a shared test suite. **Priority**: P1.
**Prompt**: [tasks/WP01-core-port-build.md](tasks/WP01-core-port-build.md). **Subtasks**: T001 to T005.
**Requirements**: FR-011, FR-012, FR-013, FR-015, FR-029, C-002, C-003, C-005, C-009
**Dependencies**: none

### WP02: The access file

**Goal**: A second SQLite file that keeps the owner, sign-ins and keys, beside a running server and a command. **Priority**: P1.
**Prompt**: [tasks/WP02-access-file.md](tasks/WP02-access-file.md). **Subtasks**: T006 to T009.
**Requirements**: FR-001, FR-003, FR-022, FR-028, NFR-003, NFR-004
**Dependencies**: Depends on WP01

### WP03: The OpenAPI file and its check

**Goal**: One file describes the owner's door, and a harmful change of it makes `verify` red. **Priority**: P2.
**Prompt**: [tasks/WP03-openapi.md](tasks/WP03-openapi.md). **Subtasks**: T010 to T012.
**Requirements**: FR-023, FR-024
**Dependencies**: none

### WP04: Passwords and commands

**Goal**: The owner account is made and its password changed on a terminal only. Wrong passwords are slowed down. **Priority**: P1.
**Prompt**: [tasks/WP04-passwords-commands.md](tasks/WP04-passwords-commands.md). **Subtasks**: T013 to T016.
**Requirements**: FR-001, FR-002, FR-003, FR-009, FR-010
**Dependencies**: Depends on WP02

### WP05: The doors

**Goal**: Every address is closed until a rule opens it to the owner or to one project's agents, and every refusal looks the same. **Priority**: P1.
**Prompt**: [tasks/WP05-doors.md](tasks/WP05-doors.md). **Subtasks**: T017 to T023.
**Requirements**: FR-004, FR-008, FR-014, FR-015, FR-016, FR-017, FR-018, FR-019, FR-020, FR-029, NFR-001, NFR-002, C-001, C-004
**Dependencies**: Depends on WP04

### WP06: Signing in and the fresh proof

**Goal**: An app signs in, proves the owner again, and is not locked out by someone who guesses. **Priority**: P1.
**Prompt**: [tasks/WP06-sign-in-proof.md](tasks/WP06-sign-in-proof.md). **Subtasks**: T024 to T028.
**Requirements**: FR-005, FR-006, FR-007, FR-008, FR-009, FR-010, FR-016, FR-018, FR-027
**Dependencies**: Depends on WP03, WP05

### WP07: Projects and keys

**Goal**: The owner makes projects and keys, and the server does exactly what the OpenAPI file says. **Priority**: P1.
**Prompt**: [tasks/WP07-projects-keys.md](tasks/WP07-projects-keys.md). **Subtasks**: T029 to T031.
**Requirements**: FR-008, FR-011, FR-012, FR-013, FR-025
**Dependencies**: Depends on WP06

### WP08: The guide and the whole server

**Goal**: Someone who follows the guide from an empty folder gets an agent in, and no secret is readable anywhere. **Priority**: P1.
**Prompt**: [tasks/WP08-guide-whole-server.md](tasks/WP08-guide-whole-server.md). **Subtasks**: T032 to T035.
**Requirements**: FR-004, FR-021, FR-022, FR-026, NFR-005
**Dependencies**: Depends on WP07

## Shared-file protocol

| File | Owner | Also edited by | Allowed edit |
|---|---|---|---|
| `kiblet-server/build.gradle`, `kiblet-server/gradle.lockfile` | WP01 | WP05 | `spring-security-crypto` becomes `spring-boot-starter-security`; the lock file is written again by Gradle |
| `openapi/owner.yaml` | WP03 | WP06, WP07 | only to repair a mistake, named in the Activity Log |
| `Problems` | WP05 | WP06, WP07 | none expected; a missing code is named in the Activity Log |
| `application.properties` | WP05 | WP06 | a setting of `Proxies` or `SignInAddresses` that is missing |
| `kiblet-server/.../server/BadFileName.java` | WP04 | | |

Lock files are written by Gradle (`--write-locks`), never merged by hand. A package may add a new file in the folders of its own files if no other package owns it; it names the file in the Activity Log.

## Hand-back points

An agent stops and reports when: it needs a file of another package beyond this table; a dependency cannot be loaded; a sentence of the spec cannot be kept. The orchestrator commits, merges and pushes. Agents never do.

## Implement-phase orchestration rules

1. Merge order is the dependency order. A lane gets the approved lanes it depends on before its agent starts.
2. After each merge: key check, and `./gradlew verify` before the agent starts.
3. Before the pull request: merge main, `verify`, squad over the whole diff, then one commit for planning and one for each package, with the same tree.
4. If issue 4 is merged first: the name of the access file goes into `docs/adapters.md` (WP08). If issue 5 is merged first: its refusals get their codes in `Problems`, contracts/addresses.md and the OpenAPI file.

## Model routing

| Package | Model | Profile | Why |
|---|---|---|---|
| WP01 | sonnet | java-jenny | well specified |
| WP02 | opus | java-jenny | locks, two processes |
| WP03 | sonnet | java-jenny | well specified |
| WP04 | opus | java-jenny | passwords, claiming |
| WP05 | opus | java-jenny | the doors |
| WP06 | opus | java-jenny | signing in, lock-out |
| WP07 | sonnet | java-jenny | well specified |
| WP08 | sonnet | java-jenny | well specified |
| reviews | opus | reviewer-renata | every package |
| security | opus | reviewer-renata | one more review of WP05 and WP06 together; one of its own for the part on known apps and forwarded addresses (PD-8, PD-16), of text and code |

## Operator steps

None before the merge.

## Rulings

1. **Codes for 405, 406 and 415 (WP03, WP05).** Every problem has a `code`: `method-not-allowed`, `not-acceptable`, `unsupported-content`. The contract says so now; the description in the OpenAPI file names them.
2. **`withdrawnAt` (WP03, WP07).** Always sent, `null` while the key is not withdrawn.
3. **Withdrawing a key (WP03, WP07).** An unknown project, a project of a wrong form and an unknown key all give `unknown-key`: there is no such key in this project.
4. **Lists and kinds (WP06, WP07).** Projects are sorted by identifier, sign-ins and keys by `begin`, the newest first, then by identifier. `kinds` may be empty; a kind sent twice counts once. Each has a test. The OpenAPI file says so.
5. **Old passwords on SQLite (WP02, T009).** The shared tests catch a gap between the check of the hash and the write only by chance when the gap is short. `SqliteAccessStoreTest` therefore proves with `Statements`, in a fixed order, that `addSignIn` and `prove` check and write in one transaction, and that `newPassword` changes the hash and removes the sign-ins in one. The shared suite stays well below its limit of 20 seconds for each test on SQLite; the time is in the Activity Log. If it does not, the adapter's test may choose fewer rounds.
6. **What counts in `Waits` (WP04, WP06).** A check that throws gives the place and the free check back, but the attempt stays counted, so nobody gets free guesses from a failing store. `addSignIn` and `prove` run inside the check that `Waits` runs: only a stored sign-in or proof is right and sets the count back.
7. **What the terminal could not read (WP04, WP08).** Without a UTF-8 character set (no `LANG`, as often in a container) Java turns each byte of a letter such as `ä` into U+FFFD. Both commands refuse a name or password with U+FFFD before they open the file, and say how to set the character set. WP08 puts it into the guide.
8. **Length before the Unicode form (WP04).** Bringing a text into one form can take seconds for a long one. A password of more than 1,000 `char` is refused before that.
9. **Main with issue 4 (WP05, WP08).** The rules store may now come from another adapter; `StoreConfiguration` opens it through `StoreAdapters`. The access file is opened only after it, so the access store is made from something that needs the `Kiblet` bean, and a new test shows that a start refused by the rules store leaves no access file. `BadFileName` is in the SQLite module. `BadSetting` goes into `RefusedStartAnalyzer` beside `AdapterRefused`. The access file stays beside `kiblet.database` with every adapter; WP08 says so in `docs/adapters.md`. Tests of the packaged jar use `PackagedServer`.
10. **The clock (WP05).** `StoreConfiguration` keeps its own system clock; the bean is for the server's own code.
11. **Answers of Spring itself to a named page (WP05).** `HEAD`, `PATCH` and `OPTIONS` get Spring's 403, and the refusal of the firewall has no headers for pages. Nobody gets in by either, and no address of Kiblet uses them, so there is no code for it; contracts/addresses.md says so.
12. **Health (WP05).** Spring Boot's own health checks are off (`management.health.defaults.enabled=false`): health says only whether the stores answer.
13. **The log at `DEBUG` (WP05, WP08).** Spring Security then logs addresses of requests. Kiblet never takes a secret in an address; the guide says not to put one there.
14. **Protection against foreign requests (CSRF) stays on (WP05).** Without it all tests stay green, because the rules for origins and the `Authorization` header do the work. It stays as a second lock, and because the code check on GitHub has a rule against switching it off.
15. **Left from the review of WP05 (WP06).** `application.properties` also holds back Tomcat's cookie messages: Kiblet takes no cookies, but a malformed one is logged with its value at the usual level. The test that lists the addresses (T028) goes red for an address without a rule, for one in the wrong package, and for an owner address that refuses a good sign-in.
16. **A proxy setting for everybody (WP06).** A network with the length 0 in `kiblet.proxies` would let every visitor choose its address, so Kiblet does not start with it. Large networks stay allowed: some operators need them.
17. **An answer nobody can read (WP06, WP07).** Whether the visitor accepts the type of the answer is checked before the address runs (`produces`), so no sign-in and no key is made whose secret nobody gets.
18. **The door is asked again after the content (WP06, for all later addresses).** One place in `access` does it for every address with content; no address has to think of it. A test holds a request open.
19. **Slow requests (WP06).** 210 requests that send their content slowly took all threads of Tomcat, also without a password. Kiblet uses virtual threads. A password check or a waiting database must not hold up the others on a computer with one or two processors; measured, not assumed.
20. **The visitor's address (WP06).** PD-8 has changed: no valve of Tomcat, `Visitors` reads the header itself; the two header settings of `server.tomcat.remoteip` and `server.forward-headers-strategy` stop the start.
21. **Memory (WP06).** With virtual threads, thousands of requests are read at once, and a small heap ran out: after that nothing answered until a restart. So the number of connections follows the size of the heap unless the operator sets it, and the content is limited to what the addresses need (issue 7 sets its own for rules). While somebody holds all connections, nobody is answered; afterwards everything works again, without a restart. The guide says so.
22. **What an address may take (WP06, WP07, issues 7 and 8).** The second look at the door also covers empty content. A test allows only known kinds of parameters and only addresses in controllers, because other ways to read the content go around that look. Whoever needs another way changes the test and names the reason.
23. **Stopping (WP06).** Held requests must not stretch the stop: 5 seconds instead of 30, because containers are killed after 10. With the sources of issue 5 the stop took 12: now Tomcat adds nothing for held requests, and a store that a reading still holds gets 1 second, then the process ends; that reading is not stored and is done again after the next start.
24. **HTTP/2 (WP07).** One connection of HTTP/2 carries 100 requests and so undoes ruling 21. Kiblet does not start with `server.http2.enabled=true`; a proxy can speak HTTP/2 to the outside.
25. **Size of the content (WP07).** The limit of 16,384 bytes is smaller than the longest project name that the core allows. The limit stays, because nobody needs such a name; `openapi/owner.yaml` and contracts/addresses.md name it, and longer content is `bad-request`.
26. **A test that depends on the order (WP07).** `HeldTest.contentCanTurnOutToBeEmpty` clears `TestAddresses.ENTERED` before it begins.
27. **Memory with sources (final review).** A reading of a source (issue 5) uses the memory that ruling 21 gave to connections. With 256 MB, a full folder and 512 connections, the server answered nobody any more. So with sources only half of the heap counts for connections, a reading without enough memory is tried again after an hour, and if a thread of Tomcat dies of it all the same, the process ends, so that systemd or Docker starts it again. A full folder needs 1 GB of heap, four at once 2 GB; the guides say so.
28. **A key and its sign-in in one change (final review).** Making a key waits for the rules store, which a reading can hold for seconds; `new-password` in between did not stop it. `addKey` now takes the sign-in and stores the key only if that sign-in still counts and its proof is fresh; if not, the answer is the refusal, also when only the proof ran out. Changes of projects wait in the same way but are in the other store: issue 7 asks the door again inside the change, above all for approvals.
29. **Changes of the landing review.** Ending a sign-in that does not work any more is `unknown-sign-in` and not a quiet success, because the owner uses it after a leak. The first health check no longer holds up the start. An unknown web page and an access file that others can read are said in the log. The guide begins with three cases; with agents on the same computer Kiblet itself needs a certificate, because a proxy hands the password to a program that took the port.

## Readiness

**Regression coverage**

| Existing test (`main` at 1b82bd4) | Regression it catches | What changes, what stays | Would the new form fail for it? |
|---|---|---|---|
| `KibletServerTest.theActuatorListPageIsOff` | the list of actuator addresses is shown | 401 `refused` for a stranger; a new case asks with the door opened in a test configuration and gets 404 | yes: with `discovery.enabled=true` the second case gets 200 |
| `KibletServerTest.anUnknownPathIsNotFound` | an unknown address answers something | 401 `refused` for a stranger; with a valid sign-in 401 too, because no rule opens it | yes: an address that answers is neither |
| `KibletServerTest.healthIsUp` | health does not answer | the assertion stays, and becomes exact: `{"status":"UP"}` | yes |
| `OwnerDeskTest.aProjectCanBeChanged` | a change is lost or incomplete | one case for name and kinds, one for public; each also asserts that the other part stays | yes: a call that writes too little or too much fails |
| `OwnerDeskTest.anUnknownProjectCannotBeChanged` | a change makes a project | asked of both calls | yes |
| `OwnerDeskTest.takingAKindOffTheListChangesNoRule`, `ProjectDeskTest`, `KibletTest`, `OneCallTest`, `DeskFixture` | as named there | only the call changes, assertions stay; `OneCallTest` counts both calls | yes |
| random histories (`Step`, `Model`) | store and model differ after a project change | one step becomes two | yes: shown by planting a call that resets `isPublic` |
| `StoreConfigurationTest` | the store is not closed; a refused start prints no message | assertions stay; new: a refused start makes no access file | yes |
| `CommandsTest`, wrong use | wrong use does something | five usage lines, exit 2 and nothing made stay | yes |
| `PackagedJarTest` | the server listens beyond loopback; backup or restore broken | assertions stay; new cases beside them | yes |

**Handoff**

| Edge | Start ref of the next | How to verify |
|---|---|---|
| WP01 to WP02 | approved lane of WP01, merged into the lane of WP02 | `git merge-base --is-ancestor <lane> HEAD`; `core/access/AccessStore.java` exists |
| WP02 to WP04 | approved lane of WP02 | same; `SqliteAccessStore.java` exists |
| WP04 to WP05 | approved lane of WP04 | same; `Waits.java` exists |
| WP03 and WP05 to WP06 | both approved lanes | same for both; `openapi/owner.yaml` and `Doors.java` exist |
| WP06 to WP07, WP07 to WP08 | approved lane before it | same; `SignInAddresses.java`; `KeyAddresses.java` |

No red interval is planned: every package ends with a green `./gradlew verify`.

**Probes**: done, see [research.md](research.md). Only visible on GitHub: the time of `verify` there (owner: the orchestrator; stop condition: 90 seconds more than on `main`).

## Follow-ups after the merge

The first comparison of the OpenAPI file with the one on `main`.
