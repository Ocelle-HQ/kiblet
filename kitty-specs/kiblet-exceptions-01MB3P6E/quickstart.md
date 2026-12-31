# Quickstart

```
./gradlew verify
./gradlew :kiblet-server:bootRun
```

1. Make a project and a key as in `docs/access.md`, write a rule and approve it as in "Approve by hand".
2. Over MCP: `get_rules`, then `report_drift` with the version, a work, a place and what is wrong: "Send the work back".
3. `request_exception` with the same version, work, place and what is wrong, and a reason and side effects. `GET /owner/exceptions?state=waiting` shows it.
4. Give the password again and send `PUT /owner/exceptions/{id}/approval`.
5. `report_drift` again: "Send the work back, unless what you found is one of the breaks below", with the exception. With another work: "Send the work back, or repair it if it is yours: this rule counts", and the first work is named.
6. With a key of another project: none of it is there.
