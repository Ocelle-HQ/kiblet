---
affected_files: []
cycle_number: 1
mission_slug: kiblet-approval-01MB0TRN
reproduction_command:
reviewed_at: '2026-12-30T01:12:58Z'
reviewer_agent: user
wp_id: WP01
---

# WP01, review 1: changes needed, only in `openapi/owner.yaml`

The tests, `Doors` and the structure of the file are good: `verify` is green and all nine planted mistakes were caught. Nothing in Java has to change.

## Blocking: false or missing statements

**1. Address 2, an identifier of a wrong form.** The file says 422 `bad-identifier` and nothing is rejected. WP05 T021 says "A wrong form is an unknown version", so the server will answer 200 with an item `unknown-version` and reject the others. The schema would also refuse that answer, because `version` of an item has `format: uuid`. Fix: remove the example `bad-identifier` from the 422, say in the description that an identifier of a wrong form is an unknown version, and take `format: uuid` away from `versions` in the content and from `version` in `Rejections`. (The general rule of the contract, 422 for a wrong form in the content, points the other way. If the orchestrator prefers that, the line in T021 changes instead and the file stays. One of the two must change now.)

**2. Address 6, `version-exists`.** "The identifier is taken by something else" is false in one case of the table *Sent again*: the same version is stored, but the request has `shownPublic: true` and the version has no approval for public projects. Say both cases, and that `/public-approval` is the way on in the second.

**3. Address 7, `already-answered`.** The example has `answer.approved: true`, so it looks as if a repeated yes were refused. A repeated yes is a success. The example must have `approved: false`. Say when `true` can come: only with `shownPublic: true` for a version approved without the approval for public projects; then use `/public-approval`. The example at address 8 is right.

**4. An identifier of a wrong form in an address.** The contract says that it is one that does not exist. The file says only the exception (400 at address 6). Say the rule once: 404 with the `unknown-...` code of the address.

**5. Filters.** An unknown `project` gives an empty page (WP04 T014); the file has only "a parameter is not as described: 400". Several filters together: all must hold. Both sentences are missing.

**6. `false` for `allProjects` and `ended`.** The schemas allow it and the text does not say what it does.
- *Write*: the contract counts only `allProjects: true` as the other choice and names `false` as a value, so `project` with `allProjects: false` is allowed. The schema is right; the text "leave the other out" leaves it open. Say: `allProjects: false` beside `project` is the same as leaving it out; alone it is 400.
- Query: say that `false` is the same as leaving it out, and that `project` together with `allProjects=true` is 400.

## Not blocking, please take along

- *Write* has no limits, unlike the content for projects. Say them in the descriptions: `text`, `reason`, `source`, `part` and each path 10,000 characters (code points); `kinds`, `paths` and `links` 50 entries each; all text together 40,000 UTF-16 units.
- `kinds` and `paths` have no order: they can come back in another order than they were sent. `links` keep theirs.
