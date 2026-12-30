# Contract: the owner's addresses for approving

`openapi/owner.yaml` is extended from this page. Doors, order of checks, shape of refusals and general refusals (401, 400, 404 `not-found`, 422 `bad-identifier`, 429, 5xx) are those of issue 6, `contracts/addresses.md`. "Proof" means a fresh proof is needed; without it 403 `fresh-proof-needed`.

| # | Request | Content | Success | Own refusals | Proof |
|---|---|---|---|---|---|
| 1 | `GET /owner/proposals` | query: `project`, `allProjects=true`, `source`, `proposedBy`, `after`, `limit` | 200: page of *Version* | | |
| 2 | `POST /owner/rejections` | `versions`: 1 to 100 identifiers | 200: `items`: `version`, `rejected`, `problem` (null, or the whole problem that 8 would give) | 422 `too-many` | |
| 3 | `GET /owner/rules` | query: `ended=true`, `project`, `allProjects=true`, `after`, `limit` | 200: page of *Version*: the one in force, or the last one that was | | |
| 4 | `GET /owner/rules/{rule}/versions` | query: `after`, `limit` | 200: page of *Version*, newest first | 404 `unknown-rule` | |
| 5 | `GET /owner/versions/{version}` | | 200: *Look* | 404 `unknown-version` | |
| 6 | `PUT /owner/versions/{version}` | *Write* | 200: *Answered* | 409 `version-exists`, `not-the-version-in-force`, `not-in-force`, `needs-separate-yes`; 404 `unknown-rule`, `unknown-version`, `unknown-project`; 422 `unchanged`, `own-rule`, `reach-not-covered`, `unknown-kinds`, and those for text | **yes** |
| 7 | `PUT /owner/versions/{version}/approval` | `shownPublic` | 200: *Answered* | 404 `unknown-version`; 409 `already-answered`, `not-newest`, `rule-withdrawn`, `rule-replaced`, `not-in-force`, `needs-separate-yes`; 422 `reach-not-covered` | **yes** |
| 8 | `PUT /owner/versions/{version}/rejection` | | 200: *Version* | 404 `unknown-version`; 409 `already-answered`, `not-newest`, `rule-withdrawn`, `rule-replaced` | |
| 9 | `PUT /owner/versions/{version}/withdrawal` | | 200: *Version* | 404 `unknown-version`; 409 `not-the-version-in-force` | |
| 10 | `GET /owner/versions/{version}/public-preview` | | 200: `items` of *Preview* | 404 `unknown-version`; 409 `not-in-force` if it neither waits nor is in force | |
| 11 | `PUT /owner/versions/{version}/public-approval` | | 200: *Answered* | 404 `unknown-version`; 409 `not-in-force` | **yes** |
| 12 | `GET /owner/questions` | query: `after`, `limit` | 200: page of *Question* without `text`, `earlierText` and `seen` | | |
| 13 | `GET /owner/questions/{question}` | | 200: *Question* | 404 `unknown-question` | |
| 14 | `PUT /owner/questions/{question}/accepted` | `seen` | 204 | 404 `unknown-question`; 409 `question-answered`, `record-changed` | **yes** |
| 15 | `PUT /owner/questions/{question}/left-out` | `seen` | 204 | as 14 | |
| 16 | `GET /owner/sources` | | 200: `items`: `name`, `revision`, `readSince`, `failure`, `failingSince`, `messages` (`file`, `reason`) | | |
| 17 | `GET /owner/reports` | query: `after`, `limit` | 200: page of *Report* | | |
| 18 | `PUT /owner/reports/{report}/dealt-with` | | 204 | 404 `unknown-report`: also if a newer one has taken its place, a question holds it back, or its source is no longer configured | |

There is no address that approves more than one version.

## Shapes

**Version**: `id`, `rule`, `number`, `state` (`waiting`, `in-force`, `replaced`, `withdrawn`, `rejected`, `outdated`), `text`, `reason`, `priority`, `allProjects`, `project` (`id`, `name`, `public`; null for all projects), `appliesToPublicProject`, `kinds`, `paths`, `source`, `links`, `proposedBy` (`name`, `agent`), `proposedAt`, `answer` (`approved`, `by`, `at`), `publicApproval` (`by`, `at`), `hiddenCharacters`. `by` is a name. `hiddenCharacters`: the names of the fields with characters that a screen normally does not show: of `text`, `reason`, `source`, `part`, `paths`; empty if there are none. An app shows this before a yes. `appliesToPublicProject`: a project where it applies is public now.

- Every field is always there; what does not exist is `null` or an empty list. Nothing is shortened.
- A **link** has `kind` (`replaces` or `contradicts`), `rule` (null for `replaces`), `version` (null for `contradicts`) and `part` (null: the whole version).

**Look**: `version` (*Version*), `inForce` (the version of the same rule that is in force, or null), `differs` (names of the fields of the content that differ from it; empty if it is null), `ends` (identifiers of the versions of *other* rules that a yes would end now; empty if it does not wait), `others` (the complete *Version* of everything that `ends` and `links` name, and the waiting version of each rule that ends; for a contradicted rule the one in force, else the newest).

**Answered**: `version` (*Version*) and `public` (what 10 gives for this version; empty if it is not in force or not approved for public projects). For a version in force with `appliesToPublicProject: true`, empty means: approved, but not for public projects.

