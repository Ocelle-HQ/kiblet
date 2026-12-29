---
affected_files: []
cycle_number: 1
mission_slug: kiblet-source-01MAZQEN
reproduction_command:
reviewed_at: '2026-12-29T12:14:08Z'
reviewer_agent: user
wp_id: WP04
---

# WP04 review: reports, questions, answers (commit 7bb3f96)

**Verdict: REJECT**, for one finding (B-1). It comes from a ruling in data-model.md that the code follows exactly, so the planner must rule first; the change after that is small. Everything else held.

## Blocking

**B-1 A yes to a missing file offers a decision while an earlier question about it is still open, and that question's reasons are not shown.** Core and SQLite, same result:

| Step | Agents | Owner |
|---|---|---|
| ADR-1 "Accepted", read | 1 NEW: COUNTS | |
| ADR-1 `active`, "Superseded by ADR-0002." | nothing | Q1: statuses disagree; "Superseded by ADR-0002." |
| file of ADR-1 removed | nothing | Q2, only reason: "Its file is gone or broken, or two files have its number." Q1 is not listed |
| yes to Q2 | **1 NEW: COUNTS, with the old text "Accepted."** | nothing is open |

The same with "Accepted. Supersedes ADR-0001 in part." in ADR-2: 1, 2 and 3 of ADR-1 are offered again after the yes. In my model run it came up 1,638 times in 60,000 sequences.

- Q1 was never decided: it opens again with the same identifier when the file is back. Until then agents have the decision.
- Against: FR-011 (every reason, with its sentence); FR-015 and scenario 2.7 (held while a question is open); PD-9 "nothing is offered that the newest text gives as replaced". It also contradicts data-model.md itself: "nothing is offered that nobody was asked about". The person can see the last text in Q2, but no reason points to it.
- Places: `Records.answered` (`counted.contains(...)`) and `Records.question` (drops all reasons but `NO_FILE`). `aYesToAMissingFileDoesNotOfferWordsThatWereInQuestion` asserts the present behaviour. `RandomReadingsTest.checkListed` has the same rule, so it cannot notice.
- Wanted: a ruling, then code, tests and data-model.md alike. Either (a) a yes without a file lets a point count only if it has no other reason, or its earlier question was answered yes; or (b) Q2 shows the kept, unanswered reasons too, so that the yes covers them. (a) keeps the promise without relying on the reader.

## Not blocking

- **N-1 Replaced while the file is gone** (planner; WP07 documents it). ADR-1 gone, yes, then ADR-2 says exactly "Supersedes ADR-0001.": ADR-1 stays offered. A person is asked, but about ADR-2, with "The record says something about itself that is not clear." It ends when the file is back. This follows contract 3.4 and "a reading adds nothing", but a careful reader calls ADR-1 replaced (H-1). Rule on it together with B-1.
- **N-2** data-model.md says that a decision left out by such a yes "is reported when the file is back". The code does so only if the words differ; with the same words it reports at once (`aYesToAMissingFileGivesBackOnlyWhatAgentsHad`). Nothing is lost or doubled. Correct the sentence.
- **N-3** Two of my mistakes stayed green and are worth one test each: `Standings.of` moved inside `change` (T016 says before the store is called), and decisions left out of `asked` when the whole record is in question (the list goes, the words stay, the answer survives). A third is equivalent: the comparison of `question` in `next` is never decisive.
- **N-4** A reason that stood at a decision and at the whole record, and then only at the whole, makes a new question although it reads the same. Rare and on the safe side.
- **N-5** `RandomReadingsTest` compares neither `outcome.questions()`, question identifiers, reasons, nor `differs`. Marks, failures, cut-offs and a second source are only in examples. My model had all of these and found nothing.

## The rulings

- "Which report" (a given decision that left the text): held. No report lost or doubled in any sequence, also when the list came, went or shrank while others ended or waited.
- "What does a yes do?": words that were in question are not offered, nothing is lost for good, nothing is doubled. Wrongly offered: B-1.
- The other recorded interpretations are sound.

## The author's model

It calls neither `Standings` nor `Records`; what a file means comes from the generator. It shares no function with the code, but it shares the ruling behind B-1.

## What I ran

- **Own model**, written from the tables before I read the author's: 4 records, 2 sources (all projects, one project), private and public projects, changed settings, failures, cut-offs before the commit, answers, marks with old, hidden and foreign identifiers, every reading twice in another order. Compared: reports, `differs`, texts, links' place, questions with reasons and identifiers, source state, rules. The differences on the way were mistakes of my model, and N-4.
  - `MemoryStore`: 60,000 sequences of 25 steps, 0 differences.
  - SQLite (copy of tag `base3`), closed and opened again every 7 steps: 400 sequences, 0 differences.
- Two answers and two readings at once, 200 rounds in memory, 30 on SQLite: always one answer stored, the other `QuestionAnswered`, one report.
- **24 planted mistakes** of my own: 21 red, 3 green (N-3).
- `verify` on a copy: green, 2 m 26 s. Core 1022 tests, 0 failed, 1 skipped; lines 99.7 %, branches 95.6 %. SQLite 155, store tests 56, server 17, checks 140. `RandomReadingsTest` 2.8 s, 8 more runs green.
- Scope: owned files and the two allowed edits. No existing assertion changed. No forbidden annotation.

## Real records (DocKitty, `docs/adr`), for the pull request

First reading at `fc51234`: **77 reports (all NEW), 16 questions (13 whole, 3 in part), 0 messages**. Second reading: nothing stored. This agrees with the spec (74 + 3; 13 + 3).

All 223 states of the folder in order: 203 reports, 35 new questions, 28 messages; no second reading stored anything. Every 18th state, ending at the newest:

| State | Files | Reports | Questions | | State | Files | Reports | Questions |
|---|---|---|---|---|---|---|---|---|
| 471bd4f | 22 | 18 | 2 | | 5b23a5e | 80 | 11 | 2 |
| 505f5b4 | 39 | 18 | 3 | | 352a5f8 | 83 | 5 | 0 |
| f43cd3f | 51 | 11 | 6 | | 5001dff | 87 | 6 | 0 |
| 7c73132 | 59 | 9 | 3 | | 33c51cc | 92 | 4 | 0 |
| b22df06 | 62 | 8 | 1 | | f321154 | 96 | 12 | 1 |
| 7067a92 | 68 | 9 | 7 | | be8c2e3 | 101 | 6 | 2 |
| 9865368 | 73 | 9 | 0 | | **sum** | | **126** | **27** |

Both ways end with 77 waiting reports and 16 open questions, and offer exactly the decisions that a first reading of the newest state offers.
