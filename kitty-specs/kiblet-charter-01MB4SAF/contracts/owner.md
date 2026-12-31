# Contract: addresses of the owner

All need the sign-in of the owner and no fresh proof. An agent gets the usual refusal.

## `GET /owner/projects/{project}/agent-rules?kind=code&kind=docs`

What an agent of this project gets from `get_rules` with these kinds and no files. Works with the add-on off.

- `kinds`: those of the project, sorted. `kindsUsed`: false if kinds were sent and could not be used (not of this project, or more than 50); then all rules are given.
- `items`: in the order of `get_rules`; each has `rule`, `version`, `number`, `priority`, `text`, `reason`, `allProjects`, `kinds`, `paths`, `source` (or `null`) and `links` (only `replaces` and `contradicts`), as this project gets them and in the form of the schema `Version`. A test compares every field with the answer of `get_rules`.
- `leftOut`: `{ "forKinds": n, "asPublic": n }`, for the whole list.
- Pages with `after`, `limit` and `next` as the other long lists. A mark of another project or other kinds is refused (400). The numbers are the same on each page.
- 404 `unknown-project`.

Core: `OwnerDesk.whatAgentsGet(ProjectId, List<String> kinds)` gives `AgentGets`. It calls `Applying.of` with the rules of `Sight.given()`. `asPublic` is the number of rules with a version in force in the view that `Sight` does not give; no other class decides that. Exceptions are not read.

## `GET /owner/charters`

`{ "on": true, "items": [ { "project", "charter", "upToDate", "reason", "since", "atLeast" } ] }`

- With the add-on off: `on` is false and `items` is empty.
- In the order of the settings. `charter` is its name. `reason` is a word of the list in the specification, or `null` if `upToDate` is true.
- `since` is a time. `atLeast` is true if it is only the last start of Kiblet and the state may be older.

## `POST /owner/charters/{project}/attempts`

202 without content. The publication is due at once, as FR-007 says; the request does not wait. A second request before it begins changes nothing. 404 `unknown-charter` if the project is not named or the add-on is off. `unknown-charter` is a new code in the list of `Problem`.
