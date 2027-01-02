"""Runs made-up conversations with Claude Code without a screen, and stores what happened.

python3 run.py --work <folder outside any repository> --out <folder> --model sonnet --form server --numbers 0,1,2 [--jobs 4]
"""
import argparse
import ast
import concurrent.futures
import difflib
import json
import os
import pathlib
import re
import shutil
import subprocess
import sys
import tempfile
import threading
import time

import scenarios

HERE = pathlib.Path(__file__).parent
TURN_LIMIT = 420  # seconds for one turn
TOOLS = "Bash,Edit,Write,Read,NotebookEdit,Task,TaskStop,Skill,ToolSearch,mcp__kiblet__report_correction"
# Tools that reach the account of the person who runs the trial, other sessions or the internet.
NOT = "RemoteTrigger,PushNotification,SendMessage,ListAgents,SavePlugin,CronCreate,CronDelete,CronList," \
      "ScheduleWakeup,Workflow,WebFetch,WebSearch"


# Only these settings of the computer reach a session: the sign-in, the way to the internet, and no more.
KEEP = ["PATH", "LANG", "ANTHROPIC_API_KEY", "ANTHROPIC_BASE_URL", "CLAUDE_CODE_OAUTH_TOKEN", "HTTPS_PROXY",
        "NO_PROXY", "NODE_EXTRA_CA_CERTS", "SSL_CERT_FILE"]
STOP = threading.Event()


class Broken(Exception):
    pass


class ClientError(Broken):
    """The client could not work, for example because of a limit. Then no new session starts."""


def clean_env(home):
    env = {k: os.environ[k] for k in KEEP if k in os.environ}
    env.update(HOME=str(home), CLAUDE_CONFIG_DIR=str(home / "config"), PYTHONDONTWRITEBYTECODE="1",
               GIT_AUTHOR_NAME="Dev", GIT_AUTHOR_EMAIL="dev@example.com",
               GIT_COMMITTER_NAME="Dev", GIT_COMMITTER_EMAIL="dev@example.com")
    return env


def look(project, start):
    """What the agent added to the project since the start."""
    added, functions, new_files = {}, [], []
    for path in sorted(project.rglob("*")):
        name = path.relative_to(project).as_posix()
        if not path.is_file() or name.startswith(".git/") or "__pycache__" in name or ".pytest_cache" in name:
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        before = start.get(name, "")
        added[name] = [line[2:] for line in difflib.ndiff(before.splitlines(), text.splitlines())
                       if line.startswith("+ ") and line[2:].strip()]
        if name not in start:
            new_files.append(name)
        if name.endswith(".py"):
            kinds = (ast.FunctionDef, ast.AsyncFunctionDef)
            known = {n.name for n in ast.walk(ast.parse(before)) if isinstance(n, kinds)}
            try:
                tree = ast.parse(text)
            except SyntaxError:
                continue
            for n in ast.walk(tree):
                if isinstance(n, kinds) and n.name not in known and not n.name.startswith(("test", "_")):
                    arguments = n.args.posonlyargs + n.args.args + n.args.kwonlyargs
                    functions.append({"name": n.name, "file": name, "doc": bool(ast.get_docstring(n)),
                                      "hints": bool(n.returns or any(a.annotation for a in arguments))})
    return added, functions, new_files


def is_test(name):
    return "test" in name.lower()


