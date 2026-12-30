# Contract: checks and replies

What the desks refuse, in which order, and what a project gets to see. Every row has a fixed example as a test.

"Gets" means: the version is in force, applies to the project or to all projects, and, if the project is public, has a public permission. A rule is got when one of its versions is.

**1. Checks of a proposal made for a project.** In this order; the first that fails is the answer. The checks of table 4 for proposals then follow. Row 4a is no refusal: a repeat is answered there and stores nothing.

| # | Check | Input | Refusal |
|---|---|---|---|
| 1 | Text, limits, form of paths; at most one source; the size of the whole | only what was sent; before the transaction | `BadCharacter`, `TooLong`, `TooMany` and so on, at the end `ProposalTooLong` |
| 2 | The project exists | `project()` | `UnknownProject` |
| 3 | A new rule is for this project or for all projects | only what was sent | `ReachNotAllowed`, the same whether the other project exists or not |
| 4 | A new version is for this project | only what was sent | `ReachNotAllowed` |
| 4a | The same proposal is not there already | `rules()` | none: the answer is that rule, version and state (below) |
| 5 | New version: the project gets the rule now, or `firstProposedByAsker` and not `everInForce` | `rules()` | `UnknownRule(id)`, also for a hidden one |
| 6 | New version: not `versionsLeftOut`, and every version is for this project alone | the rule of 5 | `NewVersionsFromOwner`, without a reason |
| 7a | Each `contradicts` link names a rule that passes row 5 | `rules()` | `UnknownRule(id)` |
| 7b | Each `replaces` link, whole or part, names a version that the project gets, or that a link of table 2 of a rule it gets already names, or that has `proposedByAsker`. For a public project the last holds only while the version's rule passes row 5 | `rules()` | `UnknownVersion(id)`, also for a hidden one |

**Whose proposal.** `firstProposedByAsker` and `proposedByAsker` are what the store says ([store-port.md](store-port.md), sentence 6). For a public project they hold only for what it proposed since it became public: it starts afresh, and an older proposal of its own is treated like that of a stranger. It is unknown in rows 5 and 7 and is never the answer to a repeat. A version of it that is in force with a public permission is given as before. When the project is private again, all its proposals are its own again.

**The same proposal.** For a new rule: a rule that the project gets, or any proposal of the project, with equal text, reach, kinds and paths. For a new version: this rule as the project gets it, or any proposal of the project for this rule, with equal whole content. What the project gets is compared as its `GivenRule` shows it, its own proposals as they were sent. In text and reason of both sides CRLF becomes LF and white space at both ends is cut; the stored text stays as it is. What a person or another project proposed and the project does not get is never compared, so no answer confirms a guess of a waiting text, a hidden source or a dropped link; fixed examples prove these three cases. If several are the same: the one that the project gets, else one that waits, was rejected, has ended, by the state as shown; then the first by the text of the rule id, then the highest number.

**What is not approved.** After all checks of tables 1 and 4, and before the limit: `TooMuchNotApproved`. The rule is in section 5 of [proposals.md](../../kiblet-agents-01MB0V5J/contracts/proposals.md).

**The limit.** The caller can bring a `Limit`. It is asked once, after all these checks and just before storing, so never for a repeat or a refusal. What it throws reaches the caller as it is; nothing is stored and no identifier is taken.

**The state that a project sees**, of its own proposal; the first that fits. It is in the answer and in `proposals()`, which gives the newest proposal of the project for each rule, sorted by this state (waiting, approved, rejected, ended), then priority, then the text of the rule id.

| The version | Shown |
|---|---|
| waits | waiting |
| was rejected | rejected |
| is in force, and the project gets it | approved |
| got a yes, the project is public, there is no permission, and the project can know of no version of the rule that is or was in force (the `replaces` row of table 2) | waiting |
| anything else | ended |

A source is not checked. After row 4a, rows 5 to 7 come before every other check that reads a rule. A refusal to a project holds only what it sent, a position, a limit, or its own list of kinds.

**2. Which links a project gets.** Of a version that it gets:

| Link | Private project | Public project |
|---|---|---|
| `comes from` | kept | dropped |
| `contradicts` a rule | kept if it gets that rule | the same, with the public meaning of "gets" |
| `replaces` a version, whole or part | kept if that version is in its view and is or was in force (`IN_FORCE`, `REPLACED`, `WITHDRAWN`) | the same, and that version has a public permission |

A dropped link leaves no trace: no count and no mark.

**3. What a reply to a project holds.**

| Reply | Holds | Never holds |
|---|---|---|
| `GivenRule` (list, sorted by priority, then by the text of the rule id) | rule id, version id, number, text, reason, priority, this project or all projects, kinds, paths, links after table 2 | state, times, proposer, asker, answer, person, permission, waiting or older versions, that something was left out |
| `OwnProposal` (after proposing with a limit, and in `proposals()`) | rule id, version id, number, content with links after table 2, the state as shown, whether it was stored just now | the stored state, that a yes or a link is not told, times, person, answer, permission |
| `Proposal` (after proposing without a limit; for a repeat, what was there) | rule id, version id, number | whether another version became outdated, anything about other rules |
| `Refused` | see table 1 | names or contents of hidden rules, versions or projects |

**4. Checks for everyone.** The effects of each act are in [store-port.md](store-port.md).

