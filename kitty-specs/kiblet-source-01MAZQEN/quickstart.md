# Quickstart

What an operator does, and what the walk for SC-007 follows.

1. Make a local repository with one record in `docs/adr/0001-logs.md`:

   ```markdown
   ---
   title: "ADR-0001: Logs"
   doc_status: active
   kind: ADR
   ---

   ## Status

   Accepted.

   ## Decision

   1. Logs are plain text.
   ```

2. Start the server with a source, for example in `application.properties` beside the jar:

   ```properties
   kiblet.sources[0].name=team
   kiblet.sources[0].address=/home/kiblet/team
   kiblet.sources[0].branch=main
   kiblet.sources[0].folder=docs/adr
   kiblet.sources[0].project=all
   ```

3. The log says `Source team: read revision ..., 1 reports, 0 questions`.
4. Change the page status to `superseded` and commit. After the next reading the log says 0 reports and 1 question.

Until issues 7 and 8 there is no address that shows the lists. The walk looks at the log; the tests look through the core.

For developers: `./gradlew verify`. The trial on real records runs only when asked: `./gradlew :kiblet-core:test --tests '*RealRecordsTest' -Precords=<folder of a clone>`.
