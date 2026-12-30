# Data model

Types: [contracts/access-port.md](contracts/access-port.md). Nothing is added to the rules database.

## The access file (SQLite)

`application_id` = `0x4B494241` ("KIBA"), `user_version` = its own layout number, layout files in `access-layout/`, beginning with `0001-access.sql`. All tables are `STRICT`. Unlike the rules, rows here are changed: a history of sign-ins is not asked for.

| Table | Columns | Rules |
|---|---|---|
| `owner` | `id`, `name`, `password_hash`, `password_set_at` | `id` is always 1: at most one row |
| `sign_in` | `id`, `fingerprint`, `app`, `begins_at`, `ends_at`, `proven_at` | `fingerprint` unique; ended rows are deleted, expired ones when a new one is added |
| `earlier_sign_in` | `id`, `fingerprint`, `begins_at` | a row for each sign-in, written with it; `fingerprint` unique; deleted by `addSignIn` 90 days after its begin. Only for counting wrong passwords |
| `agent_key` | `id`, `fingerprint`, `project`, `name`, `begins_at`, `ends_at`, `withdrawn_at` | `fingerprint` unique; index on `project`; never deleted |

## Secrets

| Secret | Form | Stored |
|---|---|---|
| Key | `kiblet_key_` and 43 characters: 32 random bytes in base64url | SHA-256 of the whole text |
| Sign-in | `kiblet_signin_` and 43 characters | the same |
| Password | 15 characters to 72 bytes, brought to the Unicode form NFC before both uses | BCrypt, strength 12 |

A fast fingerprint is enough for 256 random bits; the slow form is for what a person chose.

## Only in memory

Wrong attempts for each place: count, begin of the wait, whether a check runs. Only an attempt that got a check makes or changes an entry. At most 10,000 addresses, the oldest goes first; sign-ins are not counted in this limit and never go because of it. All are forgotten 24 hours after the last attempt. A restart forgets them.

## In the history of the rules

| Visitor | `Identity` |
|---|---|
| Owner | the owner's name, `PERSON` |
| Agent | `<name of the key> (<identifier of the key>)`, `AGENT` |

The text is stored with each entry. After the access file is lost it still names the key, and entries of one key can still be put together; its end and whether it was withdrawn are gone. New keys get new random identifiers, so no new key is ever taken for an old one.
