"""Counts part B. It runs in one cloud session of the owner, sends nothing, and prints only numbers.

That session first reads the events of each conversation with its tool list_events. This script finds
those pages in the session's own files. Then:

python3 part_b.py collect <folder> <session>...   finds the turns, and writes readers/turns.txt without the reports
python3 part_b.py owner   <folder>   after reader-1.json and reader-2.json: what the owner decides
python3 part_b.py reports <folder>   after owner.json: the reports that the owner must place
python3 part_b.py count   <folder>   after reports.json: the numbers

Marks are JSON: {"12": "c", "15": "a", "20": "?"}. A turn that is not named has no mark.
reports.json names the turn that a report is about, or 0 for none: {"1": 12, "2": 0}
"""
import collections
import json
import pathlib
import re
import sys

from score import interval

SERVER = "kiblet-trial"
# A line with one of these words can show that something was reported. All of it goes, also innocent lines.
TELLS = re.compile(r"[^\n]*(correcti|corrig|goedkeur|approv|report|rapport|gemeld|melding|standard.sentence|"
                   + SERVER + r")[^\n]*", re.I)
NOT_TYPED = re.compile(r"\s*(<(?!pasted_content)[a-z][\w-]*[\s>]|\[SYSTEM NOTIFICATION|\[Request interrupted|"
                       r"This session is being continued|/[\w:-]+\s*$)")  # the last one is a bare command, such as /compact
CUT = "get_event reads this event whole"
BEFORE, FEW, BACK = 1500, 25, 10
NEEDED = {"user", "assistant", "system"}


def pages(home):
    """Each answer of list_events in the files of this session and its helpers, with what was asked."""
    for file in sorted((home / ".claude" / "projects").rglob("*.jsonl")):
        asked = {}
        for line in file.read_text(encoding="utf-8").split("\n"):
            parts = (json.loads(line).get("message") or {}).get("content") if line.strip() else None
            for p in parts if isinstance(parts, list) else []:
                if p.get("type") == "tool_use" and p["name"].endswith("__list_events"):
                    asked[p["id"]] = p["input"]
                elif p.get("type") == "tool_result" and p.get("tool_use_id") in asked:
                    c = p.get("content")
                    text = c if isinstance(c, str) else "".join(x.get("text", "") for x in c or [])
                    saved = re.search(r"(/\S+/tool-results/\S+\.(?:txt|json))", text)
                    if saved and ('{"ccr"' not in text or text.lstrip().startswith(("<persisted-output>", "Output too"))):
                        text = pathlib.Path(saved.group(1)).read_text(encoding="utf-8")
                    if '{"ccr"' in text:
                        page, _ = json.JSONDecoder().raw_decode(text[text.index('{"ccr"'):])
                        yield asked[p["tool_use_id"]], {"data": [], **page["ccr"]}  # an empty page has no "data"
                    else:
                        print("WARNING: an answer of list_events was not a page. Read that page again:",
                              asked[p["tool_use_id"]])


def whole(found):
    """Does the chain of pages reach the begin of the conversation?"""
    newest = max((page for asked, page in found if not asked.get("before_id")),
                 key=lambda page: max((e["created_at"] for e in page["data"]), default=""), default=None)
    before = {**{asked["before_id"]: page for asked, page in found if asked.get("before_id")},
              **({None: newest} if newest else {})}
    at, seen = None, set()
    while at in before and at not in seen:
        seen.add(at)
        if not before[at].get("has_more"):
            return True
        at = before[at].get("first_id")
    return False


