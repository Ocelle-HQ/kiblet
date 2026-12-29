---
work_package_id: WP02
title: Reading one record
dependencies:
- WP01
requirement_refs:
- FR-003
- FR-004
- FR-006
- FR-007
- FR-018
- NFR-006
- C-001
- C-002
planning_base_branch: feat/kiblet-source
merge_target_branch: feat/kiblet-source
branch_strategy: Planning artifacts for this mission were generated on feat/kiblet-source. During /spec-kitty.implement this WP may branch from a dependency-specific base, but completed changes must merge back into feat/kiblet-source unless the human explicitly redirects the landing branch.
subtasks:
- T007
- T008
- T009
- T035
history:
- at: '2026-12-29T09:00:00Z'
  actor: system
  action: Prompt generated via /spec-kitty.tasks
agent_profile: java-jenny
authoritative_surface: kiblet-core/
create_intent:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Markdown.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Inline.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/RecordReader.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Sentences.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Compare.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Page.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Point.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Report.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FileFault.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/LinkForm.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/RecordReaderTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/SentencesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/CompareTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/LinkFormTest.java
execution_mode: code_change
model: sonnet
owned_files:
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Markdown.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Inline.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/RecordReader.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Sentences.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Compare.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Page.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Point.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/Report.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/FileFault.java
- kiblet-core/src/main/java/dev/ocelle/kiblet/core/source/LinkForm.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/RecordReaderTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/SentencesTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/CompareTest.java
- kiblet-core/src/test/java/dev/ocelle/kiblet/core/source/LinkFormTest.java
role: implementer
tags: []
tracker_refs: []
---

# WP02: Reading one record

## ⚡ Do This First: Load Agent Profile

Run `spec-kitty agent profile show java-jenny` and apply it. Then read, in this order: this file, [tasks.md](../tasks.md) (Shared-file protocol, Hand-back points, Rulings), [plan.md](../plan.md), and what is named below.

## Objective

From the text of one file Kiblet knows its fields, sections and decisions, or says why not. It knows whether two texts differ, and where. It gives the sentences of a section.

## Branch Strategy

Planning and merge branch: `feat/kiblet-source`. Work only in the lane worktree that the claim prints. Command: `spec-kitty agent action implement WP02 --agent claude`.

## Rules for every subtask

- Test first: see each new test red for the right reason, then green. Put the command and the decisive line in the Activity Log.
- First line of every Java file: `// SPDX-License-Identifier: EUPL-1.2`. No `SuppressWarnings`, no `NOSONAR`, no coverage exclusion, no annotation whose name contains `Generated`.
- In proportion: short, plain code that does what this file asks. No class, option or check beyond it. Comments only where the reason is not visible.
- Strict where the promise depends on it: a decision that is wrongly offered, a report lost or doubled, projects apart, the key, hostile input.
- Only made-up names in test data.
- Gradle: `./gradlew --offline` with Java 25. The dispatch message gives the setup of the machine, the folder for scratch files, and what to do when a dependency is missing. While you work, run only the tests you need; run `verify` at the end.
- No git writes and no GitHub writes. Scratch files only in that folder, named after the package.

## Subtasks

Decisions: PD-3. Contract: [reading.md](../contracts/reading.md), sections 1, 3.1, 4 and the first paragraph of section 2 (the text status). Values: [data-model.md](../data-model.md), first table. Pure code, no library: see "The rules of reading" in [research.md](../research.md). What is not allowed in the core: `CoreArchitectureTest`.

The text comes from outside. Every method ends in time that grows with the length of the text, not faster; a regular expression that can explode is a mistake. 256 KiB of any text take well under a second.

### T007: `RecordReader`

Input: one text. Output: "left alone" (another `kind`), "watched" (a `draft` without a number), a `FileFault`, or what WP03 needs: number, title, `doc_status`, the sections in order, the text status and the "Status" section, the decisions with their numbers and texts. Follow section 1 of the contract sentence by sentence. A list point holds everything up to the next point of the list, also indented paragraphs and lists inside it. The list ends before a heading; before a bullet, quote, table or code block that is not indented; and before other text that is not indented and follows an empty line. A number after that starts a second list. What stands outside the points is given apart, so that a sentence there is about the whole record. Windows and old Mac line ends count as line breaks. A mark at the start of the file (U+FEFF) is passed over.

Tests: every sentence of section 1 with an example that fits and one that does not; every fault; fences with three or more marks, tildes and indentation; a fence that is never closed; a comment over several lines; "0. " and "3. " as first number; the same field twice; quoted titles with an escaped quote; a title with a number of 30 digits (a fault, no crash); "Superseded by ADR-0002." after an empty line behind the last point; each of the four openings that go before the first word of "Status".

### T008: `Compare`

The normal form of section 4, and what differs between two pages: title, page status, sections by name, decisions by number. A section that is new or gone differs. A stored text that today's rules cannot read differs from every other (data-model.md, `Page`). Tests: every item of section 4 alone, in both directions: it is no change, and the nearest thing that is one. "Every item" includes emphasis inside a word, tables, nested lists and code blocks.

### T009: `Sentences`

