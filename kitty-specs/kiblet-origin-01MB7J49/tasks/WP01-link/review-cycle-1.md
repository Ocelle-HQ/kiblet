---
affected_files: []
cycle_number: 1
mission_slug: kiblet-origin-01MB7J49
reproduction_command:
reviewed_at: '2027-01-01T08:26:49Z'
reviewer_agent: claude
wp_id: WP01
---

# WP01, first review: rejected

Blocking
- B1 `Items.PLACE`: no test turns red when the address or the branch is not compared. Add to `ItemsTest` a source with another address and one with another branch, each with number 1, for the entry path and for the upgrade.
- B2 A refusal of `propose_rule` is not the same work for every report. Repair as PD-2 and contracts/map.md now say.
- B3 No test sees a leak in time that the core makes. In `MadeFromTest` compare the whole list of questions to the store for each hidden or held report with that of a made-up one; add the held report to `ProjectQuestionTest`.

To fix with them
- An answer of the owner that brings a new number writes an item (`ItemsTest`).
- A hidden identifier in upper case gets the same answer (test).
- `ItemId`: say that the UUID has no namespace; line over 120 characters.
- `ProjectDesk`: the class comment goes back to what it said before about time.
- `ItemsTest`: the comment "would take minutes" does not fit the numbers.
- `docs/adapters.md`, old build: "every new proposal that names a report", not "every propose_rule": a repeat does not fail.
- `Proposals`: the join of `Items.LINKS` is written twice.
- Log: `record_done` does not do the same today; correct the sentence. Name the planted fault that stayed green in `OtherProjectTest` and the test that catches it.