**Write**: `rule` (null for a new rule), `inForce` (the version in force that the owner saw; null if none was), `shownPublic`, and the whole content: `text`, `reason`, `priority`, `kinds`, `paths`, `source` (null if there is none), `links`, and exactly one of `project` (the identifier) and `allProjects: true`. A link has the four fields of *Version*, null where *Version* has null. Only `shownPublic` may be left out, which means `false`; 7 may also come without any request body. Anything else that is missing, or null where no null is named here, is 400. `shownPublic` and `allProjects` are only `true` or `false`; `1`, `"true"` and `""` are 400. So a forgotten field never makes a new rule, a rule for all projects or a whole replacement. 6 and 7 also refuse a field that they do not know, also in a link, with 400; so does 11, which knows none. The file says this at the three addresses and in its part about unknown fields. Their content has at most 262,144 bytes, all other content 16,384.

**Preview**: what a public project gets right after the yes and the approval for public projects. `projects` (identifiers): who gets exactly this. For a rule for one project it is that project; if it is private (`project.public` in *Version*), it would get this if it became public. A project that is private now is named for a rule for all projects too, if it would get something else than a project made later. Empty: a public project made later, if it would get something else than every project named. `rule` (`text`, `reason`, `priority`, `allProjects`, `kinds`, `paths`, `links`, `hiddenCharacters` as in *Version*), `sourceLeftOut`, and `leftOut`: each other link that is left out, with `canAppear`. `true`: it appears without another yes to this version, once the named version, or for `contradicts` a version of that rule that applies there, is in force and approved for public projects. The text of the source is not in it.

**Question**: `id`, `seen` (the entry whose text is shown), `source`, `number`, `title`, `file`, `revision`, `link`, `decisions` (empty: the whole record), `reasons` (`decision`, null for the whole record; `words`; `sentence` of the record that caused it, or null), `since` (first asked), `text`, `earlierText` (null, except when no file gives the record now and a yes gives agents again an earlier text than `text`: then that text), `hiddenCharacters` (of `title`, `text`, `earlierText`). The file names the values of `failure` and of `reason` in 16, as it does for `code`; apps accept new ones. For a record without a file it says: a yes gives agents again only what they had by the last report.

**Report**: `id`, `kind` (`new`, `changed`, `no-longer-counts`), `source`, `number`, `title`, `file`, `revision`, `link`, `decisions` (`number`, null for the whole record; `stands`: `counts`, `not-accepted-yet`, `no-longer-counts`, `waits`, `left-out`; `replacedBy`: numbers of the records; `unclear`: why it was unclear if it counts only by a yes of the owner, otherwise empty: `record`, the number of the one that the sentence is from, or null; `words` and `sentence` as in *Question*), `since`, `text`. If a project has dealt with a report, it stays in this list for the others; a report of a source for one project leaves it.

**Page**: `items`, `next` (null on the last page). `limit` is 1 to 100, 20 if left out. A page ends earlier when its texts pass 1,000,000 characters, but has at least one entry. `after` takes the `next` of the page before; anything else is 400.

- Proposals and rules: by priority, then rule. Versions of a rule: newest first. Questions and reports: by number of the record, then source name.
- `source` matches the beginning of the source text. `proposedBy` is the `nameInHistory` of a key, compared as a whole and only with agents.
- `project` gives only what is for that one project, `allProjects=true` only what is for all projects; both together are 400. `ended=true` gives only rules that were in force and are not any more; without it only rules in force are listed.

## `shownPublic`

`true` says: the owner was shown that this rule is for one project and that this project is public. An app sends it only if that was on the screen; Kiblet cannot check it. Then the yes also approves the version for public projects, in the same step.

| Every version of the rule is for | `shownPublic` | Result |
|---|---|---|
| one project, public now | `true` | approved, and approved for public projects |
| one project, public now | left out or `false` | approved; no public project gets it until 11 |
| anything else: a private project, all projects, or not all the same project | `true` | 409 `needs-separate-yes`; nothing changes |
| anything else | left out or `false` | approved |

## Sent again

A request is a repeat if what it asks for is already stored. Then the reply is the success, with the state as it is now, and nothing is added.

| Request | Already stored when |
|---|---|
| 6 | a version with this identifier was written by the owner, has the same content, and is of the named rule, or the first of its rule if none is named |
| 7 | the version was approved |
| 6 and 7 with `shownPublic: true` | also: it has the approval for public projects |
| 8, 2 | the version was rejected |
| 9 | the version is withdrawn |
| 11 | the version has the approval for public projects |
| 14, 15 | the question has this answer |
| 18 | the owner has marked this report, and none of the reasons for 404 in 18 holds; the core recognises it |

Anything else gets the refusal. `already-answered` carries `answer` and `newest`; `not-newest` carries `newest`; `not-the-version-in-force` carries `inForce`; `not-in-force` and `reach-not-covered` carry `version`; `unknown-kinds` carries `kinds`; `question-answered` carries `yes`, `by` and `at`. An answered question gets `question-answered` also when the record has changed since, so a repeat is recognised before `record-changed`.

The identifier in 6 is a random UUID that the app makes, one for each thing the owner saves, and sends again when it repeats. An identifier of a wrong form in an address is one that does not exist; in 6 it is 400.
