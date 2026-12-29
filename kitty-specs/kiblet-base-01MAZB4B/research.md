# Research

## R-1 JaCoCo and ArchUnit on Java 25 (risk named by the issue)

- **Decision**: use the versions from the issue unchanged.
- **Evidence**: a trial build with a core and a server module passed on 2026-12-28 with Java 25, Gradle 9.9.4, Spring Boot 4.2.1, JUnit 6.1.3, ArchUnit 1.5.1 through JUnit 6, and JaCoCo 0.8.16 with the 90 percent line and branch check. More trials on it: a Spring class in the core turned the ArchUnit test red; a missing lock file fails the build, for a module and for the build script; a dependency that is not in the lock fails; a module without tests skips the coverage check silently, so the own step is needed; the jar answered on loopback, refused on the other address, and answered there when `--server.address` named it.
- **Alternatives**: older JaCoCo reads Java 25 classes only from 0.8.14; not needed.

## R-2 Pins

Commits behind the release tags, read with `git ls-remote` on 2026-12-28. For annotated tags the tag object has another id than the commit; the commit is pinned.

| Action | Tag | Commit |
|---|---|---|
| actions/checkout | v7.0.1 | `3d3c42e5aac5ba805825da76410c181273ba90b1` |
| actions/setup-java | v6.3.0 | `d1374f8ac74474200d16ef8ecee22c7ae7a51880` |
| gradle/actions/setup-gradle | v6.5.0 | `e8fca55a592a1b6a1217db26eec54c8faaf5aceb` |
| github/codeql-action | v4.39.7 | `536ab0cf61cdc964bbc218ac93b5274e7c297b2c` |
| SonarSource/sonarqube-scan-action | v9.0.0 | `df8fcbf68e4d0aa897a60b23717c13dec6bfe079` |

Gradle 9.9.4 `-bin.zip`: sha256 `b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`, computed from the file served by services.gradle.org. The list at https://services.gradle.org/versions/all gives the same checksum, and `621008afc4f5d59357fcf06ffa644dd5aade5e091bdc363742710445f73cdaf8` for the wrapper jar. Setup-gradle checks the wrapper jar in CI.

## R-3 Dependencies (supply chain)

All from Maven Central or the Gradle plugin portal, all released and used by Pulse or managed by Spring Boot's own version list. Java builds have no install scripts. New for Kiblet: `archunit-junit6` 1.5.1, named by the issue. jqwik is excluded by C-002. No contested finding.

## R-4 Dependabot and lock files

- **Finding**: Dependabot updates Gradle lock files since [June 2025](https://github.blog/changelog/2025-06-24-dependabot-support-for-gradle-lockfiles-is-now-generally-available/). It does not update the build script lock file: its code takes back only lock files named gradle.lockfile. A pull request that updates the Spring Boot plugin is red until a person runs the lock command from the README. This is visible, not silent.

## R-5 Separate management port

Spring Boot can move health to a second port with `management.server.port`. That port does not use `server.address`. Kiblet does not set it. Someone who sets it must also set `management.server.address`. A default for that address is not possible, because Spring Boot refuses it while there is no separate port.
