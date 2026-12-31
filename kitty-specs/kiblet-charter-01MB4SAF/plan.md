# Implementation Plan: Kiblet charter: publish approved rules for Spec Kitty

**Branch**: `feat/kiblet-charter` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-charter-01MB4SAF/spec.md`

**Basis**: `main` at `5c1dee4`. Work happens on `feat/kiblet-charter` and goes into `main` by one pull request.

## Summary

For each named project Kiblet makes one pack and one activation in the charter service. The pack locks its rules, so one upload changes all of them at once. A follower with one thread hears of the owner's changes, publishes, and tries again. The content comes from `ProjectDesk.rulesFor`, the answer that `get_rules` gives. The owner gets three addresses: what an agent gets, the state of the charters, and a new attempt. No table, no module and no dependency is new.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new; the HTTP client and the digest are those of Java, JSON is the Jackson of the server
**Storage**: unchanged
**Testing**: JUnit, random histories, a stand-in for the charter service, the packaged jar, a second command against the real service
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001, 5 seconds for 100 rules; the real service takes 0.3 s for them
**Constraints**: `verify` grows by at most 30 seconds; the stop stays within 10 seconds
**Scale/Scope**: ten named projects, 3,000 rules each

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | PD-1: only rules that the project's desk gives | pass |
| No agent key can approve | the new addresses are behind the owner's door; nothing comes back from the charter service | pass |
| Core free of Spring, storage, I/O | PD-2: one question in the core; all else is in the server | pass |
| Projects apart, nothing revealed | PD-1, PD-4, PD-5, PD-14 | pass |
| Test first, 90 percent, CI budget | PD-11, PD-12 | pass |
| Public repository | made-up rules only | pass |

Checked again after the contracts were written: no change.

## Decisions

- **PD-1 One source for the content.** A publication calls `rulesFor(no kinds, no files)` of the project's desk. That is one read of the store: kinds and rules from one moment, through `Sight`. `StoreConfiguration` gives the package `charter` a function from project to `ProjectDesk`, never `Kiblet`, an `OwnerDesk` or a store, and a test of the architecture says so. The text of a rule is made by the method that `get_rules` uses, moved to a class of its own, `RuleText`.
- **PD-2 What an agent gets** is one new question of `OwnerDesk`, `whatAgentsGet(project, kinds)`. It asks the store as that project, and uses `Sight` and `Applying` as they are. `Sight` gets one more answer: how many rules in force it does not give. See [contracts/owner.md](contracts/owner.md).
- **PD-3 One upload changes all.** The pack has a policy that locks rules, so all of them are in force in an activation that only names the pack. The activation is written once and then stays. This gives FR-008 without steps between ([research.md](research.md), R-1).
- **PD-4 The content** is in [contracts/pack.md](contracts/pack.md): files, names, conditions, title. It is a pure function of project identifier, kinds, rules and number.
- **PD-5 The version proves the content.** `<number>+k<digest>`, the first number is `1.<milliseconds>`; the digest covers the number and the content. Kiblet makes the digest again for the number that is stored. If it is the same and the service calls the pack `registered`, the charter is right and nothing is written. An edited copy, also one with a new number and the old digest, does not fit. The next number is always made from the stored one. So Kiblet has to remember nothing but an upload whose end was not seen ([contracts/publication.md](contracts/publication.md)); until that is settled, a pack that fits is written once more. Nothing hidden is in the version.
- **PD-6 Following changes** ([contracts/following.md](contracts/following.md)) is two small classes that know nothing about charters. `HeardStore` stands before the store and tells a listener after each stored change who changed: the owner, a project or a source. `Follower` has one thread, does the work of each key when it is due, and tries again. Issue 33 can use both. The charter hears only the owner.
- **PD-7 One publication** is `Publication`: read version, rules, pack, activation; decide; write what differs with `If-Match` or `If-None-Match`; read back. It ends with *right* or one reason of FR-013. [contracts/publication.md](contracts/publication.md) has the table of what is found and what is done, and of answers and reasons. Too little memory is caught as in `SourceRunner`, also as the cause of a `StoreFailed`: the publication ends as `too-large`, and the next one makes a new client.
- **PD-8 The client** is the only class that sees the token and an address. `HttpClient` of Java: HTTP/1.1, no redirects, no proxy over `http`, 5 seconds to connect, 1 MiB for an answer. Each call is `sendAsync`; Kiblet waits 30 seconds, or what is left of the 2 minutes of the publication, and then cancels it, because the time limit of Java's request ends with the headers. The client is ended with `shutdownNow()`, never with `close()`, which waits for calls. It throws only reasons, never an exception of Java, whose text can hold a token.
- **PD-9 State** is kept by `Charters`, in memory. It alone knows whether a change makes a state old. One lock guards the count of changes and the states. The listener of `HeardStore` raises the count and sets the states under it, lets it go, and then calls `Follower.changed()`. A publication notes the count before it reads anything; its end compares the count and sets the state in one step. Under the lock nothing is read from the store, sent or logged, and `Follower` is not called. The addresses and the log read from the state.
- **PD-10 Wiring.** The settings are read before the store is opened. A wrong one is a `BadSetting`, which the start already shows. Only with settings are the client, the follower and `HeardStore` made; without them `Charters` is there for the addresses and says that the add-on is off. At the stop `Charters.close()` comes first: the thread of the follower, a daemon, is interrupted, which cancels the running call, and nobody waits for it. After that no result of a publication is kept or logged. `closeStore` closes at once only if the readings and the follower have ended; otherwise as it does today for a reading, on a daemon thread and with `PATIENCE`.
- **PD-11 The stand-in** is a small server in the tests that behaves as the real one in what Kiblet uses: order and history of versions, `If-Match`, asynchronous registration, `modified`, a pack that is needed, held by another pack. It can cut, delay or lose the answer to call *n*, answer before it reads the body, store an upload after later calls, never finish one, and report success without storing. `CharterServiceContract` is abstract. One subclass runs it against the stand-in in `test`; the other, tagged `charter`, against a real service with `./gradlew charterTest`, which hands `-Pcharter` and `-PcharterToken` on. So a run of `charterTest` shows where the stand-in is wrong; IC-05 runs it with both versions. The test of SC-003 has the tag too and runs only against a real service: the stand-in does not answer agents.
- **PD-12 Times in tests.** `Follower.Times` and `CharterLimits` (for the client and the publication) are records given to the constructors; the real ones are constants that one test names. `StoreConfiguration` takes them from optional beans that only a test makes. No setting. All failures, and SC-004, SC-007 and SC-008 at the owner's addresses, run in the test process with short times. The packaged jar is started, with the real times, for: an approval and `get_rules` while every call is held, a change within 5 seconds, and then a stop while a call hangs; a kill and a new start. An existing start without settings also looks at `-Xlog:class+load` (no `java.net.http`) and at the threads. Of the 30 seconds that `verify` may grow, IC-01 has a share of 4, IC-02 of 6, IC-03 of 8 and IC-04 of 12. The shares are only logged, with the time before and after; more than 30 seconds in all is a hand-back.
- **PD-13 The recorded run** (SC-006) is with 0.2.0 and 0.3.0, the packaged jar, and a real agent that only has a reading token: over MCP on 0.3, over HTTP on 0.2. It is recorded in the pull request. A mission of Spec Kitty on a charter cannot be shown: its newest version does not start one yet (R-7). The guide says how the pack is used and claims no more. The guide also says: give agents of a project that became public a key only when its charter is up to date again; after a kill of Kiblet during an upload the charter can be older than the state says for up to 10 minutes; `may-not-read` can also mean that the service does not know the host name (`charter.container.allowed-hosts`); `unreachable` with a large project can hide that registration is off.
- **PD-14 The comparison** (SC-002). Random histories of a private and a public project, also with changes between the two and with another project. The test keeps its own list of what it did; every text, reason, source, path and part is a word used once. It reads the unpacked archive, not objects.
  1. Against `get_rules`, all parts of the answer: the same rules, and each `intent` is the text of that rule without its lines about exceptions, and the fixed line.
  2. Against its own list, without `RuleText` and `Sight`, for each rule and version that item 1 found: each field stands in its file, the source only in a private project; `title` and `applicability` are as [contracts/pack.md](contracts/pack.md) says; no word of the list stands in a file but those of this version; no identifier of a rule or version stands in it but its own and those that its links name. For each choice of declared kinds, the condition fits every rule that `get_rules` gives for it.
  3. Twins: two histories that differ only in what the project may not see, or in an exception, give the same files, byte for byte and with the same `pack_version`, when both are made with the same number. A hidden version that replaces a rule that the project gets is not such a difference.
  4. For each field of FR-005, the title, the condition and the declared kinds, one leak and one loss planted in the unpacked files make 1, 2 or 3 fail.

  The test counts that these came up: a hidden rule, a hidden version over a permitted one, a hidden link target, a whole and a partial replacement, a contradiction, a source. It stands in the package `charter`; `AskedRules`, a small public class in the tests of `agents`, gives it the whole answer of the tool. So nothing of `charter` becomes public for it. IC-03 tests that addresses, headers and activation hold only the name, the revision and the token.

## Risky assumptions, tried early

| Assumption | Tried | Falls back to |
|---|---|---|
| A locked pack is in force as a whole; one upload swaps it | done, R-1 | - |
| A higher number can always be made | done, R-2 | the reason `refused` |
| A lost follower thread does not hold up the stop | IC-04, with a service that hangs | a shorter wait for readings |
| 3,000 long rules fit beside the server in 256 MB | IC-05 measures | the guide names what is needed, for the container and for the heap (NFR-006) |

## Project Structure

```
kiblet-core/.../core/              OwnerDesk, Sight, AgentGets
kiblet-server/.../agents/          RuleText (out of RuleTools), RuleTools, ProposalTools
kiblet-server/.../follow/          HeardStore, Follower
kiblet-server/.../charter/         CharterSettings, PackContent, PackArchive, PackVersion, CharterClient,
                                   CharterLimits, Publication, Charters, CharterReason
