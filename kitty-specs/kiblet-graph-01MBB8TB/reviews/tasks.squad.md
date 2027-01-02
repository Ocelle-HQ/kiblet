# Post-tasks squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: can the graph do harm if the packages are done as written | sonnet | 11 findings: 1 sev4, 5 sev3, 5 sev2 |
| R1 | L2 can each package be begun and end green, against the code | sonnet | 12 findings: 3 sev4, 5 sev3, 3 sev2, 1 sev1 |
| R1 | L3 coverage, agreement, readiness, public rules | sonnet | 16 findings: 2 sev4, 6 sev3, 7 sev2, 1 sev1 |
| R2, R4 | merge and repair | opus (orchestrator) | 39 FIX, 0 DECISION, 0 REJ |
| R3, R5 | refuter and verification in one seat, and a fresh sweep | opus | 32 verified, 7 in part, 0 regressed, 0 refuted; 10 new: 4 sev3, 5 sev2, 1 sev1; all applied |

**Most important changes**: the note of starts is touched only under the lock, which is kept until the process ends; tests show that the server does ask the graph, that changes of agents and sources reach it, and that a graph follows the feed of SQLite through random histories; the first figure of memory has the largest data on both sides and comes before the server is built; the tests share the 60 seconds of NFR-006.

**Checklist**

| Item | Result | Evidence |
|---|---|---|
| Coverage | PASS | tasks.md, *Readiness*: each changed test keeps its assertions; the two gaps that the last round named (thread group, `HeardStore`) are in PD-15 now |
| Handoff | PASS | tasks.md, *Handoff*: start commits, order and the files to look for |
| Expected-red window | PASS | none is planned |
| Probes | CONDITIONAL | the memory of the whole server: WP03, T012, stop at more than 768 MB, the owner decides |

**Waits for pull request 41**: `finalize-tasks`. The packages name files that come with it. In a scratch clone with that branch merged in, its validation passes.
