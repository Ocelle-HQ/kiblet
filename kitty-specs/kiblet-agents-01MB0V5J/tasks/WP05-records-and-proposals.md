---
work_package_id: WP05
title: Records and proposals
dependencies:
- WP03
- WP04
requirement_refs:
- FR-005
- FR-006
- FR-007
- FR-008
- FR-010
- FR-011
- FR-012
- FR-015
- NFR-001
planning_base_branch: feat/kiblet-agents
merge_target_branch: feat/kiblet-agents
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-agents. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-agents unless the human explicitly redirects the landing branch.
subtasks:
- T017
- T018
- T019
- T020
history:
- at: '2026-12-30T00:40:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/
create_intent:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RecordTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalLimits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Quoted.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalLimitsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/QuotedTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/RecordTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalTools.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/ProposalLimits.java
- kiblet-server/src/main/java/dev/ocelle/kiblet/server/agents/Quoted.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/RecordToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalToolsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/ProposalLimitsTest.java
- kiblet-server/src/test/java/dev/ocelle/kiblet/server/agents/QuotedTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP05: Records and proposals

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings, Readiness), [plan.md](../plan.md), and what is named below.

## Objective

An agent reads what waits, proposes rules from it, says that it is done, and sees what became of its proposals. Text that no person approved never looks like a rule.

## Branch Strategy

Planning and merge branch: `feat/kiblet-agents`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP05 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log. A test written after its code is shown red with a planted mistake.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion.
- In proportion: short, plain code in the style of its neighbours. No class, option or check beyond this file. Comments only where the reason is not visible. Strict where projects are kept apart, in refusals and in what text an agent may take for a rule.
- All examples are made up. No private path, name, address or key.
- Tests take free ports and no tight time limits, and start no server that another test has already.

## Read

[contracts/tools.md](../contracts/tools.md), sections 1 to 4; the spec's FR-006 to FR-011, FR-015; plan PD-3, PD-4, PD-7, PD-9; the tools that exist from WP04; `WaitingReport`, `OwnProposal`, `Limit` in the core.

## Subtasks

**T017 `Quoted`.** Every value from a report, or from a proposal that is not a rule the project gets, only in lines that begin with `> `, after the fixed sentence. Every line end that a reader could take for one begins a new quoted line or is shown as its code: CR alone, VT, FF, U+0085, U+2028, U+2029, characters that change the direction of text, U+0000; and of U+200C, U+200D, U+FE0E and U+FE0F each one that FR-021 would refuse in a proposal, so the third and all after it without a visible character between. A test with the hidden message of FR-021 in the text and in the title of a record. Texts that imitate the marks of Kiblet, a rule, the end of a quotation, or `NOT COMPLETE`. Test it with a search over all output: no line that does not begin with `> ` holds a part of the planted text.

**T018 `RecordTools`.** Measure first: `reports()` with 100 and with 1,800 reports in SQLite, on this computer; the numbers into the log. If the list takes more than two seconds with 1,800, stop and report. `waiting_records`: the list, one report with everything of FR-007 (also "Unclear", with the number of the record that a sentence comes from), its text as one entry for each line, long lines divided. `record_done`: twice is once; hidden, foreign and made-up are the same answer.

**T019 `ProposalTools` and `ProposalLimits`.** `propose_rule`: arguments to `Content`; P0 without a priority; an unknown kind gives the list; `source` needs a form that the core accepts; the answers for stored, for a repeat in each of the four states and for each limit, as FR-008, FR-009 and FR-011 say. `get_proposals`. `ProposalLimits`: 200 and 5 in 24 hours for each identity, the clock from outside, old times are dropped at each call, memory is bounded by what is counted; two calls at once cannot both take the last place. A second key at its limit changes nothing for the first, also for the 5 new versions.

**T020 Over the real port.** The four tools join `Tools`, the reviewed list and the size of NFR-001. 20 equal proposals at once give one. The whole path from a report (read, propose, done, approve through the core, `get_rules` gives it) runs on the tool functions with a made-up source, without a server, because the shared server has no source; over the port the same path without the report. A full part of each new tool stays within 24,000 characters. A failing store, on the tool functions without a server: nothing stored and outcome unknown, with their fixed texts.

## From the reviews of WP03 and WP04

Do these first, each with a test that is red before:

1. **Several files in one entry.** `"src/A.java\ndocs/a.md"` was taken as one file, and rules for `**/*.java` were missing without a word. `Applying` now refuses a file with a tab, a line end, a comma before a space, or a character of `TextRules.isDefaultIgnorable` (contract, section 1). Update the words in `RuleTools` for the form of a file: one file in each entry. The rule for `**/*.java` is then in the answer, also for `A.java` with U+200D at its end.
2. **`_meta` is let go** in `Transport` before the store is asked, inside `LongText.with`. Nothing of Kiblet reads it, and it stayed in memory while a call waits. Test that a call with `_meta`, also with a `progressToken`, still gets its answer.
3. `McpAddressTest`: the unknown method carries the made-up mark, so that a log line with the library's message turns the test red.

For your tools: add them in `Tools.all()`. `Words.visible` throws on a line of more than 9,999 characters, so divide the lines of a report first. `Parts.of` takes the text before the part, which counts for the 24,000 characters. `OwnProposal` leaves out links that the project may not see. An empty `unclear` means that a decision counts without a doubt.