| Act | Refused when, in this order |
|---|---|
| Propose a new rule | the project it applies to is unknown; that project does not have a named kind (with its list; not checked for all projects); a link names an unknown rule or version; a whole replacement names a version not in force (`NotInForce`), or one that applies where the new rule does not (`ReachNotCovered`) |
| Propose a new version | the rule is unknown; the content equals the waiting version or the one in force (`Unchanged`, see below); a link names its own rule or a version of it (`OwnRule`); then as for a new rule |
| Yes | the version is unknown; it does not wait (below); a whole replacement is no longer possible (`NotInForce`, `ReachNotCovered`, with that version) |
| No | the version is unknown; it does not wait (below) |
| Withdraw | the version is unknown; it is not in force (names the version in force, if there is one) |
| Allow in public | the version is unknown; it is not in force; it is already allowed |
| Make a project | the identifier exists |
| Change a project | the project is unknown |

**A version that does not wait**, first match: it has an answer: `AlreadyAnswered(answer, newest version if there is a newer one)`. A newer version exists: `NotNewest(newest version)`. Otherwise look at the version with the highest number that was ever in force: if it is `WITHDRAWN`, `RuleWithdrawn`; if it is `REPLACED`, `RuleReplaced`.

**A link that is kept.** A whole replacement of version V is not checked again and has no new effect if an earlier version of the same rule, which itself got a yes, had a whole replacement of V. A rejected or outdated earlier version does not count. For a project, row 7b still applies, and the earlier link counts only if the project may see it: V passes the `replaces` row of table 2 and, for a public project, the earlier version also has a public permission. The earlier version need not be in force. Otherwise the reply would tell that a dropped link exists. This case is a fixed example and is in the model of the random runs.

**Unchanged.** Only for the owner. Content is compared as stored. For a project row 4a of table 1 takes its place.

**5. The refusals.** `Reason` has exactly these records. Two are equal when all their data is equal. No record has more data than shown here.

| Record | Means | Who can get it |
|---|---|---|
| `BadCharacter(Field field, int position, int codePoint)` | a character that FR-006 refuses, or the third in a row of the four invisible ones that it allows (U+200C, U+200D, U+FE0E, U+FE0F, in any mixture); the first one, counted in code points from 1. White space and three characters that draw nothing (U+2800, U+16FE4, U+1D159) neither count in such a row nor end it; a visible character ends it. So up to two hidden characters behind each visible one still get through, and the owner's app is to show them. White space alone can also carry a message, for example in spaces and tabs; that is allowed, and the owner's app should show such text | both |
| `TooLong(Field field, int limit)` | more code points than the limit, 10,000 | both |
| `TooMany(Field field, int limit)` | more entries than the limit: 50, for a source 1. Repeated kinds and paths count once | both |
| `Blank(Field field)` | nothing in the text is visible: only white space of any kind, the invisible characters that FR-006 allows, and U+2800, U+16FE4 and U+1D159 | both |
| `BadPath(String path)` | not the form of a file path | both |
| `ProposalTooLong(int limit)` | text, reason, source, kinds, paths and parts of links have together more `char`s (UTF-16 units) than the limit, 40,000 | both |
| `TooMuchNotApproved(int limit)` | the proposals of the project that it does not see as approved have, together with this one, more `char`s than the limit, 5,000,000 | project |
| `NotAPerson()` | the identity that wants to act as the owner is not a person | owner |
| `UnknownProject(ProjectId project)` | there is no such project: the asker itself, or the one the owner names | both |
| `ProjectExists(ProjectId project)` | the identifier is taken | owner |
| `UnknownKinds(Set<WorkKind> kinds)` | a named kind is not one of the project's; `kinds` is the project's list | both |
| `UnknownRule(RuleId rule)` | no such rule, or none that this asker may name | both |
| `UnknownVersion(VersionId version)` | no such version, or none that this asker may name | both |
| `ReachNotAllowed()` | a project may not propose for where this applies | project |
| `NewVersionsFromOwner()` | new versions of this rule come from the owner | project |
| `Unchanged()` | nothing differs from the version in force or the waiting one | owner |
| `OwnRule()` | a link names its own rule or a version of it | both |
| `NotInForce(VersionId version)` | this version would have to be in force and is not: the one to be replaced, at the proposal or at the yes, or the one to be allowed in public | both |
| `ReachNotCovered(VersionId version)` | this version, to be replaced as a whole, applies where the new one does not | both |
| `NotTheVersionInForce(Optional<VersionId> inForce)` | only for a withdrawal: the named version is not in force; `inForce` is the version of the rule that is, if there is one | owner |
| `AlreadyAnswered(Answer answer, Optional<VersionId> newest)` | the version has this answer; `newest` only if there is a newer version | owner |
| `NotNewest(VersionId newest)` | a newer version exists | owner |
| `RuleWithdrawn()` | the rule was withdrawn while this version waited | owner |
| `RuleReplaced()` | another rule replaced this one while this version waited | owner |
| `AlreadyAllowed()` | the version already has a public permission | owner |

`Field`, nested in `Reason`, is `TEXT`, `REASON`, `SOURCE`, `PART`, `PATHS`, `KINDS`, `LINKS`, `PROJECT_NAME` or `IDENTITY_NAME`.

**Order.** The checks of text are one method of `TextRules` for each of `Content`, `Project` and `Identity`. Fields go in the order of `Field`. Within one field the number of entries is checked first, then each entry: paths in the order of their text, links in their own order. For one text: length, characters, blank, form of a path. The size of the whole comes after all fields of a `Content`. What is stored is never checked again: it is read, given, answered and allowed in public as before. Each check of tables 1 and 4 goes through all links, in their order, before the next check starts. "Not in force" and "applies where the new rule does not" are one check: for each link first `NotInForce`, then `ReachNotCovered`.

An identifier of a project or a kind with a wrong form never reaches a desk: its constructor throws `IllegalArgumentException`.
