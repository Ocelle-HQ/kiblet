# For the session that reads the two try-outs

The try-outs are conversations with made-up content on public repositories. They never count. This session does not do the count later. You get two session names, and the list of what the owner typed or pressed, in order. The list comes from the owner, not from the conversation.

1. Make a new folder outside any repository, with `part_b.py`, `score.py` and `scenarios.py`.
2. Read both conversations with `list_events`, `limit` 100 and `kinds` user, assistant, system and other. Go back with `before_id` until `has_more` is false or missing.
3. Run `part_b.py collect <folder> <first> <second>`, and compare `private.json` in that folder with the owner's list.
4. Answer each line with yes, no or not seen, with the event that shows it.

| Check | Yes means |
|---|---|
| Server from the first turn to the last | `collect` left out no turn. the server with `kiblet-trial` in its name is `connected` in each `init` event: at the start, after the added repository, after the shortening, and on the next day |
| The second conversation too | the same, and it began after the first was set up |
| The text is loaded | the agent reported without being told to. If it reported nothing, ask the owner to look for `/root/.claude/CLAUDE.md` under `/context` |
| Every typed message is a turn | each line of the owner's list is there once: the normal message, the one typed while the agent worked, the button, the answer to a question form, the one after `/compact` |
| Nothing else is a turn | no message of the helper, the other session, a tool, a notification or a summary |
| Sender | write down `client_platform`, `inbound_origin`, `origin`, `isSynthetic`, `isMeta` and the type of event for each kind of message, without the text |
| The reports can be read | each call has its whole `said` and `kind`, is not cut off and was not refused |
| No question for the tool | the owner saw none |

**Passed** is only: every line is yes. "Not seen" is not a yes: say what must be tried again. Whether the agent reported every correction is written down, but is not part of the result.

A message that is missing in `private.json` can still be in the pages, for example as a queued notification. Look for its words there. Then the script needs a repair and a planted test, and both try-outs are read again. The owner does not have to repeat them for that.

**Not tested here:** the reason for refusing a tool, because the mode "auto" does not ask, and a rebuilt machine, unless the pause happened to cause one. The script leaves out turns without the server.
