# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only the approval: can anyone act as the owner? | sonnet | 5 findings: 1 sev4, 3 sev3, 1 sev2 |
| R1 | L2 feasibility, by running trials | sonnet | 7 findings: 2 sev4, 3 sev3, 2 sev2 |
| R1 | L3 port, storage and the other missions | sonnet | 8 findings: 1 sev4, 4 sev3, 3 sev2 |
| R1 | L4 proofs and traceability | sonnet | 10 findings: 3 sev4, 6 sev3, 1 sev2 |
| R2 | merge | opus | 30 rows: 25 FIX (6 sev4, 13 sev3, 5 sev2, 1 sev1), 0 DECISION, 5 REJ |
| R3 | refuters A and B | sonnet | 18 FIX rows survive, 7 amended, 0 refuted; all REJ stand; 5 new (2 sev3, 3 sev2) |
| R4 | fixer (plan author) | opus | all standing rows applied |
| R5 | verification and a fresh reading, also as an attacker | opus | 29 verified, 1 partial (sev2), 0 regressed; 7 new: 2 sev3, 4 sev2, 1 sev1 |
| R4 | second pass | opus | all 7 applied; read by nobody else, because nothing was above sev3 |
| R4 | third pass, asked for by the programme orchestrator: lock-out behind a proxy and without end | opus | FR-009, FR-010, FR-026, FR-027, PD-8, PD-16, the port and the addresses |
| R3 | refuter of the third pass, with real Tomcat | opus | the idea stands; 8 findings: 2 sev4, 2 sev3, 3 sev2, 1 sev1; all applied with its text; read by nobody else |

**Most important changes**: a broken form no longer gets another answer than the refusal; more ways for a key or password into the log are closed; entries of `kiblet.proxies` are read by Kiblet itself, because Tomcat reads a list as one regular expression; the access file is named after the database, so `prod.db` and `test.db` in one folder do not share keys; all loopback addresses are one place for wrong passwords (FR-009 says so now); eight packages instead of seven, planned so that each can end green; codes of the core's refusals follow one rule.

**No way was found** to approve or act as the owner with an agent key, or to learn the name of a project.

**Rejected**: an own filter for long content; a parameter for making a missing file; the store in memory outside the tests; a code `unknown-kinds`, which belongs to issue 7; the OpenAPI file in the first package.

**Tried by running**: Spring Security, Tomcat, Jackson, `oasdiff`, SQLite and a terminal under `script`, each in small programs. **Not tried**: macOS, a product used as a proxy, IPv6 from outside, TLS, HTTP/2, the checks of passwords under load. No code of this mission exists yet, so nothing here shows that the build passes.

**Carried to the tasks**: compare the plan with the core as it really landed, first `ProjectDesk.project()`, `TextRules.check` and `Database`; the tests named in PD-11; the texts for the guide below the concern map.

**Lock-out**: an app that signed in during the last 90 days is counted at that sign-in, so someone who guesses from the owner's address does not keep it out. A forwarded address from a sender that is not named is refused at the sign-in, so a forgotten or wrong proxy setting shows. What stays: during such an attack an app that never signed in can be kept out until the attack is stopped (BD-6, ruling of the programme orchestrator, which the maintainer can overrule). Carried to the tasks: a security review of its own for this part, of the text and the code.
