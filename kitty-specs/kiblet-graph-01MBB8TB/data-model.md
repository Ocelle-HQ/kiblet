# What is in the graph

| Node | Fields |
|---|---|
| `Rule` | `id`, `place` (number of its first version in the history), `isCurrent`. |
| `Version` | `state`, `reach`, `kinds`; only current ones, one or two for a rule |
| `Item` | `id`, `place`, `kind`, `number`, `reach`, `isRead`, `shown` |
| `Project` | `id` |

| Link | From, to | When |
|---|---|---|
| `NOW` | `Rule` to `Version` | the version is in force or waits |
| `COMES_FROM` | `Rule` to `Item` | the link counts as in the overview, and the rule is current |
| `CONTRADICTS` | `Rule` to `Rule` | a current version says it |
| `REPLACES_PART` | `Rule` to `Rule` | a current version replaces a part of a version of the other one |

- `reach` is the identifier of a project, or empty for all projects.
- `shown` is a number for a source. Which source it is stands only in memory. The store works out `isRead` and the source.
- Names of kinds of work are in it. Texts, titles, addresses, branches, folders, file names and people are not.
- A link belongs to the node at which it starts. A rule in a part replaces its fields, its versions and the links that start at it, never those that point to it. An item in a part replaces its fields. All in one transaction.
- A rule that ends keeps its node and the links that point to it. No node of a rule or item goes.
- A link to a rule or item that has not come yet makes it with its `id` alone. A node without `place` does not exist for any question, also as `after`.

## State

| From | Event | To |
|---|---|---|
| off | | stays |
| making | the position is the newest | complete |
| complete | a change is stored, also while the last part is put | behind |
| behind | the position is the newest | complete |
| making, complete, behind | a failure | broken; made new later |
| making, complete, behind | a limit, or a lack of memory | broken until the next start or the owner's wish |
| making, complete, behind | a call that does not come back | broken until the next start |
| at the start | a folder that cannot be used, three ends | broken until the next start or the owner's wish; after three ends, a start after an orderly stop |
| at the start | a wrong setting, a heap that is too small | broken until the next start |
| broken, unless only a new start helps | the time of the next try, or the owner's wish | making |
