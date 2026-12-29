---
affected_files: []
cycle_number: 1
mission_slug: kiblet-adapter-01MAZQHC
reproduction_command:
reviewed_at: '2026-12-29T09:27:37Z'
reviewer_agent: reviewer-renata
wp_id: WP03
---

# WP03 review: changes requested

The page was followed literally from an empty folder with a clone of the lane: it works. A second adapter with its own package, settings and libraries showed two mistakes in the page's `build.gradle`. Both hit an author at the first real change.

## Blocking

**1. The folder can hold another version of a library than the one that was compiled and tested.**
The kit's version list reaches `compileClasspath` and `testRuntimeClasspath`, but not `runtimeClasspath`, from which `adapterFolder` copies. The list has versions for many common drivers and pools. With the page's build file and

    implementation 'com.zaxxer:HikariCP:6.3.0'
    implementation 'com.h2database:h2:2.3.232'

the build compiles and tests with HikariCP 7.1.0 and H2 2.5.252, and packs HikariCP 6.3.0 and H2 2.3.232. A test prints `2.5.252`, the server with the packed folder `2.3.232`. Nothing warns. So the shared tests prove another adapter than the one that runs, and the sentence "Other libraries are `implementation` with a version" is not true as written.

Tried and working: `java { consistentResolution { useCompileClasspathVersions() } }`. Then the packed versions are the tested ones. The list's version still wins over the author's, so the page must say so, and how to keep one's own: `'com.h2database:h2:2.3.232!!'` was then compiled, tested and packed as 2.3.232. The `!!` alone is not enough: libraries without it still differ.

**2. A server library used in the store breaks all tests.**
`slf4j-api` is `compileOnly`, so the tests do not have it. One log line in the constructor of `ExampleStore` gives `NoClassDefFoundError: org/slf4j/LoggerFactory` in 18 of 18 tests. The page's own code hides this, because only `AcmeAdapter` logs and no test opens it. PD-7 says that such a library is also `testImplementation` if the tests need it; the page does not. Add `testImplementation 'org.slf4j:slf4j-api'` to the build file and the rule to "Libraries". Tried: 18 of 18 pass, and the folder still holds only the adapter's jar.

Repeat walk 2 with a library that is in the kit's version list, and compare the version in the test with the one in the folder.

## Please fix in the same round (not blocking alone)

3. `docs/operating.md`, "Where the data is": the new paragraph says the data is elsewhere, and the next sentence says "All data is in one file". Put the default first and limit it, for example "Without a storage adapter, all data is in one file", then the adapter paragraph. "Status" in `README.md` ("It keeps its data in one file") needs "by default" too.
4. "Run an adapter" does not tell the operator that a new Kiblet needs a new build of the adapter. It stands only in the author's half. Add it to the upgrade paragraph.
5. `newPlace()`: `StoreContract` closes the first store before it opens the second. Say so. Otherwise an author whose `open` refuses a second server, as the last row of the table asks, expects the tests to fail. Say also that the random histories call `newPlace()` from several threads.
6. Say what to change for a package of one's own: the folders, the `package` line of every copied file and test, and the line in the service file.
7. The last paragraph is not right for `kiblet.adapters`: with `kiblet.store=acme`, a mistyped folder setting is refused, and SQLite is not used. Limit the sentence about SQLite to `kiblet.store`.

## Could be left out

The row `The server file cannot be read`, and the `seed` lines of the build file together with the sentence on `-Pseed`. Optional.

## Checked and right

- Walk 1: 16 + 2 tests pass; the server starts with `acme` by argument, environment and settings file, and makes no `kiblet.db`.
- Messages seen on the real server and as on the page: unknown name with and without folder, missing folder, empty folder value, unusable file name, damaged jar, one adapter in two jars, `${...}`, adapter that cannot open. The others were compared with the code.
- The promise table agrees with `Store`, `OwnerView` and `ProjectView`, and the "shared tests" rows with the tests.
- `verify` passes: 683 tests, no failure or skip. Only the three owned files changed; no code, no assertion; nothing unfit for a public repository.

Anti-pattern checklist: 1 to 3 N/A (no code), 4 FAIL (FR-015: the packaging instructions, findings 1 and 2), 5 PASS, 6 PASS, 7 N/A (owned by this package alone), 8 N/A.
