# Contract: following changes

Package `follow` in the server. It knows nothing about charters or HTTP.

## `HeardStore`

A `Store` before another. After a `change` was stored it calls a listener with the writer: `OWNER`, `PROJECT` or `SOURCE`. Also if the store cannot tell whether it stored (`StoreFailed.outcomeUnknown`). Not for a question, a refusal, or a change that failed.

- The listener is called on the thread of the change, after the store is done with it, so it may never do more than note something. What it throws reaches nobody.
- Answers and exceptions of the store pass through unchanged.

## `Follower<K>`

Made with the keys, their work and the times; `K` is a project here. The work returns whether it succeeded; whatever it throws is a failure.

| Call | Effect |
|---|---|
| `start()` | all keys are due |
| `changed()` | all keys are due; returns at once |
| `ask(key)` | this key is due; returns at once |
| `close()` | no more work; the running work is interrupted; does not wait |
| `ended()` | whether no thread of it runs |

- One thread, a daemon, made at `start()`. The work of one key at a time; keys that are due take turns, so none waits for more than one turn of each other.
- What came before the work of a key begins is served by it. What comes after leads to one more.
- After a success the key is due again after 10 minutes. After failures: 5 s, 10 s, 20 s and so on, at most 10 minutes. `changed` and `ask` cut a wait short and do not reset this row; a success does.
- `changed` and `ask` before `start()` are allowed and lose nothing.
- Times are measured with a clock that cannot jump.
