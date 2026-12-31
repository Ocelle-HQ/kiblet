# Research

**R-1 What `main` does.** A server built from `main` at `5a6a737` read a repository with made-up records and got four questions. The owner said no to record 1 (all of it), to decision 2 of record 2 and to the new record 5, and yes to record 3, which record 5 speaks about. Then an agent asked for the list, every report, the rules, the proposals and the requests. It got, from refused text: the title, the words and the reason of record 1, the name of a new heading under "What differs", decision 2 of record 2, and the sentence of record 5 in the report of record 3. The database is kept for the run after the change.

**R-2 A no can be found without a migration.** Each answer is a row of `record_entry` with `is_yes`. On the database of R-1, with SQLite 3.55.0 (the version of the driver), `SELECT number ... WHERE source = ? AND question IS NOT NULL AND is_yes = 0` is answered from the covering index `record_entry_with_question` alone, so it reads no text. With `DISTINCT`, SQLite takes `record_entry_by_record` instead and reads the rows. So the query has no `DISTINCT` and names its index; the set in Java removes doubles.

**R-3 The state of the newest entry is not enough.** A refused decision that is replaced later is `NO_LONGER_COUNTS` in every newer entry, and a yes to a missing file makes `LEFT_OUT` without a no.

**R-4 The words of one decision** are read by `RecordReader` in the plain form that Kiblet compares, without emphasis and list marks. A paragraph after the list belongs to no decision.

**R-5 What never had words of a record**: `record_done` and its refusals, `get_rules`, `get_proposals`, `propose_rule`, the tools for exceptions, the charter, the log. They do not call `ProjectView.reports()`; its only reader for agents is `RecordTools`.
