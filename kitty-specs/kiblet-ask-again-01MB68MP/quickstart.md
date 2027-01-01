# Quickstart

```
./gradlew verify
./gradlew weekly   # once, before the pull request is handed over
```

1. Make an owner, a project, a key and a source as in `docs/access.md` and `docs/sources.md`.
2. Commit a record with `doc_status: draft` and "Accepted." under "Status". As the owner answer its question with `left-out`.
3. Repair only `doc_status: active` and commit. `GET /owner/questions` has a question that says that the same text was left out before. As the agent: `waiting_records` has nothing of the text.
4. Answer `accepted`. The agent gets the text. Commit another change of the file: no question.
5. The same with a no; then stop the server, change `kiblet.sources[0].name` and start it. Kiblet asks again.
