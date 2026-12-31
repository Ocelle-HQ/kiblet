# Charters

Some people use the [charter service](https://github.com/open-kitty/spec-kitty-charter) of Open Kitty. It gives agents and Spec Kitty missions the guidance of a project. With this add-on, Kiblet copies the approved rules of a project into a charter there, and keeps the copy right. The add-on is off until you set it up. A charter is only a copy: nothing in the charter service ever changes a rule.

A **charter** is one pack and one activation in the charter service, both named `kiblet-<project>`. It has exactly the rules that an agent of that project gets from Kiblet with `get_rules`, without kinds and files.

To start, read *First*, *Turn it on*, *Is it there?* and *Connect an agent*. The rest is for later.

## First: who can read a charter

**A key that may read one charter can read all of them.** The charter service knows no projects and no rights for each activation. So:

- One charter service holds only projects whose agents may read each other's rules.
- A private project that others must not read needs a charter service of its own.
- Do not give an agent of a public project a key to a service that holds a private one.
- **Give an agent a key that only reads.** A key that can publish or compose could change what other agents read.

Kiblet publishes to one charter service only.

**An agent that runs under your computer account can read the files of the keys, and the folder of the charter service.** With them it can change what agents read. So keep Kiblet, the charter service and their keys under an account that no agent uses, or on another computer ([which case is yours](access.md#which-case-is-yours)). Only the agent's key goes to the account of the agent.

**With `http`, another account on the same computer can get Kiblet's key.** While the charter service is stopped, any program there can take its port, and Kiblet sends it the key at the next attempt. An agent's key is lost in the same way. So use `https` where agents run on that computer: a program without the right certificate gets no key.

## Turn it on

You need a charter service of the line 0.2 or 0.3 with registration switched on (`charter.registration.enabled=true`), a project that exists in Kiblet, and keys of the charter service: one for Kiblet and one for each agent. We tried it with 0.2.0 and 0.3.0 on the same computer, over `https` only with 0.3.0 and a certificate of our own, and not with the service in a container.

**To turn it off again**, remove the three settings `kiblet.charter` and restart Kiblet. The charters stay in the service and grow old, and agents still read them. So [remove each charter](#remove-a-charter) too, or disconnect the agents.

**Before the first start after a restore of Kiblet's database**, take these settings out: the restored rules would be published within seconds, also those you had withdrawn. See [Restore](operating.md#restore).

### The keys

The charter service knows a key only by the SHA-256 of its text. Its keys have these scopes:

| Key | Scopes |
|---|---|
| Kiblet | `offering:read`, `offering:publish`, `activation:read`, `activation:compose` |
| Agent | `activation:read`. Add `offering:read` only if the agent is to open single rules with the tool `read_item` of 0.3. It then reads every pack of the service. |

The service also has a first key of its own, `CHARTER_TOKEN`, which holds every scope. Give it to nobody.

On Linux, with Kiblet as a [service](access.md#as-a-service-on-linux), the charter service gets an account too. Take a release that you have checked, and in its folder run:

```bash
sudo useradd --system --user-group --create-home --home-dir /var/lib/charter --shell /usr/sbin/nologin charter
sudo chmod 700 /var/lib/charter
sudo install -D -m 644 spec-kitty-charter-service-0.3.0.jar /opt/charter/charter-service.jar
sudo -u charter bash
```

In this shell of the account `charter`, make the keys, **once**:

```bash
cd /var/lib/charter
(umask 077; for k in charter-kiblet agent admin; do openssl rand -hex 32 > "$k.key"; done)
```

Then start the service there, with the same lines at every start:

```bash
cd /var/lib/charter
digest() { tr -d '\n' < "$1" | sha256sum | cut -d' ' -f1; }
export CHARTER_SCOPED_TOKENS="kiblet sha256:$(digest charter-kiblet.key) offering:read offering:publish activation:read activation:compose;agent sha256:$(digest agent.key) activation:read"
CHARTER_TOKEN="$(cat admin.key)" java -jar /opt/charter/charter-service.jar \
    --configRootLocation="$PWD/charter" --server.port=8090 --charter.registration.enabled=true
```

The service stops when you close this terminal. A systemd service of its own, like that of Kiblet, keeps it running.

In a second terminal, under your own account, give Kiblet its key, and the account of your agents theirs (for an agent elsewhere, copy that one file there):

```bash
sudo install -D -o kiblet -g kiblet -m 400 /var/lib/charter/charter-kiblet.key /etc/kiblet/charter-kiblet.key
mkdir -p ~/.config/kiblet
(umask 077; sudo cat /var/lib/charter/agent.key > ~/.config/kiblet/charter-agent.key)
```

If no agent runs on this computer, one account does: make the keys and start the jar in a folder of your own, and name the full path of `charter-kiblet.key` there in `token-file`. The [charter service's own guides](https://github.com/open-kitty/spec-kitty-charter/tree/main/docs/guides) say more, also about running it in a container.

### The settings of Kiblet

Add to `application.properties` in the folder where the server starts (for the service, `/var/lib/kiblet`), and restart Kiblet:

```properties
kiblet.charter.address=http://127.0.0.1:8090
kiblet.charter.token-file=/etc/kiblet/charter-kiblet.key
kiblet.charter.projects=shop,docs
```

| Setting | What it is |
|---|---|
| `kiblet.charter.address` | The address of the charter service: `https://...`, or `http://` with `localhost`, a `127.x.y.z` address or `[::1]`. No user, `?` or `#`. Over `http`, no proxy is used. |
| `kiblet.charter.token-file` | A file with Kiblet's key: a regular file with one line. It is read at each publication, so a new key needs no restart. |
| `kiblet.charter.projects` | The projects that get a charter, with commas, or `kiblet.charter.projects[0]`, `[1]` and so on. Not both forms. |

All three are needed as soon as one is there. A wrong, missing or unknown one stops the start, and the message names the setting, never its value. Kiblet reads the settings at the start only.

With `https` and a certificate of your own, Java must trust it: put it with `keytool` into a copy of Java's `cacerts`, and start Kiblet with `-Djavax.net.ssl.trustStore=` and the path of the copy.

Environment variables work too: `KIBLET_CHARTER_ADDRESS`, `KIBLET_CHARTER_TOKENFILE`, `KIBLET_CHARTER_PROJECTS`. The address and the projects from the environment take the place of those in the file. `KIBLET_CHARTER_TOKENFILE` cannot replace a `token-file` of the file: Kiblet sees the same setting under two spellings and does not start.

A named project that does not exist yet gets its charter when you make it. Until then its state says `no-project`.

**Never set the Java setting `jdk.httpclient.HttpClient.log` with `headers` (or `all`) for this server.** Java then writes Kiblet's key into the log.

## Is it there?

With the sign-in of [the owner](access.md#sign-in-make-a-project-and-a-key):

```bash
curl -sS -H @<(auth "$SIGNIN") "$KIBLET/owner/charters"; echo
```

```json
{"on":true,"items":[{"project":"shop","charter":"kiblet-shop","upToDate":true,"reason":null,
  "since":"2027-01-15T08:00:00.123Z","atLeast":false}]}
```

`upToDate` is `true` when the charter had the right rules at the last look and you changed nothing since. `reason` says why it is not, and `since` since when. With `atLeast` `true`, `since` is only the start of Kiblet, and it may have been so before. The `charter` is the name: `kiblet-` and the project identifier, or, if the service does not accept that (two hyphens in a row, or too long), `kiblet-` and 32 letters and digits made from the identifier.

A new attempt, for example after you fixed something:

```bash
curl -sS -X POST -H @<(auth "$SIGNIN") "$KIBLET/owner/charters/shop/attempts"
```

It answers at once, before the publication has run.

Kiblet publishes after each change of yours and after each start, one project at a time, and looks again 10 minutes after each success. After a failure it tries again by itself: after 5 seconds, then after longer waits, at most 10 minutes. A slow service holds up all projects, because one waits for the other: some can show `pending` for minutes. A change by hand to Kiblet's pack or activation is put back at the next look, unless it makes the name taken (`name-taken`). Approvals and `get_rules` never wait for the charter service.

To see what an agent of a project gets, and how many rules are left out and why, without reading the charter: `GET /owner/projects/shop/agent-rules?kind=code` ([owner.yaml](../openapi/owner.yaml)).

## Connect an agent

The agent gets the address of the service, the name of the charter and a key that only reads. It does not need Kiblet.

**Always ask for the whole text.** The usual list of the charter service has no texts, and a title is only the first line of a rule, with `(title only: read the whole rule)` behind it.

**A kind of work** is told as `kind:docs`. The service marks a rule that is for other kinds as `inapplicable`, and still returns it. A rule with paths, and a rule in doubt, has no condition. **A kind that the project does not declare, or one with two hyphens in a row, is refused, and no rule comes**, where Kiblet would give all rules for an undeclared kind. Then ask again without kinds.

Its key is in the file `~/.config/kiblet/charter-agent.key` of its account, see above.

**If the computer has a web proxy, set `no_proxy=127.0.0.1` where you start the agent**, or add it to the list there. Without it Claude Code sends the key to the proxy, in readable form. The `curl` commands here have `--noproxy` for the same reason.

### 0.3: over MCP

A small script gives Claude Code the key, so it is in no command line and not in Claude Code's settings:

```bash
cat > ~/.config/kiblet/charter-headers.sh <<'END'
#!/bin/sh
printf '{"Authorization":"Bearer %s"}\n' "$(cat "$HOME/.config/kiblet/charter-agent.key")"
END
chmod 700 ~/.config/kiblet/charter-headers.sh
claude mcp add-json --scope user charter "{\"type\":\"http\",\"url\":\"http://127.0.0.1:8090/mcp\",\"headersHelper\":\"$HOME/.config/kiblet/charter-headers.sh\"}"
no_proxy=127.0.0.1 claude mcp list
```

The last command must say `charter: ... Connected`. With `--scope user` you have the connection in every folder. Without it Claude Code runs the script only in a folder that you have trusted.

The agent calls `get_guidance` with `"activation": "kiblet-shop"` and `"includeText": true`, and with its kinds as `"environment": ["kind:docs"]`. `read_item` opens one rule, and needs `offering:read` too.

### 0.2: over HTTP

0.2 has no MCP. The agent asks over HTTP. Put the header into a file outside the folder of your code, so the key is not in a command and not committed:

```bash
(umask 077; printf 'Authorization: Bearer %s\n' "$(cat ~/.config/kiblet/charter-agent.key)" > ~/.config/kiblet/charter.header)
curl --noproxy 127.0.0.1 -sS -H "@$HOME/.config/kiblet/charter.header" "http://127.0.0.1:8090/api/v1/activations/kiblet-shop/context?include=body&env=kind:docs"
```

Leave `env` out without kinds. Without `include=body` the answer has no texts and no titles. The text of a rule is in `artifacts[].body.directive.intent`.

### Tell the agent to ask

A connection does not make an agent ask. Put something like this into the instructions of your team, such as `CLAUDE.md` or `AGENTS.md`. This is for 0.3; for 0.2, write the `curl` command above in place of the first point. We tried it with Claude Code and 0.3.0.

```markdown
The rules of this project are in the charter `kiblet-shop`.

- Before you plan or change anything, call `get_guidance` with `activation` `kiblet-shop` and `includeText` true.
- Follow every rule that it gives, and read the whole text, not only the title. A mark `inapplicable` means that the rule is for other work.
- Without kinds, a rule for certain kinds of work is marked `undetermined`. Its text names the kinds. Follow it if your work is of one of them, or if you are not sure.
- If a kind of work is refused, ask again without kinds.
- If you cannot read the charter, stop and tell me. Do not work without the rules.
```

## Use the pack with your own

You can name the pack `kiblet-shop` in an activation of your own, together with other packs, also with the packs of several projects. You need a key with `activation:compose` for that, not the agent's and not Kiblet's. The first key has it. Run this in the shell of the account `charter`:

```bash
cd /var/lib/charter
(umask 077; printf 'Authorization: Bearer %s\n' "$(cat admin.key)" > admin.header)
curl --noproxy 127.0.0.1 -sS -X PUT -H @admin.header -H 'Content-Type: application/json' -H 'If-None-Match: *' \
  -d '{"schemaVersion":2,"packs":[{"packId":"kiblet-shop"},{"packId":"kiblet-docs"}]}' \
  http://127.0.0.1:8090/api/v1/activations/my-team
```

With the packs of two projects in one activation, a plain `kind:docs` is refused (422), and you write the name of the pack before it, once for each pack: `env=kiblet-shop::kind:docs&env=kiblet-docs::kind:docs`. Do not name an activation of your own `kiblet-<project>` for a named project.

Name the pack in an activation. Do not let another pack depend on it (`depends_on`) or refer to its rules: that can stop the publication (`held-by-a-pack`).

With Spec Kitty: its newest version cannot start a mission on such a charter yet.

## What is not the same as asking Kiblet

- **Exceptions are not in a charter.** Each rule says to ask for one in Kiblet. A charter does not say whether an exception exists.
- **Paths are not a condition.** A rule for paths is returned to every read, with its paths in the text.
- **Kinds only mark.** The service returns a rule that does not fit and marks it `inapplicable`. Asked without kinds, it marks a rule that has kinds `undetermined`, and the agent must decide itself. An unknown kind is refused, see above.
- **It is a copy that follows.** Normally a few seconds behind. While the service is away, or Kiblet cannot publish, the old charter stays, also with rules that you have withdrawn. After a kill of Kiblet during an upload, the charter can be older than the state says, for up to 10 minutes.
- **A project that becomes public** loses the rules that are not allowed in public only with the next publication. Give the agents of such a project a key only when its charter is up to date again.
- Agents cannot propose rules, report a break or ask for an exception there. There is no history.
- Two Kiblets that publish a project with the same identifier to one charter service are not supported.
- A project that you take out of the settings, or the add-on turned off, leaves the charter as it is. It grows old.

## Remove a charter

Kiblet never removes a pack or an activation. Take the project out of `kiblet.charter.projects` first and restart Kiblet, or it makes the charter again. Then, with a key that may publish and compose (registration must be on), in the shell of the account `charter`:

```bash
cd /var/lib/charter
(umask 077; printf 'Authorization: Bearer %s\n' "$(cat admin.key)" > admin.header)
curl --noproxy 127.0.0.1 -sS -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:8090/api/v1/activations/kiblet-shop
curl --noproxy 127.0.0.1 -sS -X DELETE -H @admin.header -H 'If-Match: *' http://127.0.0.1:8090/api/v1/packs/kiblet-shop
```

In this order: the service refuses to remove a pack that an activation still names. The same holds for an activation of your own that names the pack.

## Why a charter is not up to date

The log has a line when a failure begins, when its reason changes and when it ends: `Charter of shop: not up to date: unreachable`. It never has a key or a text of a rule.

| `reason` | What it means and what to do |
|---|---|
| `pending` | No failure: a change is not yet published, or the first publication since the start has not ended. If it stays for long, look into the log. |
| `no-project` | The project does not exist in Kiblet. Make it, or take it out of the settings. |
| `own-store` | Kiblet cannot read its own rules. Nothing was sent. See the log and [Running Kiblet](operating.md). |
| `token-file` | The file of `token-file` is missing, cannot be read, is not a regular file, or is not one line of visible ASCII characters. |
| `token-refused` | The service does not know the key. Check the file and the digest that the service has. The service reads `CHARTER_SCOPED_TOKENS` at its start, so restart it after a new or changed key. Making the keys again replaces all of them. |
| `may-not-read` | The key lacks `offering:read` or `activation:read`. A service in a container also refuses a host name that is not in `charter.container.allowed-hosts`. |
| `may-not-write` | The key lacks `offering:publish` or `activation:compose`. |
| `registration-off` | Start the service with `charter.registration.enabled=true`. |
| `unreachable` | Nothing answers, the connection broke, or with `https` the certificate is not trusted. For a large project it can also be a 412 or 503 that the service sent before it read all of the upload, so that registration is off can hide behind it. |
| `too-slow` | The service did not answer within 30 seconds, or the publication took over 2 minutes. |
| `version-not-supported` | The service is not 0.2 or 0.3. Kiblet writes nothing, and the old charter stays. |
| `bad-answer` | The answer was not understood, or too long, or the charter was not right after the service said that it is. Check that the address is the charter service itself, not a proxy or another program in front. |
| `name-taken` | A pack or an activation with this name is not Kiblet's, or the activation was changed to name other packs. Kiblet does not touch it. Look at it, and remove it (as above) if it is not needed. |
| `held-by-a-pack` | Another pack refers to a rule that has to go, or depends on Kiblet's pack with a version range. Find it: `curl --noproxy 127.0.0.1 -X DELETE -H @admin.header -H 'If-Match: *' "http://127.0.0.1:8090/api/v1/packs/kiblet-shop?dryRun=true"` (`admin.header` as under [Remove a charter](#remove-a-charter)) removes nothing and lists all that depends on the pack, also the activations that name it, which are no problem. Change or remove the other pack. It needs registration on. |
| `too-large` | The pack has more than 32 MiB, or Kiblet does not have the memory to make it, see below. Withdraw rules, shorten them, or give Java more memory. No change reaches the charter until then. |
| `refused` | The service refused the content for another reason, for example it has no higher version to give. Look into its log. |
| `other` | Something else. The log names the kind of error behind the reason. |

## Limits and memory

The charter service takes at most **32 MiB for one project**, all files of the pack together. Its count includes up to about 1 KiB for each rule on top of the content, so the limit comes a little earlier than the texts alone suggest. Above it the reason is `too-large`, and no change reaches the charter.

**Give Java at least 384 MB of heap for a project with thousands of long rules** (`java -Xmx384m -jar kiblet-server.jar`), and the machine or container at least 768 MB. We measured the packaged server with 3,000 rules of 9,000 characters (random letters of one byte) and a service of the line 0.3. A rule changed every 6 seconds, so Kiblet published all the time, and agents called `get_rules` one call after the other, 90 seconds for each run:

| Heap (`-Xmx`) | Add-on | Agents | Calls of `get_rules` that failed |
|---|---|---|---|
| 384 MB | on | 8 | 0 of 633 and 0 of 574 |
| 384 MB | on, the service hangs during an upload | 8 | 0 of 707 and 0 of 600 |
| 256 MB | on | 4 | 6 of 349 and 9 of 352 |
| 256 MB | on | 8 | 8 of 360 and 6 of 377 |
| 256 MB | on, the service hangs during an upload | 4 | 2 of 369 and 3 of 319 |
| 256 MB | off | 8 | 0 of 589 and 0 of 572 |

They failed for lack of memory, and the agent can call again. A call took up to 4.4 seconds at 256 MB and up to 2.8 seconds at 384 MB. The process used up to 532 MB of memory at 256 MB of heap, and up to 669 MB at 384 MB. With too little memory Kiblet can also end itself, so that it can be started again. With 128 MB or less most calls can fail during a publication, or the reason is `too-large`.

With 1,000 such rules, no call failed at 256 MB. With more agents at once, give more, see [Running Kiblet](operating.md#many-agents-at-once).

With 100 rules and the service on the same computer, a change is in the charter within a few seconds.
