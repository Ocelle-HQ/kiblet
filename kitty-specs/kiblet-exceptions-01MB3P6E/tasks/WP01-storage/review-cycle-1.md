---
affected_files: []
cycle_number: 1
mission_slug: kiblet-exceptions-01MB3P6E
reproduction_command:
reviewed_at: '2026-12-30T16:14:00Z'
reviewer_agent: reviewer-renata
wp_id: WP01
---

# WP01 review 1: one gap in the shared tests

The production code (port, SQLite store, layout, Restore) is right; no change is asked there.

## Blocking

1. **"One question reads from one moment" has no test for the owner's three new questions.** The Definition of Done asks that every promise of the port has a test that a broken store fails. Plant: a store whose `OwnerView.exceptions()`, `texts()` and `drift()` are each a question of their own, everything else from one moment. It passes all of `StoreContract` and all of `ExceptionsContract`. So an adapter with this mistake passes the shared tests. The comment at `everythingOneQuestionReadsIsFromOneMoment` ("The other shared tests ask this for the owner") is not true for these three.

   Fix, tried in a copy: a second test in `ExceptionsContract`, for the owner. Read `exceptions()`, let another thread store a request and a drift report, then check that `exceptions()` is as before, `texts()` of the new request is empty and `drift()` is empty; afterwards the request is there. It is green on the store in memory and on SQLite, and red for the plant. Then:
   - `noticesAStoreThatAnswersAQuestionAboutExceptionsFromTwoMoments` expects this test too;
   - correct the comment.

## Not blocking

2. The 15 skipped tests are no hidden gap: if the condition were wrong, `BrokenStoresTest` would be red. The older contracts do it without skipped tests, by one line in `kiblet-store-tests/build.gradle`. That file is not in the owned files: change it only if the orchestrator allows it. Then `@EnabledIf` and `hasAMistake` go. Tried: 40 tests in `BrokenStoresTest`, 0 skipped.
