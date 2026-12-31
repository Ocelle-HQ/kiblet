# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 hidden rules, and nothing else | sonnet | 4 findings: 2 sev3, 2 sev2; no way found in which a charter shows more than `get_rules` |
| R1 | L2 failure, threads, stop | sonnet | 9 findings: 2 sev3, 6 sev2, 1 sev1 |
| R1 | L3 the contracts against the released services | sonnet | 12 findings: 4 sev3, 6 sev2, 2 sev1 |
| R1 | L4 coverage, tests, proportion | sonnet | 13 findings: 1 sev4, 5 sev3, 6 sev2, 1 sev1 |
| R2 | merge (synthesizer-sam) | opus | 18 FIX (1 sev4, 11 sev3, 6 sev2), 8 REJ, 0 DECISION |
| R3 | refuters A and B | sonnet | 10 confirmed, 8 with a better text, 0 refuted; all rejections confirmed; 7 new, highest sev2 |
| R4 | fixer | opus | 25 applied |
| R5 | verification (reviewer-renata) | opus | 25 verified; 4 new, highest sev3, all applied by the orchestrator |

**Most important changes**: the comparison of a charter with `get_rules` keeps a list of its own, runs twins and fails for each planted leak; an upload whose end was not seen cannot put an old rule back unseen; one class alone knows whether a change came; "cannot be read" is one exact answer; the address may have a path; too much content is stopped before it is sent; the packages are cut again.

**Changed in the specification**: FR-007 says that a charter *known* to be right is not written.

**Decisions**: none new.

**Carried to the tasks**: the budget of time in each package (PD-12); measure the memory (NFR-006) and the 5 seconds (NFR-001).
