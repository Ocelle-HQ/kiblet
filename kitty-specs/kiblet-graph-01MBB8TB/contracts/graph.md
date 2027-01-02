# Contracts

## The storage port (`OwnerView`)

```java
/** What was stored after a position, or all of it after {@link FeedPosition#START}. */
Part since(List<SourceKey> configured, FeedPosition after, int most);

// core.graph
record FeedPosition(long history, long records) {}      // upTo() is their sum, as MapView.Position
record Part(Set<ProjectId> projects, List<ItemLine> items, List<RuleLine> rules, FeedPosition upTo, boolean isNewest) {}
record ItemLine(Item item, long place, int number, Reach reach, boolean isRead, SourceKey shownFrom) {}
record RuleLine(RuleId rule, long place, List<VersionLine> current, Set<ItemId> comesFrom, Set<RuleId> contradicts,
        Set<RuleId> replacesPartOf) {}
record VersionLine(State state, Reach reach, Set<WorkKind> kinds) {}
```

- At most `most` items, and at most `most` rules or all rules of the act that reaches it: a part never ends inside one act. Fewer are allowed, also none. `upTo` moves forward unless `isNewest`.
- An item or rule comes in the part that has its last entry or change, as it stands at that moment. One that changes between two parts comes again. A rule can come before the items and rules that it names.
- All projects that exist are in each part.
- No text, title, address or person, but in `shownFrom`, which never leaves the memory.

## The overview (`MapView`)

```java
enum Connection { COMES_FROM, REPLACES_PART, CLASH }
/** {@code from}: the rule one step nearer, empty for a rule that comes from the item. */
record Hanging(RuleCounts rule, int steps, Optional<RuleId> from, Connection by) {}
/** Shared: the current rules that hang on an item, the newest first, each once with its fewest steps. */
List<Hanging> hanging(ItemId item, boolean withClashes, Optional<RuleId> after, int most);
```

Shared: of several rules one step nearer, `from` is the newest. If both kinds of connection join the two, `by` is `REPLACES_PART`. Only a link that names a part connects. None of this depends on `after` and `most`. A place in `after` is for one value of `withClashes`.

## The graph (`core.graph`)

```java
public interface GraphAdapter {
    String name();                                            // "arcadedb"
    Graph make(String folder, List<SourceKey> configured);    // the folder is there and empty
}
public interface Graph extends AutoCloseable {
    void put(Part part);         // as a whole, or an exception; putting it again changes nothing
    MapView map();               // its position is that of the last part
    @Override void close();
}
/** Asks for an answer beside the store. Empty: ask the store. It waits for a stated time at most. */
public interface Beside {
    <A> Optional<Answer<A>> ask(Function<MapView, A> question);
    record Answer<A>(A answer, long upTo) {}
}
```

- One thread uses a graph, so an adapter need not guard against two.
- An adapter writes only into its folder, opens no port, leaves no hook that waits when Java ends, and does not keep the process alive.

## Settings

| Setting | Default | Meaning |
|---|---|---|
| `kiblet.graph` | not set: off | the name of a graph adapter; the server has `arcadedb` |
| `kiblet.graph-folder` | `kiblet-graph` in the working folder | made if it is not there |
| `kiblet.graph-size` | `200MB` | the most that the graph may take; at least `50MB` |

## Addresses of the owner

Signed in only. They follow the rules of the other addresses under `/owner`, also for changes.

**`GET /owner/graph`**

```json
{"state": "broken", "reason": "failed", "since": "2027-01-02T10:00:00Z", "upTo": null, "nextAttempt": "2027-01-02T10:00:05Z"}
```

`reason` is `null` unless it is broken. `upTo` is `null` when there is no graph. `nextAttempt` is `null` unless it is made again by itself. With `off` all but `state` are `null`.

| Reason | Made again |
|---|---|
| `failed` | by itself, after 5 seconds and then later and later, up to an hour |
| `folder-in-use`, `folder-not-kiblets`, `folder-unusable`, `out-of-memory`, `size-limit`, `disk-nearly-full` | at the next start, or when the owner asks |
| `ended-three-times` | at the next start after an orderly stop, or when the owner asks |
| `wrong-setting`, `heap-too-small`, `no-answer` | only at the next start of the server |

**`POST /owner/graph/attempts`**: 202, and the graph is made at once if it is broken; else nothing happens. 409 with the code `graph-off`, or `needs-restart` if only a new start of the server helps.

**`GET /owner/map/items/{item}/hanging?clashes=&after=&limit=`**: position, projects and parts as `/owner/map/items/{item}/rules`; each entry has the fields of a rule there, `steps`, `from` (the identifier of a rule or `null`) and `by` (`comes-from`, `replaces-part`, `clash`). `clashes=false` leaves that kind of connection out of the whole walk; without it clashes count. 404 for an unknown record; an empty list if nothing hangs on it. It says nothing about who answered.
