---
affected_files: []
cycle_number: 1
mission_slug: kiblet-graph-01MBB8TB
reproduction_command:
reviewed_at: '2027-01-02T16:44:52Z'
reviewer_agent: reviewer-renata
wp_id: WP02
---

# Review of WP02: one test is missing, the code is right

## Blocking

**No test sees a feed that cuts its rules in the wrong order, and such a feed loses a rule for good.**
`SqliteFeed.CHANGED` ends in `ORDER BY last`, and `taken` uses the last change of the last rule taken as `upTo`. If the order is any other, a rule with an earlier change can come after the cut. It is then before `upTo`, so no later part has it, and the graph still reaches the newest position. The desk uses its answers.

Put in, each alone, with `SqliteFeedTest`, `SqliteGraphTest` and `SqliteGraphHistoriesTest`: all 64 tests stayed green.

- `ORDER BY min(e.last)`
- `ORDER BY min(p.seq)`
- `ORDER BY p.rule || ''`

Plain `ORDER BY p.rule` fails only the test of the query plan. An adapter of someone else has no such test, and `docs/adapters.md` promises that the shared tests find this. The story of `FeedContract` has no rule whose last change is before the cut but which was made after the rules in front of it.

Fix: one story in `FeedContract`. It passes with SQLite and the store in memory, and fails with each of the three above, and also with `min(e.last) AS last`:

```java
@Test
void rulesComeInTheOrderOfTheirLastChanges() {
    for (var number : List.of(1, 2, 3)) {
        act(proposed(number, number, 1, content("a", IN_APPLE)));
    }
    act(proposed(1, 11, 2, content("b", IN_APPLE)));
    act(proposed(2, 21, 2, content("b", IN_APPLE)));

    var rules = parts(1).stream().flatMap(part -> part.rules().stream()).map(RuleLine::rule).toList();

    assertEquals(List.of(rule(3), rule(1), rule(2)), rules);
}
```

## Not blocking

1. `SqliteFeedTest.aPartLooksAtALimitedNumberOfEntries`: no test has an empty part before the newest. With `isNewest` true for every part without items and rules, all tests stay green. The graph would only stay behind, and the store would answer. Fix: 2,500 entries of one record; the first part is empty and not the newest, the second has the item.
2. `docs/adapters.md`, "With SQLite, a part for 200 rules takes less than 0.1 seconds": the log of this package has 130 to 186 ms for the first part of a process. Say "about", or name the exception.
3. `FeedPosition` says that its numbers are the last entry of the history and of the records; the guide says "Choose yourself what the two numbers mean". Make both say the same.
4. `GraphContract.aRuleCanComeBeforeTheRulesAndTheItemsThatItNames` does not ask `hanging` and `rulesOf` for the item before it has come. `Graph` says that it does not exist for any question. Add both to the first half.
