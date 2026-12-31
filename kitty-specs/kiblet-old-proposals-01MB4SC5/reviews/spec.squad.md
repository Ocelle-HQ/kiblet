# Post-spec squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 what a project can learn | sonnet | 6 findings: 1 sev4, 3 sev3, 2 sev2 |
| R1 | L2 the same answers as `main` | sonnet | 6 findings: 3 sev4, 2 sev3, 1 sev2 |
| R1 | L3 coverage, scope, numbers | sonnet | 8 findings: 2 sev4, 4 sev3, 2 sev2 |
| R2 | merge | opus | 7 FIX (4 sev4, 1 sev3, 2 sev2), 2 DECISION, 7 REJ |
| R3 | refuters A and B | sonnet | all survive, 6 with a better text; half of one FIX refuted; 3 new, highest sev3 |
| R4 | fixer (spec author) | opus | all applied |
| R5 | verification | opus | 10 fixed, 2 partial; 7 new, highest sev3, all applied |

**Most important changes**: what a call may read names every fact that an answer needs; a waiting version that the new one ends still counts in the check, as on `main`; the cut of the list goes by what the project sees, so that a hidden yes does not show; the owner's lists are bounded too; the random tests compare with a reference that judges as `main` does.

**Decisions**: BD-3 (`01MB4SV1C4SNWK4S79B70CQCAN`) and BD-4 (`01MB4SV5VMPW4FG8R0ZNS7J4S9`), by the orchestrator of the programme. The operator is told and may turn them.

**Carried to the plan**: two cases need a test of their own: a hidden yes that shows as ended behind 100 newer ones, and a new version after a rejected one for all projects. The owner's calls do not become pages of the store beyond what FR-007 needs.
