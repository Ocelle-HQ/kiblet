# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: what can a project learn | sonnet | 7 findings: 1 sev5, 2 sev4, 3 sev3, 1 sev2 |
| R1 | L2 the owner's side, storage, room for issue 29 | sonnet | 8 findings: 1 sev4, 6 sev3, 1 sev2 |
| R1 | L3 coverage, numbers, words | sonnet | 8 findings: 1 sev4, 6 sev3, 1 sev2 |
| R2, R4 | merge, checked against the code, and repair | opus (orchestrator) | 23 FIX, 0 DECISION, 0 REJ |
| R3, R5 | refuter and verification in one seat, because no two findings disagreed | opus | 0 refuted, 16 verified, 6 partial, 1 regressed (sev2); 8 new: 1 sev4, 7 sev3; all applied |

**Most important changes**: a closed list of what makes a hit for a project; search words of others never count for an agent, because it could guess them one by one; a repeat is no free search; a hidden yes changes no hit; the cut of weak hits counts shared words, so that many search words do not hide a rule; two data sets with fixed limits.

**Follows from BD-4, not a new decision**: a rule for all projects that another project proposed is found by an agent through its text and reason, not through its search words. The owner finds it by all of them.

**Checked at R6**: the text of the one sev4 of R5 (the cut) was tried with 18 made-up proposals: 13 of 13 wanted rules among own ones, 12 of 13 by text alone, 7 and 2 lines too many.

**Not taken**: that a whole word counts for more than the beginning of a longer one. It doubles the questions to the index; short words find only whole words instead.
