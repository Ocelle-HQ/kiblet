# Pre-merge squad: report only, nothing that hands out an unapproved version

| Round | Seat | Model | Result |
|---|---|---|---|
| R1 | L1 approval path and transactions (reviewer-renata) | sonnet | 3 findings: 1 sev4, 1 sev3, 1 sev1 |
| R1 | L2 modules, build, later work (architect-alphonso) | sonnet | 7 findings: 1 sev3, 4 sev2, 2 sev1 |
| R1 | L3 requirements and public text (lexical-larry) | sonnet | 9 findings: 1 sev4, 1 sev3, 4 sev2, 3 sev1 |
| R2 | merge (synthesizer-sam) | opus | 23 rows: 13 FIX, 3 LATER, 7 REJ, 0 DECISION |
| R3 | refuter (reviewer-renata) | sonnet | 20 rows stand, 3 amended, 0 refuted |

**Changes that followed**

- `fullfsync` is on. Without it a confirmed change could be lost in a power cut on macOS. One step of SQLite stays a plain sync there; `docs/operating.md` says so.
- `Backup.make` refuses in the process that has the database open. It would have dropped SQLite's locks, which was reproduced: a second process then wrote into a running change.
- After a restore, the command and the page also warn that a project made public after the backup is private again and gets rules that nobody released.
- The walk of an operator in `PackagedJarTest` now makes a backup during writes, with an approved rule, and compares rules and history after the restore. The program that writes is the test, because a server cannot take a change yet.
- "In use" names a restore too; backups are ignored by git; clearer sentences in `OwnerDesk`, `OwnerView`, `Layout`, the spec and the contracts.
- The review records named "user" as reviewer. Agents did these reviews, and the records now say so.

**For later missions**

- Adapters: choose what `kiblet-store-tests` hands on when it is published; name the system property `seed` in the failure message for other builds.
- Projects and keys: split `changeProject` into one call for name and kinds and one for public or private, before a person can reach it. A form that was opened earlier could make a public project private again.
- Owner's web interface: a "back up now" button must start the `backup` command as its own process.
- Agents' door: a repeated proposal after a lost reply makes a second waiting rule.

**Rejected**: six small points, each a matter of taste, tool output, or needing a caller that does not exist. Building modules at the same time was tried after this and taken back: it was reliable (16 of 16 runs, six of them under heavy load) and saved 15 seconds on a computer, but on GitHub two builds took 89 and 106 seconds, against 102 without it.

**Not proven**: a real power cut, anything on macOS, and the weekly run on GitHub, which can only start after the merge.

**Operator decisions**: none needed.
