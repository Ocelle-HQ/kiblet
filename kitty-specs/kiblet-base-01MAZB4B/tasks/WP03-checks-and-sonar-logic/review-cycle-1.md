---
affected_files: []
cycle_number: 1
mission_slug: kiblet-base-01MAZB4B
reproduction_command:
reviewed_at: '2026-12-28T23:16:06Z'
reviewer_agent: reviewer-renata
wp_id: WP03
---

**Issue 1 (blocking): an unpinned action passes when its step has the YAML tag `!!set`.**
`RepositoryRules.checkUses` (RepositoryRules.java:101-114) walks `Map`, `List` and `Object[]`. For `!!set` SnakeYAML returns a `Set` that keeps only the keys, so the value of `uses` is lost and nothing is reported.
Reproduced on a fresh clone with this step in `.github/workflows/ci.yml`:

    - !!set {uses: someone/a@v1}

`./gradlew --offline verify` ends with exit 0. The YAML reader in the public source of the GitHub runner ignores tags on mappings, so it reads this as a normal `uses` step. T012 asks for a finding for any `uses` value at any depth. This is the same kind of gap that the `Object[]` branch closes for `!!pairs`.
Fix: treat a `Set` like `Object[]` (line 111), and add `!!set {uses: someone/action@v1}` to the examples of `anActionThatIsNotPinnedIsFound`. Tried on a scratch copy: the plant turns red and names the file, and the clean repository stays green.

**Issue 2 (not blocking, one line, please take it along): a failure can repeat text of an answer.**
`Json.object` (Json.java:32) catches only `YAMLException`. The answer `{"a": !!float "<text>"}` throws a `NumberFormatException`, and `SonarGate` line 48 prints its message with the text. That contradicts the comment on `Json`. It needs an answer from SonarQube Cloud that is not JSON and repeats the token, so it is very unlikely. Fix: also catch `IllegalArgumentException` there.

No other change is asked for.
