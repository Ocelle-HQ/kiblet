# What is in the graph

| Node | Fields |
|---|---|
| `Rule` | `id`, `place` (number of its first version in the history), `isCurrent`. One that is only named by another rule has an `id` and `isCurrent = false` until its own part comes |
| `Version` | `state`, `reach`, `kinds`; only current ones, one or two for a rule |
| `Item` | `id`, `place`, `kind`, `number`, `reach`, `isRead`, `shown` |
| `Project` | `id` |

| Link | From, to | When |
|---|---|---|
| `NOW` | `Rule` to `Version` | the version is in force or waits |
| `COMES_FROM` | `Rule` to `Item` | the link counts as in the overview, and the rule is current |
| `CONTRADICTS` | `Rule` to `Rule` | a current version says it |

- `reach` is the identifier of a project, or empty for all projects.
- `shown` is a number for a source. Which source it is stands only in memory. The store works out `isRead` and the source.
- Names of kinds of work are in it. Texts, titles, addresses, branches, folders, file names and people are not.
- A rule that ends keeps its node with `isCurrent = false` and loses its versions and links. An item never goes.
- A part replaces each rule and item in it as a whole, in one transaction.

## State

| From | Event | To |
|---|---|---|
| off | | stays |
| making | the mark is the newest | complete |
| complete | a change is stored | behind |
| behind | the mark is the newest | complete |
| making, complete, behind | a failure | broken; made new later |
| making, complete, behind | a limit, or a wait that ran out | broken until the next start |
| at the start | a wrong setting, a folder that cannot be used, too little memory, three ends | broken until the next start |
