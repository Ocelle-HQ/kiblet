# Pre-merge squad

Two seats on the whole change, both new to it. WP01 had two reviews of its own before. Nothing was above severity 3.

| Seat | Model | Result |
|---|---|---|
| Only this question: does an agent whose case was allowed learn it, and does nothing read as a pass? (paula-patterns) | opus | 5 points: 1 sev3, 2 sev2, 2 sev1 |
| Criteria, documents, leftovers, public repository (reviewer-renata) | sonnet | 14 points: 2 sev3, 7 sev2, 5 sev1 |
| The fixes, made by the orchestrator (reviewer-renata, who reviewed WP01) | opus | agreed: 300 random histories answer as the contract says, and nothing of another project changes them; 4 points about documents, sev1, corrected |

| Point | What was done |
|---|---|
| With one to three exceptions for other work at the same place, and none hidden, the first line only said to send the work back. On `main` `get_rules` had shown these cases before | the first line says to read the answer to the end |
| A list for a work or a place can hold an exception from another rule | the beginning says that each counts only for the version beside it |
| No text named undoing for an agent with an old list of rules | the description of `report_drift` and the guide name it |
| An empty `request` beside a version gives "no such request" | accepted: it is so on `main`, and says that nothing is allowed |
| If an agent looks at the exceptions not shown and finds none, no sentence says what follows | accepted: "This rule counts" stands first, and there is no room |
| The guide did not say that an agent asks its person when a case cannot be found; it did not give the limits of 10 and 3 | added |
| research.md did not say whether the changed NFR-002 is met, and where the times of a drift report come from; NFR-004 was older than the last fix | said, and NFR-004 measured again |
| Comments that were untrue or said too much; the older contract of the core | corrected; `Exceptions` names both contracts |
| The evidence had no rows for the NFRs | added |
| `Case.isSamePlace` is used only by `isSame` now; two tests are alike; one limit is measured on the sentence alone | accepted: small, and each says something of its own |
