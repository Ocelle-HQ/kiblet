# Data model

Nothing new is stored. No table, no layout number, no new signature of the storage port.

| Type | Where | Holds |
|---|---|---|
| `Work` | core | kinds and files as an agent sent them |
| `Applying` | core | the project's kinds; what could not be used and why; the rules, in the order of `rules()` |
| `WaitingReport.Decision` | core, one more part | `unclear`: the reasons, only if a person said that the decision counts, else empty. Each has its kind, the number of the record that the sentence comes from, and the sentence |
| `Limit` | core | an interface: `count(Identity, Optional<RuleId>)` |
| `OwnProposal` | core | rule, version, number, content, state as shown, `stored` |
| `ProposalState` | core | `WAITING`, `APPROVED`, `REJECTED`, `ENDED`; the order of the list |
| `ProposalTooLong` | core, a new `Reason` | the limit |
| `TooMuchNotApproved` | core, a new `Reason` | the limit |
| Counted proposals | server, memory | for each identity the times and rules of the last 24 hours; forgotten at a restart |
| Calls that run | server, memory | four places for each project that has used a tool |

`ProjectDesk` gets `rulesFor(Work)`, `proposals()` and the two methods with a `Limit`. `rules()` stays.

**One identity is one key**: the access mission's name in the history holds the identifier of the key, so the limit needs nothing more from the door.

**What a change of the project's list of kinds does**: a rule with a kind that is no longer on the list is given to everyone (choosing.md, section 2).
