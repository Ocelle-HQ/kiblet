---
work_package_id: WP03
title: How decisions stand
dependencies:
- WP02
requirement_refs:
- FR-005
- FR-008
- FR-009
- FR-010
- FR-012
- FR-018
- NFR-001
- NFR-006
- C-001
- C-002
- C-006
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T010
- T011
- T012
- T013
- T015
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Names.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Replacements.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Standings.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Standing.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Cause.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/StandingsText.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/ReplacementsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/StandingsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/StandingsTextTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/ContractExamplesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/RealRecordsTest.java
execution_mode: code_change
model: opus
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Names.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Replacements.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Standings.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Standing.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Cause.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/StandingsText.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/ReplacementsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/StandingsTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/StandingsTextTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/ContractExamplesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/RealRecordsTest.java
- kiblet-core/src/test/resources/**
role: implementer
tags: []
tracker_refs: []
---

# WP03: How decisions stand

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

From all files of one revision Kiblet knows how each decision stands and why, whatever the order of the files. When it is not sure, a person is asked. What earlier readings and answers said goes on.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP03 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-3. Contract: [reading.md](../contracts/reading.md), sections 2 (the table; WP02 gives the text status), 3.2 to 3.8, 5 and 6. Values: [data-model.md](../data-model.md), first table, "Kinds of reason", "Reasons go on", "How does a point stand?" and "Two texts". Everything here is a pure function. WP04 calls them with what the store remembers. How a point stands comes from here; only a number without a file ("While no file gives the number", and a yes for it), the questions and the reports are WP04.

**The rule above all**: a wrong "counts" is worse than a question. If the contract and good sense differ, stop and report (H-1); do not widen a rule.

### T010: `Replacements`

Sections 3.2 to 3.6. First everything that every record says is collected, then it is decided. Links are resolved relative to the file, with `..` and `%20`; a target outside the folder names no record.

### T011: `Standings`

The table of section 2, then 3.7. Two files with one number: both get `NUMBER_TWICE`, neither has a standing. Chains: record 3 replaces 2, which replaced 1. Circles: 1 replaces 2 and 2 replaces 1; a record that names itself. Each has one result that does not depend on the order; the tests shuffle the files.

`Standings.of(FolderAt)` is what WP04 calls first, before the store. It gives for each number the page or its fault, the two statuses and the reasons, and beside them the messages: one (path, `FileFault`) for each file with a fault, also for each `UnreadableFile`, whose `Why` is the fault of the same name, and for both files of `NUMBER_TWICE`. A file left alone or only watched gives none.

Two more functions: "Reasons go on" (contract 3.8), from the reasons of the newest entry, those of this revision, and which records are there with both statuses accepted; and "How does a point stand?", from the two statuses, the reasons and an answer if there is one. Every line of both is a test.

### T012: Fixed examples

`ContractExamplesTest` holds every row of both tables of section 6 and every cell of the table of section 2, one test case each, in the words of the contract.

### T013: Real records

The three records 0045, 0064 and 0095 of DocKitty at `fc51234` go into the test resources, unchanged, with a notice: source, revision, copyright line and licence of that repository as it states them. Nothing else of it is copied. Their expected result is the last sentence of section 6.

`RealRecordsTest` reads a folder given by `-Precords`. Without the property it is skipped; with it and no record it fails. It prints how many records are clean, wait in part, wait as a whole, are not accepted yet, no longer count, and have a fault, with their numbers, and holds NFR-001: at most 20 wait, and no record whose "Status" begins with "Proposed" or "Superseded" has a point that counts. The dispatch message names a clone. Compare with the numbers in the spec, "What the real records showed". In planning these waited: in part 0045, 0055, 0063; whole 0002, 0004, 0005, 0009, 0013, 0015, 0017, 0030, 0033, 0044, 0047, 0049, 0064. A difference is explained in the Activity Log, record by record, and never by changing the expected numbers without a reason in the contract.

### T015: `StandingsText` and the messages

As in data-model.md, "Two texts", written and read back. An unknown word or first line is a clear failure, never a guess. One fixed example of each form is a test that nobody may change later; say so there.

## Definition of Done

- [ ] Every row and cell of the contract is a test and passes.
- [ ] The numbers on the real records are those of the spec, or each difference is explained.
- [ ] Red shown for five planted mistakes in the rules, among them: "except" is ignored; a proposed record replaces; the first row holds without a sure name.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Try to get a decision offered that a careful reader would call replaced: write your own sentences, at least thirty, also in the forms of section 5. Run the real records yourself. Shuffle the files.

## Activity Log


### WP03 done (implementer)

Files, all new, in lane-c. Owned: Replacements, Standings, Standing, Cause, StandingsText; the five tests; three records and
`NOTICE` in `src/test/resources/doc-kitty`. Outside: `core/source/Names.java` (package-private, 283 lines): the words of a
sentence and the records it names (3.3), split off so that Replacements holds only the rules. No existing file or assertion changed.

Gates: `./gradlew --offline verify` green, 1 m 30 s. Core 826 tests, 0 failed, 1 skipped (`RealRecordsTest`, no `-Precords`);
lines 98.7 %, branches 95.0 %. Store-sqlite 155, store-tests 56, server 17, checks 140. `ReplacementsTest` takes 3.6 s
(hostile texts). 256 KiB of hostile "Status" text: worst 151 ms with a stack of 256 KiB. A throwaway run of 300,000 random folders
of three records: no exception, order without effect, texts come back, a second reading adds no reason. The code has no regular expression.

Real records (`-Precords`, `docs/adr` at fc51234): **74 clean, 3 in part (45, 55, 63), 13 whole (2, 4, 5, 9, 13, 15, 17, 30, 33,
44, 47, 49, 64), 9 not accepted yet, 0 no longer count, 0 faults.** The same numbers and records as in the spec. H-1 (a past form
at the start asks also about the record itself) changes nothing there. An empty folder fails.

| Red first | Decisive line |
|---|---|
| Types as stubs | 313 tests completed, 313 failed (UnsupportedOperationException) |
| `superseded_by` in code taken as the word (record 69 waited) | 192 tests, 1 failed |
| "[Superseded](2.md).", "[Superseded by the new rule](2.md).", "Withdrawn as of <date>." in "Decision" | 195 tests, 3 failed |

Planted in a copy, 551 tests each, all red: "except" ignored (3 failed); a proposed record speaks (2); one that is not accepted replaces
(2); first row without a sure name (11); sentences behind an exact one ignored (4); a touched record replaces (4); past form at the
start not asked (4); missing number ignored (5); newer taken as older (11); `HAD_REPLACED` forgotten (1); no `STATUSES` (7); a yes
brings back a replaced decision (1); a `#` part is sure (2).

Interpretations:
- A number that two files have is not in `records` and is "no record of the source" (3.4 rule 4).
- Nouns are forms of the verbs: replacement, reversal, revocation, withdrawal, supersession.
- "and so on" in 3.4 rule 1: words without a name may stand between past form and "by". If the name is not directly behind "by", or
  behind "with", this record is asked about AND rule 2 holds.
- A relative link that leads outside the folder names a record only by its form (text, number, file name), and is not sure.
- The line of a definition is a sentence: behind "Supersedes [ADR-0001][1]." it makes a question.
- `ITSELF` stays beside `REPLACED`; "nothing is asked" follows from the order in "How does a point stand?".

About 105 own sentences tried (70 in "Status", 35 in "Decision"). What stays unnoticed:

| Sentence | Section 5 |
|---|---|
| "Obsoletes / Deprecates / Rejects / Overrides / Retires / Cancels / Undoes / Closes X", "Takes the place of X", "Instead of X", "Successor to X", "X is obsolete / void / no longer in force", "Obsolete.", "Reverted.", "No longer applies.", "See / merged into ADR-3" | "in other words" |
| "Does not supersede X. It replaces it." | over two sentences |
| "Decision": "ADR-3 supersedes this.", "See ADR-3, which superseded this." | after the name of another record |
| "Supersedes decisions 1, 2 of X; keeps 3." and other additions without a number: only the numbered ones wait | third row |
| **G1** "Status": "This record was superseded, see ADR-3.", "This was withdrawn in favour of ADR-3.", "Update: superseded, see ADR-3.", "Decision 2 is superseded, see ADR-3.": 3 waits, this record counts | **none** |
| **G2** "Decision": "This decision was withdrawn.", "Now revoked.", "Status: superseded", "2026-05-01: Withdrawn.", "Superseded in favour of / Revoked in ADR-3.", "Superseded partly.", "Superseded by the new cache rule.", "Superseded by [rule](web address)", "~~Two.~~ Superseded." | **none** |
| **G3** "Status": "This record supersedes the previous decision / record 1 / #1 / 0001-r.md / decision 2" (word, but no name by 3.3) | **none** (same kind as "It supersedes that record.") |
| **G4** "Status": "Superseded by ADR-3, X withdrawn." (the comma joins X to the newer one) | **none** |

G1 to G4 follow the contract word for word; not changed, for the planner to decide. G1 could be closed by "or if no other record is
named before the past form"; tried in a copy: no further real record waits.

### WP03 after the rulings (G1 to G4, long sentences)

Changed: Replacements, Cause, ReplacementsTest, StandingsTest. G1, G2, G3 and the cut at 1,000 characters are in; G4 is a limit (one test holds it).
Assertions only added; none of the ones above changed. `verify` green, 1 m 37 s: core 859 tests, 0 failed, 1 skipped, lines 98.7 %, branches 94.9 %.

Real records: 74 / 3 / 13 / 9 / 0 / 0, the same records **and the same reasons** as before. No record waits newly, so no rule was left out.

Red first: 271 tests, 22 failed (9 for G1 and G3, 12 for G2, 1 for the cut). Planted in a copy, 584 tests, all red: G1 only at the
start (7), G1 without looking at the name before (8), G2 without the introduction (7), G2 without "in [record]" (1), G3 without "this" (4),
cut without the hash (1), cut through a character of two parts (1), "except" ignored again (3). The random run: still no finding.

Interpretations: "by this" (rule 2) also holds for the past form of rule 4: "The old rule is replaced by this one." asks nothing. "And so on" of
G3: "this" with up to two words before the verb. Form of a cut: `<1000 characters> [...] (<length> characters, <hash>)`; the cut never
splits a character of two parts.

Still unnoticed, all in "Decision", and in no line of section 5: "Superseded in favour of ADR-3.", "Superseded partly.", "Withdrawn
since May.", "Update 2026-05-01: withdrawn.", "Status: superseded", "Is hereby repealed.", "Deprecated since version 2.", "~~Two.~~
Superseded.". They follow the words of 3.6; the last one because "~~" does not end a sentence.
- Last ruling (3.6: any "in", "partly", "since"): red 5 of 231 tests, then `:kiblet-core:check` green, 863 tests, 0 failed, 1 skipped; real records: same numbers and reasons. "Revoked in the evening." moved from "asks nothing" to "asks", as the new words say.

### After review 1

Changed (all owned): Replacements, Standings, Cause, StandingsText; ReplacementsTest, StandingsTest, StandingsTextTest.
B1 to B3, notes 1, 2, 4 and 6 are in; note 3 (a limit) has a test.

Gates: `verify` green, 1 m 36 s. Core 895 tests, 0 failed, 1 skipped; lines 98.7 %, branches 95.0 %. Others as before.
Real records: 74 / 3 / 13 / 9 / 0 / 0, same records and same reasons; no rule was left out.
Time and memory (test process with Gradle's 512 MB): the four cases of B3 (10,000 decisions with 7,000 sentences; 1,000 records that name
each other) pass, each within 8 s; `ReplacementsTest` now takes 9 s instead of 4 s. Random: 40,000 sequences of 5 readings, 33,817 of
the readings with `MANY`: never more than 20 reasons, a second reading adds nothing, nothing replaced counts again.

| Red first | Decisive line |
|---|---|
| B1 (4 texts) and B3 | 4 failed, then OutOfMemoryError in the test process |
| B2, notes 1, 2, 4, 6, limit, `MANY` | 213 tests, 22 failed |

Planted in a copy, 620 tests each, all red: only a record that is there (4), "by this" excuses always (1), "this record was" ignored (2),
limit 21 (4), no limit (6), `MANY` forgotten (4), 20 reasons of this reading plus `MANY` (1), sum not limited (3), `hashCode` (1), `write`
trusts (4). Two stayed green at first and got an assertion each, now red: one byte for each character (1), fingerprint without the
decisions (1).

Changed assertions: "Replaced by this record: X." now asks about record 2 too (protects the direction of "by this"; with "by this excuses
always" the row beside it is red). The cut now expects the fingerprint (with `hashCode` it is red).

Interpretations:
- A reason is one kind, record and sentence at one decision, so "decisions 1 to 21" in one sentence are 21 reasons, also if clear.
- `goOn`, more than 20 in the sum: one `MANY` stands for those that go on, beside those of this reading. If this reading alone has exactly
  20, one `MANY` stands for these, as if it had given one. Only so does a second reading give the same.
- Control characters in a sentence become U+FFFD, so that no file can make `write` fail. `write` refuses them in sentences and paths. In
  the name of a section it refuses only a line break, because a heading of a file can have another control character.
