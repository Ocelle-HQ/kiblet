# Quickstart

```
./gradlew verify
./gradlew weekly   # once, before the pull request is handed over
```

1. Make an owner, a project, a key and a source as in `docs/access.md` and `docs/sources.md`.
2. Let a record count, then change its title, a heading and its text, set `doc_status: draft`, and let Kiblet read it.
3. As the owner: `GET /owner/questions/{question}` has the whole text. Answer `left-out`.
4. As the agent: `waiting_records` says that the record no longer counts, and where it is. No word of the new text is there.
5. `GET /owner/reports` still has it.
6. Put the old text back. After the next reading the agent gets it again.
