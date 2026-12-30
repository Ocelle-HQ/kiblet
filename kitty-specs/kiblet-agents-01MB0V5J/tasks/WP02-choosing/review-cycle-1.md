---
affected_files: []
cycle_number: 1
mission_slug: kiblet-agents-01MB0V5J
reproduction_command:
reviewed_at: '2026-12-30T02:55:16Z'
reviewer_agent: claude
wp_id: WP02
---

# WP02, review 1: two missing proofs

The code does what the contract says; no change under `src/main` is asked for. Two checks that keep a rule from being lost can be removed while the core's `PathPatternTest`, `ApplyingTest` and `OneCallTest` stay green. Both are repaired with rows in `PathPatternTest.MORE`.

**Issue 1 (blocking): "ends in `/`" of rule 4 has no proof.** With `!path.equals(file) ||` removed from `PathPattern.Target.of`, no test turns red, because every file with a `/` at its end in the tests has a last part without a dot. The pattern `conf.d/x/*.c` is then left out for the file `conf.d/`, the very case that the contract names at its end. Add:
- `yes("conf.d/x/*.c", "conf.d/", "4")`
- `no("conf.d/x/*.c", "conf.d", "4")`

**Issue 2 (blocking): the comma in a brace that is not closed has no proof.** With `commas.peekLast()` instead of `commas.contains(true)`, no test turns red. The rows `{a,b` and `{a,{b,c}` are marked "comma" but match through rules 2 and 7 anyway. The log records this reading as an interpretation, so it needs a row that only it can satisfy. Add:
- `yes("src/{a,b", "other.txt", "comma")`

Show each new row red with the change named above, then green, and put both into the Activity Log.
