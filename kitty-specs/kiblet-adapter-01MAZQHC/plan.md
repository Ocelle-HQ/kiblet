# Implementation Plan: Kiblet adapter: load a storage adapter from outside through configuration

**Branch**: `feat/kiblet-adapter` | **Date**: 2026-12-29 | **Spec**: [spec.md](spec.md)
**Input**: `kitty-specs/kiblet-adapter-01MAZQHC/spec.md`

## Summary

An adapter is one class that gives a name and opens a store. A standard Java service entry announces it. At the start the server reads the entries in its own file and in the jars of one configured folder, checks them, picks the named adapter and opens it. The jars sit in a class loader behind the server's, so nothing in them can replace a part of the server. One Gradle task makes the *adapter kit*: port, shared tests and server file. The example in `examples/memory-store` is a build of its own that uses only the kit. `verify` runs it when its folder is there.

## Technical Context

**Language/Version**: Java 25
**Primary Dependencies**: none new. Gradle's own `maven-publish` writes the kit
**Storage**: the core mission's port and SQLite adapter; the example keeps data in memory
**Testing**: JUnit 6 as in the base; the shared test library of the core mission; the packaged jar as its own process
**Target Platform**: Linux; developer machines with Java 25
**Project Type**: the existing Gradle build, plus one separate build under `examples/`
**Performance Goals**: the start reads one small entry per jar
**Constraints**: draft run under 5 minutes, ready run under 12
**Scale/Scope**: a handful of jars in one folder

## Charter Check

| Rule | Plan | Result |
|---|---|---|
| Adapters by configuration, also from outside | PD-1 to PD-5 | pass |
| Core free of Spring, storage, I/O | PD-2: one interface that uses only `java.util` types | pass |
| One shared suite per port | PD-8: the example runs the core mission's suite, nothing is copied | pass |
| Test first, 90 percent | PD-9 | pass |
| CI budget | PD-10 | pass |
| Loopback unless configured | PD-1: a jar cannot change the server's settings | pass |
| Public repository | made-up names only | pass |

## Decisions

- **PD-1 A child class loader, not the PropertiesLauncher.** The setting `kiblet.adapters` names the folder. The server puts the jars that lie directly in it, sorted by name, into one `java.net.URLClassLoader` whose parent is the server's own loader. The issue allows another way with a reason; this is the reason, tried with one server jar each ([research.md](research.md), R-2 to R-5):

  | | PropertiesLauncher | Child class loader |
  |---|---|---|
  | An `application.properties` in a jar that nobody named | took over: the other adapter was used without a store setting | no effect |
  | Order of classes | the folder comes before the server | the server comes first |
  | Spring auto-configuration in a jar | runs | not seen |
  | How the folder is given | `-Dloader.path`, `LOADER_PATH`, or a `loader.properties` that lies in the working folder; not as an argument | like every other setting |
  | Code | one manifest line | about five lines |

  It is a standard class of the JDK, not a loader of our own. The packaging and the start command of the server do not change.
- **PD-2 One interface, in the core.** `StoreAdapter` in `dev.ocelle.kiblet.core.store`: `name()` and `open(settings)`. See [contracts/adapter.md](contracts/adapter.md). It is announced with a file `META-INF/services/dev.ocelle.kiblet.core.store.StoreAdapter`. No Spring auto-configuration: an author would have to add the right condition by hand, or their adapter would act without being named; two beans of one name give an unclear error; and the core mission wants no `Store` as a bean. The settings come as a function from a name to an optional value. So the core stays free of Spring, and an adapter gets arguments, environment and settings files alike.
- **PD-3 SQLite is an adapter like the others.** `SqliteAdapter` in `kiblet-store-sqlite`, named `sqlite`, reads `kiblet.database` and opens the store as the core mission does. `BadFileName`, which has the message for a file name that the computer cannot use, moves from the server to this module and becomes public: the adapter, the two commands and the folder setting use it. It is announced in the same way, so there is one path for all, and an outside adapter that calls itself `sqlite` is simply a double name.
- **PD-4 Reading the announcements.** An empty folder value is refused before a path is made of it, because an empty path is the working folder. `StoreAdapters` in the server reads the service entries itself: those of the server file through its class loader, those of the folder by opening each jar. It keeps class name and place. Then it makes each class once and asks its name. Java's `ServiceLoader` is not used, for three reasons: it keeps silent when two jars announce the same class, which is the case of two versions of one jar (R-6); its error does not name the jar; and a class loader skips a damaged jar without a word (R-7). The rules for a line are those of Java: text after `#` and blanks are ignored, and a class named twice in one file counts once.
- **PD-5 Order at the start.** Folder, announcements, making and naming every adapter, double names, choice, and only then `open`. Every refusal before `open` leaves no file of a store. Whatever is thrown while an adapter is made, named or opened, also an `Error` such as a missing library class, and a `null` store, ends the start with the message of its row. While an adapter is made, named and opened, the thread's context class loader is the folder's; then the old one is put back. Without this, a library that looks up its own parts finds none and may silently use a default. At the end `StoreConfiguration` closes first the store and then the class loader; after a refusal the class loader is closed too. Messages: [contracts/settings.md](contracts/settings.md). They reach the operator as the core mission's do: a `FailureAnalyzer`, no stack trace. When a start fails, for whatever reason, `KibletServer` ends the process with code 1, so it ends even if an adapter left a thread running. An `ExitCodeGenerator`, planned first, does not do that in the full server and adds a stack trace (tasks.md, ruling 2). `DatabaseRefused` and `BadFileName` are passed on unwrapped and keep the core mission's messages. `RefusedStartAnalyzer` learns the new exception; `StoreConfiguration` keeps a `Store` instead of a `SqliteStore`. The assertions of `StoreConfigurationTest` and `CommandsTest` stay as they are.
- **PD-6 Log.** One line, `Storage adapter in use: <name>`, after the store is open. Names have the form of a project identifier; any other form counts as an adapter that cannot give its name. So a name cannot break the log or the message.
- **PD-7 The adapter kit.** `./gradlew adapterKit` makes `build/adapter-kit/` from nothing each time:
  - `libraries/`: a Maven repository in a folder, with `kiblet-core` and `kiblet-store-tests`, made by Gradle's `maven-publish`, each with its source jar, because the comments of the port are its contract. Both carry the version list: `kiblet-core` becomes a `java-library` with the list as a `compileOnlyApi` platform, so it still has no runtime dependency. So the author writes no version for JUnit, nor for a library of the server, which is `compileOnly` like the core (and `testImplementation` if the tests need it). A library that the server does not have gets its version from the author (R-8, R-14).
  - `kiblet-server.jar`: the unchanged server file.

  Every jar of the build, the server file included, carries `META-INF/LICENSE` (R-15).

  An author gets it from a clone of Kiblet at the commit they run. Rejected: a composite build (`includeBuild`), because every author would build with Kiblet's source; `publishToMavenLocal`, because a hidden folder shared by all projects mixes versions; GitHub Packages, because it asks for a token even to read, and nothing is released yet. A release can later offer the same folder as one file.
