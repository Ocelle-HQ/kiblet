# Review of the tasks

**Result: PASS.** One lens (git and server security) had four findings of severity 4 or 5; all are corrected.

| Round | Who | Result |
|---|---|---|
| R1 | 4 lenses (sonnet): fit with the code that landed; every promise built and tested once; the core packages; git and server security | 32 findings |
| R2 | merge (opus), with trials through real JGit fetches | 25 items, all to be fixed, no decision |
| R3 | 2 refuters (sonnet) | none refuted that stays out; 6 corrected in words |
| R4 | coordinator | all applied |
| R5 | verifier (opus) | 25 verified, 4 new remarks of severity 2 and 3, applied; PASS |

What changed most:

- The time limit of a reading. Closing the connection does not end a slow answer, and unpacking was under no limit. Now the reading runs on a virtual thread that is interrupted, and the progress monitor throws.
- Git's old protocol of plain files passed by the limit for one object. `Door` opens two addresses only.
- The JDK writes the key into its log at debug. A filter on that logger stops it.
- The rules for "how does a point stand" are in one package, WP03.
- `Restore` takes the last entry, not the highest time.

Known and not solved: a small pack made for it can use much memory while it is unpacked (research.md). The look-up of a host name ends only when the system gives up.
