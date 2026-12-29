# Research

Throwaway programs outside the repository, 29 December 2026, on `main` at `317df70`: Temurin 25.0.5+8, Gradle 9.9.4, Spring Boot 4.2.1, Linux. The port was written down from the core mission's contract (its code had not landed), with four of the shared tests and a stand-in for SQLite that only makes the file. What the server promises becomes a test.

| # | Question | Result | Used in |
|---|---|---|---|
| R-1 | The four rows of the issue, with a child class loader and one server file | SQLite; refused (exit 1, no database file); SQLite; the outside adapter (no database file). The checksum was the same before and after. The settings also worked through the environment | PD-1, PD-5 |
| R-2 | The four rows with PropertiesLauncher | the same four results | PD-1 |
| R-3 | A jar that nobody named, with its own `application.properties`, `application.yaml`, `config/application.properties`, an auto-configuration and a changed copy of a server class | PropertiesLauncher: the outside adapter was used, the server listened on every address, the auto-configuration ran and the changed class replaced the server's. Child class loader: SQLite, loopback only, none of it had an effect | PD-1 |
| R-4 | How PropertiesLauncher gets the folder | A `loader.properties` in the working folder switched it on. The argument `--loader.path` did not | PD-1 |
| R-5 | Source of PropertiesLauncher at `v4.2.1` | `getClassPathUrls()` adds the paths of `loader.path` first, then the server file's own | PD-1 |
| R-6 | One adapter in two jars | `ServiceLoader` finds one and says nothing. Reading the entries finds both and names both files | PD-4 |
| R-7 | A half-copied jar | The class loader finds nothing in it and says nothing. `JarFile` throws `ZipException` | PD-4 |
| R-8 | The example outside the repository, with only the kit | It compiled and passed. The published metadata brought the version list with JUnit. A second run of the task left a second snapshot beside the first, so the folder is emptied first | PD-7 |
| R-9 | The wrong store, with a draft of the shared tests | It failed the test about opening again (for the real tests see R-15). Gradle also ran the nested wrong class as a normal test; a tag that the run leaves out stops this | PD-8 |
| R-10 | The example from `verify` | `GradleBuild` without a daemon: 8 s in all, 1 to 3 s with one. A mistake in the example made the main build red. Without the folder there is no such task and the rest is as before | PD-10 |
| R-11 | A JDBC driver in the folder | `DriverManager.getConnection` says "No suitable driver"; after `Class.forName` of the driver it works. Tried again with the folder as context class loader: `DriverManager` found the driver in `open` | PD-11 |
| R-12 | `RepositoryTest` with a build two folders deep | The list of Sonar folders does not ask for it | PD-10 |
| R-13 | Other wrong starts | An empty name, an outside adapter named `sqlite`, a missing class, a folder that is not there, an adapter that throws while opening: each refused, no database file | PD-5 |
| R-14 | From the plan squad: context class loader, threads, errors | With the server's context class loader, `ServiceLoader.load` in a folder jar found nothing; with the folder's it did. A failed adapter that left a thread kept the process alive; with `ExitCodeGenerator` it ended with 1. `Path.of("")` lists the working folder. With the version list as a `compileOnlyApi` platform of `kiblet-core`, `slf4j-api` resolved without a version and the core kept no runtime dependency | PD-4, PD-5, PD-7 |
| R-15 | The merged core mission (commit 1b82bd4) with the kit and the example | From outside, the example passed all 16 shared tests and both tests of the random histories, in 6 s with the kit. A store that forgets when it is opened again failed five shared tests, `everyKindOfActComesBackWithEveryFieldAfterOpeningAgain` with "history() has the wrong number of entries". The library `slf4j-api` resolved without a version. One line, `metaInf { from ... LICENSE }`, puts the licence into the server file and both libraries | PD-3, PD-7, PD-8 |

**Supply chain**: no new dependency. `maven-publish` is part of Gradle.
