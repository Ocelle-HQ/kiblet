---
affected_files: []
cycle_number: 1
mission_slug: kiblet-approval-01MB0TRN
reproduction_command:
reviewed_at: '2026-12-30T01:46:44Z'
reviewer_agent: user
wp_id: WP02
---

The code at df90dfb is correct against the contract that it was written for. The contract changed at c137151 (01:37 UTC), during the review. Two parts of the current contract are missing.

**Issue 1**: `Preview.whoGets` leaves private projects out of the preview of a rule for all projects. contracts/core.md and `openapi/owner.yaml` now say: each project that is private now is named too, if it would get something else than a project made later if it became public. Add this, with an example for both sides (a link to a version for that private project: named; the same result as a later project: not named). `ApprovalSteps.compare` expects only the public projects for a rule for all projects and has to compare the private ones too, on the copy.

**Issue 2**: `HiddenCharacters` (FR-023, T007, end of contracts/core.md) does not exist. Add it, with a test for each sentence and for each character that `TextRules` accepts though a screen does not show it (U+200C, U+200D, U+FE0E, U+FE0F).

Everything else is accepted and does not have to change. Notes, not blocking:
- `Kiblet.forOwner(by, null)`: no test is red when the null check is taken out.
- `FIXED_SEED` 3 is a good choice for this generator. If issue 8 needs another change, take 120 histories instead of 60 rather than only another seed.
