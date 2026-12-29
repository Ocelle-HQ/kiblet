# Pre-merge squad: report only, no serious mistake left

Every work package had an independent review before. The squad read the whole change.

| Seat | Model | Result |
|---|---|---|
| P1 code (reviewer-renata) | sonnet | 3 findings: 1 sev2, 2 sev1 |
| P2 build and CI (architect-alphonso) | sonnet | 1 finding: sev1 |
| P3 acceptance and public text (lexical-larry) | sonnet | 4 findings: 3 sev2, 1 sev1 |
| Fixes | opus and the author of the guide | 7 fixed, 1 kept as it is |
| Check of the fixes (reviewer-renata) | opus | all verified, `verify` green |

**Changes that followed**

- `KibletServer` ends the process after every failed start. Before, a port in use together with a thread left by an adapter kept it alive. `AdapterJarTest` has a case for it, red with the old code. Twelve failing starts show the same messages as before.
- The adapter kit also holds the source jars, because the comments of the port are its contract.
- The guide says that every way Spring Boot takes a setting counts, and what `--debug` shows.
- The contract of the messages names two refusals that were missing there; two sentences that were no longer true are gone.

**From the review of the guide, which was sent back once**: with the build file of the page, a library could be tested in one version and packed in another; and a store that uses the server's logging library failed all shared tests. Both are fixed and were tried with an adapter with its own package, settings and libraries.

**Kept**: Kiblet's version stands in the example and in the guide. A new version turns `verify` red through the example; whoever changes it also changes the guide.

**Not proven**: other systems than Linux; building an adapter with an empty Gradle cache.

**Operator decisions**: none needed.
