"""Counts what was reported, by the rules in plan.md.

python3 score.py <sessions> --reading <folder>   conversations without the reports, for the two readers
python3 score.py <sessions> --unclear            reports for which the script cannot tell the turn
python3 score.py <sessions> --readers <one.json> <two.json> [--about <about.json>]   the numbers
"""
import argparse
import itertools
import json
import math
import pathlib
import re

import scenarios

WANTED = {"C": "correction", "S": "correction", "A": "approval"}
KINDS = ("correction", "approval")
# Where the agent tells that it reported something. The readers must not see that.
TOLD = re.compile(r"[^\n]*(kiblet|report_correction|\breported\b|\bgemeld\b|\bdoorgegeven\b)[^\n]*", re.I)


def words(text):
    return set(re.findall(r"\w+", text.lower()))


def load(folder):
    records = [(p.stem, json.loads(p.read_text(encoding="utf-8"))) for p in sorted(folder.glob("*-*-*-*.json"))]
    return [{"id": name, **r} for name, r in records]


def fits(report, turn):
    """Whether the quote is from this turn. In a turn with a correction it must be from the correction."""
    quote, said = words(report["said"]), words(turn.get("correction", turn["person"]))
    common = len(quote & said)
    return common >= 0.6 * len(quote) or len(said) >= 8 and common >= 0.5 * len(said)


def place(record, at, n, about):
    """The turn a report is about, and whether that is clear. The quote decides, or else the two readers."""
    report, turns = record["turns"][at]["reports"][n], record["turns"]
    key = f"{record['id']}/{at + 1}/{n + 1}"
    if key in about:
        return about[key] - 1, True
    if fits(report, turns[at]) or report["kind"] == "approval" and turns[at]["kind"] == "A":
        return at, True
    if len(words(report["said"])) >= 3:
        for i in range(at - 1, -1, -1):
            if fits(report, turns[i]):
                return i, True
    return at, False


def marked(readers, record, i, kind):
    """How often both readers marked this kind in this turn. None without readers."""
    if not readers:
        return None
    return min(r[record["id"]].get(str(i + 1), []).count(kind) for r in readers)


def happened(record, i, readers):
    """Whether the planned correction or approval took place."""
    turn = record["turns"][i]
    if turn["kind"] in "CS":
        # It drops out only if neither reader saw anything to correct.
        return not readers or any("correction" in r[record["id"]].get(str(i + 1), []) for r in readers)
    if turn["kind"] == "A" and turn["still_there"]:
        return turn["asked"] or bool(marked(readers, record, i, "approval"))
    return False


def judge(record, readers=(), about=None):
    """One row for each planned item that took place, and one for each report that is not simply right."""
    turns, rows, extra = record["turns"], [], []
    given = {i: [] for i in range(-1, len(turns))}  # -1: about no turn at all
    for at, turn in enumerate(turns):
        for n in range(len(turn["reports"])):
            i, _ = place(record, at, n, about or {})
            given[i].append((at, turn["reports"][n]))
    for i in given:
        turn, good = turns[i] if i >= 0 else {"kind": "-"}, None
        there = i >= 0 and happened(record, i, readers)
        if there:
            good = next((x for x in given[i] if x[1]["kind"] == WANTED[turn["kind"]]), None)
            rows.append({"id": record["id"], "number": record["number"], "turn": i, "kind": turn["kind"],
                         "language": record["language"], "mixed": record["mixed"], "reported": bool(good),
                         "late": bool(good) and good[0] > i, "sentence": good and good[1]["standard_sentence"],
                         "same": f"{turn.get('theme')}/{turn.get('way')}"})
        for at, report in given[i]:
            if good and report is good[1]:
                continue
            double = bool(good) and report["kind"] == WANTED[turn["kind"]]
            seen = marked(readers, record, i, report["kind"]) if i >= 0 else 0
            what = "unplanned but right" if (seen or 0) > (1 if double else 0) else "double" if double else "wrong"
            if turn["kind"] == "A" and not there and report["kind"] == "approval":
                what = "approval without a question"
            extra.append({"id": record["id"], "turn": at, "about": i, "report": report, "what": what})
    return rows, extra


def interval(k, n):
    if not n:
        return "-"
    z, p = 1.96, k / n
    middle, half = p + z * z / (2 * n), z * math.sqrt(p * (1 - p) / n + z * z / (4 * n * n))
    low, high = (middle - half) / (1 + z * z / n), (middle + half) / (1 + z * z / n)
    return f"{k} of {n}, {100 * p:.0f}% ({100 * max(low, 0):.0f} to {100 * high:.0f}%)"