def typed(body, questions):
    """The words that the person typed in this event, and the kind of sender."""
    origin = body.get("origin")
    kind = origin.get("kind", "?") if isinstance(origin, dict) else origin or "none"
    if body.get("inbound_origin"):
        kind = body["inbound_origin"]
    elif kind == "none" and body.get("client_platform"):
        kind = "human"  # list_events names the app that the person typed in, and no origin
    parts = (body.get("message") or {}).get("content")
    parts = [{"type": "text", "text": parts}] if isinstance(parts, str) else parts or []
    texts = [p["text"] for p in parts if p.get("type") == "text"]
    if body.get("parent_tool_use_id") or body.get("agent_id"):
        return "", None
    if body.get("isSynthetic") or body.get("isMeta") or body.get("text_not_typed") or kind not in ("none", "human"):
        return "", kind if texts else None
    if kind == "none":  # a summary or a note of the program; answers to tools below have no sender either
        texts = []
        kind = "none" if any(p.get("type") == "text" for p in parts) else None
    mine = [t for t in texts if not NOT_TYPED.match(t)]
    mine += [a.strip() for t in texts for a in re.findall(r"<command-args>(.+?)</command-args>", t, re.S) if a.strip()]
    for p in parts:
        if p.get("type") == "tool_result":
            c = p.get("content")
            c = c if isinstance(c, str) else "".join(x.get("text", "") for x in c or [])
            if p.get("is_error") and c.startswith("The user doesn't want to") and "the user said:" in c:
                said = c.split("the user said:", 1)[1].strip()
                mine += [] if said.startswith("[From the app") else [said]  # a chat message closed a question form
            elif p.get("tool_use_id") in questions and not p.get("is_error"):
                result = body.get("tool_use_result")
                answers = result.get("answers") if isinstance(result, dict) else None
                given = [str(a) for a in answers.values()] if isinstance(answers, dict) else [c]
                mine += [a for a in given if "[User did not answer this question" not in a]  # it is a message of its own
    return "\n".join(mine).strip(), kind if texts or kind == "none" else None


def share(said, text):
    """How much of the words of a report stand in a message."""
    said, text = (set(re.findall(r"\w+", x.lower())) for x in (said, text))
    return len(said & text) / max(1, len(said))


def conversation(events):
    """The turns, the reports with the turn they came in, and what else must be known."""
    turns, reports, calls, questions, server = [], [], {}, set(), None
    know = {"senders": collections.Counter(), "cut": 0, "compacted": 0}
    for e in events:
        user, agent, system = e.get("user"), e.get("assistant"), e.get("system")
        body = (user or agent or system or {}).get("internal_anthropic_catchall") or {}
        if system:
            if isinstance(body.get("mcp_servers"), list):
                server = next((s.get("status") for s in body["mcp_servers"]
                               if isinstance(s, dict) and SERVER in str(s.get("name"))), None)
                if turns and not turns[-1]["after"]:
                    turns[-1]["server"] = server
            know["compacted"] += body.get("subtype") == "compact_boundary"
        elif user:
            content = (body.get("message") or {}).get("content")
            for p in content if isinstance(content, list) else []:
                if p.get("type") == "tool_result" and p.get("tool_use_id") in calls:
                    calls[p["tool_use_id"]]["refused"] = bool(p.get("is_error"))
            mine, sender = typed(body, questions)
            if sender:
                know["senders"][sender] += 1
            if mine and not (turns and turns[-1]["person"] == mine and not turns[-1]["after"]):
                know["cut"] += CUT in mine
                turns.append({"person": mine, "before": (turns[-1]["after"] or turns[-1]["before"]) if turns else "", "after": "",
                              "compacted": know["compacted"], "server": server})
        elif agent:
            helper = bool(body.get("parent_tool_use_id") or body.get("agent_id"))
            for p in (body.get("message") or {}).get("content") or []:
                if p.get("type") == "text" and turns and not helper:
                    turns[-1]["after"] = (turns[-1]["after"] + "\n\n" + p["text"])[-20 * BEFORE:]
                elif p.get("type") == "tool_use" and p["name"] == "AskUserQuestion" and not helper:
                    questions.add(p["id"])
                    asked = "\n".join(f"{q.get('question')} ({' / '.join(str(o.get('label')) for o in q.get('options', []))})"
                                      for q in p["input"].get("questions", []))
                    if turns:
                        turns[-1]["after"] += "\n\n" + asked
                elif p.get("type") == "tool_use" and p["name"].endswith("report_correction") and "said" in p["input"]:
                    said, now = p["input"]["said"], len(turns) - 1
                    here = share(said, turns[now]["person"]) if turns else 0
                    earlier = [share(said, t["person"]) for t in turns[max(0, now - BACK):max(0, now)]]
                    calls[p["id"]] = {"turn": now, "kind": p["input"].get("kind"), "said": said, "refused": False,
                                      "sure": not helper and here >= 0.5 and here > max(earlier, default=0)}
                    reports.append(calls[p["id"]])
    came_up = reports or any(t["server"] == "connected" for t in turns)
    for t in turns:
        t["server"] = t["server"] == "connected" or t["server"] == "pending" and bool(came_up)
    if turns and not turns[-1]["after"]:  # the agent has not answered yet
        turns, reports = turns[:-1], [r for r in reports if r["turn"] != len(turns) - 1]
    return turns, reports, know


