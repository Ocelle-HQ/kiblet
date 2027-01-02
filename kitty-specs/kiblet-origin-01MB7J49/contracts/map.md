# Contract: the link, the port, SQLite, the tool and the addresses

All that is not named here stays. The words are those of [spec.md](../spec.md): item, counting link, current rule, choice, group, clash, held.

## Core

- `core.map.ItemId(UUID)`; `ItemId.ofRecord(SourceKey, int number)` as PD-1. `Item(ItemKind kind, ItemId id)`; `ItemKind` has `RECORD`, and others can come.
- `Act.Proposed` and `Version` get `List<Item> madeFrom`, empty by default, without doubles. The constructors of today stay.
- `ProjectDesk.proposeRule` and `proposeVersion` with a `Limit` get a second form that also takes an `Optional<EntryId> report`. The forms of today stay. Refusal: `UnknownReport`, after all others and before the limit is asked.
- `GroupKey`: `OfReach(Reach)` or `OfKind(Optional<WorkKind>)`, where empty is "no kind". `Choice(Optional<Reach>, Optional<OfKind>)`.
- `Numbers(inForce, waiting, clashes, itemsUsed, Optional<Held> held)`; `Held(items, withoutRule)` is there only if neither the choice nor the group is about a kind of work; "no kind" is about one too.

## Port

`ProjectView.report(Set<SourceKey> among, EntryId id)` gives the last report with this `id` of a record of one of these sources, whether dealt with or not: source, number, identifier, and whether it may be named: what the rule of the core says for the standings of the report and of the newest entry of the record. If there is none, it gives a last report of these sources in its place that does not depend on what was asked; it compares the identifier only for being equal, and looks for both every time. Empty only if the sources have none. So the caller decides on what it gets and then compares the identifier. Rule for adapters: it looks only among these sources, never by `id` alone, does the same work in both cases, and reads no text, no standings and no mark, so that a hidden or held identifier takes as long as one that does not exist. So a store applies the rule when it stores an entry and keeps the answer.

`Optional<Noticed> OwnerView.newest(SourceKey source, int number)` gives the newest entry of a record of this source; empty if there is none. `OwnerView.map(List<SourceKey> configured)` gives a `MapView`. `configured`: the sources of the settings in their order.

| `MapView` | Gives | Order |
|---|---|---|
| `position()` | the number of the newest change that the answers contain, and whether there is none after it | |
| `groups(choice, by, after, most)` | the numbers of the choice, and a part of its groups, by reach or by kind, each with its numbers | "all projects" first, then the projects by identifier; "no kind" first, then the kinds by name |
| `connections(choice, by, after, most)` | pairs of groups with shared items or clashes, and both numbers; the first key of a pair is the smaller one | by the first key, then by the second |
| `rules(choice, after, most)` | rules, each with its numbers of items and clashes | the rule whose first version came last is first |
| `rule(rule)` | the same for one rule, also if it has ended; none if there is no such rule | |
| `itemsOf(rule, after, most)` | items | the item whose first entry came last is first |
| `clashesOf(rule, after, most)` | the other rule with its numbers, and who says it: this one, the other or both | as `rules` |
| `itemsWithoutRule(reach, kind, after, most)` | items | as `itemsOf` |
| `item(id)`, `rulesOf(id, after, most)` | one item; its rules | as `rules` |

Every item of `madeFrom` is of a record that has an entry; the core sees to that. A store may refuse an act with another item, and never drops a link without a word.

The values, nested in `MapView`: `enum By {REACH, KIND}`; `Position(long upTo, boolean isNewest)`; `Group(GroupKey key, Numbers numbers)`; `Groups(Numbers total, List<Group> part)`; `PairKey(GroupKey first, GroupKey second)`, which is also the `after` of `connections`; `Pair(PairKey key, int itemsUsed, int clashes)`; `RuleCounts(RuleId rule, int itemsUsed, int clashes)`; `ItemRow(Item item, int number, SourceKey shownFrom, boolean inSettings, int rules)`; `Clash(RuleCounts other, SaidBy saidBy)` with `enum SaidBy {THIS, OTHER, BOTH}`. Each `after` is an `Optional`, `most` an `int`; `itemsWithoutRule` takes an `Optional<Reach>` and an `Optional<ItemKind>`.

- `after` is the key or identifier of the last entry of the part before. One that is not in the list any more keeps its place in the order, so nothing comes twice and nothing that was there all the time is left out. For rules and items, an identifier that never existed gives an empty part. A key of a group has its place in the order whether it exists or not.
- An item is given as kind, identifier, number, the `SourceKey` of the source that it is shown from, whether a configured source reads its place, and how many rules come from it. The source is the first configured one that reads the place and has the record, or else the one whose entry was added last.
- Keys are compared by code point.
- A group by reach comes for each project that exists, each that a configured source or a held item names, and "all projects". A group by kind comes only with a number that is not 0.
- By reach goes only with a choice without a reach, and by kind only with a choice without a kind of work; "no kind" is one too. Anything else is an `IllegalArgumentException`.
- `position` is the sum of the entries of the history and those about records. It does not move with the settings.

