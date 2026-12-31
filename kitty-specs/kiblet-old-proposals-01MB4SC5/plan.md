# Implementation Plan: Kiblet old proposals: what nobody needs any more costs nothing

**Branch**: `feat/kiblet-old-proposals` | **Date**: 2026-12-31 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-old-proposals-01MB4SC5/spec.md`

**Basis**: `main` at `5c1dee4`. Work happens on `feat/kiblet-old-proposals` and goes into `main` by one pull request.

## Summary

The store no longer gives a project everything at once. It gives the versions that ever had a yes, and beside them, only when a call needs them, the project's own proposals that wait, the newest of its closed ones, the one that a repeat fits, or one rule. The owner's side loads only the rules that a call is about. SQLite gets three tables that say which version is which without reading its text; the one of the approved versions also holds a copy of what they say. The rules of the core stay as they are; they work on fewer versions.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: SQLite, one new layout file `0004-proposals.sql`; the storage port grows ([contracts/storage.md](contracts/storage.md))
**Testing**: JUnit, shared store tests, random histories, counted steps of SQLite, a killed process, a database made by `main`
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001 to NFR-003
**Constraints**: 256 MB; `verify` grows by at most 30 seconds
**Scale/Scope**: one owner, more than ten full projects, thousands of rules, a few calls a second

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | the state and the answer of a version are read as today | pass |
| Core free of Spring, storage, I/O | PD-1, PD-2 | pass |
| Projects apart, nothing revealed | PD-3, PD-4 | pass |
| Test first, one shared suite for a port, 90 percent, CI budget | PD-10 | pass |
| Public repository | made-up rules only | pass |

## Decisions

- **PD-1 Parts of a rule, not a new type.** Each new question gives `VisibleRule`s with some of their versions. The core joins them by rule and gives them to `Sight` and `ProposalRules`, which stay as they are except for PD-3 and PD-4. Rejected: a light type without text beside it (two ways to say the same), and a store that judges a repeat itself (the guard stays in the core).
- **PD-2 Which call reads what.**

| Call | Reads |
|---|---|
| `rules`, `rulesFor`, `exceptions`, `exception` | `approved()` |
| `reportDrift`, `askException` | `approved()`, `version()` of the one named |
| `proposals` | `approved()`, `waiting()`, `settled()` |
| `proposeRule` | `approved()`, `waiting()`, `closedLike()`; `version()` of what a `replaces` link names; `rule()` of what a `contradicts` link names, if it is not in `approved()` |
| `proposeVersion` | the same without `closedLike()`, and `rule()` of its rule |
| the owner's look, preview, yes, no, withdrawal, permission, proposal, own text | `version()` and `rule()` of the rule that it is about; `now()` and `version()` of what its links name |
| the owner's bulk no | the same as for one, one after the other |
| list of rules, also ended ones; requests for an exception | `approved()` |
| list of waiting proposals | `waiting(Consumer)`, and keeps only the entries of the page |
| `checkStore` | the projects and `rule()` of an identifier that no rule has |

`rule()` also gives a project versions for it alone that are not its own and never had a yes. Only their number, state and identifier are used.

The comment of `ProjectDesk` then says that the time of a reply grows with the versions for this project or for all projects that had a yes, with the project's own proposals that the call needs, with every version of a named rule that is for this project alone, and with facts without text about every version of a rule that had such a yes, that the project proposed for, or that the call names and that has a version for this project or for all projects. It does not grow with other rules, and does not tell one from an identifier that does not exist.

- **PD-3 The cut of the list** is made in the core, by what the project sees. It asks `settled()` for 101 more than it has own versions in `approved()`, so there are always 101 closed ones if there are so many, whatever is approved. The order of `settled()` is that of storing, also for one with a hidden yes. A rule has one line, for the newest proposal of the project, or none if that one is cut; `newestOfAsker` tells.
- **PD-4 Room** counts own versions whose state the project sees as waiting. They are in `waiting()`, and in `approved()` if a yes is hidden.
- **PD-5 200 versions.** `proposeVersion` checks it after `NewVersionsFromOwner`, with a new reason `TooManyVersions`.
- **PD-6 The upgrade** is one transaction, as every layout file. `Layout` gets one step in Java for the digest. It reads one version at a time, so it fits in 256 MB.
- **PD-7 The three tables** (R-1 to R-3). `waiting_version` is the first table of the rules with rows that go. It holds nothing that is not in `effect`; triggers write it, and its guard compares with `effect`. `HistoryGuardTest` names it.
- **PD-8 The list of waiting proposals** (FR-007). `OwnerDesk.waitingProposals` takes a filter, an order and how many, goes over them one by one and keeps only the first ones. The address asks for one more than a page has. No address calls `OwnerDesk.rules()` any more; the list of ended rules gets a method of its own over `approved()`. No address changes, and the store does not make pages.
- **PD-9 Issue 30** adds a state of its own and leaves it out of `closedLike`. The state is in `effect`, so it is read without a text, and nothing here has to change for it.
- **PD-10 Tests.** Shared tests: every new question against the complete rules of the owner, in examples and at each step of the random histories, for both stores and the example. The model of the random histories keeps judging as `main` does, from all versions; so every answer is compared with that of `main` (SC-002). `ProjectQuestionTest` counts the steps of SQLite for every question while others get waiting, rejected and ended proposals. SQLite: guards, killed in the middle of the upgrade and of each act, a database from `main`. The twins get one more story: another project is full and has 101 rejected proposals for all projects; the shop itself has 101, and behind them one with a hidden yes that shows as ended; and a rule with 200 versions (SC-004). Two cases have a test of their own: that hidden yes, and a new version after a rejected one for all projects.
  - *Projects apart*: a rule has an approved version for all projects and beside it a waiting, a rejected and an ended one for all projects that another project proposed; `rule()` and `version()` give only the approved one, and `onlyForAsker` is false. In the test that counts steps the proposals of others are of rules of their own; and `rule()` and `version()` of a rule of another project, with one version or many, take as many steps as for a made-up identifier.
  - *The owner*: a core test on a store whose `OwnerView.rules()` and `history()` throw runs `Kiblet.checkStore()` and every method that `AllowedTest` lists, except `rules()` and `history()` of the desk.
  - *Limits*: the random histories are too short for them, so `TooManyVersions` joins `TOO_BIG` and the core has tests of its own. List: 100 closed lines give no note; of 101 the one stored first is left out, also if it was answered last; waiting and approved lines do not count, and with the note the first line names no total. Versions: the 200th is stored, the 201st refused; the owner's and closed ones count; a repeat and an unknown rule are answered as before; the owner can still add one. Room: rejected and ended versions do not count, also approved once; a new version fits exactly and one character more does not, with the waiting one of the same rule counted once, also with a link to that rule and with a hidden yes.
- **PD-11 Measurements** are one run by hand with the program that filled the databases for `main`; the program is not committed. The run of NFR-002 also asks for the list of ended rules.

## Existing tests that change

| Test | Change | Why its guarantee stays |
|---|---|---|
| `StoreContract`, `ProjectQuestionTest` | what `rules()` gave a project is asked in parts | each part is compared with what the contract gives of the same examples; steps are counted for each |
| `ExceptionRecordsCrashTest` | fills the old layout by copying rows, upgrades to layout 3 only | the same assertions and kills; layout 4 has its own |
| `KibletTest` | the check fails if `rule()` fails | the same promise |
| `BrokenStores` | the broken project views break the new methods | the shared tests are still shown to fail |
| other tests that implement or call the views; lists of reasons | new methods, `TooManyVersions` | the same assertions |
| `RandomHistories` | the questions compared with `Parts`, `TooManyVersions` in `TOO_BIG` | `Model` stays and still judges from all versions |
| tests that call `ProjectDesk.proposals()` or `ProposalTools.list` | follow the new type | the same assertions |
| tests that name `TooMuchNotApproved` | words; a no makes room | issue 18 |
| `HistoryGuardTest` | one named exception, and one act more | the guard of `waiting_version` has a test of its own |
| `LayoutTest`, `UpgradeTest` | layout 4 | the old database stays, one of layout 3, made by `main`, is added |
| `AllowedTest` | two methods of `OwnerDesk` that only read | the list stays complete |

## Risks

| Risk | Answer |
|---|---|
| The parts leave out a version that decides an answer | the model judges from all versions, at every step |
| A copy goes wrong: a version waits but is not in `waiting_version` | compared with the states at each step of the random histories; a test reads both after a kill |
| The upgrade of a large database is slow | measured early, in WP01 |
| The disk grows with closed proposals | the guide gives the size |

## Implementation Concern Map

- **IC-01 Storage**: port, digest, both stores and the example, layout 4, `docs/adapters.md`. Depends on nothing. `VisibleRule` changes and the views get methods, so IC-01 also adapts what builds or implements them, in the core and the server too. The core answers as on `main`; `ProjectView.rules()` stays until IC-02 removes it.
- **IC-02 Core and server**: which call reads what, room, cut, 200 versions, words, list of waiting proposals, health check, random histories, twins. Depends on IC-01.
- **IC-03 Numbers and guides**: measured before and after, `docs/agents.md`, `docs/operating.md`. Depends on IC-02.
