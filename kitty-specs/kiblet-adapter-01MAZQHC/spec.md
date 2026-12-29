# Mission Specification: Kiblet adapter: load a storage adapter from outside through configuration

**Mission Branch**: `feat/kiblet-adapter`
**Created**: 2026-12-29
**Status**: Draft
**Input**: [Issue 4](https://github.com/Ocelle-HQ/kiblet/issues/4), part of [epic 1](https://github.com/Ocelle-HQ/kiblet/issues/1). Baseline: `main` at `317df70`, plus the core mission ([issue 3](https://github.com/Ocelle-HQ/kiblet/issues/3), designed on `feat/kiblet-core`).

## Intent

Kiblet reaches storage through a port. Someone with other needs must be able to write a storage adapter in their own, also private, repository, and use it with an unchanged Kiblet.

- **Actors**: an adapter author, who builds the adapter elsewhere. An operator, who starts the server.
- **Trigger**: the operator puts the adapter's jar into a folder and names the adapter in the settings.
- **Outcome**: the same server file runs with that adapter, and its start log says so.
- **Rule that always holds**: Kiblet uses exactly the adapter that the setting names, or it does not start. It never falls back to SQLite.

The issue is the confirmed brief. It has no open product decisions, so there was no discovery interview.

## Domain Language

| Term | Meaning | Avoid |
|---|---|---|
| **Storage adapter** | Code that keeps Kiblet's rules and history behind the storage port. | plugin, extension, driver |
| **Built-in adapter** | The one inside the server file: SQLite, named `sqlite`. | default database |
| **Outside adapter** | One built elsewhere and added as a jar. | third-party plugin |
| **Rules database** | The SQLite file of the built-in adapter. "Database file" in this specification always means this one. | |
| **Name** | The word by which the setting picks an adapter. | id, type |
| **Store setting** | The setting that holds the name. | |
| **Folder setting** | The setting that says where adapter jars are. | plugin path |
| **Shared tests** | The tests in the core mission's test library that are written for every storage adapter. An adapter must pass all of them. | |
| **Adapter kit** | One folder with everything an author needs from Kiblet: port, shared tests, and the server file. | SDK |

## User Scenarios & Testing

### User Story 1 - The operator picks an adapter by configuration (Priority: P1)

The operator uses an adapter that Kiblet does not contain, without building or changing Kiblet.

**Why this priority**: This is the purpose of the mission.

**Independent Test**: Start one server file with and without an outside adapter in the folder, and with each value of the store setting. Compare the file's checksum before and after.

**Acceptance Scenarios**:

1. **Given** no adapter jar and no store setting, **When** the server starts, **Then** it uses SQLite.
2. **Given** an outside adapter in the folder and no store setting, **When** the server starts, **Then** it uses SQLite, as in scenario 1.
3. **Given** an outside adapter in the folder and its name in the store setting, **When** the server starts, **Then** it uses that adapter, and no rules database is made.
4. **Given** scenarios 1 to 3 and scenario 1 of story 2, **When** they have run, **Then** all used the same server file and its checksum is unchanged.
5. **Given** any start that succeeds, **When** the operator reads the log, **Then** one line names the adapter in use, and that line holds no value of another setting.
6. **Given** a jar in the folder with its own `application.properties`, `application.yaml` and `config/application.properties`, each naming the jar's adapter and another listen address, and with a changed copy of a class of the server, **When** the server starts without a store setting, **Then** it uses SQLite, listens on loopback only, and uses its own class.
7. **Given** an outside adapter with a setting of its own that holds a made-up secret, **When** the server starts with that adapter, **Then** the adapter gets the value, and the value is nowhere in the output. It is also not in the output when the start is refused because of a wrong name.

---

### User Story 2 - A mistake stops the start (Priority: P1)

The operator misspells a name, forgets the jar, or leaves two versions of a jar in the folder. Kiblet says what is wrong and does not start.

**Why this priority**: Rules kept in the wrong place are worse than no server.

**Independent Test**: Make each mistake, start the server, and read the message. Look for a database file.

**Acceptance Scenarios**:

1. **Given** no jar for it, **When** the store setting names an outside adapter, **Then** the server does not start. The message holds the setting and the unknown name, and no database file exists.
2. **Given** two adapters with one name, **When** the server starts, **Then** it stops, whichever name the setting holds. The message holds that name and where both come from. No database file exists.
3. **Given** two versions of one adapter jar in the folder, **When** the server starts, **Then** scenario 2 applies.
4. **Given** no folder setting, but a jar in the folder that the guide suggests, **When** the store setting names its adapter, **Then** scenario 1 applies.
5. **Given** a jar that announces an adapter whose class is missing, **When** the server starts, **Then** it stops, whichever name the setting holds. The message holds the class, the jar and the cause. No database file exists.
6. **Given** an outside adapter that fails when it opens its store, **When** the store setting names it, **Then** the server does not start, the message holds the adapter's name and the cause, and no rules database is made.
7. **Given** a folder setting that names no folder, **When** the server starts, **Then** it stops, whichever name the store setting holds. The message holds the setting and its value. No database file exists.

---

### User Story 3 - An author builds and proves an adapter elsewhere (Priority: P1)

An author writes an adapter in their own repository and knows, before anyone uses it, that it keeps the promises that the shared tests check, and which promises they must prove themselves.

**Why this priority**: Without the port and the shared tests outside, nobody can write a correct adapter.

**Independent Test**: Build the example from its own build, with nothing of Kiblet but the adapter kit. Then break it on purpose.

**Acceptance Scenarios**:

1. **Given** the adapter kit, **When** the example is built from its own Gradle build, **Then** it compiles and passes the shared tests, without the source of Kiblet.
2. **Given** a deliberately wrong version of the example, **When** the same shared tests run, **Then** they fail for that mistake.
3. **Given** the built example and the server file from the kit, **When** the server starts with the example named, **Then** it uses the example.
4. **Given** an empty folder and the guide, **When** someone follows the guide word by word, **Then** they end with a server that uses their adapter.

---

### User Story 4 - The example is only an example (Priority: P2)

A maintainer changes or removes the example without touching Kiblet.

**Why this priority**: Kiblet must not depend on an adapter it does not own.

**Independent Test**: Remove the example's folder and run `./gradlew verify`.

**Acceptance Scenarios**:

1. **Given** the example's folder is removed, **When** `verify` runs, **Then** it passes.
2. **Given** the example is present, **When** `verify` runs, **Then** it also builds and tests the example, and a mistake in it turns `verify` red.

### Edge Cases

- The store setting is present but empty, or differs only in upper and lower case: no such adapter, the start is refused.
- An outside adapter calls itself `sqlite`: two adapters with one name.
- The folder is empty: nothing is added. If the setting names an outside adapter, the start is refused as above.
- A jar in the folder is no adapter, for example a library that an adapter needs: adapters can use it, and nothing else happens.
- A jar says it holds an adapter, but the adapter cannot be created or cannot give its name, for example because a class is missing: the start is refused with the reason, also when the setting names another adapter. Its name is unknown, so Kiblet cannot tell that all names differ.
- A `.jar` file in the folder is damaged, for example half copied: the start is refused and the message names the file, because it could hold an adapter.
- An adapter was built for another Kiblet: this is not always seen at the start and may fail only later. The guide says to build it again with the kit of the Kiblet that runs.
- The chosen adapter cannot open its storage: the server does not start, and nothing else is tried.
- `backup` and `restore` work on SQLite files only, whatever the store setting and the folder setting say.

## Requirements

### Functional Requirements

| ID | Title | Requirement | Story | Priority | Status |
|----|-------|-------------|-------|----------|--------|
| FR-001 | Store setting | One setting names the storage adapter. Without it Kiblet uses SQLite. Names are compared exactly. | 1 | High | Open |
| FR-002 | Folder setting | One setting names a folder with adapter jars. It is off by default: until the operator gives it, no jar outside the server file is loaded. A value that names no folder stops the start, and the message holds the setting and the value. The guide says every way to give it. | 1, 2 | High | Open |
| FR-003 | Presence changes nothing | An adapter in the folder is not used until the store setting names it. Until then Kiblet creates it only to ask its name, and does not open its store. Whatever a jar in the folder holds, the server keeps its own settings, classes and libraries, and takes no settings and no Spring parts from the jar. | 1 | High | Open |
| FR-004 | Unknown name | If no adapter has the name in the setting, the server does not start and ends with an error. The message holds the setting, the unknown name, the names that exist, and how to give the folder. It never uses another adapter instead. | 2 | High | Open |
| FR-005 | One name, one adapter | If two adapters have the same name, or one adapter is there twice, the server does not start, whatever the setting says. The message holds the name and both places. | 2 | High | Open |
| FR-006 | Refused before anything opens | The choice is complete before any storage is opened. In a refusal of FR-002, FR-004, FR-005 or FR-007, Kiblet opens no store and makes no rules database, and no other file for a store. | 2 | High | Open |
| FR-007 | Adapter that cannot be loaded | If a jar in the folder cannot be read, or an announced adapter cannot be created or cannot give its name, the server does not start. The message holds the jar, the class if one was announced, and the cause. | 2 | Medium | Open |
| FR-008 | Start log | The start log says once which adapter is in use, by name. That line holds no other setting. Kiblet adds no value of an adapter's own setting to the log or to a refusal. A cause that comes from the adapter is passed on as it is. | 1 | High | Open |
| FR-009 | Unchanged server | Every case runs with the same server file. One automatic test runs the four rows of the issue's table and compares the checksum before and after. The test brings its own small adapter, so it also runs when the example is removed. | 1 | High | Open |
| FR-010 | What an adapter provides | An adapter gives its name and opens its store. It can read its own settings from the server's configuration. It needs no Spring for this. | 1, 3 | High | Open |
| FR-011 | Adapter kit | One command makes a folder with the port and the shared tests as libraries and the server file. Another Gradle build can use it, needs no source of Kiblet, and gets the matching versions of shared libraries from it. Nothing is published to a public place. | 3 | High | Open |
| FR-012 | Example | An example adapter that keeps its data in memory, and says so, lives in this repository in a build of its own. It implements the port itself and does not use the memory store of the test library. The main build does not include it as a module, and no code or test of the main build names it. | 3, 4 | High | Open |
| FR-013 | Example proves itself | The example passes the shared tests from its own build, a deliberately wrong version of it fails them, and it is used by the server file from the kit. | 3 | High | Open |
| FR-014 | Part of `verify` | `./gradlew verify` also builds and tests the example. It passes when the example's folder is removed. | 4 | High | Open |
| FR-015 | Guide | One guide for authors and operators explains the port, the shared tests, the packaging, the settings and how an adapter reads its own, with commands to copy and a suggested folder for the jars. It says: that Kiblet and an adapter share libraries and the server's version is used, so versions must match, and an adapter is built again for another Kiblet; which promises of the port the shared tests do not prove, so that the author must prove them; that an adapter does nothing before it is opened, and writes no secrets to the log or into its errors; that a jar in the folder has all rights of the server, so only the operator may write there; that a change of the store setting moves no data; which data the store setting covers and which it does not (BD-1), which file therefore stays with every adapter, and that this file is not in a backup; and that `backup` and `restore` are for SQLite only. | 3 | High | Open |
| FR-016 | Chosen adapter cannot open | If the chosen adapter cannot open its store, the server does not start, the message holds the adapter's name and the cause, and no other adapter is opened. A refused SQLite database has the core mission's message instead, which names the file. | 2 | High | Open |

### Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Light CI | A draft run stays under 5 minutes and a ready run under 12. The pull request says how much time this mission adds. | Performance | High | Open |
| NFR-002 | Coverage | At least 90 percent line and branch coverage in every module of the main build. | Maintainability | High | Open |
| NFR-003 | Small seam | An adapter needs only the port to plug in. The plan chooses how the jars are loaded, and gives the reason if it is not the PropertiesLauncher. | Maintainability | Medium | Open |

### Constraints

| ID | Title | Constraint | Category | Priority | Status |
|----|-------|------------|----------|----------|--------|
| C-001 | Pure core | The core still knows no Spring, no storage and no other I/O. | Technical | High | Open |
| C-002 | Store stays behind the desks | As the core mission decided: later doors reach the store only through the core, never directly. | Technical | High | Open |
| C-003 | Storage port only | Nothing is built for ports that do not exist yet. The same way should fit them later. | Technical | High | Open |
| C-004 | Out of scope | A second real database, publishing to Maven Central, replacing an adapter while the server runs, keeping an adapter's libraries apart, signed adapters, and backup for outside adapters. | Business | High | Open |
| C-005 | Order | Design may start now. Tasks and code wait until the core mission is merged, and the plan is then checked against what landed. If issue 5 or 6 changes the storage port, whoever merges last updates the example adapter. | Technical | High | Open |
| C-006 | Public repository | No private rules, customer names, keys or private plans, also not in the example. | Business | High | Open |
| C-007 | Delivery | One pull request, tests first, every commit signed off, independent review before the merge. The guide is followed once from an empty folder, and the result is in the pull request. | Business | High | Open |

### Key Entities

- **Storage adapter**: a name, and a way to open a store with the settings of the server.
- **Adapter jar**: the adapter's classes and one entry that announces it.
- **Adapter kit**: port and shared tests as libraries, and the server file, all from one commit.

## Success Criteria

- **SC-001**: All four rows of the issue's table give their expected result with one server file, whose checksum is the same before and after.
- **SC-002**: In every refused start of story 2, Kiblet makes no rules database, and the message holds what the scenario or its requirement asks for. When the choice itself is refused (all scenarios but 6), no store is opened.
- **SC-003**: The example passes 100 percent of the shared tests, and the wrong version fails at least one of them, for the planted reason.
- **SC-004**: Someone who follows the guide once from an empty folder reaches a server that uses their adapter, without opening Kiblet's source.
- **SC-005**: With the example's folder removed, `./gradlew verify` passes.

## Binding decisions

- **BD-1 What the store setting covers.** Decided by the maintainer on 29 December 2026. It covers the rules, their history, and the noticed records of issue 5, which go behind the storage port with shared tests: an outside adapter keeps all of them. The owner's account, sign-ins and keys of issue 6 are not part of it. They get a small port of their own in the core, with a SQLite adapter and a file of its own, which exists with every adapter, is not in a backup, and is described by issue 6. "Never falls back to SQLite" is about the store setting. The same way of loading should fit that port later; it is not built now (C-003).

## Assumptions

These follow from the issue or are the careful reading of it.

1. **One name twice** counts for all adapters that are found, not only for the one that is named. The issue says that Kiblet refuses to start when two adapters use the same name.
2. **One adapter present twice**, such as an old and a new version of a jar, is the usual form of that mistake. It is refused too, although both are the same class.
3. **An adapter that cannot be loaded** stops the start also when it is not named. This is louder than "changes nothing", but that sentence is about an adapter that works, and a broken one could hide a double name.
4. **Libraries of an adapter** go into the same folder.
5. **Getting the kit**: until there are releases, an author makes it from a clone of Kiblet at the commit they use. A release can offer the same folder later.
6. **Who may write**: with the folder setting on, whoever can write to that folder controls the server. Kiblet says so and does not check permissions. FR-003 prevents accidents. It is no protection against a harmful jar.
7. **A folder that is not there** stops the start. The issue does not say so; it is treated like every other mistake in the settings.
