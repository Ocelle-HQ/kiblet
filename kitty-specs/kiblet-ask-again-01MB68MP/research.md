# Research

**R-1 What `main` does.** `RefusedTextTest` at `084a9e5` has three tests in which a refused text counts again without a question: a repair, another record, a missing file. The landing comment of pull request 38 names the changed source.

**R-2 Cost of an old text.** `RecordReader` reads a record of 14,000 characters in about 0.3 ms on the computer of this mission (2,000 texts in 585 to 835 ms, five rounds, Java 25.0.5). 2,000 records with 5 answers and the readings between them are 20,000 to 24,000 texts, so about 7 seconds once after a start.

**R-3 A no is found without a migration.** Each answer is a row of `record_entry` with `is_yes`, its text and its standings; `seq` orders the rows of all sources. The table `source` has the project first in its unique index.

**R-4 One desk for each source lives as long as the server** (`SourceRunner.Watched`), so it can remember what it found. A start of the server reads every source once, also without a new commit.

**R-5 Time of the build.** `./gradlew verify` on `main` at `084a9e5` on this computer: 4:10, green.

**R-6 Old entries in order without a sort.** `EXPLAIN QUERY PLAN` (SQLite 3.55, layouts 0001 to 0004): a join of `source` and `record_entry` with `ORDER BY seq` uses a temporary tree that takes whole rows with their texts. `WHERE seq IN (SELECT ...) ORDER BY seq` goes by the primary key and an index that has all it needs, without a sort.
