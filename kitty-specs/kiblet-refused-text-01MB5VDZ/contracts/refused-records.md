# Contract: the records that were refused

```java
/** In ProjectView. */
Map<SourceKey, Set<Integer>> refusedRecords();
```

- **Shared**: the numbers of the records of which an entry was ever stored by `OwnerChanges.answer` with a no, by their source. Only sources with the asker's project or with none, and only those with such a record.
- **Shared**: also a record that never had a report, and one that got a yes or any other entry later. A yes alone, or a question that nobody answered, does not make one.
- **Shared**: it gives no text, no question, no person and no time.
- **Adapter**: it reads no text of an entry, and, as for `reports()`, nothing that cannot concern the asker.

`ProjectChanges` gives the same inside a change. It is asked together with `reports()` in one call, so both are of one moment.

SQLite: the entries with a question and `is_yes = 0`, for each source of `readKeys`. No `DISTINCT`, because SQLite then takes another index; the query says `INDEXED BY record_entry_with_question`, which has source, number and `is_yes`. `EXPLAIN QUERY PLAN` must show it as covering.