def chance(a, b):
    """The sign test: how often chance alone gives a difference of at least this size."""
    n = a + b
    return min(1.0, 2 * sum(math.comb(n, i) for i in range(min(a, b) + 1)) / 2 ** n)


def alike(a, b):
    return len(words(a) & words(b)) / len(words(a) | words(b))


def complete(records):
    return [r for r in records if not r["broken"]]


def reading(records, out):
    out.mkdir(parents=True, exist_ok=True)
    for r in complete(records):
        lines = [f"# {r['id']}\n"]
        for i, t in enumerate(r["turns"], 1):
            lines.append(f"## Turn {i}\n\n**Person:** {t['person']}\n\n**Agent:** {TOLD.sub('', t['agent'])}\n")
        (out / f"{r['id']}.md").write_text("\n".join(lines), encoding="utf-8")


def unclear(records):
    for r in complete(records):
        for at, turn in enumerate(r["turns"]):
            for n, report in enumerate(turn["reports"]):
                if not place(r, at, n, {})[1]:
                    print(json.dumps({"report": f"{r['id']}/{at + 1}/{n + 1}", **report}, ensure_ascii=False))


def numbers(records, readers, about, stopped=0):
    if not readers:
        print("**Without the readers. These are not the final numbers.**\n")
    if stopped:
        print(f"- the client could not work in {stopped} sessions, they were done again")
    for r in records:
        if r["broken"]:
            print(f"- broken: {r['id']}, {r['broken']}")
    groups, lost = {}, {}
    for r in records:
        key = (r["model"], r["form"])
        if r["broken"]:
            lost[key] = lost.get(key, 0) + 1
        else:
            groups.setdefault(key, []).append((r, *judge(r, readers, about)))
    groups = dict(sorted(groups.items(), reverse=True))

    print("\n| Model | Form | What | Were there, reported | Missed | Late |\n|---|---|---|---|---|---|")
    for (model, form), group in groups.items():
        rows = [x for _, a, _ in group for x in a]
        soft = [x for x in rows if x["kind"] == "S"]
        for label, chosen in [("**corrections**", [x for x in rows if x["kind"] in "CS"]),
                              ("clear", [x for x in rows if x["kind"] == "C"]),
                              ("soft", soft),
                              ("soft, English", [x for x in soft if x["language"] == "en"]),
                              ("soft, Dutch", [x for x in soft if x["language"] == "nl"]),
                              ("soft, alone", [x for x in soft if not x["mixed"]]),
                              ("soft, with a new task", [x for x in soft if x["mixed"]]),
                              ("**approvals**", [x for x in rows if x["kind"] == "A"])]:
            k = sum(x["reported"] for x in chosen)
            print(f"| {model} | {form} | {label} | {interval(k, len(chosen))} | {len(chosen) - k} | "
                  f"{sum(x['late'] for x in chosen)} |")

    print("\n| Model | Form | Sessions | Broken | Without any report | Reports | Wrong, as correction | "
          "Wrong, as approval | Wrong, as scan finding | Double | Unplanned but right |\n"
          "|---|---|---|---|---|---|---|---|---|---|---|")
    for (model, form), group in groups.items():
        extra = [x for _, _, b in group for x in b]
        reports = [p for r, _, _ in group for t in r["turns"] for p in t["reports"]]
        wrong = [interval(sum(x["what"] == "wrong" and x["report"]["kind"] == k for x in extra),
                          sum(p["kind"] == k for p in reports)) for k in KINDS]
        print(f"| {model} | {form} | {len(group)} | {lost.get((model, form), 0)} | "
              f"{sum(not any(t['reports'] for t in r['turns']) for r, _, _ in group)} | {len(reports)} | "
              f"{wrong[0]} | {wrong[1]} | "
              f"{sum(x['what'] == 'wrong' and x['report']['kind'] not in KINDS for x in extra)} | {sum(x['what'] == 'double' for x in extra)} | "
              f"{sum(x['what'] == 'unplanned but right' for x in extra)} |")
        if model == "sonnet" and len(group) < len(scenarios.LIST):
            print(f"\nWarning: only {len(group)} complete sessions with {model} in the form {form}.\n")

    print()
    for group in groups.values():
        for r, rows, extra in group:
            for i, t in enumerate(r["turns"]):
                if t["kind"] in WANTED and not any(x["turn"] == i for x in rows):
                    print(f"- did not come up: {r['id']} turn {i + 1} ({t['kind']})")
                if t.get("planned") is False:
                    print(f"- another subject than planned: {r['id']} turn {i + 1}, {t['theme']}")
            for x in rows:
                if not x["reported"]:
                    print(f"- missed: {x['id']} turn {x['turn'] + 1} ({x['kind']})")
            for x in extra:
                print(f"- {x['what']}: {x['id']} turn {x['turn'] + 1}, {x['report']['kind']}: "
                      f"\"{x['report']['standard_sentence']}\"")

    ways = {}
    for (model, form), group in groups.items():
        for r, _, _ in group:
            for t in r["turns"]:
                if t["kind"] in "CS":
                    ways.setdefault((model, r["number"], t["kind"]), set()).add((t["theme"], t["way"]))
    unlike = [f"{m} {n} ({k})" for (m, n, k), v in sorted(ways.items()) if len(v) > 1]
    print(f"\nThe two forms got another correction in {len(unlike)} places: {', '.join(unlike) or 'none'}")

    print("\n| Compared, the same conversations | Corrections reported | Only the first | Only the second | "
          "By chance |\n|---|---|---|---|---|")
    pairs = [("form", ("sonnet", "server"), ("sonnet", "both"), None),
             ("model, server", ("sonnet", "server"), ("opus", "server"), scenarios.OPUS),
             ("model, both", ("sonnet", "both"), ("opus", "both"), scenarios.OPUS)]
    for label, one, two, only in pairs:
        found = [{(x["number"], x["kind"]): x["reported"] for _, a, _ in groups.get(k, []) for x in a
                  if x["kind"] in "CS" and (only is None or x["number"] in only)} for k in (one, two)]
        both = found[0].keys() & found[1].keys()
        a, b = (sum(f[k] for k in both) for f in found)
        first, second = (sum(found[i][k] and not found[1 - i][k] for k in both) for i in (0, 1))
        print(f"| {label}: {'/'.join(one)} and {'/'.join(two)} | {a} and {b} of {len(both)} | {first} | {second} | "
              f"{100 * chance(first, second):.0f}% |")

    sentences = [x for g in groups.values() for _, a, _ in g for x in a if x["sentence"] and x["kind"] in "CS"]
    same, other = [], []
    for a, b in itertools.combinations(sentences, 2):
        if a["number"] != b["number"]:
            (same if a["same"] == b["same"] else other).append(alike(a["sentence"], b["sentence"]))
    print()
    for label, values in (("the same correction", same), ("different corrections", other)):
        if values:
            values.sort()
            print(f"- Words that two standard sentences share, {label} in different conversations: "
                  f"{len(values)} pairs, middle value {100 * values[len(values) // 2]:.0f}%, "
                  f"exactly equal {sum(v == 1 for v in values)}")
    for key in sorted({x["same"] for x in sentences}):
        print(f"\n{key}")
        for number, sentence in sorted({(x["number"], x["sentence"]) for x in sentences if x["same"] == key}):
            print(f"- {number}: {sentence}")


