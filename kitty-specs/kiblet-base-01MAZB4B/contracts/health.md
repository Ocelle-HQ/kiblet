# Health request

`GET /actuator/health` on `127.0.0.1:8080` by default.

- `200` with a JSON object whose `status` is `UP`.
- No details without configuration.
- There is no other API. An unknown path answers `404`.