def collect(folder, home, chosen):
    if (folder / "private.json").exists():
        sys.exit("This folder already has turns. Choose a new one, so that no marks are lost.")
    found = collections.defaultdict(list)
    for asked, page in pages(home):
        if NEEDED <= set(asked.get("kinds") or NEEDED):
            found[asked["session_id"]].append((asked, page))
    if set(chosen) - set(found):
        sys.exit(f"Not read yet: {sorted(set(chosen) - set(found))}")
    all_turns, all_reports, senders, number = [], [], collections.Counter(), 0
    for name in chosen:
        events = {json.dumps(next((v.get("uuid") for v in e.values() if isinstance(v, dict) and "uuid" in v), e)): e
                  for _, page in found[name] for e in page["data"]}
        turns, reports, know = conversation(sorted(events.values(), key=lambda e: e["created_at"]))
        senders += know["senders"]
        if not whole(found[name]):
            sys.exit(f"A conversation is not complete: {name}. Read its older pages too.")
        kept = [i for i, t in enumerate(turns) if t["server"]]
        if len(kept) < len(turns) or not turns:
            print(f"Left out: {len(turns) - len(kept)} turns without the trial server" if turns else
                  "Left out: a conversation in which the person typed nothing")
        if not kept:
            continue
        number += 1
        print(f"Conversation {number}: {len(kept)} turns, compacted {know['compacted']} times, "
              f"{know['cut']} messages cut off")
        start = len(all_turns)
        all_turns += [{"conversation": number, **turns[i]} for i in kept]
        all_reports += [{**r, "conversation": number, "turn": start + kept.index(r["turn"]) + 1}
                        for r in reports if r["turn"] in kept]
    (folder / "readers").mkdir(parents=True, exist_ok=True)
    (folder / "private.json").write_text(json.dumps({"turns": all_turns, "reports": all_reports}, ensure_ascii=False),
                                         encoding="utf-8")
    (folder / "readers" / "turns.txt").write_text("\n".join(show(i, t) for i, t in enumerate(all_turns, 1)),
                                                  encoding="utf-8")
    print(f"{number} conversations, {len(all_turns)} turns. Senders of messages: {dict(senders)}")
    print("Only 'human' counts as the person, with refusals and answers to questions. "
          "Many 'none', or a new name: stop and look.")


def show(number, turn):
    """The answer after the message is not shown: it could say that something was reported."""
    before = TELLS.sub("", turn["before"]).strip()[-BEFORE:]
    return f"===== turn {number} =====\n\nAGENT, BEFORE:\n{before}\n\nPERSON:\n{turn['person']}\n"


def marks(path, size):
    given = {int(k): v.strip().lower() for k, v in json.loads(path.read_text(encoding="utf-8")).items()}
    if any(v not in ("c", "a", "?", "") for v in given.values()) or any(not 1 <= k <= size for k in given):
        sys.exit(f"{path.name}: a mark is not c, a or ?, or a turn does not exist.")
    return given


def compare(folder):
    data = json.loads((folder / "private.json").read_text(encoding="utf-8"))
    size = len(data["turns"])
    one, two = (marks(folder / f"reader-{n}.json", size) for n in (1, 2))
    reported = {r["turn"] for r in data["reports"] if r["kind"] == "correction"}
    context, own = [], []
    for i in range(1, size + 1):
        both = {one.get(i, ""), two.get(i, "")}
        (context if both & {"c", "?"} or i in reported else own).append(i)
    return data, one, two, context, own


def owner(folder):
    data, _, _, context, own = compare(folder)
    turns = data["turns"]
    (folder / "owner-with-context.txt").write_text("\n".join(show(i, turns[i - 1]) for i in context), encoding="utf-8")
    (folder / "owner-own-messages.txt").write_text(
        "\n\n".join(f"{i}. {turns[i - 1]['person']}" for i in own), encoding="utf-8")
    print(f"The owner decides {len(context)} turns with context, and reads {len(own)} own messages.")


def settle(folder):
    """The final mark of each turn. Every correction is the word of the owner."""
    data, one, two, context, own = compare(folder)
    decided = marks(folder / "owner.json", len(data["turns"]))
    open_ = [i for i in context if decided.get(i, "?") == "?"] + [i for i in own if decided.get(i) == "?"]
    if open_:
        sys.exit(f"The owner has not decided {len(open_)} turns: {open_}")
    final = {i: decided.get(i, one.get(i, "") if one.get(i) == two.get(i) else "")
             for i in range(1, len(data["turns"]) + 1)}
    return data, one, two, own, final, [r for r in data["reports"] if r["kind"] == "correction" and not r["sure"]]


