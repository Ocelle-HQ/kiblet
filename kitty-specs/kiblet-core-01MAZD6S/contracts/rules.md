# Contract: checks and replies

What the desks refuse, in which order, and what a project gets to see. Every row has a fixed example as a test.

"Gets" means: the version is in force, applies to the project or to all projects, and, if the project is public, has a public permission. A rule is got when one of its versions is.

**1. Checks of a proposal made for a project.** In this order; the first that fails is the answer. The checks of table 4 for proposals then follow.

| # | Check | Input | Refusal |
|---|---|---|---|
| 1 | Text, limits, form of paths; at most one source | only what was sent; before the transaction | `BadCharacter`, `TooLong`, `TooMany` and so on |
| 2 | The project exists | `project()` | `UnknownProject` |
| 3 | A new rule is for this project or for all projects | only what was sent | `ReachNotAllowed`, the same whether the other project exists or not |
| 4 | A new version is for this project | only what was sent | `ReachNotAllowed` |
| 5 | New version: the project gets the rule now, or `firstProposedByAsker` and not `everInForce` | `rules()` | `UnknownRule(id)`, also for a hidden one |
| 6 | New version: not `versionsLeftOut`, and every version is for this project alone | the rule of 5 | `NewVersionsFromOwner`, without a reason |
| 7a | Each `contradicts` link names a rule that passes row 5 | `rules()` | `UnknownRule(id)` |
| 7b | Each `replaces` link, whole or part, names a version that the project gets, or that a link of table 2 of a rule it gets already names, or that has `proposedByAsker`. For a public project the last holds only while the version's rule passes row 5 | `rules()` | `UnknownVersion(id)`, also for a hidden one |

A source is not checked. Rows 5 to 7 come before every other check that reads a rule. A refusal to a project holds only what it sent, a position, a limit, or its own list of kinds.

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
| `Proposal` (after proposing) | rule id, version id, number | whether another version became outdated, anything about other rules |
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

**Unchanged.** For the owner, content is compared as stored. For a project it is compared with what that project has: the version in force exactly as its `GivenRule` shows it, and a waiting version only if it proposed that version itself. Everything else is a new version. Otherwise the refusal would confirm a guess of a waiting text, a hidden source or a dropped link. Fixed examples prove these three cases.

**5. The refusals.** `Reason` has exactly these records. Two are equal when all their data is equal. No record has more data than shown here.

| Record | Means | Who can get it |
|---|---|---|
| `BadCharacter(Field field, int position, int codePoint)` | a character that FR-006 refuses; the first one, counted in code points from 1 | both |
| `TooLong(Field field, int limit)` | more code points than the limit, 10,000 | both |
| `TooMany(Field field, int limit)` | more entries than the limit: 50, for a source 1. Repeated kinds and paths count once | both |
| `Blank(Field field)` | nothing in the text is visible: only white space of any kind and the invisible characters that FR-006 allows | both |
| `BadPath(String path)` | not the form of a file path | both |
| `NotAPerson()` | the identity that wants to act as the owner is not a person | owner |
| `UnknownProject(ProjectId project)` | there is no such project: the asker itself, or the one the owner names | both |
| `ProjectExists(ProjectId project)` | the identifier is taken | owner |
| `UnknownKinds(Set<WorkKind> kinds)` | a named kind is not one of the project's; `kinds` is the project's list | both |
| `UnknownRule(RuleId rule)` | no such rule, or none that this asker may name | both |
| `UnknownVersion(VersionId version)` | no such version, or none that this asker may name | both |
| `ReachNotAllowed()` | a project may not propose for where this applies | project |
| `NewVersionsFromOwner()` | new versions of this rule come from the owner | project |
| `Unchanged()` | nothing differs from the version in force or the waiting one | both |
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

**Order.** The checks of text are one method of `TextRules` for each of `Content`, `Project` and `Identity`. Fields go in the order of `Field`. Within one field the number of entries is checked first, then each entry: paths in the order of their text, links in their own order. For one text: length, characters, blank, form of a path. Each check of tables 1 and 4 goes through all links, in their order, before the next check starts. "Not in force" and "applies where the new rule does not" are one check: for each link first `NotInForce`, then `ReachNotCovered`.

An identifier of a project or a kind with a wrong form never reaches a desk: its constructor throws `IllegalArgumentException`.
