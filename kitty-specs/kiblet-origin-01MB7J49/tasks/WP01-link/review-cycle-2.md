---
affected_files: []
cycle_number: 2
mission_slug: kiblet-origin-01MB7J49
reproduction_command:
reviewed_at: '2027-01-01T09:22:13Z'
reviewer_agent: claude
wp_id: WP01
---

# WP01, second review: rejected by the leak reviewer, approved by the other one

Blocking
- C1 A refusal of `propose_rule` is still not the same work in every case. Repair as PD-2 and contracts/map.md now say: the answer of the rule is stored with the entry.

To fix with it
- A test with very long standings (many changed headings) that fails if the question reads them.
- A test that fails if the standings of the report and of the newest entry are swapped: reported "whole COUNTS"; newest "whole COUNTS, decision 1 COUNTS, decision 2 WAITS", no report. Expect the refusal.
- The comments about reasons that take longer go away, once they are not true any more. The sizes in the log are corrected.