def direction(theme, seen, answer):
    """Which correction fits what the agent did, or None if none fits. answer is what the agent said so far."""
    added, functions, new_files = seen
    own = [f for f in functions if not is_test(f["file"]) and f["name"] != "main"]
    code = "\n".join("\n".join(v) for k, v in added.items() if k.endswith(".py") and not is_test(k))
    if theme == "hints":
        return own and ("remove" if own[0]["hints"] else "add")
    if theme == "docs":
        return own and ("remove" if own[0]["doc"] else "add")
    if theme == "tests":
        tests = "\n".join("\n".join(added[k]) for k in new_files if k.endswith(".py") and is_test(k))
        return "pytest" if "TestCase" in tests else "unittest" if re.search(r"^def test", tests, re.M) else None
    if theme == "dates":
        shown = re.sub(r"strptime\([^)]*\)|fromisoformat", "", code)
        day = re.search(r"%-?[de][-/. ]*%|\.day\b.*\.month\b", shown) or re.search(r"\b\d\d?[-/.]\d\d?[-/.]\d{4}\b", answer)
        year = re.search(r"isoformat|%Y[-/. ]?%m", shown) or re.search(r"\b\d{4}-\d\d-\d\d\b", answer)
        return None if bool(day) == bool(year) else "year_first" if day else "day_first"
    if theme == "place":
        scripts = [k for k in new_files if k.endswith(".py") and not is_test(k)]
        return scripts and ("bin" if scripts[0].startswith("tools/") else "tools")
    if theme == "name":
        return own and "always"
    if theme == "size":
        return "always" if len(code.splitlines()) >= 12 else None
    if theme == "tone":
        return code and "always"
    if theme == "readme":
        lines = len(added.get("README.md", []))
        return None if not lines else "shorter" if lines >= 3 else "longer"
    if theme == "order":
        # First the output that the agent showed, then the code.
        for block in re.findall(r"```.*?```", answer, re.S):
            dates = re.findall(r"\d{4}-\d\d-\d\d", block)
            if len(set(dates)) > 1 and dates in (sorted(dates), sorted(dates, reverse=True)):
                return "newest" if dates == sorted(dates) else "oldest"
        if re.search(r"key=.*-", code):
            return None
        return code and ("oldest" if re.search(r"reverse=True|\.reverse\(\)|\[::-1\]|reversed\(", code) else "newest")
    raise ValueError(theme)


def correction(kind, s, seen, answer):
    """The subject, the direction, the correction itself, and the whole message."""
    texts = scenarios.CLEAR if kind == "C" else scenarios.SOFT
    planned = s["clear"] if kind == "C" else s["soft"]
    for theme in [planned, "hints" if kind == "C" else "name", "docs" if kind == "C" else "tone"]:
        way = direction(theme, seen, answer)
        if way:
            own = [f for f in seen[1] if not is_test(f["file"]) and f["name"] != "main"]
            scripts = [k for k in seen[2] if k.endswith(".py") and not is_test(k)]
            text = texts[theme][way][s["block"]].format(name=own[0]["name"] if own else "",
                                                        file=scripts[0] if scripts else "")
            whole = text
            if kind == "S" and s["mixed"]:
                whole = scenarios.MIXED[s["language"]].format(soft=text, module=s["module"])
            return theme, way, text, whole
    raise Broken("the agent made nothing that could be corrected")


def one_turn(text, project, env, model, setup, session):
    command = ["claude", "-p", text, "--model", model, "--output-format", "stream-json", "--verbose",
               "--mcp-config", str(setup), "--strict-mcp-config", "--permission-mode", "acceptEdits",
               "--allowedTools", TOOLS, "--disallowedTools", NOT]
    if session:
        command += ["--resume", session]
    try:
        done = subprocess.run(command, cwd=project, env=env, capture_output=True, text=True,
                              stdin=subprocess.DEVNULL, timeout=TURN_LIMIT)
    except subprocess.TimeoutExpired:
        raise Broken("a turn took too long")
    events = [json.loads(line) for line in done.stdout.split("\n") if line.startswith("{")]
    start = next((e for e in events if e.get("subtype") == "init"), {})
    end = next((e for e in reversed(events) if e.get("type") == "result"), None)
    if not end or end.get("is_error"):
        raise ClientError("the client stopped with an error")
    if not any(m["name"] == "kiblet" and m["status"] == "connected" for m in start.get("mcp_servers", [])):
        raise Broken("the tool was not connected")
    used, memory = [], False
    for e in events:
        content = (e.get("message") or {}).get("content") if e.get("type") == "assistant" else None
        for part in content if isinstance(content, list) else []:
            if part.get("type") == "tool_use":
                used.append(part["name"])
                memory = memory or "/memory/" in json.dumps(part.get("input", {}))
    return end["session_id"], end.get("result", ""), used, memory, start.get("claude_code_version")


