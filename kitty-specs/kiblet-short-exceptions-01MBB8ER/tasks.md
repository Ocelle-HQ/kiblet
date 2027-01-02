# Tasks: Kiblet short exceptions

One work package: all parts use the same few classes.

## Subtask Index

| ID | Description | WP | Parallel |
|---|---|---|---|
| T001 | The core counts and chooses | WP01 |  |
| T002 | The check of a character | WP01 |  |
| T003 | `get_rules` and `report_drift` | WP01 |  |
| T004 | `get_exceptions` and the parts of an answer | WP01 |  |
| T005 | Projects apart, and the sessions of agents | WP01 |  |
| T006 | The guide | WP01 |  |
| T007 | The measurements | WP01 |  |

## Work Packages

### WP01: Short exceptions

**Goal**: `get_rules` stays short, and an agent whose case was allowed finds it. **Priority**: P1.
**Prompt**: [tasks/WP01-short-exceptions.md](tasks/WP01-short-exceptions.md). **Subtasks**: T001 to T007.
**Requirements**: FR-001, FR-002, FR-003, FR-004, FR-005, FR-006, FR-007, FR-008, NFR-001, NFR-002, NFR-003, NFR-004, C-001, C-002, C-003
**Dependencies**: none in this mission

T001 The core counts and chooses (WP01)
T002 The check of a character (WP01)
T003 `get_rules` and `report_drift` (WP01)
T004 `get_exceptions` and the parts of an answer (WP01)
T005 Projects apart, and the sessions of agents (WP01)
T006 The guide (WP01)
T007 The measurements (WP01)

## Shared-file protocol

There is one package, so no file is shared. A new file beside an owned one is named in the log. No dependency is added, so no lock file changes.

## Hand-back points

- **H-1**: a file beyond the list of the package; a sentence of the spec, the plan or the contract that cannot be kept or contradicts another; an existing test that would have to change and is not in the table below; any change of the storage port or the database; the stop condition of PD-5. Stop, report, do not choose.
- Commits, pushes, the pull request: only the orchestrator.

## Implement-phase orchestration rules

1. The package starts only when pull request 41 is in `main` and `main` is merged into `feat/kiblet-short-exceptions`. Then the analysis is run again.
2. Agents write no git and no GitHub state. The orchestrator commits after a scope check and a key check. Every commit is signed off. No other branch is pushed.
3. Code is pushed after a green `./gradlew verify`. Before the pull request: `main` is merged if it moved, `verify`, a squad over the whole diff. Then one commit for planning and one for the package, with the same tree.

## Model routing

| WP | Model | Profile | Reason |
|---|---|---|---|
| WP01 | sonnet | java-jenny | the words and the numbers are fixed in the contract |
| reviews | opus | reviewer-renata | plays agents whose case was allowed, and looks for a leak |

## Operator steps

None before the merge. After it nothing must be done: no change of the database, no new build of an adapter, and the keys and instructions of agents stay.

## Rulings

