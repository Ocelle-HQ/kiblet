# Try it

Needs the merged source and access missions. All names are made up.

1. Start the server, make the owner account, a project `shop` with the kinds `server` and `docs`, and a key for it, as `docs/access.md` says, and a source for `shop` with one accepted record, as `docs/sources.md` says.
2. Connect Claude Code (the guide has the exact text):
   `claude mcp add --transport http kiblet http://127.0.0.1:8080/agents/shop/mcp --header "Authorization: Bearer $KIBLET_KEY"`
3. Ask the agent to work through the waiting records. It proposes a rule and says that a person must approve it.
4. Approve it (tests: through the core; later: with an approving app).
5. Give the agent an ordinary task in a new session, without a word about Kiblet. It asks for the rules first.

Checks by hand: the key of `shop` at the address of another project gets the door's refusal; `kinds: ["servr"]` gets the list of kinds and all rules; the same proposal again names the first one.
