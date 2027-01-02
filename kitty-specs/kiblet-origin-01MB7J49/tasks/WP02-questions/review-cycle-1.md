---
affected_files: []
cycle_number: 1
mission_slug: kiblet-origin-01MB7J49
reproduction_command:
reviewed_at: '2027-01-01T13:57:23Z'
reviewer_agent: claude
wp_id: WP02
---

# WP02, first review: rejected. The counting is right; the shared tests let wrong stores pass

Blocking
- B1 `MapHistories.inParts`: no test notices a store that ignores `most`. Also assert that no part is larger than `most`.
- B2 Promises of `MapView` marked "Shared" that no shared test holds:
  - an unknown `after` in `itemsOf`, `clashesOf` and `rulesOf` gives an empty part;
  - `after` an entry that has left the list keeps its place, in `clashesOf`, `itemsOf` and `rulesOf`;
  - names in the order that the contract says, also with a hyphen (kinds "a-c" and "ab");
  - `connections` refuses a key of the other sort.

To fix with them
- N1 `Tally.connections` sorts the places of both rules again for each clash: keep them once for each rule.
- N2 `map` belongs into the test that one answer comes from one moment (`StoreContract`).
- N3 A story with ten versions or more: version 10 is newer than version 9.
- N4 `BrokenStoresTest`: the sentence "Gradle runs this class too" and the branch for it are out of date, and so is the log.
- N5 `MapView.groups`: "has a current version".
- N6 One sentence: what a `MapView` shows of something added in the same change after it was asked for.