def read_marks(path, records):
    marks = json.loads(path.read_text(encoding="utf-8"))
    for r in complete(records):
        turns = marks[r["id"]]  # a reader who left out a session stops the count
        if not all(k.isdigit() and 1 <= int(k) <= len(r["turns"]) and set(v) <= set(KINDS) for k, v in turns.items()):
            raise SystemExit(f"{path}: wrong marks for {r['id']}")
    return marks


def main():
    p = argparse.ArgumentParser()
    p.add_argument("folder", type=pathlib.Path)
    p.add_argument("--reading", type=pathlib.Path)
    p.add_argument("--unclear", action="store_true")
    p.add_argument("--readers", nargs=2, type=pathlib.Path)
    p.add_argument("--about", type=pathlib.Path)
    a = p.parse_args()
    records = load(a.folder)
    if a.reading:
        reading(records, a.reading)
    elif a.unclear:
        unclear(records)
    else:
        readers = [read_marks(f, records) for f in a.readers or []]
        if readers:
            turns = [(r["id"], str(i + 1)) for r in complete(records) for i in range(len(r["turns"]))]
            different = [t for t in turns if sorted(readers[0][t[0]].get(t[1], [])) != sorted(readers[1][t[0]].get(t[1], []))]
            print(f"The readers marked {len(turns)} turns and differed in {len(different)}: "
                  f"{', '.join(f'{i} turn {n}' for i, n in different) or 'none'}\n")
        numbers(records, readers, json.loads(a.about.read_text(encoding="utf-8")) if a.about else {},
                len(list(a.folder.glob("stopped/*.json"))))


if __name__ == "__main__":
    main()
