# Contract: proposals of a project

Additions to [rules.md](../../kiblet-core-01MAZD6S/contracts/rules.md) and [store-port.md](../../kiblet-core-01MAZD6S/contracts/store-port.md) of the core mission. That text is changed with the code.

## 1. Whose proposal

`VisibleVersion.proposedByAsker` and `VisibleRule.firstProposedByAsker` keep their names and types. New meaning, for both:

> The entry that added the version has this project as asker. If the project is public now, it is also an entry after the newest one that made the project public: `ProjectMade` with public, or `ProjectChanged` from private to public. A change that leaves it public does not count. The order of entries decides, not their time.

| Sequence | The proposal is the project's |
|---|---|
| private, propose | yes |
| private, propose, public | no |
| public, propose | yes |
| public, propose, renamed or other kinds | yes |
| private, public, propose, private, propose | both |
| private, public, propose, private, public | no |

So `ProjectDesk` treats an older proposal like that of a stranger: no name, no repeat, no link to it. It stays in the view with this fact false. A version that is in force with a permission is given as before.

## 2. The state that a project sees

One method in the core, for a proposal of the project; the first row that fits:

| The version | Shown |
|---|---|
| waits | *waiting* |
| was rejected | *rejected* |
| is in force, and the project gets it | *approved* |
| got a yes, the project is public, there is no permission, and the project can know of no version of the rule that is or was in force | *waiting* |
| anything else | *ended* |

"Can know of" is the set that the core already uses for links: a version in view that is or was in force and, for a public project, has a permission.

## 3. Proposing

`ProjectDesk.proposeRule(Content, Limit)` and `proposeVersion(RuleId, Content, Limit)`. `Limit` is an interface of the core with one method, `count(Identity by, Optional<RuleId> newVersionOf)`. The core calls it once, just before it stores, inside the change. What it throws stops the change and reaches the caller as it is. The methods without a limit stay and give a `Proposal` as today; for a repeat it is the one that was there.

`Proposal` and `OwnerDesk` do not change.

The two methods with a limit give `OwnProposal(rule, version, number, content, state, stored)`. The content is what the project may see of it. `stored` is false if the same proposal was there.

Order:

1. Table 1 of rules.md, rows 1 to 4, and the size of the whole (section 4).
2. The same proposal, as the spec says under FR-009. Before the comparison, in text and reason of both sides, CRLF becomes LF and what Java's `strip()` cuts is cut. All else is compared as it is. The stored text is never changed. Among equal matches in one state: the first by the text of the rule identifier, then the highest number.
3. Table 1, rows 5 to 7, and table 4.
4. How much of the project is not approved (section 5).
5. The limit.
6. The entry.

For a project `Unchanged` is no longer possible: it becomes an answer with `stored` false. For the owner nothing changes.

| Sequence for one project | Answer to the last | Entries |
|---|---|---|
| X, X | X, waiting | 1 |
| X, X with another reason or source | X, waiting | 1 |
| X, no, X | X, rejected | 2 |
| X, yes, X | the rule that it gets | 2 |
| X, the owner changes it to Y with a yes, X as a new rule | X, ended | no new one |
| X, the owner changes it to Y with a yes, X as a new version | X, ended; Y stays in force | no new one |
| X, version Y of it by the project, X as a new rule | X, ended | no new one |
| X, yes, withdrawn, X | X, ended | no new one |
| a person's own X waits, X | stored as new | 1 more |
| private, X, public, X | stored as new | 1 more |
| 20 times X at once | one stored, 19 not | 1 |

`ProjectDesk.proposals()` gives `List<OwnProposal>`, with `stored` false: for each rule the newest proposal of the project, sorted by the state as shown (waiting, approved, rejected, ended), then priority, then the text of the rule identifier. A public project gets the content without its source and without links that it may not see.

## 4. Size of the whole

Text, reason, source, kinds, paths and parts of links have together at most 40,000 `char`s. Checked after the single fields, in `TextRules.check(Content)`, so for the owner too. Refusal: `ProposalTooLong(int limit)`. Rules that are stored are never checked again: they can be read, answered, given and backed up as before.

Why 40,000: JSON needs at most 6 bytes for one `char`, so 240,000. With 50 links and the names of the fields that is about 243,300 bytes, less than the 262,144 of a request. A test builds the worst case and measures it.

## 5. How much is not approved

The `char`s of all versions that are the project's (section 1) and whose state as shown (section 2) is not *approved*, counted as in section 4 and together with the new one, are at most 5,000,000. Refusal: `TooMuchNotApproved(int limit)`. Judged in the change that stores, also without a `Limit`.

| What happens | Room for the project |
|---|---|
| an approval that the project sees | more |
| a rejection, a newer version | the same |
| an approved version of the project is replaced or withdrawn | less; what is stored stays |
| the project becomes public | all of it, until it is private again |
| a yes that is hidden from a public project | the same, so that the refusal does not tell it |
| a proposal of a person or of another project | the same |

It is only for projects. The owner can always propose and approve.

Why: each call of each project reads all versions for all projects, also those that do not count, and nothing removes them. Without this, one key could fill the memory of the server in some weeks.
