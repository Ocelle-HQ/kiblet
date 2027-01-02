# Post-plan squad: R6 PASS

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 only: what can an agent learn, tried with SQLite | sonnet | 5 findings: 1 sev4, 3 sev3, 1 sev2 |
| R1 | L2 storage, upgrade, counting, speed, tried with SQLite | sonnet | 4 findings: 3 sev3, 1 sev2 |
| R1 | L3 port, addresses, work packages, coverage | sonnet | 11 findings: 1 sev4, 6 sev3, 4 sev2 |
| R2, R4 | merge (L1 and L2 met in one) and repair | opus (orchestrator) | 20 FIX, 0 DECISION, 0 REJ |
| R3, R5 | refuter and verification in one seat, because no two findings disagreed, with probes | opus | 0 refuted, 19 verified, 1 in part; 5 new: 2 sev3, 3 sev2; all applied |

**Most important changes**: the question for a report names its index, because SQLite else takes the one of the identifier and does more work for a hidden report; a text that is no identifier is handled as one that does not exist; twins with an accepted link, and a planted leak for each case; the upgrade takes a source with two names; a later part of the connections is as fast as the first.

**Measured in the last round**, with `-Xmx256m`: first, middle and last part of the connections with their numbers took at most 357 ms on the sets D, G and H. Not measured yet: the held items, the texts of a page, and the addresses as a whole.
