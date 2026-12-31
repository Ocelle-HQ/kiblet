---
affected_files: []
cycle_number: 1
mission_slug: kiblet-old-proposals-01MB4SC5
reproduction_command:
reviewed_at: '2026-12-31T02:25:48Z'
reviewer_agent: user
wp_id: WP01
---

# WP01 review (reviewer-renata), lane at 5787b6a

Verdict: REJECT, for one missing shared test. No defect found in the shipped code. 1 blocking, 2 notes.

## Blocking

B1. No test notices a `waiting()` that gives a project a version for another project.
- Promise: contracts/storage.md, "never one that `main` leaves out"; docs/adapters.md says the shared tests check it. Definition of Done, item 1: every promise has a test that a broken store fails.
- Evidence: in `Proposals.WAITING` (kiblet-store-sqlite/src/main/java/dev/ocelle/kiblet/store/sqlite/Proposals.java) `AND proposal.reach IN ('', ?1)` was taken out. The whole module `:kiblet-store-sqlite:test` stayed green (1:40). A fuzz test of my own against `rules()` was red at seed 0, step 4. The same plant in `closedLike` and in `settled` is red in SqliteStoreContractTest.
- Reach: the core refuses such a proposal (`ReachNotAllowed`), so no user can see it today. It matters for the shared tests that adapters rely on.
- Fix, tried:
  1. StoreContract.ofClosedProposalsWithOneDigestARejectedOneComesFirst, after the entry with `proposed(0, 1, 1, same)`:
     `// Its own and waiting, but for another project.`
     `write(byProject(APPLE, 14, proposed(6, 61, 1, content("for banana", IN_BANANA))));`
     With it the plant is red ("waiting() of apple").
  2. BrokenStoresTest.noticesAStoreThatGivesAVersionOfAnotherProject: the words for that test become "version() of apple" (now "version() of banana"). Seen as the only red test of :kiblet-store-tests after step 1; the changed words themselves were not run.

## Notes, not blocking

N1. `newestOfAsker` also counts a version proposed for another project. `firstProposedByAsker` of main counts in the same way, and it only tells a project of its own act. But main's `Sight.proposals()` takes the newest *given* one, so WP02 must not drop a line because of a number that is not given. The core cannot make such a version. Interpretation accepted.
N2. `number` in the index `proposal_by_rule` serves no query: `reach` stands before it, so the owner's ORDER BY number sorts anyway (read from the SQL, not measured). The contract asks for it; leave it or change both.

## Checked

- `./gradlew verify --no-build-cache`, clean clone: green in 3:39 (main 4:25, measured by others).
- Fuzz: 40 histories of up to 60 acts on SQLite, three projects, public and back, versions moved between projects. Each question compared after each act with main's `rules()` (its query is unchanged): versions, facts, order of settled, choice of closedLike. Rows of the three tables compared at the end of each. Green. The other two stores: only by the shared tests and by reading.
- Odd text in a copy (NUL, control characters, unpaired surrogate, U+FEFF, literal \u0000, quote, empty): approved() equals rules().
- 13 plants of my own: 12 red, 1 green (B1).
- Upgrade, -Xmx256m: A 0.3 s, E 1.2 s, D 2.4 s, F 2.0 s. A, D, F: integrity and foreign keys ok, rows of the three tables fit (kinds, paths, links and digests are not in this check; ProposalsTest and UpgradeTest have them).
- D killed with SIGKILL at 7 moments from 0.5 to 2.2 s, each with a journal left: the next start finished the upgrade and the rows fit.
- Main's code on the upgraded D: refused, "layout 4 ... only up to 3", same SHA-256.
- Guards read; the implementer's plants of the 12 triggers were not repeated. Steps for a rule of others: test read, green in verify.
- Changed assertions read: the old guarantees stay. layout-3.sqlite: no path or name of this computer found, not ignored by git.
- Proportion: apart from N2 nothing to take out.
