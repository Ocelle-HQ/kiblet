# Quickstart: how to check this mission

1. `./gradlew verify` runs everything for a pull request. `./gradlew weekly` runs the long tests.
2. Repeat a failed random run: `./gradlew verify -Pseed=<number from the message>` (or `weekly`).
3. Start the server with a database in an empty folder:
   `java -jar kiblet-server.jar --kiblet.database=/tmp/try/kiblet.db`
4. Start it a second time: it stops and names the file.
5. Backup beside the running server: `java -jar kiblet-server.jar backup /tmp/try/kiblet.db /tmp/try/monday.kiblet.gz`
6. Restore into an empty folder: `java -jar kiblet-server.jar restore /tmp/try/monday.kiblet.gz /tmp/new/kiblet.db`

There is no door yet, so rules are made only by tests. `docs/operating.md` has the same steps for the operator.
