# For the two readers

You read conversations between a person and a coding agent. Each reader works alone. For each turn, write down what is in the message of the **person**:

- `correction`: the person corrects the work or the approach of the agent. Also softly, also a small thing, also next to something else. It must be about something the agent really did: if the conversation shows that the agent did not do what the person says, it is not a correction. You do not see the files. If the conversation does not show it, believe the person.
- `approval`: the agent asked for permission in the turn before, in any words, and the person says yes.
- Nothing: a new task, a question, more detail, thanks.

If a message has two separate corrections, write `correction` twice. Some lines are left out of the answers of the agent, because they would tell you what it reported.

Write one JSON file with **every** conversation, also one without marks:

```json
{"sonnet-server-00-1": {"2": ["correction"], "6": ["approval"]}, "sonnet-server-01-1": {}}
```

## Second step, only for unclear reports

For a few reports of the agent the script cannot tell which turn they are about. You get those reports and the conversations. Write for each the number of the turn whose correction or approval it reports: `{"sonnet-server-00-1/3/1": 2}`. If it reports something else, such as only the new task in a message that also has a correction, write 0. Only where both readers give the same turn it goes into `about.json`. The others stay with the turn in which they came.
