---
affected_files: []
cycle_number: 1
mission_slug: kiblet-approval-01MB0TRN
reproduction_command:
reviewed_at: '2026-12-30T03:35:37Z'
reviewer_agent: user
wp_id: WP04
---

# WP04 review: changes needed

What the owner sees is right and complete: every part of Content, Look and Preview was compared with the file on a running server. Three things to do.

1. **A mark of another list hides what waits (blocking).** The file says of `after`: "The `next` of the page before. Anything else is 400." `Page.Place.of` takes any number and text. The `next` of `/owner/proposals`, sent to `/owner/rules/{rule}/versions`, gives 200 with no items although the rule has five versions; the mark `1 zzz` on proposals gives 200, `items: []`, `next: null` with six waiting. The app then shows "nothing waits". Also taken: `+1 a`, `-0 a`, an Arabic digit, bytes that are not UTF-8, 3,000 characters.
   Do: put the list (address, and rule for the versions; best also the filters) into the mark and refuse another one; accept only the form that `mark()` writes (encode again and compare). A made-up mark in exactly the right form cannot be told apart without a signature; that is fine. Tests: a mark of each list on another one; the forms above.
2. **An identifier of a wrong form opens a version (blocking).** The file says that it is 404. `UUID.fromString` fills up and cuts: with version `0a1b2c3d-0000-4000-8000-0000000000df`, `a1b2c3d-0-4000-8000-0000000000df` and `f0a1b2c3d-0-4000-8000-0000000000df` give 200. The same code is in `RuleAddresses`. WP05 builds its writing addresses on it.
   Do: one shared method that also compares `toString()` with what was sent, ignoring case, as `KeyAddresses` does. Test both forms with an identifier that has a leading zero.
3. **Facts that no test guards (needed with this round).** All of these planted at once leave the whole server suite green:
   - `appliesToPublicProject` always false for a rule for all projects
   - `part` of a whole replacement `""` instead of `null`
   - `kinds` of a preview always empty
   - `canAppear` always true
   - the preview entry without a project dropped
   - the size of a version counted as 0 in `VersionBody.page` (also: only `text` counted), so no real list ends at 1,000,000 characters

Notes, not blocking: `limit` takes `+5` and Arabic digits; `allPages` in `WithRules` has no bound, so a mark that repeats an entry hangs `verify` instead of failing.
