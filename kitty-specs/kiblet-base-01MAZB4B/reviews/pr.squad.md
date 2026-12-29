# Pre-merge squad: report only, nothing above sev2

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 code and guards (reviewer-renata) | sonnet | 1 finding: 1 sev2 |
| R1 | L2 CI and supply chain (architect-alphonso) | sonnet | 4 findings: 3 sev2, 1 sev1 |
| R1 | L3 requirements and public text (lexical-larry) | sonnet | 7 findings: 4 sev2, 3 sev1 |
| R2 | merge (synthesizer-sam) | opus | 12 rows: 11 FIX, 1 REJ, 0 DECISION |
| R3 | refuter | sonnet | 6 FIX rows and the REJ row stand, 5 amended, 0 refuted |

**Changes that followed**: `IO` and `System.Logger` are refused in the core; `sonar.java.source=25`; two notes in the README; the pull request says what happens with Dependabot and with the first Sonar run on `main`; the mission's own log is part of the pull request, without local paths; four corrected statements in the mission files.

**Rejected**: lock files are not part of the Gradle cache key. This costs some download time and is never wrong.

**From the review of WP04 and the re-check**: three unicode forms hid an annotation from the repository rules. All are fixed, with permanent examples. The re-check (reviewer-renata, opus) found every applied row in order.

**Not proven**: the effect of `sonar.java.source` on a real scan, because no scan was allowed.

**Operator decisions**: none needed.
