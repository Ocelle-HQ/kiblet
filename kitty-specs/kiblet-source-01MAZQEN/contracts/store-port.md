# Contract: what this mission adds to the storage port

It is added to [the core mission's contract](../../kiblet-core-01MAZD6S/contracts/store-port.md). Its sentences 1 to 5 and 8 to 11 hold here too. Nothing that exists there changes.

```java
public interface Store {                    // added: a third asker
    <T> T change(SourceKey reader, Function<SourceChanges, T> change);
}
public interface SourceChanges {            // what a reading sees and can store: only its own source
    KnownSource known();
    void noticed(Instant at, Noticed entry);
    void state(Instant at, SourceState state);
}
public interface ProjectView    { List<VisibleReport> reports(); }                  // added
public interface ProjectChanges { void dealtWith(Instant at, Identity by, EntryId report); }
public interface OwnerView      { List<KnownSource> sources(); }
public interface OwnerChanges   { void dealtWith(Instant at, EntryId report);
                                  void answer(Instant at, SourceKey source, Noticed now, boolean yes); }

public record SourceKey(String name, String address, String branch, String folder, Optional<ProjectId> project) {}

/** One entry about one record. `standings` is text of the core; a store keeps it and does not read it. */
public record Noticed(EntryId id, int number, String file, String revision, String text, String standings,
        Optional<ReportKind> report, Optional<QuestionId> question) {}
/** `messages` is text of the core too. */
public record SourceState(Optional<String> revision, Optional<Instant> readSince,
        Optional<Failure> failure, Optional<Instant> failingSince, String messages) {}

public record KnownSource(SourceKey key, Optional<SourceState> state, List<KnownRecord> records) {}
public record KnownRecord(Noticed newest, Optional<Noticed> reported, Optional<Instant> reportedAt, Optional<Instant> askedAt, Map<QuestionId, Answer> answers,
        List<Mark> marks) {}
public record VisibleReport(SourceKey source, Noticed reported, Noticed newest, boolean dealtWith) {}
public record Mark(Optional<ProjectId> project, Identity by, Instant at) {}   // no project: the owner

public enum ReportKind { NEW, CHANGED, NO_LONGER_COUNTS }
```

`Failure` is that of the [source port](source-port.md), `Answer` that of the core. `EntryId` and `QuestionId` are random UUIDs. What the two texts hold is in [data-model.md](../data-model.md).

12. *Adapter.* Every entry of a source is kept, also an older one that no view gives any more. *Shared.* `newest` is the last entry of a number, `reported` the last one with a report, `reportedAt` its time, and `askedAt` the time of the first entry that has the question of `newest`. `answers` has every answer that the record ever got, `marks` those of `reported`. `state` is the last one stored. `known()` of a source that has nothing yet is empty, and `sources()` gives every source that has something.
13. *Shared.* A reader sees and writes only its own source. Two sources that differ in any part of the key share nothing.
14. *Shared.* `reports()` gives each record that has a report, only of sources with the asker's project or with none. `dealtWith` is true for a mark of this asker or of the owner. It gives no person and no other project's mark. *Adapter*, as for rules: it does not read what cannot concern the asker, so that the time of a reply does not show how much others have. Entries come as stored; the core holds reports back and never passes a question to a project. Of the reasons it passes on only those of a decision that counts because a person said so, in `WaitingReport`.
15. *Shared.* `answer` stores `now` as `noticed` does, and with it the answer to the question that `now` has, the person and the time. Several entries may have one question. `dealtWith` names an entry with a report. A second mark of the same asker changes nothing, also not its time.
16. *Shared.* Nothing in this list adds to `history()` or changes what `rules()` gives.

As before the store keeps and does not judge. The core refuses a question that is not the one of the newest entry, or that has an answer, or an answer to an entry that is no longer the newest, before it calls `answer`, and it checks which sources are configured and may be seen. Changes run one after the other (sentence 4), so of two answers at once the second is refused.

**Tests.** `SourceRecordsContract` in `kiblet-store-tests`, beside `StoreContract` and used in the same way. Its texts have line breaks, quotes and characters outside the first plane, and are not in the core's form. Broken stores that must fail: mixes two sources, forgets a mark, keeps an entry of `answer` without the answer, shows a project another project's report.

**One transaction, now and later.** `change` for a project or the owner reaches both rules and reports. So issue 8 can store a proposal and "dealt with" together, and issue 7 a rule by hand and "dealt with". Neither needs a change of the port.
