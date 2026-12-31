---
affected_files: []
cycle_number: 1
mission_slug: kiblet-charter-01MB4SAF
reproduction_command:
reviewed_at: '2026-12-31T07:28:33Z'
reviewer_agent: claude
wp_id: WP05
---

# Review of WP05, cycle 1: changes needed (guides only)

The guide was followed by hand in fresh folders with the released 0.2.0 and 0.3.0. What it says about settings, reading, kinds, packs of two projects, removal, the dry run and `token-file` is true of both. Four gaps are blocking. Each needs a few sentences, no code.

## Blocking

1. **An agent on the same computer can read the keys that may write** (`docs/charter.md`, *First* and *The keys*). The only worked example puts `kiblet.key`, `admin.key`, `admin.header` and the folder of the charter service under the reader's own account. An agent that runs under that account can open all of them, and then change what every other agent reads. FR-017 says that an agent never gets a token that may write. The guide does not say this. `docs/access.md` says the same about Kiblet itself.
   Fix: in *First*, in bold: "An agent that runs under your computer account can read these files, and the folder of the charter service." Then: keep Kiblet, the charter service and their keys under another account or on another computer, with a link to `access.md#which-case-is-yours`. Only `agent.key` or its header goes to the account of the agent.

2. **The guide's own commands show a key to others without saying so.**
   - `claude mcp add ... --header "Authorization: Bearer $KEY"` puts the key into the list of running programs. `docs/agents.md` says so for the same command, `docs/charter.md` does not, and this key reads every charter. Fix: the same sentence, or the way of the charter service's own guide (`headersHelper`), which has no key on a command line; if that one is used, run it first.
   - No `curl` to the charter service is protected from a web proxy. Tried: with `http_proxy` set and no `no_proxy`, the proxy got the agent's key in readable form. With `admin.header` it would be a key that holds every scope. Fix: `export no_proxy=127.0.0.1` before the first such command, with the reason, also for the 0.2 command that the agent gets (`curl --noproxy 127.0.0.1 ...` is safe in any shell).

3. **A restore can show rules that are not allowed in public** (`docs/operating.md`, *Restore*). Tried with both versions: backup, project made public, restore, start. Within about 5 seconds of the start the charter had the rules again that were never allowed in public, for every key of that charter service. The paragraph names only withdrawn rules, and "check the charters after a restore" comes too late.
   Fix: say that a project that was made public after the backup is private again and its charter gets all its rules at once. Advise to take the three `kiblet.charter` settings out before the first start after a restore, to check rules and public projects, and then to put them back and restart.
   Also: "each charter follows the restored rules" is not true of a project that was made after the backup. It says `no-project`, and its charter keeps its old rules (tried). Say so, with the link to *Remove a charter*.

4. **Following the text as it stands does not turn it on.** The keys are made in the current folder, the example setting names `/etc/kiblet/kiblet.key`, and nothing puts the file there or lets Kiblet's account read it. A reader with the service of `access.md` ends at `token-file`. And `access.md` already uses the name `kiblet.key` in Kiblet's folder for the private key of its certificate: `openssl rand -hex 32 > kiblet.key` in that folder overwrites it.
   Fix: another name, such as `charter-kiblet.key`, in all places, and one command that installs it, for example `sudo install -D -o kiblet -g kiblet -m 400 charter-kiblet.key /etc/kiblet/charter-kiblet.key`, with the plain case (same account, path of the file) beside it. Run it as written.

## Not blocking

- 0.2: `@charter.header` is relative, so the agent needs the file in the folder of the code, where it can be committed. Use a path outside it, such as `~/.config/kiblet/charter.header`.
- A kind of the project with two hyphens in a row, such as `a--b`, is refused with 400, not 422 (tried, both), although the project declares it. Say: "A kind that the project does not declare, or one with two hyphens in a row, is refused, and no rule comes."
- The team text for agents does not say what to do when a kind is refused. Add "ask again without kinds".
- `CHARTER_SCOPED_TOKENS` is read when the charter service starts: say that a new or changed key needs a restart of it, and that running the first block again overwrites the keys. Add this to `token-refused`.
- `https` was tried in this review with 0.3.0 and a certificate of its own: `unreachable` until Java trusted it (`-Djavax.net.ssl.trustStore=...`), then up to date. The guide can say how.
- Record: the restore was not in the list *Not run*. It was tried now with both versions: withdrawn rules come back, later ones go, the version of the pack still rises.
- Table, criterion 11 and SC-006: no agent read a charter over the connection that the guide gives for 0.3 (`claude mcp add`); the one that was watched used `curl`. The guide and the log say so honestly, but the table's last sentence counts it as covered. One run through Claude Code's own tools closes it, or the orchestrator decides that it is enough.
