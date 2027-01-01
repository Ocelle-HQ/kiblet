# Contract: what a reading sees of the past

```java
/** In SourceChanges. */
Map<Integer, EntryId> leftOutRecords(Predicate<SourceKey> which);
void past(int number, Predicate<SourceKey> which, Consumer<Past> each);

record Past(SourceKey source, Noticed entry, Optional<Boolean> answer) {}
```

A **sibling** is here a source with the same project as the reader, or, if the reader has none, one without a project, that `which` accepts. The caller says with `which` whose answers count; the store never asks it about a source with another project setting, and gives nothing of a source that it does not accept.

- **Shared**: `leftOutRecords` has the number of each record of which a sibling has an entry that `OwnerChanges.answer` stored with a no, also after a later yes. Its value is the identifier of the last entry added for that number in all siblings. So with the same `which`, `past` gives the same as long as it is the same.
- **Shared**: `past` gives every entry of all siblings with this number, one after the other in the order added, whatever their times and identifiers, each with its source and with the answer if `answer` stored it. Nothing for a number without entries.
- **Shared**: neither gives anything of a source with another project setting. `known()` stays as it is: only the reader's own source.
- **Shared**: both also see what this call has added.
- **Adapter**: `leftOutRecords` reads no text of an entry. `past` does not hold all entries at once. Neither passes a row of a source that is no sibling.
- **Caller**: `each` calls nothing of the store while `past` runs. What `each` throws comes out of `past` unchanged.

SQLite: both start at the rows of `source` with this `project` that `which` accepts. `leftOutRecords` uses `record_entry_with_question` for the noes and `record_entry_by_record` for the last entry. `past` is `... FROM record_entry WHERE seq IN (SELECT ... source, number ...) ORDER BY seq`: written as a join, SQLite sorts whole rows with their texts first. It passes each row on at once; `SqliteStore.read` collects a list.
