# Implementation Plan: Kiblet origin: let the owner read what each rule was made from

**Branch**: `feat/kiblet-origin` | **Date**: 2027-01-01 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-origin-01MB7J49/spec.md`

**Basis**: `main` after pull request 39. That one adds no database layout, so this mission makes layout 6. Work happens on `feat/kiblet-origin` and goes into `main` by one pull request.

## Summary

An agent names a report; the core turns it into a lasting identifier of the record and stores that beside the proposal, not in it. The store keeps one short row for each record and one for each link. A small part of the storage port answers the overview with identifiers and numbers only. The core counts, in one pass and without texts; the texts of a page are read one by one after that.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: SQLite, one new layout file `0006-origin.sql`; the storage port grows ([contracts/map.md](contracts/map.md))
**Testing**: JUnit, shared store tests, random histories, twins, a killed process, a database made by `main`
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001 to NFR-004
**Constraints**: 256 MB; `verify` grows by at most 30 seconds
**Scale/Scope**: one owner, 2,500 current rules, 50,000 records

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | the link is beside the content; `get_rules` and the charter are not touched | pass |
| Core free of Spring, storage, I/O | PD-1 and PD-5 are plain Java | pass |
| Projects apart, nothing revealed | PD-2, PD-3 | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-10 | pass |
| Public repository | made-up rules and records only | pass |

## Decisions

- **PD-1 The identifier of a record follows from its place.** `ItemId` is made by the core from the `project` setting, address, branch, folder and number, each with its length before it, hashed by `Cause.fingerprint`. The form may never change. The name of the source is no part. So it needs no state, and is the same after a new name, a restore or in another store.
- **PD-2 The report is found in one targeted question.** `ProjectView.report(sources, id)`: the core gives the sources that this project may list (in the settings, for it or for all, and open if it is public). The store looks the identifier up only among the reports of these sources, with an index that has the source first and that the query names. It reads no text of any length: whether the last report of a record may be named is stored as a yes or no with each entry, by the one rule of the core (`Offer.holds`), when the entry is added, and by the upgrade for the newest entry of each older record. If it finds nothing, it gives another last report of these sources in its place, if there is one, always the same whatever was asked. The core looks at the source and at this yes or no, and only then compares the identifier. `record_done` asks the same question. `waiting_records` goes on applying the rule to the standings; a test holds both equal. So a report that is hidden or held back is as much work as a made-up one. (Changed twice after reviews of WP01. If the rule ever changes, the stored answers must be made anew.) A text that is no identifier becomes one that no entry has, and takes the same way.
- **PD-3 The order**: text and limits of the content, project, reach, repeat, all other refusals, the report, the limit of the key, storing. The refusal has the words of `record_done`, with "Nothing was stored." before them.
- **PD-4 The link is beside the content**, as the search words are: `Act.Proposed` and `Version` get `madeFrom`, a list of items, each with kind and identifier. It has no part in digest, comparison, room or limits. `VisibleVersion` has none, so no answer to an agent can have one. A list, because later kinds can need several.
- **PD-5 The core counts**, in a package `core.map`: `Tally` takes the projects that exist, the number of items in the places that configured sources read, for each project and for all, who holds each item that a current rule comes from, the versions of each rule together with their states, kinds and links, and then the clashes, and gives numbers and pairs. It is never given all items. Every store may use it, so all count the same. It holds small numbers only. Of the pairs it holds no more than the page asks for: keys above the largest one wanted can be dropped for good. After a part it begins at that key: in each set of groups it seeks the key, and does not go through the pairs before it. SQL alone took 12 seconds for the pairs of 50 kinds (R-1).
- **PD-6 The overview is a part of its own in the port**: `OwnerView.map(configured)` gives a `MapView` with ten questions. It gives identifiers and numbers, never a text, and nothing that shows how it was computed. Places in lists are given by the identifier of the last entry, not by a number of the store. That is all that another store has to answer later. The desk reads titles and beginnings with the other questions of `OwnerView`, one text at a time.
- **PD-7 Layout 6** has two tables that are only added to: `item`, one short row for each record, and `version_item`, one for each link. `item` gets its row with the first entry of a record. The upgrade fills it in Java in the order of the first entries, without reading a text, in one transaction with the layout.
- **PD-8 One pass for one answer.** An address reads in one transaction: the numbers, the position, then the texts of the page. Clashes are read from the current versions, not from all that ever contradicted; no index for it is needed (R-1).
- **PD-9 Nine addresses** under `/owner/map`, all `GET`, in [contracts/map.md](contracts/map.md). They are signed-in only as the other lists. `Version` gets one field, `madeFrom`.
- **PD-10 Tests.**
  - *Core*: the identifier (each part changes it, the name does not; parts that run into each other; one fixed identifier for one fixed place); `Tally` against a plain count on random input, with 0, 1 and many kinds, pairs cut at a page and begun after any key; the order of PD-3; each case of User Story 2, also as a repeat and at a full limit; `AllowedTest`.
  - *Shared*: random histories of their own (`MapHistories`), with acts and entries about records in one history; after some steps and at the end all questions against a plain count over that history (`PlainCount`), which shares no code with `Tally`; every list read in parts of 1, 2 and 100 equals the whole; the same items under two names and two sources; a change of `configured` alone; the sums of "How things are counted" on data of `MadeUp`. `BrokenStores` shows that the tests can fail: one that counts rejected links, one that forgets links of replaced versions, one that keeps the link of an outdated version after a no, one that counts a clash twice, one that counts a clash with an ended rule, one that leaves out a record under its new name, one that drops a pair at the cut, one that finds a report of another source, one that finds an older report.
  - *SQLite*: the rows that the query for a report reads are the same for a hidden and a made-up identifier (`ProjectQuestionTest`), also if other projects are done with that report, and a planted look by identifier alone fails; killed in a proposal with a link, in a reading and in the upgrade; a full disk in the upgrade; a database of `main` with layout 5, with a source that got another name and two sources over one place; a restored backup; the older Kiblet refuses; the guard names both tables.
  - *Server*: twins for each case of User Story 2, with and without the hidden record, but an older report on one server, as it cannot be a pair; each with a planted leak in `TwinsTest` that it finds, where also the later answers of all tools are equal; twins of which only one sends a report that counts: its answer and every later answer of all tools and what the charter is made from, for this project and for another, are equal while the proposal waits, after a yes, after a no and after a repeat; a text that is no identifier, and an empty one, as a made-up identifier, and on a repeat as without a report; an agent's key at each new address; the file against the server; each special text in titles and beginnings; the guide as one test from the first address to a record.
  - *The gap of issue 28*: in `SearchIndexTest`, a rule whose version 9 was rejected and whose version 10 waits. The test must fail when the number is compared as text.
- **PD-11 Measurements** use the generator of FR-014, by one run by hand with a program that is not committed, `main` against this branch, a fresh copy for each run. `weekly` gets one test with the full size that checks the limit of one second with room for a slow computer (five seconds). `verify` uses a small size only. Measured are: every address on each data set, with the first call after a start; of the connections also a part from the middle and one near the end; `get_rules`; `propose_rule` without and with a report, also with 2,000 reports of 15 KB, and with a hidden against a made-up one; the upgrade; the growth of the file; `verify` in CI.

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `HistoryGuardTest` | two tables more | all others are still checked |
| `LayoutTest`, `UpgradeTest`, `SearchIndexCrashTest` | layout 6 | the old databases stay, one of layout 5 is added |
| `AllowedTest` | the new methods of `OwnerDesk`, which only read | the list stays complete |
| `StoreContract`, `SourceRecordsContract`, `BrokenStores`, `BrokenStoresTest` | new stories and broken stores | nothing is taken out; `RandomHistories`, `Parts` and `Model` stay |
| tests that implement the views | new methods | the same assertions |
| `agents/tools.json` | the new argument | the limit stays; the reviewer reads the text |
| `OldProposalsTest` | the question for a report joins those that it watches | it still shows what each call reads |
| `AdapterJar` | its source text implements the new methods | the same assertions |
| `Twins`, `TwinsTest` | pairs for the argument | the old pairs stay |
| `OtherProjectTest` | 30 arguments in place of 29 | the same comparison for each |
| `ProposalAddressesTest` | `madeFrom` in the exact answer | all other fields stay |
| `VersionBody` and the answers in the owner's tests | one field more | the old fields stay |

## Risks

| Risk | Answer |
|---|---|
| The time of a proposal tells whether a hidden record exists | PD-2; the rows read are compared in a test, and the time is measured |
| An item without a row, because a path that stores entries was forgotten | one place adds entries; the random histories compare with a plain count; the foreign key of the link |
| The counting is right in both stores and wrong in the same way | the plain count of the shared tests shares no code with it |
| One connection: a long answer of the owner lets agents wait | at most some 0.4 seconds in the probe (R-1); the comment of `ProjectDesk` says already that a reply can wait for other work |
| A record of a megabyte on each line of a page | texts are read one by one, and only the title is kept |

## Implementation Concern Map

- **IC-01 The link**: `ItemId`, `madeFrom` in the act and the version, the question for a report, both stores and the example, layout 6 and its upgrade, `ProjectDesk`, `propose_rule`, the owner's `Version` with `madeFrom`, also in `openapi/owner.yaml`, twins, `docs/agents.md`, `docs/adapters.md` for these, and the gap of issue 28. Depends on nothing.
- **IC-02 The questions**: `core.map`, `MapView`, both stores and the example, shared tests and broken stores, the generator, `docs/adapters.md` with its list of files to copy. Depends on IC-01. No door uses it yet.
- **IC-03 The owner's addresses**: `OwnerDesk`, nine addresses, these in `openapi/owner.yaml`, `docs/approving-app.md`, `docs/sources.md`. Depends on IC-02.
- **IC-04 Numbers**: measured before and after, the weekly test, `docs/operating.md`. Depends on IC-03.
