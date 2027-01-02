# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: what can an agent learn by naming a record | sonnet | 5 findings: 1 sev3, 3 sev2, 1 sev1. No leak in the answer itself |
| R1 | L2 counting and the life of the link, with random histories | sonnet | 5 findings: 1 sev4, 3 sev3, 1 sev2 |
| R1 | L3 coverage, the app, room for issues 29, 30 and 33 | sonnet | 8 findings: 1 sev4, 5 sev3, 2 sev2 |
| R2, R4 | merge, checked against the code, and repair | opus (orchestrator) | 17 FIX, one of them in part, 1 REJ, 0 DECISION |
| R3 | refuter of all sev4, sev3 and REJ | sonnet | 0 refuted, 2 found less severe, both rejections upheld |
| R5 | verification and a fresh sweep, 40,000 random histories | opus | all fixes there, 3 in part; 7 new: 3 sev3, 4 sev2; 3 nits; all applied |

**Most important changes**: a link counts only if its version waits or had a yes, or if a newer version that does took its place, so a link that nobody approved does not stay; a project and a kind can be chosen together; a source may name a project that does not exist yet, and it still counts; each list says what an entry holds; the report is looked up only among the sources of the one who asks.

**Not taken**: another name for the argument `report`, because `record_done` already calls the same identifier so; and to leave out FR-017, because whoever gave the mission asked for it.
