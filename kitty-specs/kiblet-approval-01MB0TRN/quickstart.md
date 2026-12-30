# Quickstart

After the steps of issue 6 (owner account, project `demo`, sign-in), with a proposal that waits:

1. `GET /owner/proposals`: what waits, P0 first.
2. `GET /owner/versions/{id}`: the complete proposal, what it changes and what it ends.
3. `POST /owner/proof` with the password: 10 minutes.
4. `PUT /owner/versions/{id}/approval`: approved. The same request again: the same answer.
5. `PUT /owner/versions/{new random UUID}` with `rule` and `inForce` null and the whole content for `"project":"demo"`: a rule by hand, approved.
6. `GET /owner/rules`: both.
7. `GET /owner/versions/{id}/public-preview`, then `PUT .../public-approval`: public projects get it too.

`docs/approving-app.md` shows each step with a command to copy.
