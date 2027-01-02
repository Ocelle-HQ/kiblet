# Try it

```sh
java -Xmx384m -jar kiblet-server.jar --kiblet.graph=arcadedb
```

1. Sign in as the owner and ask `GET /owner/graph` until it says `complete`.
2. Ask `GET /owner/map/rules`, take an item of one rule, and ask `GET /owner/map/items/{item}/hanging`.
3. Start again without the setting: `/owner/graph` says `off`, `kiblet-graph/graph` is gone, and the second answer is the same.
4. Turn it on again with `--kiblet.graph-size=50MB` or a folder that is read-only: the server starts, a rule can be approved, and `/owner/graph` says why there is no graph.