kiblet-server/.../owner/           AgentRulesAddress, CharterAddresses
kiblet-server/.../problem/         Problem
kiblet-server/.../                 StoreConfiguration
kiblet-server/src/test/.../charter/ StandIn, CharterServiceContract, the comparison
kiblet-server/src/test/.../agents/ AskedRules
kiblet-server/build.gradle
openapi/owner.yaml, docs/charter.md, docs/, README.md
```

**Structure Decision**: two new packages in the server. What is public between packages stands in [tasks.md](tasks.md), *Shared-file protocol*; all else that is new is package-private. `Charters` makes the client and the follower.

## Shared files

| File | First | Then |
|---|---|---|
| `openapi/owner.yaml` | IC-01: what an agent gets | IC-04: charters, `unknown-charter` |
| `StandIn` | IC-03 | IC-04 uses it |
| `kiblet-server/build.gradle` | IC-03: `charterTest`, and `test` leaves its tag out | nobody |

## Existing tests that change

| Test | Now | Then | The guarantee stays because |
|---|---|---|---|
| `AllowedTest`, `OneCallTest` (IC-01) | the questions of `OwnerDesk` | one more | every question is still listed |
| `RuleToolsTest` (IC-02) | calls `RuleTools.shown` | `RuleText.shown` | the same texts are compared |
| `ProblemsTest` (IC-04) | each code of the server with its answer | one more line, `unknown-charter` | the list is by hand; nothing is taken away |
| `PackagedJarTest`, `NoReadableSecretTest` (IC-04) | a start without settings; all addresses are tried for secrets | also classes and threads; also the new addresses | nothing is taken away |
| `SourceWiringTest` (IC-04) | makes `StoreConfiguration` from settings | and without times | the same is checked |

New tests of the architecture, each in a class of its own: `follow` uses neither `charter` nor HTTP (IC-01); `charter` as in PD-1 (IC-02).

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| A writer for tar | the service takes a pack as `tar.gz`; Java has none | a dependency for 40 lines |
| A stand-in with its own rules for versions | lost answers and crashes must be tried in `verify` | canned answers would hide a wrong order of calls |

## Implementation Concern Map

| Concern | Holds | Only owner of | Depends on | Requirements |
|---|---|---|---|---|
| IC-01 What an agent gets; following changes | two parts, a commit each: the question in the core with its address and the file; `HeardStore` and `Follower` | the core, `AgentRulesAddress`, `follow` | none | FR-009, FR-015, C-002, C-004, C-005, SC-009 |
| IC-02 The content | `RuleText`, the three `Pack` classes, the comparison (PD-14) | those, `RuleTools`, `ProposalTools`, `AskedRules` | none | FR-004 to FR-006, FR-018, SC-002 |
| IC-03 A publication | two parts, a commit each: client, limits, reasons, stand-in, contract test and `charterTest`; publication | those, `kiblet-server/build.gradle` | IC-02 | FR-003, FR-008, FR-010 to FR-012, FR-016, SC-003, SC-005, SC-010 |
| IC-04 In the server | settings, state, wiring, start and stop, the addresses of the charters; a test for each kind of change of story 1 | `CharterSettings`, `Charters`, `CharterAddresses`, `StoreConfiguration`, `Problem` | IC-01, IC-03 | FR-001, FR-002, FR-007, FR-013, FR-014, NFR-001, NFR-002, NFR-005, SC-004, SC-007, SC-008 |
| IC-05 Guides and the real run | the guides, memory, the recorded run, `charterTest` with 0.2.0 and 0.3.0 at the end of the package (the orchestrator runs it once more on the tree that is pushed last); a table, made by hand, with each criterion of the issue | the guides | IC-04 | FR-017, NFR-006, SC-001, SC-003, SC-006 |

Order: IC-01 and IC-02 at once; IC-03 as soon as IC-02 is done, also beside IC-01; IC-04; IC-05. IC-01 to IC-04: opus writes them. IC-05: sonnet. Opus reviews all. Every package keeps NFR-003, NFR-004, C-001, C-003, C-007 and C-008.

## What can only be seen after the merge

Whether a later version of the charter service still works: Kiblet then writes nothing and says so. Whether Spec Kitty reads a charter from the service one day: the pack is ready for it.
