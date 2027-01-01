---
affected_files: []
cycle_number: 1
mission_slug: kiblet-word-search-01MB5D1P
reproduction_command:
reviewed_at: '2026-12-31T19:13:32Z'
reviewer_agent: reviewer-renata
wp_id: WP04
---

# Review of WP04, round 1: changes requested

The speed, the numbers, the equal results and the crash safety are confirmed. What blocks is small.

## Blocking

**B-1. New SonarQube findings.** CI fails on any new one. I ran the Java analyser 8.46 with its "Sonar way" profile on the files of this commit and of the commit before. New here:

- `SearchIndex.java` 263 and 264, S127 (two findings): `end` is declared in the head of the `for` and assigned in the body, so it counts as a loop counter. Declare it in the body, or go over the parts of the text in a plainer way.
- `CharterInServerTest.java` 317, S5838: `assertThat(x.contains(y)).isFalse()`. Use `doesNotContain`.

After the change, measure `propose_rule` short on data A and B once more: this loop reads every hit.

## Not blocking, please do them in the same round

**N-1. No test holds the line that protects a public project.** In `SearchIndex.alike`, "a public one always asks" can go (`if (hadAYes(on, reach))` for all) and all 387 tests of the module stay green. `SearchIndexTest` always has one yes in both databases. A cheap test without a clock: a public project asks as many words with a hidden yes (no permission) as without any yes.

**N-2. A reason in `docs/operating.md` is not true to the numbers.** "A new proposal takes longer with many rules, because Kiblet also looks for those that may look alike." With 3,000 long rules it took about as long on `main` (132 and 136 ms), which does not look for them. The time goes mostly into reading the rules that the project gets. Say that, and that the search adds a little; with 10,000 short rules about a fifth.
