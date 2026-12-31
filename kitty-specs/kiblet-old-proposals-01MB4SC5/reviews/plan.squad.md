# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 projects apart, the same answers | sonnet | 4 findings: 1 sev4, 1 sev2, 2 sev1 |
| R1 | L2 SQLite and upgrade, tried with SQLite | sonnet | 3 findings: 1 sev3, 1 sev2, 1 sev1 |
| R1 | L3 the owner's side, size, tests | sonnet | 6 findings: 2 sev4, 2 sev3, 2 sev2 |
| R2 | merge (synthesizer-sam) | opus | 9 FIX (3 sev4, 2 sev3, 3 sev2, 1 sev1), 1 DECISION, 3 REJ |
| R3 | refuters A and B | sonnet | 7 survive, 6 with a better text; 1 in part; 2 refuted; 0 new |
| R4 | fixer (author) | opus | all applied |
| R5 | verification (reviewer-renata) | opus | all fixed; 5 new, highest sev2, all applied |

**Most important changes**: a named rule gives no text of another project's proposal, and `onlyForAsker` answers what needed it; each version is joined once, so room is not counted twice; a store that throws shows that no address of the owner loads everything; the limits of 100, 200 and 5,000,000 have tests of their own.

**Decision** (technical, by the orchestrator of the mission): a named rule also gives the project the versions for it alone that are not its own. Only their number, state and identifier are used.

**Carried to the tasks**: the random histories ask `rule()` and `version()` only for the identifiers of the step, and for all at the end, so that `verify` stays fast.