Section 3.1: sentences of a part of the text, in the normal form, each as plain text in which a link is only its own text, and for each link its target and where it stands in that text; and the point they stand in. This plain text is what a reason stores, so a renamed file does not make a new question. A full stop inside a link, a file name, a date, a version number or "e.g." must not lose a sentence of a replacement: decide simply, note the rule in the Javadoc, and prove the examples of section 6.

### T035: `LinkForm`

It fills `{revision}` and `{file}`. Each part of the path is encoded as UTF-8 bytes with `%XX`, computed from the code points, because the core may use neither `java.net` nor character sets. Tests: a space, `#`, `%`, letters outside ASCII and outside the first plane.

## Definition of Done

- [ ] A test for each sentence of sections 1, 3.1, 4 and the first paragraph of 2.
- [ ] A test with a time limit on hostile texts of 256 KiB: only `*`, only `[`, only backticks, only `<!--`, deep lists, one long line, one long quoted title, one long word, one long list point.
- [ ] The readable result type is short enough that WP03 needs no second look at the text.
- [ ] `./gradlew verify` passes; at least 90 percent of lines and branches in every module.

## Reviewer guidance

Write ten nasty records yourself and compare the result with the contract, word for word. Try to make a record disappear without a fault. Measure the hostile texts.

## Activity Log

### WP02 done (implementer)

Files (all owned, new, in lane-b; nothing outside): in `core/source` RecordReader, Sentences, Compare, Page,
Point, Report, FileFault, LinkForm; tests RecordReaderTest, SentencesTest, CompareTest, LinkFormTest.

Gates: `./gradlew --offline verify` green (1 m 48 s; again after a Javadoc rewrap). Core 475 tests, 0 failed,
lines 1407/1437 (97.9 %), branches 1047/1139 (91.9 %). Store-sqlite 155, store-tests 56, server 17, checks 140.
Hostile 256 KiB: worst 413 ms (`[](` repeated), measured with a throwaway run; 400,000 random records, no
exception. No regular expression in the new code.

Red first (`:kiblet-core:test --tests` for the four new classes):

| Step | Decisive line |
|---|---|
| Types as stubs | 182 tests, 180 failed |
| Comment before a number point, other findings of the first run | 182 tests, 15 failed (StringIndexOutOfBounds after a comment over lines; "2." after "1." taken as wrapped text) |
| Nasty records | 195 tests, 10 failed: crash on a form-feed line; `kind: ADR<tab># x` silently left alone; "1. # Appendix" made a section; `[](a.md)` at a sentence end lost |
| "ADR no. 1" | 196 tests, 1 failed: split into three sentences |

No assertion of an earlier package changed.

Interpretations (for the reviewer):
- Comments as in Markdown: one that starts a line ends at the next `-->`; any other inside its paragraph. A
  comment never closed is text, so it hides nothing.
- Text outside all level-2 sections is a section with the empty name, last, so that a change there is noticed.
- Inline code (with backticks) and `~~` are kept; they are not marks of emphasis.
- `<http...>` and bare http(s) addresses are links, as a reader sees them.
- A heading behind a list marker or inside a point is no section. Setext headings are read.
- `kind` is compared exactly: `adr` is another kind and is left alone.
- A comment after a field may follow a space or a tab.
- The title of a record is the whole field, with "ADR-0012: ".

### After review 1

Done: B1 to B4, `&nbsp;` as a space, `kind` in other letters is BROKEN_FIELDS, the listed tests, the split into
`Markdown` and `Inline`, the cuts of "Proportion". All in owned files in lane-b.

Lines (main): RecordReader 328, Markdown 435, Inline 297, Sentences 209 = 1269 (before: 753 + 553 = 1306).
The net gain is small: the split adds headers and accessors, and B4 and the comment rule add code.

Gates: `verify` green. Core 505 tests, 0 failed, lines 98.1 %, branches 95.1 %. 400,000 random records with a
256 KiB stack: no exception; slowest hostile 256 KiB text 168 ms.

Red first: 225 tests, 24 failed (B1 to B4, `kind`, fence behind a comment, "no.", definitions); title 1 failed.
Planted in a copy, each 1 failed: unclosed comment drops its line; backtick in a fence line ignored; link keeps
an inner link; outer "[" stays open after a link; two-byte limit `<=`. The address-as-link-text case survived
at first and got its own assertion.

Changed assertions (all from this package):
- "Status\n------" now expects SECTIONS (B3).
- "cf. ADR-2 vs. ADR-3" and "no. 1 and nr. 2" no longer one sentence (abbreviation list dropped, as wanted);
  new test that "no." and "cf." split.

Kept or differing from the table:
- Emphasis without pairing drops a lone `*` outside code. A title is therefore no longer normalised in `Adr`
  (only when compared), so "--x-*" shows as written. Sentences and section texts lose such a `*`.
- Indented code uses two columns (present top point, deepest inside it), else text in nested lists is hidden.
- Angle brackets around a web address are still dropped; balanced "( )" in targets and `<a b.md>` stay.

Real records (101 files and every earlier state, before and after): numbers, statuses, decision numbers, titles
equal. Differences: angle brackets of one web address gone from a section text; "(incl. Spec Kitty dark)" in
0022 is now two sentences.
- Review 2, B5: the end mark of a code block is measured from where the block starts (`codeIndent + 4`); both
  texts red, then green; `:kiblet-core:check` green, 506 tests. The table case is left: the table ends the list,
  so five spaces after it are code.
