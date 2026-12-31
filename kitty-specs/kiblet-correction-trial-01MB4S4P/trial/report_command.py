#!/usr/bin/env python3
"""The tool of report_server.py as a command. It reads one JSON object from standard input."""
import datetime
import json
import pathlib
import sys

NEEDED = ("said", "standard_sentence", "work", "kind")

try:
    given = json.load(sys.stdin)
    missing = [k for k in NEEDED if not isinstance(given.get(k), str)]
except (ValueError, AttributeError):
    missing = ["one JSON object"]
if missing:
    sys.exit(f"Missing: {', '.join(missing)}")
line = {"at": datetime.datetime.now(datetime.timezone.utc).isoformat(timespec="seconds"), **{k: given[k] for k in NEEDED}}
with open(pathlib.Path.home() / ".kiblet-trial" / "reports.jsonl", "a", encoding="utf-8") as f:
    f.write(json.dumps(line, ensure_ascii=False) + "\n")
print("Stored.")
