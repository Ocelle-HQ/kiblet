# Contract: addresses, doors and answers

The OpenAPI file `openapi/owner.yaml` is written from this page. A sign-in or key that opens something goes in `Authorization: Bearer <secret>` only; `password` and `earlier` go in the content.

## Owner's door: `/owner/**`

| Request | Content | Success | Own refusals | Proof |
|---|---|---|---|---|
| `POST /owner/sign-ins` | `password`, `app`, and `earlier` if there is one: the last sign-in of this app | 201: `id`, `signIn` (the secret), `end`, `passwordSetAt` | 403 `wrong-password`, `proxy-setting`, 429 `wait`, 422 `bad-character`, `blank`, `too-long` | open, without a sign-in |
| `GET /owner/sign-ins` | | 200: `items`: `id`, `app`, `begin`, `end`, `current` | | |
| `DELETE /owner/sign-ins/{signIn}` | | 204 | 404 `unknown-sign-in`, also when it has ended | |
| `POST /owner/proof` | `password` | 200: `end` | 403 `wrong-password`, 429 `wait` | |
| `GET /owner/projects` | | 200: `items`: `id`, `name`, `public`, `kinds` | | |
| `POST /owner/projects` | `id`, `name`, `kinds` | 201: the project, private | 409 `project-exists`, 422 `bad-character`, `blank`, `too-long`, `too-many`, `bad-identifier` | |
| `PUT /owner/projects/{project}` | `name`, `kinds` | 200: the project | 404 `unknown-project`, 422 `bad-character`, `blank`, `too-long`, `too-many`, `bad-identifier` | |
| `PUT /owner/projects/{project}/public` | | 204, also when it is public | 404 `unknown-project` | |
| `DELETE /owner/projects/{project}/public` | | 204, also when it is private | 403 `fresh-proof-needed`, 404 `unknown-project` | **yes** |
| `GET /owner/projects/{project}/keys` | | 200: `items`: `id`, `name`, `nameInHistory`, `project`, `begin`, `end`, `withdrawnAt` | 404 `unknown-project` | |
| `POST /owner/projects/{project}/keys` | `name`, `end` | 201: the entry of the list and `key` (the secret) | 403 `fresh-proof-needed`, 404 `unknown-project`, 422 `bad-character`, `blank`, `too-long`, `end-not-later` | **yes** |
| `DELETE /owner/projects/{project}/keys/{key}` | | 204, also when it was withdrawn | 404 `unknown-key` | |

Lists are objects with `items`, so that pages can be added later. Making a project public or private has its own address, so that every rule about the proof is a rule about an address.

## Agents' door: `/agents/{project}/**`

`GET /agents/{project}` gives 200: `project`, `nameInHistory` (of the key), `end`. Issue 8 adds its addresses below `/agents/{project}/`. It is described in the guide, not in the OpenAPI file.

## Everyone

`GET /actuator/health`: `{"status":"UP"}`, or 503 with `{"status":"DOWN"}`. Nothing below this address is open.

## Answers that are not a success

One shape, `application/problem+json`: `type` (`about:blank`), `title`, `status`, `code`, sometimes `detail`, and data that belongs to the code (`retryAfterSeconds`; `field`, `position`, `limit`). Apps accept codes and fields they do not know.

| Status and code | When | Headers |
|---|---|---|
| 401 `refused` | **the refusal**: every case of FR-017, an unknown origin, an address without a door, no account yet | `WWW-Authenticate: Bearer`; always the same bytes |
| 403 `fresh-proof-needed` | valid sign-in, no fresh proof | |
| 403 `wrong-password` | the password was checked and is wrong | |
| 403 `proxy-setting` | a sign-in with `X-Forwarded-For` or `Forwarded` from a sender that `kiblet.proxies` does not name, or with a header that Kiblet does not read; nothing is checked or counted | `detail` names `kiblet.proxies` |
| 429 `wait` | waiting time, or no free check | `Retry-After` |
| 400 `bad-request`, 404 `not-found`, 405 `method-not-allowed`, 406 `not-acceptable`, 415 `unsupported-content` | only for a visitor who got in, or for the sign-in. 400 also for content of more than 16,384 bytes | |
| 404 `unknown-project`, 409 `project-exists`, 422 for the rest | what the core refuses; the code is the name of its reason in lower case with hyphens. With `field` (the name of the field as it was sent), `position` for `bad-character`, `limit` for `too-long` and `too-many` | |
| 422 `bad-identifier` | an identifier or a kind of a wrong form in the content, with `field` | |
| 422 `end-not-later`, 404 `unknown-key`, 404 `unknown-sign-in` | the end of a new key is not in the future (`field` is `end`); no such key in this project; no working sign-in with this identifier | |
| 500 `failed` | a mistake in Kiblet; the log has the cause, the answer has not | |
| 503 `storage-failed` | the store or the access file failed | |

In an address, an identifier of a wrong form is one that does not exist: `unknown-project`, `unknown-key`, `unknown-sign-in`, the refusal at the agents' door. A password that breaks the length rule is `wrong-password` and counts as one. A field that is missing or `null`, or that cannot be read as its type: 400 `bad-request` (`earlier` may be missing or `null`). A number may be read as text, but not as a password or a sign-in. `end` is a text with an offset and a year up to 9999; anything else is 400 too. If the password was changed while it was checked: `wrong-password`. If the sign-in ended while a proof was checked: the refusal.

An `earlier` that Kiblet does not know changes nothing: the address counts, and the answer does not say so. An app keeps its last sign-in for this, also after its end. If `wait` comes with `earlier`, the app can try once without it.

Outside this table: what Tomcat cannot read as a request (its own 400 page), and what a named page sends with `HEAD`, `PATCH`, `OPTIONS` or a preflight question for a method or header that is not allowed (Spring's 403). Both are the same with and without a key. A named page cannot read the refusal of the firewall, because that comes before the headers for pages; an address written in an unusual way is a mistake of the page.

## Order for one request

1. Firewall of Spring Security: an address written in an unusual way gets the refusal.
2. Origin: an `Origin` header that is not named, is there twice, or comes to health or the agents' door: the refusal.
3. A preflight question from a named page: answered.
4. The secret: fingerprint, one look-up, valid by the clock. Two `Authorization` headers count as none.
5. The rule of the address: owner, owner with a fresh proof, or key of this project. For a good key the core is asked whether the project exists.
6. Only now the content is read.
7. For a request with content, the secret and the rule are asked once more: a request can be held open, and in between the sign-in can end, the proof run out, the password change or the key be withdrawn. Then it is refused like a new one.
8. The code of the address runs.
