# Contracts

## The storage port (`OwnerView`)

```java
/** What was stored after a mark, or all of it after {@link Mark#START}. */
Changes changes(List<SourceKey> configured, Mark after, int most);

record Mark(long history, long records) {}          // core.graph; upTo() is their sum, as MapView.Position
record Changes(Set<ProjectId> projects, List<ItemLine> items, List<RuleLine> rules, Mark upTo, boolean isNewest) {}
record ItemLine(Item item, long place, int number, Reach reach, boolean isRead, SourceKey shownFrom) {}
record RuleLine(RuleId rule, long place, List<VersionLine> current, Set<ItemId> comesFrom, Set<RuleId> contradicts) {}
record VersionLine(State state, Reach reach, Set<WorkKind> kinds) {}
```

- At most `most` items and as many rules; fewer are allowed, none only if nothing of either is left up to `upTo`. `upTo` moves forward unless `isNewest`.
- An item or rule comes in the part that has its last entry or change, as it stands at that moment. One that changes between two parts comes again.
- All projects that exist are in each part.
- No text, title, address or person, but in `shownFrom`, which never leaves the memory.

## The overview (`MapView`)

```java
record Hanging(RuleCounts rule, int steps) {}
/** Shared: the current rules that hang on an item, the newest first, each once with its fewest steps. */
List<Hanging> hanging(ItemId item, Optional<RuleId> after, int most);
```

## The graph (`core.graph`)

```java
public interface GraphAdapter {
    String name();                                            // "arcadedb"
    Graph make(Path folder, List<SourceKey> configured);      // the folder is there and empty
}
public interface Graph extends AutoCloseable {
    void put(Changes part);      // as a whole, or an exception; putting it again changes nothing
    MapView map();               // its position is the mark of the last part
    @Override void close();
}
/** Asks for an answer beside the store. Empty: ask the store. Never throws, and waits for a stated time at most. */
public interface Beside {
    <A> Optional<Beside.Answer<A>> ask(Function<MapView, A> question);
    record Answer<A>(A answer, long upTo) {}
}
```

- One thread uses a graph, so an adapter need not guard against two.
- An adapter writes only into its folder, opens no port, and does not keep the process alive.

## Settings

| Setting | Default | Meaning |
|---|---|---|
| `kiblet.graph` | not set: off | `arcadedb` |
| `kiblet.graph-folder` | `kiblet-graph` in the working folder | made if it is not there |
| `kiblet.graph-size` | `200MB` | the most that the graph may take; at least `50MB` |

## Addresses of the owner

Both are `GET`, signed in only, and follow the rules of the other addresses under `/owner`.

**`/owner/graph`**

```json
{"state": "broken", "reason": "size-limit", "since": "2027-01-02T10:00:00Z", "upTo": 4711}
```

`reason` is `null` unless it is broken. `upTo` is `null` when there is no graph. With `off`, `since` is `null` too.

| Reason | Made again |
|---|---|
| `failed` | by itself, after 5 seconds and then later and later, up to an hour |
| `wrong-setting`, `folder-in-use`, `folder-not-kiblets`, `folder-unusable`, `too-little-memory`, `size-limit`, `disk-nearly-full`, `hangs` | at the next start |
| `ended-three-times` | at the next start after an orderly stop |

**`/owner/map/items/{item}/hanging?after=&limit=`**: position, projects and parts as `/owner/map/items/{item}/rules`; each entry has the fields of a rule there, and `steps`. 404 for an unknown record; an empty list if nothing hangs on it. It says nothing about who answered.
