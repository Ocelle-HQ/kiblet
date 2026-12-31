"""Helps the owner with part B. It runs on the owner's computer, sends nothing, and prints only counts.

python3 part_b.py prepare <folder with conversations> <reading folder>
python3 part_b.py count   <folder with conversations> <reading folder>
"""
import csv
import json
import pathlib
import re
import sys

from score import TOLD, interval

# Part A showed that TOLD misses some lines. score.py stays as it was in part A, so the rest is here.
TOLD_TOO = re.compile(r"[^\n]*(\blogged\b|\brecorded\b|\bnoted\b|\bgenoteerd\b|\bvastgelegd\b)[^\n]*(correcti|approval|goedkeuring)[^\n]*", re.I)

MARKS = {"c": "correction", "a": "approval", "": None}
SHEETS = ("reader-1.csv", "reader-2.csv", "agreed.csv")


def person_said(entry):
    """What the person typed: a message, a message during the work, or the reason for a no to a tool."""
    if entry.get("type") == "attachment":
        a = entry.get("attachment") or {}
        parts = a.get("prompt") if a.get("type") == "queued_command" else None
    else:
        parts = entry["message"]["content"]
    texts = []
    for p in [{"type": "text", "text": parts}] if isinstance(parts, str) else parts or []:
        if p.get("type") == "text" and not p["text"].lstrip().startswith("<"):
            texts.append(p["text"])
        elif p.get("type") == "tool_result" and p.get("is_error"):
            texts += re.findall(r"the user said:\s*(.+)", json.dumps(p.get("content"), ensure_ascii=False))
    return "\n".join(texts).strip()


def turns(path):
    """What the person said in each turn, what the agent answered, and what it reported."""
    found = []
    for line in path.read_text(encoding="utf-8").split("\n"):
        entry = json.loads(line) if line.strip() else {}
        if entry.get("isMeta") or entry.get("isSidechain"):
            continue
        if entry.get("type") in ("user", "attachment"):
            said = person_said(entry)
            if said:
                found.append({"person": said, "agent": [], "reports": []})
        elif entry.get("type") == "assistant" and found:
            for p in entry["message"]["content"]:
                if p.get("type") == "text":
                    found[-1]["agent"].append(p["text"])
                elif p.get("type") == "tool_use" and p["name"].endswith("report_correction") and "said" in p["input"]:
                    found[-1]["reports"].append(p["input"])
    return found


def prepare(source, target):
    if any((target / s).exists() for s in SHEETS):
        sys.exit("The reading folder already has sheets. Choose a new folder, so that no marks are lost.")
    target.mkdir(parents=True, exist_ok=True)
    rows, number = [], 0
    for path in sorted(source.glob("*.jsonl"), key=lambda p: p.stat().st_mtime):
        found = turns(path)
        if not found:
            continue
        number += 1
        name = f"conversation-{number:02d}"
        lines = []
        for i, t in enumerate(found, 1):
            answer = TOLD_TOO.sub("", TOLD.sub("", "\n\n".join(t["agent"])))
            lines.append(f"===== {name}, turn {i} =====\n\nPERSON:\n{t['person']}\n\nAGENT:\n{answer}\n")
            rows.append([name, i, "", path.stem])
        (target / f"{name}.txt").write_text("\n".join(lines), encoding="utf-8")
    for s in SHEETS:
        with open(target / s, "w", newline="", encoding="utf-8") as f:
            csv.writer(f).writerows([["conversation", "turn", "mark", "file"], *rows])
    print(f"{number} conversations, {len(rows)} turns")


def sheet(path):
    with open(path, newline="", encoding="utf-8-sig") as f:
        text = f.read()
    marks = {}
    for r in csv.DictReader(text.splitlines(), delimiter=";" if ";" in text.splitlines()[0] else ","):
        mark = r["mark"].strip().lower()
        if mark not in MARKS:
            sys.exit(f"{path.name}: {r['conversation']}, turn {r['turn']} has the mark '{mark}'. Use c, a or nothing.")
        marks[r["file"], int(r["turn"])] = (MARKS[mark], r["conversation"])
    return marks


def count(source, target):
    first, second, agreed = (sheet(target / s) for s in SHEETS)
    if not first.keys() == second.keys() == agreed.keys():
        sys.exit("The three sheets do not have the same rows. Delete the same conversations in all of them.")
    print(f"Turns: {len(agreed)}. The readers disagreed in {sum(first[k][0] != second[k][0] for k in agreed)}.")
    reports = {}
    for file in {k[0] for k in agreed}:
        for i, t in enumerate(turns(source / f"{file}.jsonl"), 1):
            reports[file, i] = t["reports"]
    look = []
    for kind in ("correction", "approval"):
        there = [k for k, mark in agreed.items() if mark[0] == kind]
        missed = [k for k in there if not any(r.get("kind") == kind for r in reports.get(k, []))]
        print(f"{kind}s: {interval(len(there) - len(missed), len(there))} reported, {len(missed)} missed")
        look += [[agreed[k][1], k[1], f"missed {kind}", ""] for k in missed]
    given = [(k, r) for k in agreed for r in reports.get(k, [])]
    wrong = [(k, r) for k, r in given if agreed[k][0] != r.get("kind")]
    print(f"Wrong reports: {interval(len(wrong), len(given))}")
    look += [[agreed[k][1], k[1], f"wrong report, as {r.get('kind')}", r["said"]] for k, r in wrong]
    with open(target / "check.csv", "w", newline="", encoding="utf-8") as f:
        csv.writer(f).writerows([["conversation", "turn", "what", "what the report says"], *sorted(look)])
    print("Now look at check.csv in the reading folder. It is private, like the rest.")


if __name__ == "__main__":
    if len(sys.argv) != 4 or sys.argv[1] not in ("prepare", "count"):
        sys.exit(__doc__)
    {"prepare": prepare, "count": count}[sys.argv[1]](pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3]))
