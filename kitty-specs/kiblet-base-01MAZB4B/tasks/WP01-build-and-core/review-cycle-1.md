---
affected_files: []
cycle_number: 1
mission_slug: kiblet-base-01MAZB4B
reproduction_command:
reviewed_at: '2026-12-28T22:50:15Z'
reviewer_agent: claude (reviewer-renata)
wp_id: WP01
---

# Review of WP01: changes requested

**Issue 1 (blocking): the architecture rule does not see every production class of the core.**
`kiblet-core/src/test/java/dev/ocelle/kiblet/core/CoreArchitectureTest.java:42-44` imports only the package `dev.ocelle.kiblet.core`. A class in `kiblet-core/src/main/java` with another package is never checked. FR-003 and FR-007 are about the core module, and T006 asks for the production classes, chosen by location.

Reproduced on a scratch copy: `dev.ocelle.kiblet.storage.Store` in the core's main sources, which calls `Files.readString`, plus a test that covers it. `./gradlew verify`: `BUILD SUCCESSFUL`.

Fix: import the folder of the main classes instead of a package name, and drop the import option, which is then not needed:

    ONLY_PURE_JAVA.check(new ClassFileImporter()
            .importUrl(ProjectId.class.getProtectionDomain().getCodeSource().getLocation()));

Tried: `verify` is green without the plant. With it, `theCoreFollowsTheRule() FAILED` and the message names `Store.r` and `java.nio.file.Files`. No new permanent test is needed; show this plant red once and put the line in the log.

**Not blocking, nothing to do in WP01**

- While `kiblet-server` and `kiblet-checks` are empty, a missing or outdated `gradle.lockfile` there stays green, because Gradle resolves nothing. With one class and one test in the server, a deleted lock is red. WP02 and WP03 close this by adding code.
- `new Scanner(X.class.getResourceAsStream(name))` in the core passes the rule: `Scanner` is in `java.util` and is not among the refused classes of the spec. This is a question for the spec, not a fault of the code.
- `Property.java:28` catches `RuntimeException` and `AssertionError`. Another `Error`, such as `StackOverflowError`, would show no seed.

Everything else in the Definition of Done was repeated and is confirmed.