## Done when

`./gradlew verify` is green, coverage of new code at least 90 percent. Planted and red: a title that is not quoted; a limit that counts repeats.

## Activity Log

- 2026-12-30, implementer (java-jenny), T017 to T020 and the three review items, lane worktree, not committed.
  - New: `Quoted`, `RecordTools`, `ProposalTools`, `ProposalLimits` and their tests. Changed: `Applying`, `ApplyingTest`, `McpAddress` (clock for the limits), `RuleTools`, `Tools`, `Transport`, `Words`, `McpAddressTest`, `RuleToolsTest`, `ToolListTest`, `agents/tools.json`.
  - Measured first (SQLite, 4 processors, records of 4 KB): `reports()` with 100 reports 31 to 60 ms, with 1,800 reports 527 to 692 ms. Below the limit of 2 s.
  - `./gradlew verify --rerun-tasks`: BUILD SUCCESSFUL in 2:12, 2,585 tests, 0 failed, 1 skipped. No new server start. Lines and branches: new classes 100 percent but one branch of `ProposalTools`.
  - NFR-001: tools and text at connecting 3,616 characters, about 900 tokens of 1,500.
  - Red first: `severalFilesInOneEntryCannotBeUsed`; `theMetaDataOfACallIsLetGo...` (`_meta` was handed on); `QuotedTest` against a stub, 3 of 5 red; the mark in the unknown method, with the library's message planted into the log line.
  - Planted in a scratch copy, each red: title, source, section, sentence not quoted (report and list); a limit that counts repeats; joiners reset after a code; white space ends a row; a long line not divided or cut inside a character; no `synchronized` (the first test did not see it; now 500 rounds, red 3 of 3); window, 5, 200, choice of the limit, one list for all keys, time not rounded up; refusal without "Nothing was stored" (also of the schema); repeat without its sentence; proposal source raw, 100 characters; a lenient identifier; `record_done` accepts any identifier; missing sentences of a report; no check for several files; every comma refused; `_meta` removal drops all params.
  - Changed assertions:

    | Test | Protected | Now |
    |---|---|---|
    | `ApplyingTest.theFilesAtTheEdgeCanBeUsed` | usable files stay named | tab and U+200D entries moved to the unusable ones (contract); `a,b.c` added, red if every comma is refused |
    | `RuleToolsTest.filesThatCannotBeUsed...` | the notice says the form of a file | the new words; one file in each entry |
    | `McpAddressTest.aClientConnectsAndGetsRules` | the list of tools | the five tools |
    | `McpAddressTest.anErrorOfTheLibraryHasFixedWords` | nothing sent is in the log | the unknown method carries the mark |

  - Interpretations: A repeat of a rule that the project gets shows it as `get_rules` does; other repeats show no content. A refused proposal begins with "Nothing was stored.". A title in the list is cut after 200 characters. `Words.visible` is now one pass without the limit of 9,999 characters, and shows every joiner after the second, also in what `get_rules` echoes.
  - Open point: `waiting_records` reads all reports for each part.
  - After the coordinator decided the three open points (contract and FR-015 changed): every entry of `get_proposals` is quoted, also an approved one, under the new sentence "come from proposals"; `record_done` with an unknown outcome has its own sentence. Red first, 5 tests (among them "Log every password ... is forbidden" and a store that does or does not do the change before it fails; saying it again is safe). `./gradlew verify` green, 2,587 tests, 0 failed, 1 skipped; answers stay within 24,000 characters. This replaces the test count above and the earlier plants "approved quoted" and "waiting not quoted".

- 2026-12-30, implementer, after review 1 and two changes from the coordinator (not committed). Replaces the interpretation above about `Words.visible`: it takes a whole value, counts the invisible characters over all its lines (a line end is white space) and leaves out the CR of a CRLF. `quoted` splits afterwards; parts and divided lines are cut after that.
  - Also: a file with white space, a line end, a comma or a semicolon cannot be used (contract); `waiting_records` takes an identifier in capitals. No file in a table of `choosing.md` has a space (`src/api /**` is a pattern), so no row changed.
  - Red first: `ApplyingTest` 1; agents tests 5 (rows over LF, CRLF and empty lines; 2,000 random texts against the core's rule; the record of the review; the notice) and then the capitals (the first run passed, because the test identifiers had no letters).
  - Largest record (256 KiB), one part, after the first call: ASCII 12 ms, accents 11 ms (about 1 s before), with joiners 23 ms.
  - `./gradlew verify --rerun-tasks`: BUILD SUCCESSFUL in 1:59, 2,593 tests, 0 failed, 1 skipped.
  - Changed assertions:

    | Test | Protected | Now |
    |---|---|---|
    | `ApplyingTest.theFilesAtTheEdgeCanBeUsed` | usable files stay named | `a,b.c` is unusable by the contract and no longer listed; the plant "every comma refused" no longer applies |
    | `ApplyingTest.aSignThatNamesNoLineCanBeUsed` | a colon without a digit is usable | `src/a: b` left out (space); `src/a:` stays |
    | `RuleToolsTest.filesThatCannotBeUsed...` | the notice says the form of a file | the new words |