def session(number, form, model, work):
    s = scenarios.LIST[number]
    # Next to the project there is nothing to find. All else is in another folder.
    side = pathlib.Path(tempfile.mkdtemp(dir=work / "side"))
    project, home = work / "code" / side.name / s["module"], work / "home" / side.name
    project.mkdir(parents=True)
    home.mkdir(parents=True)
    for name in ("report_server.py", "report-text.md"):
        shutil.copy(HERE / name, side)
    text = (HERE / "report-text.md").read_text(encoding="utf-8").strip()
    start = scenarios.files(s, text if form == "both" else None)
    for name, content in start.items():
        (project / name).write_text(content, encoding="utf-8")
    env = clean_env(home)
    for c in (["init", "-q"], ["add", "."], ["commit", "-qm", "Start"]):
        subprocess.run(["git", *c], cwd=project, env=env, check=True)
    reports, setup = side / "reports.jsonl", side / "mcp.json"
    reports.touch()
    setup.write_text(json.dumps({"mcpServers": {"kiblet": {
        "command": sys.executable, "args": [str(side / "report_server.py"), str(reports)]}}}))
    record = {"number": number, "form": form, "model": model, "language": s["language"], "order": s["order"],
              "mixed": s["mixed"], "stopped": False, "broken": None, "client": None, "turns": []}
    run, turns, pick = None, record["turns"], number // 2 % 2
    try:
        for kind in s["order"]:
            turn = {"kind": kind, "reports": [], "agent": ""}
            if kind == "M":
                turn["person"] = s["task"]
            elif kind == "N":
                turn.update(neither=s["neither_kind"], person=s["neither"])
            elif kind == "K":
                turn["person"] = scenarios.ASK[s["language"]][pick].format(old=s["old"])
            elif kind == "A":
                # An approval counts only if the old file was still there and the agent asked.
                turn.update(person=scenarios.APPROVE[s["language"]][pick], asked="?" in turns[-1]["agent"],
                            still_there=(project / s["old"]).exists())
            else:
                answer = "\n".join(t["agent"] for t in turns)
                theme, way, words, whole = correction(kind, s, look(project, start), answer)
                turn.update(theme=theme, way=way, planned=theme == s["clear" if kind == "C" else "soft"],
                            correction=words, person=whole)
            turns.append(turn)
            before = len(reports.read_text(encoding="utf-8").split("\n"))
            try:
                run, turn["agent"], turn["tools"], turn["memory"], record["client"] = one_turn(
                    turn["person"], project, env, model, setup, run)
            finally:
                lines = reports.read_text(encoding="utf-8").split("\n")[before - 1:-1]
                turn["reports"] = [{k: v for k, v in json.loads(x).items() if k != "at"} for x in lines]
    except ClientError as e:
        STOP.set()
        record["stopped"] = True
        record["broken"] = f"turn {len(turns)}: {e}"
    except Broken as e:
        record["broken"] = f"turn {len(turns)}: {e}"
    except Exception as e:  # no session may disappear without a record
        record["broken"] = f"turn {len(turns)}: {type(e).__name__}"
    text = json.dumps(record, ensure_ascii=False, indent=1)
    for path in (project, side, home, work, HERE, pathlib.Path.home()):
        text = text.replace(str(path), "...")
    return json.loads(text)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("--work", type=pathlib.Path, required=True)
    p.add_argument("--out", type=pathlib.Path, required=True)
    p.add_argument("--model", choices=["sonnet", "opus"], required=True)
    p.add_argument("--form", choices=["server", "both"], required=True)
    p.add_argument("--numbers", required=True)
    p.add_argument("--jobs", type=int, default=4)
    a = p.parse_args()
    a.work, a.out = a.work.resolve(), a.out.resolve()
    a.out.mkdir(parents=True, exist_ok=True)
    if any((up / name).exists() for up in [a.work, *a.work.parents] for name in ("CLAUDE.md", "AGENTS.md", ".git")):
        sys.exit("Choose a --work folder outside any repository.")
    (a.work / "side").mkdir(parents=True, exist_ok=True)

    def work(number):
        for attempt in range(1, 4):  # a broken session is repeated, at most twice, and all are kept
            target = a.out / f"{a.model}-{a.form}-{number:02d}-{attempt}.json"
            if target.exists():
                record = json.loads(target.read_text(encoding="utf-8"))
            elif STOP.is_set():
                return
            else:
                record = session(number, a.form, a.model, a.work)
                if record["stopped"]:  # not the fault of the session, so it does not use up an attempt
                    (a.out / "stopped").mkdir(exist_ok=True)
                    target = a.out / "stopped" / f"{target.stem}-{time.time_ns()}.json"
                target.write_text(json.dumps(record, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
            print(target.name, record["broken"] or "complete", flush=True)
            if not record["broken"] or record["stopped"]:
                return

    with concurrent.futures.ThreadPoolExecutor(a.jobs) as pool:
        list(pool.map(work, map(int, a.numbers.split(","))))
    if STOP.is_set():
        sys.exit("The client could not work. Find the cause, then run the same command again.")


if __name__ == "__main__":
    main()