## Shared tests and the example

`MapHistories` are random histories of their own, in which acts with links, readings, answers, new names of sources and changes of `configured` happen. After some steps and at the end every question is asked and compared with `PlainCount`. `core.map.Tally` does the counting for who wants it. `MadeUp` in the shared tests makes data of any size from a seed, as acts and entries, so that every store can take it. `docs/adapters.md` lists all new methods.

## SQLite, layout 6

| Table | Row | Rules |
|---|---|---|
| `item` | `seq INTEGER PRIMARY KEY`, `id TEXT UNIQUE`, `kind`, `place` (the first `source` row with these files and this project), `number`; `UNIQUE (place, number)` | strict, only added to, three triggers |
| `version_item` | `version`, `item` (the `seq`), primary key both, without row numbers; index by item | the same |

Index `record_entry_by_report` on `record_entry (source, id, number, report) WHERE report IS NOT NULL`, so that no row is read, which would show how long its text is. A table `record_offer` has for an entry whether the last report of its record may be named after it: a row for each entry added from now on whose record has a report, and for the newest entry of each such record from before. Like the others it is only added to, with three triggers. The query for a report names it with `INDEXED BY`: without that SQLite can take the unique index on `id`, which finds the row of a hidden report.

An entry about a record adds the row of its item in the same transaction if there is none: looked up first, because the triggers refuse a replacement. The upgrade adds one row for each place and number, also if several rows of `source` have that place, in the order of the first entry over all of them, from `record_entry_by_record` alone, which has no text. `readVersions` reads the links only on the paths of the owner, as it does for the search words, so `get_rules` runs no new statement.

## Tool `propose_rule`

Argument `report`, a text, not required. Description: *The identifier of the report that this rule comes from, if any.* Refusal: "Nothing was stored." and the words that `record_done` uses for an unknown report. The answer to a stored proposal does not change. Every text that was sent, also an empty one, reaches the core as an identifier: one that is none becomes `00000000-0000-0000-0000-000000000000`. It never gets the words for other identifiers, and never counts as no report.

## Addresses

All `GET`, signed-in owner only, no fresh proof. Choice: `project=<id>` or `allProjects=true`, and `kind=<name>` or `noKind=true`; both of a pair, or a value that is not allowed, is `bad-request`. A project or kind that nothing names gives zeros, and an empty list except where every project comes. `by` missing or another word, `by=project` with `project` or `allProjects`, and `by=kind` with `kind` or `noKind`, is `bad-request`. An unknown rule is `unknown-rule`, an unknown item `unknown-item`, both 404, also at the addresses below them and for a text that is no identifier. Every field is always there: what does not apply is `null`. `after` and `limit` (1 to 100) as in the other lists; `next` is made from the key of the last entry only. Every answer has `upTo` (the number of FR-012) and `isNewest`.

| Address | Answer |
|---|---|
| `/owner/map/groups?by=project\|kind` and a choice | `total`, and `items` of `{group, numbers}` |
| `/owner/map/connections?by=…` and a choice | `items` of `{first, second, itemsUsed, clashes}` |
| `/owner/map/rules` and a choice | rule summaries |
| `/owner/map/rules/{rule}` | one rule summary |
| `/owner/map/rules/{rule}/items` | item summaries |
| `/owner/map/rules/{rule}/clashes` | `{rule: summary, saidBy: this\|other\|both}` |
| `/owner/map/items-without-rule` with `project=`, `allProjects=true` or neither, and `itemKind=` (only `record` today; without it, all kinds) | item summaries |
| `/owner/map/items/{item}` | one item summary |
| `/owner/map/items/{item}/rules` | rule summaries |

- **A group** always has five fields: `by` (`project` or `kind`), `allProjects`, `project`, `exists`, `kind`. By project: `kind` is `null`; for all projects `allProjects` and `exists` are `true` and `project` is `null`. By kind: `allProjects`, `project` and `exists` are `null`, and `kind` is `null` for "no kind".
- **Rule summary**: `rule`, `isCurrent`, `itemsUsed`, `clashes`, `versions`: those in force and waiting, or else the newest, each with `id`, `number`, `state`, `priority`, `allProjects`, `project`, `kinds` and `hiddenCharacters` as in `Version`, `textBeginning` and `sourceBeginning` (200 code points, never half a character; the second is `null` without a source), and `textIsCut` and `sourceIsCut`.
- **Item summary**: `kind`, `item`, `rules` (how many), and a part `record`, `null` for other kinds: `number`, `source`, `inSettings`, `title`, `file`, `link` (made by the first source in the settings that reads the place, also if the item is shown from an entry under another name; `null` if none reads it), `decisions` as in `/owner/reports`, `revision`, and `text`, which is `null` in lists: only `/owner/map/items/{item}` gives it.
- `total` and `numbers`: `inForce`, `waiting`, `clashes`, `itemsUsed`, `itemsHeld`, `itemsWithoutRule`; the last two are `null` where `Held` is not there.
- `Version` gets `madeFrom`: a list of `{kind, item}`.
- The interface file has the section "How things are counted", and says that new values of `kind` of an item can come.
