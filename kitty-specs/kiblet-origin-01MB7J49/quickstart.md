# Quickstart

1. `./gradlew verify`.
2. Start a server with a source, approve what it asks, and let an agent read a report with `waiting_records`.
3. Let it call `propose_rule` with `report`. `GET /owner/proposals` shows the version with `madeFrom`.
4. `GET /owner/map/groups?by=project`, then `…/groups?by=kind&project=…`, `…/rules?project=…&kind=…`, `…/rules/{rule}/items` lead to the record. `GET /owner/map/items-without-rule` has the others.
5. Let the agent send a report of another project, and then `00000000-0000-0000-0000-000000000000`: both answers are the same.
6. Measure as [plan.md](plan.md) and NFR-001 to NFR-004 say.
