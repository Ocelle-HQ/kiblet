# The trial

Throwaway code. It is not part of Kiblet and not in its build. It is removed when part B is done.

## Repeat part A

You need Claude Code (part A used 2.1.358), Python 3 and git, on Linux or a Mac. Each session starts with empty settings, so the normal sign-in of your computer does not reach it. Set `ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN` first. The agents may use the shell, so run this in a container or on a computer without private files. The sessions cost money, and the results differ each time.

```bash
for form in server both; do
  python3 run.py --work /tmp/code --out round --model sonnet --form $form --numbers 0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,19 || break
  python3 run.py --work /tmp/code --out round --model opus --form $form --numbers 5,11,12,13,19 || break
done
python3 score.py round --reading reading
python3 score.py round --unclear
```

`run.py` keeps the sessions that are already in the folder `round` and goes on where it stopped. Use a new folder for a new round.

Then two readers follow [readers.md](readers.md), and:

```bash
python3 score.py round --readers reader-1.json reader-2.json --about about.json
```

| File | What it is |
|---|---|
| `report_server.py`, `report-text.md` | the server with one tool, and the text that asks for reports |
| `scenarios.py` | the made-up conversations |
| `run.py` | runs them |
| `score.py`, `readers.md` | counts, and what the two readers do |
| `test_score.py` | planted cases that check both the choice of the correction and the counting |
| `setup-check.sh`, `plugin`, `report_command.py`, `report-text-command.md` | the next check of [how the tool gets into a cloud session](../part-b-guide.md#the-way-to-bring-in-the-tool) |
| `part-b-tryout.md` | how the two try-outs are read |
| `part_b.py`, `part-b-count.md`, `part-b-readers.md` | count part B |
