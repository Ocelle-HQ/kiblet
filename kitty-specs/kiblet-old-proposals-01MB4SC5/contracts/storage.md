# Contract: what the store gives

Only the changes of the port. All else in `ProjectView`, `OwnerView` and their contracts stays. *Own*, *became public* and *order of storing* mean what `VisibleVersion` and `ProjectView` say today.

## What a project can read

`VisibleRule` gets one more fact about the whole rule: `newestOfAsker`, the highest number of a version that the asker proposed, also if that version is not given; empty if there is none. The other facts are about the whole rule as today, so closed versions count in them. `versionsLeftOut` goes; in its place comes `onlyForAsker`: every version of the rule is for the asker's project alone.

Every method below gives `VisibleRule`s with **some** of the versions that `rules()` gives on `main` today, never one that `main` leaves out. The core joins the parts by rule and, within a rule, by the identifier of the version: each version is there once.

| Method | Versions |
|---|---|
| `approved()`, in place of `rules()` | those for the asker or for all projects that ever had a yes. A rule without one is not given. |
| `waiting()` | own, waiting |
| `settled(int most)` | of each rule the newest own version, if it does not wait; the `most` of these that were stored last, the last one first; each in a `VisibleRule` of its own. One in force is among them: a public project may see it as ended |
| `closedLike(String digest)` | at most one: own, rejected or ended, with this digest. Rejected before ended, then the smallest text of the rule's identifier, then the highest number |
| `rule(RuleId)` | of this rule those for the asker or for all projects that ever had a yes, the own ones, and all that are for the asker's project alone; empty if none |
| `version(VersionId)` | this one alone, if `rule()` of its rule gives it; else empty |

- *Rejected* or *ended* in `closedLike` means the stored states `REJECTED` and `OUTDATED`. A later way to end that may be proposed again is left out here, and nowhere else (issue 30).
- **Adapter**: none of these reads the text of a version that it does not give. The facts are read without a text. None passes a row, not even to skip it, of a rule that the project never proposed for, that never had a yes for it or for all projects, and that the call does not name. So the time of a reply does not grow with the proposals of others for other rules. And for a rule or a version of others, with nothing for the asker or for all projects, `rule()` and `version()` take as many steps as for an identifier that does not exist.
- **Digest**: `Content.digest()` in the core, made by `Cause.fingerprint` as for a request for an exception (128 bits), over plain text, reach, sorted kinds and sorted paths, each with its length. *Plain* is today's comparison: line ends made one, white space around it cut off, as `Sight.plain` does it, not `Exceptions`; the pinned test has a text with a no-break space at its end. The store computes it when it stores a proposal. The value is stored, so a test pins it. The core compares the content again.

## What the owner can read

`rules()` and `history()` stay complete. New:

| Method | Gives |
|---|---|
| `approved()` | each rule that ever had a yes, with only the versions that did |
| `rule(RuleId)` | the rule with every version; empty if there is none |
| `now(RuleId)` | the rule with only the versions that wait or are in force, or else the newest; empty if there is none |
| `version(VersionId)` | the rule with this version alone; empty if there is none |
| `waiting(Consumer<Rule>)` | one after the other, each rule with its waiting version alone; in no promised order. **Adapter**: it does not hold them all |

The core joins these in the same way: a rule once, and in it each version once.

## SQLite, layout 4

| Table | Row | Rules |
|---|---|---|
| `proposal` | one for each version, without its texts: version, rule, number, seq, project that proposed (none: the owner), project it is for (empty text: all), digest | only added to |
| `approved_version` | one for each version that had a yes: seq of the version (the key, a number), project it is for (empty text: all), version, and a copy of what it says: text, reason, priority, kinds, paths and links (the last three as JSON) | only added to |
| `waiting_version` | one for each version that waits now: seq of the version (the key, a number), version, project that proposed, project it is for, and the same copy of what it says | a copy, not history: a row goes when the version no longer waits. A trigger refuses to delete it while the newest effect says that it waits, and to change or replace it |

Indexes: `proposal` by (project that proposed, digest), (project that proposed, seq), (rule, project it is for, number) and (project it is for, version); `approved_version` by (project it is for, version); `waiting_version` by project. Here too an empty text stands for all projects. The last two let `rule()` and `version()` look only for the asker and for all projects first, and read the facts only then.

`approved_version` and `waiting_version` are written by triggers on `answer` and `effect`, in the same change: a yes adds a row to the first; the effect `WAITING` adds one to the second, and every other effect takes it out. So no act can forget them. The guard of `waiting_version` still refuses every other way to remove or change a row.

The upgrade fills all three in the transaction of the layout file. The digest needs the core, so `Layout` runs one step in Java in the transaction of layout 4, after its file and before the number of the layout. It reads one version at a time. No table of layout 3 changes.

What an approved or a waiting version says is read from `approved_version` or `waiting_version` alone, by its number. In `version` and `version_link` a look for one identifier also reads the long rows beside it, so each call would take longer with the texts of others. Approved texts are therefore stored twice, and waiting ones as long as they wait; the truth stays in `version`, and a test compares them. All other texts are read from `version` and its three tables as today, for the identifiers that the small tables gave.
