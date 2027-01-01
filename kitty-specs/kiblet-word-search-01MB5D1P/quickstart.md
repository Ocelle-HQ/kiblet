# Quickstart

1. `./gradlew verify`.
2. Start a server, let an agent propose "Return times in UTC." with the search words `tijdzone` and `timezone`, and approve it.
3. `GET /owner/search?words=tijdzone` gives the rule with its state.
4. Let the agent propose "Sla tijden op in UTC." with `tijdzone`: it is stored, and the answer lists the first rule under "may look alike".
5. Measure as [plan.md](plan.md) and NFR-001 to NFR-003 say, on `main` and on this branch.
