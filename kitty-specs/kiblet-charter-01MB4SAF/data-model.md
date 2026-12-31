# Data model: Kiblet charter

Nothing is stored in Kiblet. This is what is in memory and in the charter service.

| Thing | Fields | Rule |
|---|---|---|
| `AgentGets` (core) | `Applying`, `leftOutForKinds`, `leftOutAsPublic` | from one read of the store; given + both numbers = rules in force for this project or for all. The test takes the right side from `OwnerDesk.rulesInForce()`, not from `Sight` |
| Settings | address, token file, named projects in their order | all or none |
| Pack | name, `pack_id`, version, policy, kinds, rules | [contracts/pack.md](contracts/pack.md) |
| Activation | the name of the pack | never anything else |
| State of a charter | up to date or a `CharterReason`; since; whether *since* is only the start; while `pending` after a change: the *since* of before; the time of the first change since the running publication began | see below |
| End of a publication | right or a `CharterReason`; whether anything was written | goes to `Charters` |
| Mark of an upload | for a project: the revision that it named, or none | in memory, kept by `Charters`; a publication gets it and gives it back |
| Work of the follower | key, due time, failures in a row, whether `changed` or `ask` came since its work began | in `follow`, without a word about charters |

**State of a charter**

| From | What happens | To |
|---|---|---|
| start | - | `pending`, since the start, at least |
| up to date | the owner changes something | `pending`, since the change |
| up to date | a publication ends right | up to date; since as before if nothing was written, else since now |
| `pending` | a publication ends right, nothing was written, and it was up to date before the change | up to date, since as before |
| `pending` | a publication ends right | up to date, since now; after a start with nothing written: since at least the start |
| up to date or `pending` | a publication fails | the reason, since now; for the first one after a start: at least since the start |
| `pending` or a reason | a change | the same, since as before |
| any | the owner asks for a new attempt | the same, since as before |
| a reason | a publication fails for the same reason | the same, since as before |
| a reason | a publication fails for another reason | the new reason, since now |
| a reason | a publication ends right | up to date, since now |
| any (this row goes before the others) | a publication ended right, but a change came after it began | `pending`, since the first change after it began. The *since* of before is now what the other rows give for this end without that change |
