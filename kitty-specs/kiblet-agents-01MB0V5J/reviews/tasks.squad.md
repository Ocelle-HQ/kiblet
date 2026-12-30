# Squad on the tasks

**Verdict: PASS** (30 December 2026). Nothing above severity 3 was left; the open findings of the last round are applied.

| Seat | Question | Model | Result |
|---|---|---|---|
| T1 | Can a project learn what is not cleared for it? | sonnet | 4 findings, none above 3: no leak in the behaviour, gaps in the proof |
| T2 | Can it be built on the code that landed? | sonnet | 4, one of severity 4; tried on a copy |
| T3 | Is everything covered, with one owner for each file? | sonnet | 9, none above 3 |
| Merge | against the corrected text | opus | 12 closed, 5 open, 3 new |
| Refuter | the open ones | sonnet | 1 refuted, 3 weaker, 1 correction changed |
| Trial | does the remedy for severity 4 hold? | opus | not as proposed; the smallest form that holds was found |
| Fix | author of the tasks | opus | all applied |
| Verify | each finding, then a fresh reading | opus | 5 of severity 3, 1 of 2, 2 of 1; applied |

## What changed most

- **Many long texts at once** ended a server with 256 MB when they were parsed. Now 2 are parsed at once, only a small result goes on, and each connection counts 768 KB, so 341 connections instead of 512 at 256 MB.
- **`LongText`** became WP07, because the approval mission needs it early.
- **Hidden text**: at most two invisible characters without a visible one between them (FR-021), also when white space stands between, and shown as codes when a record holds more.
- **`TwinsTest`** puts things of the other project within reach first: a pair in which nothing could leak proves nothing.
- The tests for reports run without a port, because the shared server has no source.

## Rejected

- A rule of its own for handing `LongText` to the approval mission: that mission already takes it from this branch.

## Not proven here

The trial had one run for each case, with trial code. A really locked database, large answers and running sources were not tried; WP04 and WP07 measure again.