- **PD-8 The example.** `examples/memory-store/`, package `com.example.memorystore`, adapter name `example-memory`: its own `settings.gradle` and `build.gradle`, no wrapper of its own. One property, `kibletKit`, says where the kit is; the default fits this repository. It compiles against `kiblet-core` without packing it. Tests:
  1. `MemoryStoreTest` extends `StoreContract` and `MemoryRandomHistoriesTest` extends `RandomHistories`: all shared tests pass.
  2. `WrongStoreTest`: the same store, but it forgets everything when it is opened again. The shared tests run on it through JUnit's test kit. `everyKindOfActComesBackWithEveryFieldAfterOpeningAgain` must be among the failures, with its message about the history. Other shared tests may fail too (R-15). The random histories do not open a store again, so they do not find this mistake. The wrong store carries a tag that the normal run leaves out, because Gradle would otherwise run it as a test (R-9).
  3. `ServerTest`: the server file of the kit starts with the example and says so in its log. The test task declares the server file as an input, so a changed server runs it again.
- **PD-9 Tests of the server.** They use no example. The tests compile small adapters from source text with the compiler of the JDK and pack them into jars, so no test adapter is on the class path of the tests. `AdapterJarTest` starts the packaged server: the four rows with the checksum before and after; one adapter in two jars; the folder setting off with a jar in the usual place; a jar with its own settings files (each names its adapter and the listen address `192.0.2.1`, so a server that took them cannot start), an auto-configuration and a changed copy of a class of the core that its adapter uses and that throws when it is loaded (only the adapter's own classes ask the folder's class loader, so a changed class that nobody there uses would prove nothing); a secret setting, given through the environment, that the adapter receives and the output does not hold, also when the start is refused for a wrong name; an adapter that starts a thread and then fails to open: exit 1, its name and the cause, no stack trace. The test adapter leaves a mark when it is opened and when its store is closed: with its jar in the folder, no mark when SQLite is used or the choice is refused; one of each in the fourth row after a normal stop. "No database file" means the rules database (BD-1). Fast tests of `StoreAdapters` with small jars in a temporary folder cover the rest: two classes with one name, an outside `sqlite`, a bad name, a missing class, a class named twice in one file, a missing library in `open`, a `null` store, a damaged jar, a folder that is not there, an empty folder, an empty folder value, an empty or wrong-case store setting, an adapter that uses a library beside it, and one that finds a service of its own through the context class loader in `open`. Child processes run at most four at a time.
- **PD-10 `verify` and the example.** The root build looks for `examples/*/settings.gradle` and makes one task per folder that runs `check` of that build after `adapterKit`. No folder, no task. So no file of the main build holds the name of the example. The nested build is a `GradleBuild` task: no second Gradle process, about 8 seconds without a daemon (R-10). The task passes the project properties on, so also `-Pseed`, and the example's build gives it to its tests as the main build does. CI runs `verify` as before; no workflow changes. Sonar and the coverage gate do not cover the example: it is documentation that runs. The check for licence lines does cover it. The pull request records once: `verify` green without `examples/`, red with a mistake in the example, no file of the main build that names it, and the added time.
- **PD-11 The guide.** `docs/adapters.md`, for authors first and then for operators, with the content of FR-015. It holds a complete `settings.gradle` and `build.gradle`, says that the clone's `gradlew -p <folder>` with Java 25 runs them, and has a task in that build file that puts the adapter and its libraries into one folder, and the commands that copy it and start the server from the folder that holds it. It names every way to give the two settings. It has a table of the port's sentences: shared or to be proven by the author, two servers on one storage included. It names `adapters/` beside the server file as the suggested folder, and says that a JDBC driver must be loaded by its class or used through its `DataSource`, because `DriverManager` looks for drivers only once, at its first use, so whether it finds one in the folder depends on who used it first (R-11). To upgrade, empty the folder first: two versions of a library mix, and for a class in both the first file by name wins. It says what `kiblet.store` covers, which file stays with every adapter, and that this file is not in a backup (BD-1). If issue 6 is not merged yet, issue 6 adds that file to the guide. `docs/operating.md` gets one link and two sentences: `backup` and `restore` are for SQLite only, and a change of `kiblet.store` moves no data.
- **PD-12 No lock file for the example.** It names no version except that of Kiblet; everything else has an exact version from the kit.

