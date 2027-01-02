# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: can the graph do harm | sonnet | 9 findings: 1 sev5, 6 sev4, 2 sev3 |
| R1 | L2 can it be met and tested, against the code of issue 32 | sonnet | 10 findings: 1 sev5, 4 sev4, 4 sev3, 1 sev2 |
| R1 | L3 privacy, operation, coverage of the issue | sonnet | 13 findings: 3 sev4, 7 sev3, 2 sev2, 1 sev1 |
| R2, R4 | merge, checked against the code, and repair | opus (orchestrator) | 30 FIX, 1 REJ, 1 DECISION |
| R3, R5 | refuter and verification in one seat, and a fresh sweep | opus | 17 verified, 12 in part, 2 refuted (one is the REJ), 0 regressed; 12 new: 1 sev4, 5 sev3, 5 sev2, 1 sev1; all applied |

**Most important changes**: an answer of the graph counts only if all of it is from one position and that is the newest when the store is looked at; the question runs outside the store; three ends without an orderly stop keep the graph away until someone stops the server in an orderly way; Kiblet deletes only a folder with its mark, under a lock; a graph that hangs stays broken until the next start; the store works out which source a record is shown from, so no address is in the graph.

**Not taken**: that the configured sources come with each question. They are fixed while the server runs, so a graph is made for one list of them, and the tests make one for each list.

**With the owner**: whether an adapter of a graph can come from outside the repository now (OD-3). Beside it OD-1 and OD-2 are open. The design goes on with the proposals; each is easy to change.

**After the last round** the orchestrator applied its 12 remarks and the parts that were open; the post-plan squad reads the specification again with the plan.

**Carried to the plan**: numbers for each default, wait, reserve and the least heap; the heap that fits 512 and 768 MB; how long "hangs on" holds the store.
