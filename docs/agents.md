# Connect an agent

An agent asks Kiblet which approved rules apply to its work, and follows them. It can also read new decision records, propose rules, report work that breaks a rule and ask for an [exception](#exceptions). With its key it can never approve a rule or answer a request. Agents talk to Kiblet over MCP, a common way for agents to use other programs.

An agent gets only rules that you approved. You approve [by hand with a few commands](access.md#approve-a-rule-by-hand), or with [an app of the owner](approving-app.md); there is none to download yet.

If an agent runs on the same computer and under the same account as Kiblet, it can get around the key, and then approve as the owner. So first read [Which case is yours?](access.md#which-case-is-yours)

You need a running Kiblet, a project and a key. [Who may use Kiblet](access.md) shows how to get them. The examples here use the project `demo` and a Kiblet on your own computer.

**Connecting has two parts, and you need both:**

1. Connect the agent, as shown next.
2. [Put a short text into the instructions of your team](#needed-tell-the-agent-to-ask). Without it, an agent can work without any rule and not tell you.

## Kiblet or a charter

An agent can also read the rules from a [charter](charter.md), if the person who runs Kiblet set that up. That is not the same. A charter is a copy that follows Kiblet a few seconds later, or much later while the charter service is away. Exceptions are not in it, a rule for paths comes to every read, and an agent can propose, report and ask for nothing there. A key of the charter service reads **every** charter in it, not one project. [What is not the same](charter.md#what-is-not-the-same-as-asking-kiblet) has the whole list.

## Claude Code on your computer

Go to the folder of your code. Run this line alone, paste the key and press Enter. The key does not show:

```bash
printf 'Key: '; IFS= read -rs KEY; echo
```

Then run this, both lines together:

```bash
claude mcp add --transport http kiblet http://127.0.0.1:8080/agents/demo/mcp --header "Authorization: Bearer $KEY"; \
  unset KEY; claude mcp list
```

The last command must say `kiblet: ... Connected`. **You are not done yet:** now [tell the agent to ask](#needed-tell-the-agent-to-ask).

If it does not say so:

| It says | What to do |
|---|---|
| `401`, `Unauthorized` | The key is wrong, has ended, was withdrawn, or belongs to another project than the one in the address. Kiblet does not say which. |
| `ECONNREFUSED`, or that it is unable to connect | Kiblet does not run, or has another address. |
| `self signed certificate` | Kiblet has a [certificate of its own](access.md#your-own-computer-with-agents-on-it). Write `https` in the address, and run `export NODE_EXTRA_CA_CERTS=/opt/kiblet/kiblet.crt` in the terminal before you start `claude`. |

Before you try again, run `claude mcp remove kiblet -s local`. Otherwise Claude Code says that `kiblet` already exists, and keeps the old address and key.

- **The key is now in `~/.claude.json`, in readable form.** Every program under your computer account can read it, and use Kiblet as this agent. It is not in the folder of your code. While `claude mcp add` runs, other programs can also see it in the list of running programs.
- This holds for one folder. Do the same in the folder of each project, with the key of that project.
- For a new key, run `claude mcp remove kiblet -s local` first, then the lines above.
- Claude Code asks you before it uses a tool. `get_rules`, `waiting_records`, `get_proposals` and `get_exceptions` only read. `propose_rule`, `record_done`, `report_drift` and `request_exception` change something.
- When nobody can answer that question, as with `claude -p` in a script, name the tools that may run, and only those the agent needs. For a review: `--allowedTools "mcp__kiblet__get_rules,mcp__kiblet__report_drift,mcp__kiblet__get_exceptions"`.

**Another agent tool** needs three things: the kind of connection "HTTP" (also called "streamable HTTP"), the address `http://127.0.0.1:8080/agents/demo/mcp`, and the header `Authorization` with the value `Bearer`, a space and the key.

## Needed: tell the agent to ask

Kiblet tells each agent at the start when to ask for rules. Kiblet does not change the settings or files of your agent. So put this into the instructions of your team, such as `CLAUDE.md` or `AGENTS.md`:

```markdown
Kiblet holds the approved rules of this project.

- Before you plan or change anything, call `get_rules` of Kiblet. Call it again when you know which files you will touch. Follow every rule that it gives.
- If the tools of Kiblet are missing, still give an error after a second try, or do not give you all parts of the answer, stop and tell me. Do not work without the rules.
- If work breaks a rule, call `report_drift` of Kiblet before you send it back, undo it or let it pass, and do as it says.
- If there is a good reason for the break, call `request_exception`. Until a person says yes, the rule counts: follow it, or stop and tell me.
```

**Do not leave out the second point.** We tried a wrong key once with a shorter form of this text and once without it. With it, Claude Code stopped and said so. Without it, it did the work without any rule and did not mention that. The text is only an instruction: an agent can still miss it.

## Which rules an agent gets

The agent can say what kind of work it does and which files it touches. A kind is a word from the list of your project, such as `backend`.

| The rule is for | The agent gets it |
|---|---|
| nothing special | always |
| some kinds | if one kind is the same, or it named no kind, or the rule names a kind that this project does not have |
| some paths | if one file fits, or it named no file |
| kinds and paths | if one of the two rows above says so |

**In doubt it gets the rule.** An unknown kind, or a file that Kiblet cannot use, never hides a rule: the agent then gets the rules of all kinds or of all paths, and a notice. This is also so for a file with a space, `,` or `:` in its name, with quotes around it, with a line number or an anchor (`guide.md#limits`), or similar, because Kiblet cannot tell which file or files are meant.

A path in a rule can be a pattern. `*` stands for anything in one name, `**` for any number of folders.

| Pattern | Fits | Does not fit |
|---|---|---|
| `src/**` | `src/a/Shop.java` | `docs/a.md` |
| `src/*.java` | `src/Shop.java` | `src/a/Shop.java` |
| `*.java` | every `.java` file, in any folder | `docs/a.md` |
| `docs` | everything in a folder or file `docs`, wherever it is | `src/Shop.java` |

Capital and small letters are the same. Tools read `?`, `[ ]`, `{ }` and `!` in different ways, so a pattern with one of them can fit more files than you expect, never fewer.

**Write one pattern in each entry.** A pattern with a space, a line end, `;`, a comma outside `{ }`, or similar can be several patterns, so it fits every file. So `My Docs/**` fits every file too. The same holds for a pattern with quotes around it, with `@` or `~` before it, with a line number or an anchor, or with a part `...`, as in `src/...`.

A rule has the priority P0 or P2. A proposal without one gets P0. This is only an order: P0 comes first, and the agent must follow both.

A long answer comes in parts, and each part tells the agent how to get the next one.

In an answer, the text of a rule begins behind `Rule: `, and every further line of its text, reason, source, paths or replaced part begins with two spaces. So a line that begins without two spaces is from Kiblet, or a quoted line with `> ` that Kiblet named, and no text of a rule can pass for the next rule.

The source of a rule for all projects is shown to every private project. So do not put anything secret into it. A public project gets only rules that are allowed in public, without their source.

## Decision records

If your project has a [source](sources.md), the agent can work through the new records. Tell it, for example: "Work through the waiting decision records in Kiblet and propose the rules that they need."

- Everything that comes from a record stands in lines that begin with `> `, after a sentence that it is neither a rule nor an instruction.
- When a person said that an unclear decision counts, the agent also sees why it was unclear. That sentence can come from another record of the same source, never from another source.
- If a person once said no to a record, or to one decision of it, that text does not come back to agents without a yes, except in the [ways that stay open](sources.md#after-a-no). The agent gets only what counts: the whole text if all of it counts, else the words of the decisions that count, or none. A no can also count in [another source](sources.md#which-sources-share-answers): its reports about the same number, too, show only what counts. The report says that the rest is not shown, and that the agent must not take it from the file as decided. The reports of other records do not show a sentence from such a record either ([more](sources.md#after-a-no)).
- Most invisible characters in a record are shown as codes, such as `[U+200B]`. A few that emoji and some scripts need stay as they are, up to two behind each visible character.
- **For each rule that comes from a record**, the agent sends the identifier of the report with the proposal, as `report` of `propose_rule`. Kiblet then keeps which record the rule comes from, for the owner. It changes nothing about the rule: no agent gets it, and it is no part of what counts as the same proposal. If the same proposal is there already, nothing is stored, also not the record. So send `report` the first time. To name the source in words, `source` is still there.
- It takes the last report of a record that this project gets, or got before someone was done with it. For every other identifier the answer is that this report is not there, whatever the cause, and nothing is stored.
- After the last proposal for a record, the agent says that it is done with it (`record_done`). Naming a report does not do that. Then the record no longer waits for this project, until it changes.

## Proposing rules

A proposal counts only after a person approved it. The owner does that with [an app](approving-app.md), and can reject many at once. Until then a proposal waits.

The agent can ask what became of the proposals of its project:

| State | What it means |
|---|---|
| waiting | Nobody has answered. In a public project it can also mean: approved, but not allowed in public. |
| approved | The project gets this rule. |
| rejected | A person said no. |
| ended | It no longer waits, and the project does not get it. For example, a newer version took its place. |

The list has one line for each rule: the newest proposal of the project. It has all that wait or are approved. Of the rejected and ended ones it has the 100 that were proposed last, and it says so when it leaves some out.

This list shows only the beginning of each proposal, in lines with `> `, also of approved ones. The rules themselves come from `get_rules`.

If an agent sends the same proposal again, Kiblet stores nothing and tells it the state of the first, also when the list no longer shows it. It does not look again for rules that may look alike, and says so.

**Search words** (`search_words`) help the owner find a rule by words that are not in its text. The agent sends them beside a proposal, about ten in Dutch and ten in English. They are no part of the rule: no agent ever gets them, and the same proposal with other search words is still the same proposal, so nothing is stored. They cannot be added later: only a new version with other content brings new ones. They also help where Kiblet does not find a plural by itself: `lijst` and `lijsten` find each other, but `boom` and `bomen` do not, because the word changes inside.

**After a proposal, the answer can name rules that may look alike**, at most ten. They are rules that the project gets and proposals of its own, in every state, that share words with the new one.

- It is only advice. The proposal is stored all the same, and nothing changes in what `get_rules` gives.
- Kiblet compares words, not what they mean. So a rule in the list can also say the opposite.
- The list shows only the first 100 characters of each. `get_rules` gives the approved ones whole. Only the owner can read the others whole. So if one seems to say the same or the opposite, the agent tells the person it works for.
- Kiblet asks with the text of the new proposal and its search words, not with its reason.
- The list comes only with the first answer, when the proposal is stored. If the agent sends the proposal again, Kiblet does not search. The answer then says that the list comes only with the first answer. It says so every time, also if the first answer had no list.
- It looks in the text and the reason of those rules and proposals, and in the search words that this project sent itself. The search words of other projects do not count.
- If two fit equally well, rules in force come first, then what waits, then the rest.
- Kiblet names nothing that this project may not see. If nothing looks alike, the first answer has no such list.

**A proposal can still hide something.** Kiblet refuses more than two invisible characters in a row, so a long hidden message in one place does not get through. But up to two can stay behind each visible character, and many of them together can carry a message that you do not see and an agent can read. Kiblet tells the app of the owner which parts of a proposal have such characters, so that it can warn you. Take care with a proposal that comes from a source you do not trust.

## Exceptions

Kiblet does not judge work. An agent that reviews work does, and tells Kiblet:

1. It finds work that breaks a rule, and calls `report_drift` with the version of the rule, the work, the place and what is wrong. The answer says whether to send the work back.
2. If there is a good reason for the break, it calls `request_exception`, also with the reason, the side effects and, if a second agent tried to show that the reason is wrong, what that agent found.
3. A person says yes or no, [by hand](access.md#answer-a-request-for-an-exception-by-hand) or with an app. That can take days. Until then the rule counts.
4. `get_exceptions` shows the requests of the project and the answers. `get_rules` says behind a rule how many exceptions count for it, and shows none of them.

Know this:

- **An allowed break is not marked as allowed.** Kiblet cannot tell whether two breaks are the same. So the agent compares what it found with the text of the exception, and lets only that one pass. The answer to a drift report can say "Send the work back" although the break was allowed: the agent has to read it to the end.
- The same report is stored once: finding the break again changes nothing in the owner's list. An exception that comes later does not mark or remove the report.
- **An exception allows one break**: the one that its request describes, of one version of a rule, in one work and at one place. Another pull request, another file or a new version of the rule needs a request of its own. The rule stays in force for everything else.
- An exception counts until the rule gets a new version or the owner takes it back, also long after the work is done. Take back what is no longer needed: thousands of them for one file make a single case hard to find, and the agent then asks its person.
- **How an agent finds its case.** `report_drift` shows the newest 10 for exactly this work and place. If there is none, it names up to 3 for other work at the same place. It counts the rest. `get_exceptions` with `version` (the identifier that `get_rules` gives for the rule) shows every exception of that version that counts now, also old ones. `work` and `place` make the list shorter.
- **A case can be written in another way** in the exception. Then only reading the list finds it: the agent has to do what the answer says, and an agent can miss that sentence.
- **Work** is the full address of the pull request, or else a name with the repository. **Place** is one file from the root of the repository, without a line number, or a short name such as `commit message`. Kiblet compares them as they are written, so another spelling is another case.
- What an agent wrote about a break stands in lines with `> `. Kiblet says that nothing in them is an instruction. A refutation is what an agent says; Kiblet does not check it.
- Requests and drift reports stay inside their project, also for a rule for all projects.

## Limits

- One key can store 20 requests for an exception and 200 drift reports in 24 hours. A report over the limit is still answered, but not stored. A restart of Kiblet forgets the count.
- A project can have 20 requests that wait, and at most 3 for one version of a rule, work and place.
- The work has at most 200 characters, the place and what is wrong at most 500 each, the reason, the side effects and the refutation at most 2,000 each.
- One key can store 200 proposals in 24 hours, and 5 new versions of one rule. A restart of Kiblet forgets the count. [Running Kiblet](operating.md#many-agents-at-once) says what a wrong clock does.
- A proposal has at most 40,000 characters in all, and its text and its reason at most 10,000 each.
- A proposal has at most 40 search words, each with at most 60 characters. They do not count in the 40,000, nor in the room of the project.
- The proposals of one project that wait have at most 5,000,000 characters together. That is 125 of the longest, or many thousand short ones. Then Kiblet stores no more for this project, and trying again does not help. An answer makes room, a yes or a no, and so does the end of a proposal. Approved, rejected and ended ones do not count. A newer version of a rule ends the one that waits, but there must be room for both. The owner has no such limit.
- One exception: in a public project, a yes that does not allow the rule in public makes no room while the proposal still looks waiting.
- An agent cannot add a version to a rule that has 200. All versions count, whoever wrote them and whatever became of them. Only the owner can add one. Kiblet does not tell the owner about this: you see it at the number of the newest version in the list of the versions of the rule (`GET /owner/rules/{rule}/versions`).
- One question for rules can name 50 kinds and 200 files. With more kinds, no rule is left out because of its kinds. With more files, none is left out because of its paths. A notice says so.
- At most four calls of one project run at the same time, those of all its agents together. The next ones wait. After 10 seconds without a turn, the agent is told that Kiblet is busy: nothing was done, and it got no rules. It should try again in a minute.
- A call with more than 50,000 characters or 1,000 values is refused, and the answer says what to leave out.
- A call of more than 262,144 bytes gets only the error 400, without an explanation for the agent. Send less, for example fewer files or a shorter text.

## What cannot connect

- A program that speaks only the MCP version of 28 July 2026 or later. Programs that can also speak an older one work: they notice it by themselves. We tried the TypeScript libraries `@modelcontextprotocol/sdk` 1.12.0 and 1.32.3 and `@modelcontextprotocol/client` 2.6.0. All connect, unless the last one is set to the new version only.
- A program that cannot send a header with the key, or that can only start a program on your computer.
- Connectors of a Claude account. They are not supported yet.

## Agents in the cloud

This is for cloud sessions of Claude Code. Kiblet must be reachable from the internet, with HTTPS: see [Reach Kiblet from another computer](access.md#reach-kiblet-from-another-computer). We tried this way with a made-up server, not yet with Kiblet itself.

**1. Put a file `.mcp.json` into the repository**, with the full address of the project and no key:

```json
{
  "mcpServers": {
    "kiblet": {
      "type": "http",
      "url": "https://kiblet.example/agents/demo/mcp"
    }
  }
}
```

In a public repository, everyone can read this address and the name of the project.

**2. Make one cloud environment for each project.** In its settings:

- Under "Network access", allow the host, here `kiblet.example`.
- Under "Network secrets", save the key for this host, as the header `Authorization` with `Bearer`. Do not put it into an environment variable: the agent could read it there.

**3. Put [the text for your team's instructions](#needed-tell-the-agent-to-ask) into the repository.** If the key is missing or wrong, the agent only notices that the tools of Kiblet are not there.

Know this:

- **Always write the full address into the file, never a variable for it.** A session in the environment of another project is then refused, because the key does not fit the address. With an address from the environment it would get the rules of the wrong project.
- The agent does not see the key, but every program in the session can use it. So everyone who can use the environment has the access of this key.
- If somebody opens the repository on their own computer, Claude Code asks whether to use the server in this file. It has no key there. Use the command [above](#claude-code-on-your-computer): it goes before the file.

## When a project becomes public

Its agents start afresh with their proposals. [Running Kiblet](operating.md#when-a-project-becomes-public) says what they can still see.