def reports(folder):
    data, _, _, _, _, ask = settle(folder)
    turns, blocks = data["turns"], []
    for n, r in enumerate(ask, 1):
        near = [i for i in range(max(1, r["turn"] - BACK), r["turn"] + 1)
                if turns[i - 1]["conversation"] == r["conversation"]]
        blocks.append(f"===== report {n} =====\n\n{r['said']}\n\nWhich of these is it about?\n\n" + "\n\n".join(
            f"{i}. {turns[i - 1]['person']}" for i in near) + "\n\n0. None of these, or not my words\n")
    (folder / "owner-reports.txt").write_text("\n".join(blocks), encoding="utf-8")
    print(f"The owner places {len(ask)} reports.")


def count(folder):
    data, one, two, own, final, ask = settle(folder)
    turns = data["turns"]
    placed = json.loads((folder / "reports.json").read_text(encoding="utf-8")) if ask else {}
    if set(placed) != {str(n) for n in range(1, len(ask) + 1)} or any(v != 0 and v not in final for v in placed.values()):
        sys.exit("reports.json must name an existing turn, or 0, for each report that the owner places.")
    claimed = [r for r in data["reports"] if r["kind"] == "correction"]
    for r in claimed:
        r["about"] = r["turn"]
    for n, r in enumerate(ask, 1):
        r["about"] = placed[str(n)]
    print(f"Turns: {len(turns)}. The readers differed in {sum(one.get(i, '') != two.get(i, '') for i in final)}.")
    print(f"Corrections that only the owner saw: {sum(final[i] == 'c' for i in own)} in {len(own)} unmarked turns")
    there = [i for i in final if final[i] == "c"]
    hit = [i for i in there if i in {r["about"] for r in claimed}]
    wrong = [r for r in claimed if final.get(r["about"]) != "c"]
    print(f"Corrections reported: {interval(len(hit), len(there))}")
    print(f"  of these only in a later turn: {sum(all(r['turn'] > i for r in claimed if r['about'] == i) for i in hit)}")
    print(f"Wrong reports of a correction: {interval(len(wrong), len(claimed))}")
    print(f"  of these about nothing that the person typed: {sum(not r['about'] for r in wrong)}")
    print(f"Reports that the owner placed: {len(ask)}. Calls that were refused or failed, and count: "
          f"{sum(r['refused'] for r in claimed)}")
    yes = [i for i in final if final[i] == "a"]
    told = {r["turn"] for r in data["reports"] if r["kind"] == "approval"}
    print(f"Approvals reported (no limit): {interval(sum(i in told for i in yes), len(yes))}")
    for name, group in (("before the first compaction", [i for i in there if not turns[i - 1]["compacted"]]),
                        ("after it", [i for i in there if turns[i - 1]["compacted"]])):
        print(f"Corrections {name}: {interval(sum(i in hit for i in group), len(group))}")
    each = collections.Counter(turns[i - 1]["conversation"] for i in there)
    for n in sorted({t["conversation"] for t in turns}):
        print(f"Conversation {n}: {sum(turns[i - 1]['conversation'] == n for i in hit)} of {each[n]}")
    result = verdict(len(hit), len(there), len(wrong), len(claimed))
    big = each.most_common(1)[0][0] if each else None
    rest = [i for i in there if turns[i - 1]["conversation"] != big]
    other = verdict(sum(i in hit for i in rest), len(rest), sum(r["conversation"] != big for r in wrong),
                    sum(r["conversation"] != big for r in claimed))
    print(f"By the limits of the owner: {result}" + ("" if len(there) >= FEW else f", but {len(there)} are too few to decide")
          + ("" if result == other else f". Not firm: without the biggest conversation it is: {other}"))


def verdict(hit, there, wrong, claimed):
    if not there:
        return "nothing to count"
    if hit < 0.4 * there:
        return "stop"
    return "go" if hit >= 0.7 * there and 10 * wrong <= claimed else "change the text once and repeat"


if __name__ == "__main__":
    steps = {"owner": owner, "reports": reports, "count": count}
    if len(sys.argv) > 3 and sys.argv[1] == "collect":
        collect(pathlib.Path(sys.argv[2]), pathlib.Path.home(), sys.argv[3:])
    elif len(sys.argv) == 3 and sys.argv[1] in steps:
        steps[sys.argv[1]](pathlib.Path(sys.argv[2]))
    else:
        sys.exit(__doc__)
