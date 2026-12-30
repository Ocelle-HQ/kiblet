# Contract: the storage port

Package `dev.ocelle.kiblet.core.store`; the model types are in `dev.ocelle.kiblet.core`. Names may change slightly in the code; the sentences may not.

```java
public interface Store extends AutoCloseable {
    <T> T ask(ProjectId asker, Function<ProjectView, T> question);
    <T> T ask(Owner asker, Function<OwnerView, T> question);
    <T> T change(ProjectId asker, Function<ProjectChanges, T> change);
    <T> T change(Owner asker, Function<OwnerChanges, T> change);
    @Override void close();
}

public interface ProjectView {
    Optional<Project> project();          // the asker itself; empty if there is no such project
    List<VisibleRule> rules();            // sentence 6
}
public interface OwnerView {
    List<Project> projects();
    List<Rule> rules();                   // every rule with every version
    List<Entry> history();
}
public interface ProjectChanges extends ProjectView {
    void propose(Instant at, Identity by, Proposed proposed);
}
public interface OwnerChanges extends OwnerView {
    void add(Instant at, Act act);        // the identity is the owner's
}

/** What a project's desk may work with. The core never passes these types on. */
public record VisibleRule(RuleId id, List<VisibleVersion> versions,
        boolean versionsLeftOut,          // the rule has versions that this asker may not see
        boolean firstProposedByAsker,     // version 1 was proposed by the asker: sentence 6
        boolean everInForce) {}           // any version was ever in force, also one left out
public record VisibleVersion(VersionId id, int number, Content content, State state,
        boolean proposedByAsker,          // sentence 6
        boolean publicPermission) {}

/** One entry of the history. */
public record Entry(Instant at, Identity by, Optional<ProjectId> project, Act act) {}   // no project: the owner asked

public sealed interface Act {
    Set<Effect> effects();                // follows from the fields; at most one per version
}
public record ProjectMade(Project project) implements Act {}
public record ProjectChanged(Project project) implements Act {}
public record Proposed(RuleId rule, VersionId version, int number, Content content,
        Optional<VersionId> outdated) implements Act {}
public record Approved(VersionId version, Set<VersionId> replaced, Set<VersionId> outdated) implements Act {}
public record Rejected(VersionId version) implements Act {}
public record Withdrawn(VersionId version, Optional<VersionId> outdated) implements Act {}
public record AllowedInPublic(VersionId version) implements Act {}

public record Effect(VersionId version, State state) {}

public final class StoreFailed extends RuntimeException {
    public boolean outcomeUnknown();
}
```

Model types used above:

```java
public record Owner(Identity person) {}   // refuses an identity that is not a person
public record Rule(RuleId id, List<Version> versions) {}
public record Version(VersionId id, int number, Content content, Identity proposer, Instant at,
        Optional<ProjectId> proposedFor, State state,
        Optional<Answer> answer, Optional<PublicPermission> publicPermission) {}
public record Answer(boolean yes, Identity by, Instant at) {}
public record PublicPermission(Identity by, Instant at) {}
```

| Act | Its effects |
|---|---|
| `ProjectMade`, `ProjectChanged`, `AllowedInPublic` | none |
| `Proposed` | `version` WAITING; `outdated` OUTDATED |
| `Approved` | `version` IN_FORCE; `replaced` REPLACED; `outdated` OUTDATED |
| `Rejected` | `version` REJECTED |
| `Withdrawn` | `version` WITHDRAWN; `outdated` OUTDATED |

**Sentences.** *Shared*: tested by `StoreContract`. *Adapter*: proven by each adapter's own tests.

1. *Shared.* A change is stored as a whole when its function returns, or not at all when it throws. What the function threw reaches the caller unchanged.
2. *Shared.* When `change` has returned, every later call sees the change, also after closing and opening again.
3. *Adapter.* When `change` has returned, the change survives a killed process and a power cut. A store that cannot promise this, because it keeps data only in memory or on some system, says so.
4. *Shared.* Changes run one after the other, and the function of each runs exactly once. It reads the state it builds on, and also what it has added itself. It may add more than one act; each becomes one entry.
5. *Shared.* Everything that one question reads is from one moment.
6. *Shared.* A `ProjectView` gives exactly the rules that have a version for the asker's project or for all projects, and of each only those versions. The three yes-or-no facts of a `VisibleRule` are about the whole rule, also about versions left out. A version is proposed by the asker (`proposedByAsker`, and for version 1 `firstProposedByAsker`) if its `Proposed` entry has this project as asker and, if the project is public now, comes after the newest entry that made it public: `ProjectMade` with public, or `ProjectChanged` from private to public. A change that leaves it public does not count. The order of the entries decides, not their time.
7. *Shared.* A view is what the entries so far give. The state of a version is its newest effect. Its proposer, time and `proposedFor` come from its `Proposed` entry, its answer from the `Approved` or `Rejected` entry whose `version` it is, its public permission likewise from `AllowedInPublic`. A project is as its newest entry says. `history()` returns every entry once, complete, in the order added.
8. *Shared.* Text comes back exactly as given, except an unpaired surrogate, and times to the millisecond. The store returns what it has stored, even if the core's rules for new text would refuse it today.
9. *Shared.* A call from inside another call on the same thread, and a call after closing, throw `IllegalStateException`. A call from another thread is not refused for that reason. *For callers:* a view may be used only while its function runs, and only on the thread that runs it. A store may refuse anything else, and the shared tests do not ask what it does then.
10. *Adapter.* If storage fails, the caller gets `StoreFailed` and nothing was stored, even if the function caught the failure and went on; every later use of the view in that call throws `StoreFailed` too. Only if the store cannot tell, `outcomeUnknown()` is true; then it refuses every later call with `StoreFailed` until it is opened again.
11. *Note.* Projects, rules and the versions of a rule come in no promised order. The core sorts.

The asker and, for the owner, the identity of an entry come from the call, so an entry cannot name someone else. The store does not check who may do what; that is the core's work (PD-3, [rules.md](rules.md)).

In SQLite: `history.act` is `project-made`, `project-changed`, `proposed`, `approved`, `rejected`, `withdrawn` or `allowed-in-public`. `propose` and `add` share one private method that writes an `Entry` and one `effect` row for each of `act.effects()`. An act is read back from its own rows and its effects by state. The tables are in data-model.md. A second kind of answer later is a new act; old entries keep their meaning.
