---
affected_files: []
cycle_number: 1
mission_slug: kiblet-charter-01MB4SAF
reproduction_command:
reviewed_at: '2026-12-31T03:19:46Z'
reviewer_agent: claude
wp_id: WP01
---

# Review of WP01: changes needed

One blocking finding. Part one (what an agent gets, its address, the OpenAPI file) has none.

## Blocking

**B-1 `HeardStore`: a stored change can stay unheard.** `heard` tells the listener after a normal return and after `StoreFailed` with `outcomeUnknown()`. Anything else that is thrown after the change was stored passes without a call. The SQLite adapter can do that: `SqliteStore.commit` catches only `SQLException`, and after the native `COMMIT` its driver still reads the generated keys and makes objects. An `OutOfMemoryError` there reaches the caller as it is, with the change stored. The server lives on, because a request has a virtual thread. A listener that marks a state as old is then not called, so a charter could be shown as up to date with old rules for up to 10 minutes. This breaks "After a `change` was stored it calls a listener" in contracts/following.md.

Seen with a store that stores the change of the owner and then throws `OutOfMemoryError`: the project is there, heard `expected: <[OWNER]> but was: <[]>`.

Fix: note when the function of the change has returned. Call the listener for

- a normal return;
- a `StoreFailed` whose outcome is unknown;
- anything else that is thrown after the function returned, but not a `StoreFailed` whose outcome is known.

What the function itself throws, such as `Refused`, stays unheard. So the contract needs no change. In short:

    var decided = new AtomicBoolean();
    try {
        answer = store.apply(changes -> {
            var result = change.apply(changes);
            decided.set(true);
            return result;
        });
    } catch (Throwable e) {
        if (e instanceof StoreFailed failed ? failed.outcomeUnknown() : decided.get()) {
            tell(writer);
        }
        throw e;
    }
    tell(writer);

Test: an inner store that stores and then throws an `Error`, for each writer: heard once, and the same error reaches the caller. And a function that throws an `Error`: not heard.

## Not blocking, but do them in the same round

- **N-1 `Follower.changed`** goes over the list with `forEach`, which makes an iterator. With too little memory no key becomes due, and `HeardStore` hides the error. Use a loop over the index, as `next` does.
- **N-2 `Follower.start`**: a second call makes a second thread. After `close()` the first one still waits, and `ended()` says true. Fix: `if (!closed && thread == null)`, with a test.
- **N-3 An interrupt that comes late**, while the follower waits and is not closed, ends the thread for good, and later changes are not served. The comment in `run` says that only `close()` can do it, but a helper of the work could too. Fix: catch `InterruptedException` around `timedWait` in `next` and let the loop look at `closed`. Then `run` needs no `catch`. With a test.

All four fixes were tried together in a scratch copy: the tests of `follow` and the new ones are green.
