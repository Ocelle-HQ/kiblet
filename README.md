# Kiblet

Kiblet is a memory layer for coding agents. It keeps your team's rules, has a person approve them, and gives each agent only the rules that apply to its work.

*Kiblet* is a working name and may change.

## Status

Kiblet is a small server. By default it keeps its data in files on your computer. One person, the owner, can sign in, make projects and give agents keys. Agents can ask over MCP which approved rules apply to their work, read what is new in the decision records, and propose rules. They can report work that breaks a rule and ask for an exception, which only the owner can grant, for one break in one piece of work; [Connect an agent](docs/agents.md) explains how. The owner approves rules [by hand with a few commands](docs/access.md#approve-a-rule-by-hand), or with an app; there is no app yet, and [Build an approving app](docs/approving-app.md) explains how to make one. Kiblet can make and restore backups, and answers a health request. It can follow the decision records in a git repository and says in its log what is new, changed or replaced; [Sources](docs/sources.md) explains how. It can copy the approved rules of projects into [charters](docs/charter.md) of the Open Kitty charter service. There is no release.

## Build and test

You need Java 25, git and a network connection.

```bash
./gradlew verify
```

This builds everything and runs every check. GitHub runs the same command on each pull request.

Longer crash and random tests run weekly on GitHub. To run them yourself:

```bash
./gradlew weekly
```

## Start

```bash
java -jar kiblet-server/build/libs/kiblet-server.jar
```

At the first start this makes the database `kiblet.db` and the access file `kiblet-access.db` in the current folder. To put the database elsewhere, add `--kiblet.database=<file>`.

Until you make an owner account, every address but health refuses. [Who may use Kiblet](docs/access.md) explains that, signing in, keys for agents and proxies. **Read its first part before agents run on the same computer.** [Running Kiblet](docs/operating.md) explains the database, backup, restore and every refusal.

Ask for its health from a second terminal:

```bash
curl http://127.0.0.1:8080/actuator/health
```

The answer contains `"status":"UP"`.

## Settings

The server listens on `127.0.0.1` and port 8080, so only your own computer can reach it. Put other values at the end of the start command:

```bash
java -jar kiblet-server/build/libs/kiblet-server.jar --server.address=127.0.0.1 --server.port=9090
```

**Warning:** Kiblet speaks plain HTTP. Do not let it listen on an outside address: passwords and keys would travel in readable form. [Put a proxy before it](docs/access.md#reach-kiblet-from-another-computer).

If you set a separate management port, also set `management.server.address`. Without it, that port listens on every address.

## For developers

There are seven modules:

- `kiblet-core` holds the rules of the product. It uses no Spring, no storage and no other I/O, and a test guards this.
- `kiblet-store-tests` holds the tests that every storage of Kiblet must pass.
- `kiblet-store-sqlite` keeps the data in SQLite.
- `kiblet-source-tests` holds the tests that every way to fetch decision records must pass.
- `kiblet-source-git` fetches decision records from a git repository, local or over HTTPS.
- `kiblet-server` is the program you start.
- `kiblet-checks` holds the checks on this repository. It is not part of the server.

What a proposal or an answer is checked for, in which order, and what a project gets to see, is written down in [the contract "checks and replies"](kitty-specs/kiblet-core-01MAZD6S/contracts/rules.md). Comments that name a table or a row mean this file. Comments about sources that speak of the contract or the data model mean [reading.md](kitty-specs/kiblet-source-01MAZQEN/contracts/reading.md) and [data-model.md](kitty-specs/kiblet-source-01MAZQEN/data-model.md) of that mission.

Every Java file starts with the licence line you see in the others. Do not suppress warnings: solve them, or discuss the exception in your pull request. A new module also goes into `sonar-project.properties` and into the command below.

Kiblet can keep its data somewhere else than SQLite, with a storage adapter: `kiblet.store` names it and `kiblet.adapters` names the folder with its jars, for example `--kiblet.store=acme --kiblet.adapters=adapters`. `./gradlew adapterKit` makes what the build of an adapter needs, and `examples/` holds an adapter that keeps everything in memory. [Storage adapters](docs/adapters.md) explains the rest.

The versions of all dependencies are locked. After you change one, write the lock files again and commit them:

```bash
./gradlew :kiblet-core:dependencies :kiblet-server:dependencies :kiblet-checks:dependencies :kiblet-store-tests:dependencies :kiblet-store-sqlite:dependencies :kiblet-source-tests:dependencies :kiblet-source-git:dependencies --write-locks
```

An update of the Spring Boot plugin by Dependabot starts red, because Dependabot does not update `buildscript-gradle.lockfile`. Run the command above on its branch.

Some tests use random values. When one fails, its message shows a seed. Repeat the test with the same values:

```bash
./gradlew verify -Pseed=<number>
```

## What we are building first

1. Kiblet follows your decision records and notices when one is added, changed or replaced.
2. Agents turn those records into proposed rules. Each rule keeps a link to where it came from.
3. A person approves or rejects every proposed rule. An agent cannot approve.
4. Agents, on a computer or in the cloud, ask Kiblet over MCP which approved rules apply, and report when work drifts from them.

Kiblet will run as one small server that you control. There is no language model inside: the agents you already use do the thinking.

## Contributing

We do not accept code from outside yet. See [CONTRIBUTING.md](CONTRIBUTING.md). Ideas and questions are welcome as issues.

## Security

See [SECURITY.md](SECURITY.md).

## Licence

Copyright 2026 the Ocelle authors.

Licensed under the [European Union Public Licence 1.2](LICENSE) (EUPL-1.2). The licence does not cover the product names.
