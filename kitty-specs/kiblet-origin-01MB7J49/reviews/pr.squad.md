# Pre-merge squad

Two lenses on the whole change, and one check on the running server. Each package had a review of its own before, by somebody who did not write it.

| Seat | Model | Result |
|---|---|---|
| What a refusal tells an agent, the only question of this lens (reviewer-renata) | opus | the code passes; four smaller points about texts |
| Criteria, documents, leftovers, public repository (reviewer-renata) | sonnet | approved, five small points |
| Each point checked against the source | opus (orchestrator) | see below |

**On the running server**, with the final code: in a public and in a private project, every report that may not be named gets the same words and takes the same time as a made-up one.

| Point | What was done |
|---|---|
| Logs and comments said more than a reader needs | shortened |
| The literal `place` three times in `SqliteMap` | a constant |
| `WeeklyMapTest` named a requirement without its file | it names the criterion of the issue |
| A rule without a link: its source text is not checked | rejected: `MapAddressesTest.aRuleWithoutALinkShowsItsTextAsOrigin` checks it |
| `MemoryMap` and the example look items up in a list, one after the other | accepted: they hold small data, and plain code is their purpose |
| Ten parameters in `Version` | accepted: every field of the value has one, and the shorter constructor keeps older adapters building |
| The limit of one second holds after one call, and 256 MB is the limit of the Java heap | the pull request says so |

**Found by `verify` on the final code**: `NoReadableSecretTest` keeps the whole log of the process at `TRACE`. While `TwinsTest` ran beside it, the memory of the tests ran out. It is so on `main` too, and the new cases of this change made it more likely. That test now runs alone (`@Isolated`): 14 seconds in place of 59. No assertion changed.
