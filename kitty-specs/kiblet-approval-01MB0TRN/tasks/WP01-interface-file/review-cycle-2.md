---
affected_files: []
cycle_number: 2
mission_slug: kiblet-approval-01MB0TRN
reproduction_command:
reviewed_at: '2026-12-30T01:18:22Z'
reviewer_agent: user
wp_id: WP01
---

# WP01, review 2: three sentences to correct, only in `openapi/owner.yaml`

All points of review 1 are done. The checks and the tests that read the file are green. Three sentences are not true:

**1. `Write`, limit of `links`.** "`kinds`, `paths` and `links` 50 entries each" is wrong if there is a source: the core keeps the source as a link, so 50 links and a source are refused with `too-many`, `field: links`, `limit: 50` (tried on `TextRules`). 49 links and a source pass. Say: `kinds` and `paths` 50 entries each, `links` 50, or 49 with a `source`. (The mistake came from review 1.)

**2. `GET /owner/versions/{version}`.** "No other field warns the owner: what a yes touches is in ..." leaves out `inForce`. A yes also ends that version, and `ends` names only versions of other rules. Add `inForce` to the list and say that a yes ends it.

**3. `shownPublic`.** "they get fewer links" is not always so: a link whose target is approved for public projects is given. Say "and can get fewer links".

Not blocking: wrap the lines that are now much longer than the others (the text on 503, the last paragraph of `PUT /owner/versions/{version}`, its 409, "Of several filters all").
