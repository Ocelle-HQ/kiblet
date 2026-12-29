---
affected_files: []
cycle_number: 1
mission_slug: kiblet-core-01MAZD6S
reproduction_command:
reviewed_at: '2026-12-29T01:20:55Z'
reviewer_agent: reviewer-renata
wp_id: WP01
---

# Review of WP01, round 1: build, model and port

**Verdict: REJECT.** One blocking finding, in a lock file. The Java code is right and its names can stay as they are.

Reviewed: commit `f942812`.

## Blocking

### B-1: The lock file of `kiblet-store-tests` is incomplete, so the module cannot compile a test

- **Where**: `kiblet-store-tests/gradle.lockfile`, lines 5 to 19.
- **What**: it has no entry for `testCompileClasspath` or `testRuntimeClasspath`. `junit-platform-testkit`, `junit-jupiter` and the launcher are missing. T001 asks for strict lock files of all five modules.
- **Evidence**: with one small test class in the module, `./gradlew --offline :kiblet-store-tests:test` fails: "Locking strict mode: Configuration ':kiblet-store-tests:testCompileClasspath' is locked but does not have lock state." `verify` is green only because the module has no test yet. WP02 would fail at its first test.
- **Cause**: `junit-platform-testkit:6.1.3` was not in the local cache. The `dependencies` task then prints `FAILED` beside it, writes no lock for that class path, and still ends with "BUILD SUCCESSFUL". The Activity Log does not mention this.
- **Fix**: first download it, online: `./gradlew :kiblet-store-tests:compileTestJava --write-locks`, repeated if the download fails. Then run the lock command of the README and check that its output holds no `FAILED`. Tried on a copy: only this one lock file changes, a test that uses the test kit compiles and passes, and `verify` stays green.

## Not blocking

- **N-1**: `TextRulesTest`: nothing proves that the number of paths is checked before each path. With the two lines of `TextRules` (37 and 38) swapped, all tests pass. Add a case with 51 paths, one of them bad, that expects `TooMany(PATHS, 50)`.
- **N-2**: `TextRulesTest`, line 34: U+FFFA is not among the examples. Without it in `TextRules`, line 85, all tests pass. Add it to the list.
- **N-3**: `TextRules`, lines 14 to 15, and the comment of the table test name `DerivedCoreProperties.txt` as the source. The ranges were taken from the npm package `@unicode/unicode-16.0.0`, which is generated from it. Say so in the comment.
- **N-4**: `Reason`: only `UnknownKinds` refuses null; the other records accept it. T002 asks for "not null". A null here could only come from a mistake in the core. Add the checks or leave it on purpose.
- **N-5**: The path tests have no example for a backslash or `C:/`. If the interpretation below stays, add both to `acceptsARelativePath`, so that a later change is a decision.

## Interpretations

| Interpretation | Judgement |
|---|---|
| A backslash or a drive prefix (`C:/x`) in a path is accepted | Acceptable. The contract forbids only empty, `.` and `..` parts and a leading `/`. Paths are only kept here; issue 8 matches them. `C:/x` is absolute on Windows, so "relative" is not fully enforced. The check is in `TextRules`, not in a constructor, so it can become stricter without making old history unreadable. The log names only the backslash; add the drive prefix. |
| Repeated identical links are kept | Right. FR-004 makes every difference in links a difference, and exempts only kinds and paths. |
| Act records are nested in `Act` | Fine. Fields and names are those of the contract; later packages write `Act.Proposed`. |
| Open names (`Identity.Kind`, `isPublic`, `value()`, `OneProject(project)`, `Replaces(version, part)` and so on) | Fine. Nothing to rename. |

## What was checked

- **Port and model**: every type of `store-port.md` by name, field, type and order, and the effects of each act: equal. The added null checks and copies fit the contract. All shared and adapter sentences are in the Javadoc.
- **Refusals**: all 23 records of section 5 and the nine values of `Field`, by name, field, type and order: equal. The message of `Refused` holds only the kind of reason.
- **Constructors**: they check null, the form of an identifier, a person as owner, and one state per version in an act. None applies a text rule, a limit or the form of a path.
- **Ignorable characters**: 17 ranges, 4,174 code points. Perl (Unicode 15.0) and Node (Unicode 17.0) both give exactly these ranges. No Unicode 16.0 data was at hand; the same result before and after it makes a difference in 16.0 very unlikely.
- **Characters tried**: U+180E, U+E0001, U+3164 and a lone surrogate are refused. U+200D and U+FE0F are accepted, also as the whole text: FR-006 allows them and `String.isBlank` does not count them as blank. That follows the contract.
- **Order of checks**: as in section 5, for `Content`, `Project` and `Identity`.
- **Planted mistakes**: eleven in a copy; nine made tests fail, among them the four that the Definition of Done names. The two others are N-1 and N-2.
- **Build**: `verify` passes. `sqlite-jdbc` is 3.55.0.0 on both runtime class paths and in the packaged jar, whose manifest has the native access line. `weekly` runs only tagged tests, passes the seed on, shows output, runs again each time, and passes when no test has the tag; `test` leaves them out. The ignore patterns work.
- **Architecture test**: unchanged and green.
- **Scope and proportion**: only owned files and the allowed shared edits. No suppression, no private data. No unneeded class or option.

## For later packages

`Content` turns a missing priority into P0, as asked. A store that loses the priority of a P2 rule would therefore not fail by itself: WP02 needs a P2 example in its contract tests, and WP04 a `NOT NULL` column.