## Project Structure

```
kiblet-core/src/main/java/dev/ocelle/kiblet/core/store/StoreAdapter.java     new
kiblet-store-sqlite/src/main/java/.../store/sqlite/SqliteAdapter.java        new
kiblet-store-sqlite/src/main/resources/META-INF/services/...StoreAdapter     new
kiblet-server/src/main/java/.../server/StoreAdapters.java, AdapterRefused    new
kiblet-server/src/main/java/.../server/StoreConfiguration.java               asks StoreAdapters
kiblet-server/src/test/java/.../server/StoreAdaptersTest, AdapterJarTest     new
examples/memory-store/                                                       new, its own build
docs/adapters.md                                                             new
```

**Structure Decision**: the seam sits beside the port, because an author needs both and nothing else. Finding and choosing belong to the server, because only it knows settings and files.

## Shared files

Issues 5 and 6 are designed at the same time. This mission touches:

| File | Change |
|---|---|
| `build.gradle` (root) | the task `adapterKit`, `maven-publish` for two modules, the tasks for `examples/*`, one line in `verify` |
| `StoreConfiguration`, `RefusedStartAnalyzer` | how the store is opened and refused, nothing else |
| `Commands`, `BadFileName` | the class moves to the SQLite module |
| `README.md` | two settings, one link, one sentence on the kit |
| `docs/operating.md` | one link and two sentences |
| `kiblet-core/build.gradle`, its lock file | `java-library` and the version list for the kit |
| `settings.gradle`, `kiblet-server/build.gradle`, `sonar-project.properties`, `application.properties`, `.github/` | not touched |

Noticed records of issue 5 go behind the storage port, so an outside adapter keeps them too. The owner's account, sign-ins and keys of issue 6 do not: they have a port and a file of their own (BD-1). Whichever of the missions merges later updates the example adapter if the port has changed (C-005), and adds to the guide what is new for an author or an operator.

## Needs from the core mission

It has landed, and all three hold (R-15):

1. `StoreContract` (and `RandomHistories`) can be extended from another package and need only what `kiblet-store-tests` exports.
2. `SqliteStore` can be opened from `SqliteAdapter` with a path, and `DatabaseRefused` can be told apart.
3. The server opens the store in one place.

The port itself needs no change.

## Complexity Tracking

| Addition | Why needed | Simpler alternative rejected because |
|---|---|---|
| Reading service entries (about 25 lines) | FR-005, FR-007 | `ServiceLoader` hides a second jar with the same class |
| A folder as Maven repository | versions and dependencies reach the author's build | plain jars lose them |

## Implementation Concern Map

| Concern | Holds | Depends on | Requirements |
|---|---|---|---|
| IC-01 Choice of the adapter | `StoreAdapter`, `SqliteAdapter`, `StoreAdapters`, `AdapterRefused` with its analyzer, `StoreConfiguration`, `BadFileName`, their tests | the merged core mission | FR-001 to FR-010, FR-016, NFR-003, C-001, C-002, SC-001, SC-002 |
| IC-02 Kit and example | root `build.gradle`, `kiblet-core/build.gradle` and lock file, `examples/memory-store/` | IC-01 | FR-011 to FR-014, NFR-001, SC-003, SC-005 |
| IC-03 Guide | `docs/adapters.md`, `docs/operating.md`, `README.md`, the walk from an empty folder | IC-02 | FR-015, C-007, SC-004 |

One work package each, in this order. IC-01 is for opus (it decides where the truth is kept), IC-02 and IC-03 for sonnet; every review is opus. NFR-002 and C-003 to C-006 hold for all.

## Test time

Measured here: one server start 2 to 3 s; the example's build 8 s without a daemon. Expected on GitHub: about 12 starts, four at a time, 20 to 30 s; kit and example 20 to 40 s. Together about 1 minute on top of the core mission's 3 to 4. If the draft run passes 5 minutes, stop and ask the maintainer.
