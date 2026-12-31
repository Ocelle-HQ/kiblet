# Quickstart

```
./gradlew verify
./gradlew :kiblet-server:bootRun
```

1. Make a project, a key and an owner as in `docs/access.md`.
2. Over MCP: `propose_rule`. As the owner: reject it. `propose_rule` with the same text: "rejected", and nothing is stored.
3. Fill the project: 125 proposals of 40,000 characters for all projects. One more is refused, and the words say that a yes or a no makes room.
4. Reject them, at most 100 with one call. The next proposal is stored.
5. `get_proposals`: the waiting one and 100 rejected ones, and that older ones are not listed.
6. With a key of another project: `get_rules` is as fast as before, and shows nothing of it.
7. `GET /owner/versions/{id}` of a rejected one: all of it is there.
