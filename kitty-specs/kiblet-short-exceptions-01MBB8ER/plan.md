# Implementation Plan: Kiblet short exceptions: get_rules stays short with many exceptions

**Branch**: `feat/kiblet-short-exceptions` | **Date**: 2027-01-02 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-short-exceptions-01MBB8ER/spec.md`

**Basis**: `main` at `a318aa8`, and before any code `main` with pull request 41. Work goes into `main` by one pull request.

## Summary

`get_rules` gives a number behind each rule and says once in each part what to do. `report_drift` counts what it does not show, and `get_exceptions` can show every exception that counts. The check of a character uses the predicates that the core has. The store stays as it is.

## Technical Context

**Language/Version**: Java 25, Spring Boot 4.2.1
**Primary Dependencies**: none new
**Storage**: unchanged
**Testing**: JUnit, random histories in the core, two servers with the same story (`Twins`)
**Target Platform**: Linux; macOS for developers
**Project Type**: the existing Gradle build, no new module
**Performance Goals**: NFR-001, NFR-002, NFR-004
**Constraints**: no change of the storage port; the limit of `ToolListTest` stays

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Only what a person approved counts | only approved requests are counted or shown | pass |
| Core free of Spring, storage, I/O | counting and choosing are in the core, words in the server | pass |
| Projects apart, nothing revealed | everything comes from the asker's own requests since it last became public; no shared memory (PD-4) | pass |
| Test first, 90 percent, CI budget | PD-6 | pass |
| Public repository | made-up data only | pass |

## Decisions

- **PD-1 The words** are in [contracts/tools.md](contracts/tools.md). What to do stands once in each part, not behind each rule: 100 rules with exceptions then cost about 16,000 characters, not 60,000. Behind the rule stays the call that matters most.
- **PD-2 Numbers, not lists, from the core.** `Applying` has a number for each version, so no text of a request reaches `RuleTools`. `GivenExceptions` goes away. It is no part of the storage port.
- **PD-3 `get_exceptions` can show all.** It reads what it reads today; only the limit of 100 falls when the agent names something. So no question to the store changes.
- **PD-4 The check of a character** is `TextRules.isRefused`, then `isDefaultIgnorable` (only the two joiners and two selectors are left), then `isInvisible`. Compared with `main` over all 1,114,112 code points: no difference (research.md). Kept results that outlive a call are refused, because their time would tell about other projects.
- **PD-5 Memory.** `Parts` makes each entry when it needs it and does not join them: the list of 5,000 longest exceptions is then held once, as rows. The value for the next part stays the same as today, so a value from before the change still works. Stop condition: if four calls at once with 256 MB still fail, the implementer stops and reports.
- **PD-6 Tests.** Each criterion of issue 25 is named in a comment.
  - **Core**: an example for each row of the contract; the newest first, with more than 100 that fit; the random histories compare the numbers, `nearby`, `others` and the three filters with their model.
  - **Words**: whole answers for each sentence, in the singular too. `TextsOfAgentsTest` finds no text of an agent in `get_rules`, and quoted ones in `get_exceptions` with each argument. Its longest answers have `nearby` and `others` and stay within 1,200 characters. `get_rules` is the same for short and for the longest texts.
  - **Characters**: one test compares `Words.visible` with the old way, by `TextRules.check`, for every code point (about 2.5 s).
  - **Projects apart**: `Twins` also calls `get_exceptions` with each argument. In one story the other project has exceptions from a rule for all projects, at the very work and place that the shop asks about, at that place for other work, and for that work at another place; the shop has its own beside them. A planted leak in each number and in each filter must be found.
  - **One test follows agents** that read `get_rules` without arguments, call only what the words name, and find their case: same spelling, other place, other work, both other, older than 100 requests, one that may only read, and one with an old break.
  - No test measures time. Sizes, times and memory are measured by hand with the finished code.

## Implementation Concern Map

### IC-01 - Short exceptions

- **Purpose**: all of it. The parts use the same few classes, so splitting would only make them wait for each other.
- **Relevant requirements**: all
- **Affected surfaces**: in `kiblet-core`: `Applying`, `GivenExceptions` (goes), `Exceptions`, `DriftAnswer`, `ProjectDesk`, `TextRules`. In `kiblet-server`: `RuleTools`, `ExceptionTools`, `Words`, `Parts`, `agents/tools.json`. `docs/agents.md`. Their tests.
- **Sequencing/depends-on**: pull request 41 in `main`
- **Risks**: words that are read as a pass; an old database with many exceptions makes `report_drift` longer, held by the 1,200 characters.

## Carried from the spec squad

Memory: PD-5. 1,200 characters: contract and `TextsOfAgentsTest`. Exact sentences: contract.
