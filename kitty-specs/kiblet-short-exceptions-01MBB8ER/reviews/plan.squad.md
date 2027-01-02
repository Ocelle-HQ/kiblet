# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 an agent whose case was allowed, through the exact words (paula-patterns) | sonnet | 7 findings: 1 sev4, 4 sev3, 2 sev2 |
| R1 | L2 feasibility, projects apart, tests (reviewer-renata) | sonnet | 4 findings: 1 sev4, 3 sev2; no leak found |
| R1 | L3 coverage and proportion (lexical-larry) | sonnet | 7 findings: 1 sev4, 2 sev3, 4 lower |
| R2, R4 | merge and fix, by the author of the plan | opus | 12 rows, all fixed |
| R3 | refuter, on rows and fixes | sonnet | all rows stand; 4 new: 2 sev4, 1 sev2, 1 sev1 |
| R5 | verification (reviewer-renata) | opus | 11 verified, 1 partial; 3 new, highest sev2 |

R3 and R5 ran side by side. What they found was fixed after them: the length is counted as the test counts it, the words that could be read as a pass are gone, whoever may not call `get_exceptions` is sent to a person, and the other project's data also lies beside the case. The squad on the tasks looks at these fixes again.

**Most important changes**: every sentence was counted against the 1,200 characters. An exception that is not shown is never called one "for other work" when it may be the agent's own. Each character is compared with `main` in a test.

**Carried to the tasks**: the exact words; where the other project's exceptions lie; an agent with an old break in the test of sessions.