1. **NFR-002 was missed and is changed** (orchestrator, 2 January 2027, after the implementer's hand-back). The target was: the whole of `get_rules` takes at most twice as long with the longest Chinese texts as with short Latin ones. Measured: 87 to 91 ms against 38 to 40 ms with a short "wrong" (2.2 times), 104 to 114 ms with all texts at their longest (2.8 times). Before: 8,274 ms. The time that is left is the store reading 5,000 requests with their texts. To read fewer is out of scope in the spec, and C-001 forbids to change the port for it, so the old target contradicted both. The new one is about what this package can change. The pull request says that the old one was missed.
2. `TextRules.isDefaultIgnorable` as a loop, beyond PD-4: allowed. It is an owned file, and gives the same for every character.
3. **After the squad on the whole change** (orchestrator): an answer that shows exceptions for other work at the same place also begins with "Read this to the end."; a list for a work or a place says that each exception counts only for its version; the description of `report_drift` names undoing. So `ExceptionToolsTest.oneListAloneHasTheHeaderToo` changes on purpose: it protects the whole answer, and fails if the first line says only to send the work back.

## Readiness

**Regression coverage.** Tests that change on purpose, at `eaae581` (`main` with pull request 41, where each was looked up again):

| Test | Old mistake that it catches | What varies, what stays | New assertion, and what makes it fail |
|---|---|---|---|
| `RuleToolsTest.theExceptionsOfARuleStandBehindIt`, `oneExceptionIsToldAsOne` | exceptions behind another rule, or something else in the answer changes | the rule; the rest of the answer | the whole answer with the new sentences; fails if the number stands behind another rule |
| `RuleToolsTest.theNewestTenAreShownAndTheOthersCounted` | a wrong number, a wrong order | the number of exceptions | the number 12 behind the rule; the order moves to the core test of `exceptionsThatCount`, which fails for the oldest first |
| `RuleToolsTest.whatIsNoExceptionNowIsNotThere` | one that waits, was refused, withdrawn or has ended counts | the state | the same, with the number; fails if any state but approved is counted |
| `RuleToolsTest.theLongestRuleAndItsExceptionsAreInOnePart` | a rule and its exceptions in two parts | the length | the longest rule and its number in one part; the longest texts of exceptions move to `get_exceptions`, where an entry is never divided |
| `RuleToolsTest.theLongestAnswerHasItsLimit` | a part longer than a client takes | the head, the entries | stays, and one rule gets an exception, so the longer beginning counts too |
| `TextsOfAgentsTest.whatAnAgentWroteStandsOnlyInQuotedLines` | text of an agent outside quoted lines | the tool | `get_rules` has none of it; `get_exceptions` with each argument has it only in quoted lines |
| `TextsOfAgentsTest.theLongestAnswersToADriftReportAreShort` | the words of Kiblet grow | the lists | the same limit, now with *nearby* and *others*; the lines "There are" are counted anew |
| `ExceptionToolsTest`: `whatWasAskedHereAndAllowedElsewhereIsShownAndDoesNotCount`, `ofManyOnlyTheFirstAreShownAndTheOthersCounted`, `anExceptionForThisCaseIsShownWithWhatItCovers`, `ofManyExceptionsHereTheOthersAllowNothingUntilTheyAreRead`, `oneMoreIsToldAsOne` | a wrong list, number or sentence | what is allowed and where | whole answers with the sentences of the contract |
| `ExceptionToolsTest.aLongListComesInParts` | a list that is cut without a word, or has one twice | the number | the same, and the beginning says that these are the newest 100 |
| core: `ExceptionsOfAProjectTest`, `ExceptionHistoriesTest`, `ExceptionsTest` | a wrong state, version, project or order; a wrong number of others | the history | numbers for `rulesFor`; lists and order for `exceptionsThatCount`; `nearby` and `others` against the model |
| core `ValuesTest` (the values with lists and with null) | a value that can be changed from outside | the value | `InForce` in its new form; the line of `GivenExceptions` goes with the class |
| `OtherProjectTest.anIdentifierOfAnotherProjectIsLikeAMadeUpOne` | a tool argument that the test does not try | the number of text arguments | the number, three higher than after pull request 41; fails if an argument is added and not tried |
| `agents/tools.json` | a tool that can do more, without a look | the tools | three new optional arguments of a tool that only reads |

`PartsTest`, `ToolListTest`, `QuotedTest`, `WordsTest` and the four looks of `TwinsTest` keep every assertion.

**Handoff**

| Edge | Merge target | Start | Check |
|---|---|---|---|
| pull request 41 to WP01 | `main`, then `feat/kiblet-short-exceptions` | the lane of WP01, made from `feat/kiblet-short-exceptions` after that | `git merge-base --is-ancestor <merge commit of 41> HEAD` in the lane, and `tools.json` has the argument `report` |
| WP01 to the pull request | its lane, then `feat/kiblet-short-exceptions` | | the same tree before and after the fold |

No red interval is planned: the package ends with a green `./gradlew verify`.

**Probes**

| Question | Result | Where |
|---|---|---|
| How long is the answer with only the number? | 61,034 characters in 4 parts, in every shape | research.md |
| Do the predicates of the core say the same about each character? | yes, for all 1,114,112 | research.md |
| Do the new sentences fit in 1,200 characters? | yes, 1,193 at most, so there is hardly room for another word | contract |
| Do four of the longest lists fit in 256 MB? | not tried; the stop condition is in PD-5, the orchestrator decides, and plan.md and the spec would change | T007 |
