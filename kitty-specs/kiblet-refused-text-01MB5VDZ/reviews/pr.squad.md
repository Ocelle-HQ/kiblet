# Pre-merge squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 every way from a record to an agent (paula-patterns) | sonnet | 2 findings: 1 sev3, 1 sev2; every other way closed, or it never had the text |
| R1 | L2 code and tests (java-jenny) | sonnet | 5 findings: 2 sev2, 3 sev1 |
| R1 | L3 spec, guides, public repository (lexical-larry) | sonnet | 4 findings: 1 sev4, 3 sev2 |
| R2, R3 | merge, and each finding checked against the code; no two disagree | opus (orchestrator) | 10 FIX, 1 REJ |
| R4 | fixer | opus | 10 applied |
| R5 | verification (reviewer-renata) | opus | nine right; the guide's sentence about a changed source was not true in each case, because Kiblet does not always ask again; corrected as proposed |

**Applied**: the limit of a changed source is in the guide and is BD-5, decided by the orchestrator of the programme; a review file that a merge had left with both sides is repaired; the requirements and success criteria without a row have one; no path of a computer is in the files or in the history; a comment on `Why.number` is true now; four small things in the code and tests.

**Rejected**: that FR-009 needs a sentence when a report with its whole text lacks one sentence of the record itself. FR-009 gives the reason that something of the record does not count; here all of it counts, so that sentence would be false.

## Landing review

Four fresh reviewers, all agents, looked at the open pull request. All approved. Repaired after it: a test for a no to one decision while another source has the same record; the text of a report is read once and no longer twice; the notes to agents say "not shown", because "was left out" is what a no is called; the guides name two more ways in which a refused text can count again, and how to make a no last.
