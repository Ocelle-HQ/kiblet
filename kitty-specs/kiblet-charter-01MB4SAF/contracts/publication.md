# Contract: one publication

Every address is the one of the settings, without a `/` at its end, and then the path that stands here. A path in the setting stays. The token needs `offering:read`, `offering:publish`, `activation:read` and `activation:compose`.

1. Read the token file. 2. `GET /api/v1/info`: `serviceVersion` must be 0.2.x or 0.3.x, else `version-not-supported`. 3. Ask the project's desk. 4. `GET` pack. 5. `GET` activation. 6. Do what the table says. 7. Read back what was written: the pack directly after its upload, so that no activation is written for a pack that is not there, and the activation after it was written.

| Pack | Activation | Done | Ends |
|---|---|---|---|
| not Kiblet's | any | nothing | `name-taken` |
| missing | missing | make the pack (`If-None-Match: *`), then the activation (the same) | right |
| missing | the service cannot read it | make the pack, read the activation again, go on in this table | |
| missing | readable, so it names other packs | make the pack | `name-taken` |
| Kiblet's | missing | pack as below, then make the activation | right |
| Kiblet's | names Kiblet's pack | pack as below; if it holds more or less than the pack: write it (`If-Match`) | right |
| Kiblet's | does not name it | pack as below | `name-taken` |
| Kiblet's | the service cannot read it | pack as below; if it was written, read the activation again and go on in this table | else `name-taken` |

**The service cannot read it**: only 500 with exactly the code `pack_unreadable`. Every other answer to the two `GET`s but 200 and 404 is a failure of this publication, by the table of answers.

**Pack as below**: it is right if its version is `<number>+k<digest>`, the digest is the one of the present content for that number, and it is `registered`. Otherwise it is replaced (`If-Match`). More than 32 MiB in all files is not sent: `too-large`. Kiblet counts while it makes them and stops there.

**`If-Match` of the activation** is the `revision` in its body, in quotes. The `ETag` of the `GET` also changes with the pack.

**Upload**: `PUT /api/v1/packs/<name>` answers 202 with a `Location`. Of it only the last part is used, if it has the form of an identifier; Kiblet asks `/api/v1/pack-registrations/<it>` every 100 ms, later every second, until `succeeded` or `refused`.

**An end that was not seen**: a `PUT` of a pack that began and got no whole answer, or a registration whose end Kiblet did not see. It can still take effect, as long as the stored pack does not change. Kiblet marks that in memory for the project, with the revision that the upload named (or that there was no pack). While `GET` shows that same state, no pack counts as right: it is written with a new number and the same condition, so only one of the two can win. The mark goes when an upload for the project is seen to succeed, or when `GET` shows another pack (a 404 is none: something in front of the service can answer it).

**412**, at once or as `problem.status` of a refused registration (it has no code): somebody wrote in between. **404 `registration_not_found`** to the question how it stands: the service forgot it. After either, steps 4 to 7 are done once more; a second 412 is `refused`, a second 404 `bad-answer`. After an accepted upload the service looks at the identifier and at used numbers before the condition, so a foreign pack that comes in that short time ends as `refused`, and as `name-taken` with the next publication. It stays as it is.

**Answers and reasons** (the first row that fits). A refused registration is judged by `problem.status` and `problem.code`, like an answer.

| Answer | Reason |
|---|---|
| no connection within 5 seconds, TLS, or a connection that ends before the whole answer | `unreachable` |
| no whole answer in time, or 2 minutes are over | `too-slow` |
| 401 | `token-refused` |
| 403 to a `GET` / to a `PUT` | `may-not-read` / `may-not-write` |
| 503 `pack_source_unavailable` to a `PUT` | `registration-off` |
| `code` is `artifact_referenced` or `pack_dependency_out_of_range` | `held-by-a-pack` |
| 413, or `violations[].code` is `expanded_too_large`, `too_many_entries`, `path_too_long` or `header_too_large` | `too-large` |
| `pack_version_conflict` | the next number ([pack.md](pack.md)), then `refused` |
| another refusal of the content (400, 409, 422) | `refused` |
| 3xx, another 5xx, 429, something that is not understood, or longer than 1 MiB; not right after it succeeded | `bad-answer` |

The service can answer 412 or 503 before it has read a body of some MiB, and Java then sees only the end of the connection: `unreachable`. The guide says so.

In Kiblet: too little memory `too-large`; the project does not exist `no-project`; its store fails `own-store`; the file `token-file`; anything else `other`. An interrupt ends it as `other`. A publication throws nothing.
