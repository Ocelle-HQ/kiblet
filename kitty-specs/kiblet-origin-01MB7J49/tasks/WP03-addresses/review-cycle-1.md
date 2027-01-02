---
affected_files: []
cycle_number: 1
mission_slug: kiblet-origin-01MB7J49
reproduction_command:
reviewed_at: '2027-01-01T16:24:03Z'
reviewer_agent: claude
wp_id: WP03
---

# WP03, first review: rejected. No wrong answer was found; tests are missing and one sentence of the guide is false

Blocking
- B1 `MapNumbersTest`: the lists of a rule in parts of 1 are compared with nothing left, because the rule that is withdrawn is the same one. Choose other rules, assert that no expected rest is empty, and bound the loop that reads to the end.
- B2 No test over HTTP holds: `link` is null for an item outside the settings; the mark of each list is refused by each other list, also of another rule, another item and another `by`; `upTo` and `isNewest` are right in all nine answers; `priority` and the project's `public`; the end of a part by size for rules and clashes.
- B3 The guide says that the source is all that Kiblet knows of the origin of a rule without items. That is false for an ended rule: say "a current rule", and point to `madeFrom` for an ended one.

To fix with them (guide)
- N1 "the other rules" that come from an item: the list has all of them.
- N2 "as large as its number of rules": name the field. A rule can be in `inForce` and in `waiting`.
- N3 What to do with `inSettings: false` and with `isNewest`; a record of a removed source can show `waits` for good, without a question.
- N4 An ended rule shows its newest version, which can be a rejected one and not the one that was in force.

Accepted
- N5 The decisions of a record do not count for the size of a part. It is bounded.
