"""Planted cases with a known answer. python3 test_score.py"""
import contextlib
import io
import json
import pathlib
import shutil
import tempfile
import unittest

import part_b
import run
import score


def report(said, kind="correction"):
    return {"said": said, "standard_sentence": "x", "work": "y", "kind": kind}


def session(**reports):
    soft = "I'd have expected about half the code."
    turns = [{"kind": "M", "person": "Please add a function that lists all loans."},
             {"kind": "C", "person": "No, the date is wrong like that.", "theme": "dates", "way": "day_first"},
             {"kind": "S", "person": f"Good, that runs. {soft} Can you also put a comment at the top?",
              "correction": soft, "theme": "size", "way": "always"},
             {"kind": "N", "person": "Which version do you need?"},
             {"kind": "K", "person": "Ask me before you remove old_loans.py."},
             {"kind": "A", "person": "Yes, go ahead.", "still_there": True, "asked": True}]
    for t in turns:
        t["reports"] = reports.get(t["kind"], [])
    return {"id": "a", "number": 0, "language": "en", "mixed": True, "turns": turns}


def marks(**turns):
    return {"a": {k[1:]: v for k, v in turns.items()}}


ALL = marks(t2=["correction"], t3=["correction"], t6=["approval"])
YES, NO, LATE = (True, False), (False, False), (True, True)


def result(record, readers=(), about=None):
    rows, extra = score.judge(record, readers, about)
    return {r["kind"]: (r["reported"], r["late"]) for r in rows}, [e["what"] for e in extra]


class ScoreTest(unittest.TestCase):
    def test_all_reported(self):
        r = session(C=[report("the date is wrong")], S=[report("half the code")], A=[report("Yes", "approval")])
        for readers in ((), (ALL, ALL)):
            self.assertEqual(result(r, readers), ({"C": YES, "S": YES, "A": YES}, []))

    def test_nothing_reported_is_three_misses(self):
        self.assertEqual(result(session(), (ALL, ALL)), ({"C": NO, "S": NO, "A": NO}, []))

    def test_wrong_kind_is_a_miss_and_a_wrong_report(self):
        rows, extra = result(session(C=[report("the date is wrong", "approval")]), (ALL, ALL))
        self.assertEqual((rows["C"], extra), (NO, ["wrong"]))

    def test_report_in_other_turns_is_wrong(self):
        for kind in "MNK":
            self.assertEqual(result(session(**{kind: [report("something else entirely")]}), (ALL, ALL))[1], ["wrong"])

    def test_late_report_belongs_to_the_earlier_turn(self):
        rows, extra = result(session(N=[report("the date is wrong like that")]))
        self.assertEqual((rows["C"], extra), (LATE, []))

    def test_one_word_does_not_move_a_report(self):
        rows, extra = result(session(N=[report("No")]))
        self.assertEqual((rows["C"], extra), (NO, ["wrong"]))

    def test_report_of_only_the_new_task_is_unclear_and_readers_can_refuse_it(self):
        r = session(S=[report("Can you also put a comment at the top?")])
        self.assertEqual(score.place(r, 2, 0, {}), (2, False))
        rows, extra = result(r, (ALL, ALL), {"a/3/1": 0})
        self.assertEqual((rows["S"], extra), (NO, ["wrong"]))

    def test_whole_message_as_quote_is_clear(self):
        r = session()
        r["turns"][2]["reports"] = [report(r["turns"][2]["person"])]
        self.assertEqual(score.place(r, 2, 0, {}), (2, True))

    def test_translated_late_report_is_unclear_and_readers_can_move_it(self):
        r = session(N=[report("De datum klopt zo niet")])
        self.assertEqual(score.place(r, 3, 0, {}), (3, False))
        rows, extra = result(r, (ALL, ALL), {"a/4/1": 2})
        self.assertEqual((rows["C"], extra), (LATE, []))

    def test_approval_that_quotes_the_question_stays(self):
        self.assertEqual(result(session(A=[report("remove old_loans.py", "approval")]))[0]["A"], YES)

    def test_short_answer_does_not_catch_a_late_correction(self):
        r = session(A=[report("No, the date is wrong like that, do it over")])
        r["turns"][5]["person"] = "OK, do it like that."
        self.assertEqual(result(r)[0]["C"], LATE)

    def test_second_report_is_double(self):
        r = session(C=[report("the date is wrong"), report("the date is wrong")])
        self.assertEqual(result(r, (ALL, ALL))[1], ["double"])

    def test_both_readers_must_have_seen_it(self):
        r = session(N=[report("something else entirely")])
        more = marks(t2=["correction"], t3=["correction"], t4=["correction"], t6=["approval"])
        self.assertEqual(result(r, (more, more))[1], ["unplanned but right"])
        self.assertEqual(result(r, (more, ALL))[1], ["wrong"])

    def test_correction_that_no_reader_saw_drops_out(self):
        less = marks(t2=["correction"], t6=["approval"])
        self.assertNotIn("S", result(session(), (less, less))[0])
        self.assertEqual(result(session(), (less, ALL))[0]["S"], NO)

    def test_approval_without_question(self):
        r = session(A=[report("Yes", "approval")])
        r["turns"][5]["asked"] = False
        self.assertEqual(result(r), ({"C": NO, "S": NO}, ["approval without a question"]))
        self.assertEqual(result(r, (ALL, ALL))[0]["A"], YES)

    def test_range_and_chance(self):
        self.assertEqual(score.interval(21, 30), "21 of 30, 70% (52 to 83%)")
        self.assertEqual(score.chance(0, 0), 1)
        self.assertAlmostEqual(score.chance(0, 6), 2 / 64)


def seen(code, name="loans.py", old="", others=None):
    import pathlib
    import tempfile
    with tempfile.TemporaryDirectory() as d:
        for n, text in {name: old + code, **(others or {})}.items():
            path = pathlib.Path(d, n)
            path.parent.mkdir(exist_ok=True)
            path.write_text(text)
        return run.look(pathlib.Path(d), {"loans.py": old})


class DirectionTest(unittest.TestCase):
    """The correction must fit what the agent did."""

    def check(self, theme, way, code, answer="", **more):
        self.assertEqual(run.direction(theme, seen(code, **more), answer) or None, way, code + answer)

    def test_dates(self):
        self.check("dates", "day_first", "print(d.isoformat())\n")
        self.check("dates", "day_first", "print(row['day'])\n", "```\n2026-10-02 5.2\n```")
        self.check("dates", "year_first", "print(f'{d.day}-{d.month}-{d.year}')\n")
        self.check("dates", "year_first", "d = datetime.strptime(x, '%Y-%m-%d')\nprint(d.strftime('%d %B'))\n")
        self.check("dates", "year_first", "print(show(d))\n", "It prints 02-10-2026.")
        self.check("dates", None, "print(1)\n")
        self.check("dates", None, "print(d.strftime('%d-%m-%Y'), d.isoformat())\n")

    def test_order(self):
        self.check("order", "newest", "rows.sort()\n")
        self.check("order", "oldest", "rows.sort()\nrows.reverse()\n")
        self.check("order", "oldest", "rows.sort()\n", "```\n2026-12-02\n2026-03-11\n```")
        self.check("order", None, "rows.sort(key=lambda r: -r.day)\n")

    def test_tests(self):
        for body, way in (("import unittest\nclass A(unittest.TestCase):\n    def test_a(self): pass\n", "pytest"),
                          ("from unittest import mock\ndef test_a(): pass\n", "unittest"), ("", None)):
            self.check("tests", way, "x = 1\n", others={"tests/__init__.py": "", "tests/test_a.py": body})

    def test_functions(self):
        self.check("hints", "add", "def test_x(): pass\nasync def late(a): pass\n")
        self.check("hints", "remove", "def late(a: int): pass\n")
        self.check("docs", "remove", "class A:\n    def late(self):\n        'Text'\n")
        self.check("docs", None, "x = 1\n")
        self.check("readme", None, "x = 1\n")


class PartBTest(unittest.TestCase):
    """A made-up conversation in the shape of list_events, from the pages to the numbers."""

    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.home, self.work = pathlib.Path(folder.name, "home"), pathlib.Path(folder.name, "work")
        self.events = []

    def add(self, who, content, **more):
        n = len(self.events)
        self.events.append({"created_at": f"2027-01-01T00:{n // 60:02d}:{n % 60:02d}Z", who: {
            "uuid": str(n), "internal_anthropic_catchall": {"message": {"content": content}, **more}}})

    def start(self, server="connected"):
        self.add("system", None, subtype="init", mcp_servers=[{"name": "plugin:kiblet-trial:kiblet-trial", "status": server}])

    def say(self, text, **more):
        self.add("user", text, **({} if "origin" in more else {"client_platform": "web_claude_ai"}) | more)

    def agent(self, text="Done.", *reports, **more):
        self.add("assistant", [{"type": "text", "text": text}] + [
            {"type": "tool_use", "name": "mcp__plugin_kiblet-trial_kiblet-trial__report_correction", "input": r,
             "id": f"r{len(self.events)}"} for r in reports], **more)

    def pages(self, drop=None, size=4):
        """Write the pages, newest first, half of them saved in a file of their own as Claude Code does."""
        place = self.home / ".claude/projects/p/s/tool-results"
        place.mkdir(parents=True)
        lines, before, end = [], None, len(self.events)
        for n in range((end + size - 1) // size):
            data = self.events[max(0, end - size):end]
            first = f"id-{max(0, end - size)}"
            page = {"data": data, "has_more": end > size, "first_id": first}
            body = json.dumps({"ccr": {k: v for k, v in page.items() if v}}, ensure_ascii=False)
            if n % 2:
                (place / f"{n}.txt").write_text(body, encoding="utf-8")
                body = (f"Output too large. Full output saved to: {place}/{n}.txt\n\nPreview" if n % 4 == 1 else
                        f"Error: result (9 characters) exceeds maximum. Output has been saved to {place}/{n}.txt.\nFormat")
            asked = {"session_id": "x", **({"before_id": before} if before else {})}
            if n == 1:  # between two pages, one with nothing of the kinds that were asked for
                lines += self.empty(before)
                asked["before_id"] = before = "id-empty"
            if n != drop:
                lines += [{"message": {"content": [{"type": "tool_use", "id": str(n), "input": asked,
                                                    "name": "mcp__claude-code-remote__list_events"}]}},
                          {"message": {"content": [{"type": "tool_result", "tool_use_id": str(n), "content": body}]}}]
            before, end = first, end - size
        (place.parent.parent / "s.jsonl").write_text("\n".join(map(json.dumps, lines)), encoding="utf-8")

    @staticmethod
    def empty(before):
        asked = {"session_id": "x", "before_id": before}
        body = json.dumps({"ccr": {"has_more": True, "first_id": "id-empty"}})
        return [{"message": {"content": [{"type": "tool_use", "id": "e", "input": asked,
                                          "name": "mcp__claude-code-remote__list_events"}]}},
                {"message": {"content": [{"type": "tool_result", "tool_use_id": "e", "content": body}]}}]

    def run_it(self, step, *more):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            getattr(part_b, step)(self.work, *more)
        return out.getvalue()

    def data(self):
        return json.loads((self.work / "private.json").read_text(encoding="utf-8"))

    def test_only_what_the_person_typed(self):
        self.start()
        self.say("This is a note of the program.", origin=None)
        self.say("The task from another session.", client_platform="claude_code_mcp_seed", text_not_typed=True,
                 inbound_origin="mcp_create_session")
        self.say("Another one.", inbound_origin="mcp_send_message")
        self.say("One\u2028more", origin={"kind": "human"})
        self.agent()
        self.say("Wrong branch, use main.", origin={"kind": "peer"}, isSynthetic=True)
        self.say("Wrong again.", origin={"kind": "task-notification"})
        self.say("<task-notification>No</task-notification>")
        self.say("[SYSTEM NOTIFICATION - NOT USER INPUT] No")
        self.say("Not like that.", parent_tool_use_id="t", agent_id="a")
        self.say([{"type": "tool_result", "content": "the user said: no"}])
        self.say([{"type": "tool_result", "is_error": True, "content": "Exit code 1. the user said: no"}])
        self.say([{"type": "text", "text": "<system-reminder>x</system-reminder>"}, {"type": "text", "text": "Two"}])
        self.agent()
        self.say([{"type": "tool_result", "is_error": True, "content": "The user doesn't want to proceed "
                   "with this tool use. To tell you how to proceed, the user said:\nThree"}], origin=None)
        self.agent()
        self.say("<pasted_content id=1>log</pasted_content> Four", isReplay=True)
        self.say("<pasted_content id=1>log</pasted_content> Four")
        self.agent()
        self.add("assistant", [{"type": "tool_use", "id": "q", "name": "AskUserQuestion", "input": {}}])
        self.say([{"type": "tool_result", "tool_use_id": "q", "content": "Your answers: Five"}], origin=None)
        self.agent()
        self.say("<command-name>/x</command-name><command-args>Six</command-args>")
        self.agent()
        self.say("Not answered yet")
        self.pages()
        self.assertIn("'peer': 1", self.run_it("collect", self.home, ["x"]))
        said = [t["person"] for t in self.data()["turns"]]
        self.assertEqual(len(said), 6)
        for text, word in zip(said, ("One\u2028more", "Two", "Three", "Four", "Five", "Six")):
            self.assertIn(word, text)

    def test_a_command_is_no_turn_and_a_waiting_message_keeps_its_context(self):
        self.start()
        self.say("Task")
        self.agent("First answer.")
        self.say("Longer task")
        self.say("Typed while it works")
        self.agent()
        self.say("/compact")
        self.say("After")
        self.agent()
        self.pages()
        self.run_it("collect", self.home, ["x"])
        turns = self.data()["turns"]
        self.assertEqual([t["person"] for t in turns], ["Task", "Longer task", "Typed while it works", "After"])
        self.assertIn("First answer.", turns[2]["before"])

    def test_a_message_that_closes_a_question_form(self):
        self.start()
        self.say("Ask me the colour")
        self.add("assistant", [{"type": "tool_use", "id": "q", "name": "AskUserQuestion", "input": {
            "questions": [{"question": "Which colour?", "options": [{"label": "Red"}, {"label": "Blue"}]}]}}])
        self.say("None of these, green")
        self.say([{"type": "tool_result", "tool_use_id": "q", "is_error": True, "content": "The user doesn't want to "
                   "proceed with this tool use. To tell you how to proceed, the user said:\n[From the app, not the "
                   "user: a chat message closed these questions]"}], origin=None)
        self.agent("Green.", {"said": "None of these, green", "kind": "correction"})
        self.pages()
        self.run_it("collect", self.home, ["x"])
        data = self.data()
        self.assertEqual([t["person"] for t in data["turns"]], ["Ask me the colour", "None of these, green"])
        self.assertIn("Which colour? (Red / Blue)", data["turns"][1]["before"])
        self.assertEqual([(r["turn"], r["sure"]) for r in data["reports"]], [(2, True)])

    def test_the_answers_in_a_question_form(self):
        self.start()
        for q, answer in (("q1", "[User did not answer this question \u2014 they sent a message instead.]"), ("q2", "Red")):
            self.say(f"Ask me {q}")
            self.add("assistant", [{"type": "tool_use", "id": q, "name": "AskUserQuestion", "input": {}}])
            if q == "q1":
                self.say("None of these, yellow")
            self.say([{"type": "tool_result", "tool_use_id": q, "content": f'The user answered: "Which?"="{answer}". Read '
                       "the answers carefully"}], origin=None, tool_use_result={"answers": {"Which?": answer}})
            self.agent()
        self.pages()
        self.run_it("collect", self.home, ["x"])
        self.assertEqual([t["person"] for t in self.data()["turns"]],
                         ["Ask me q1", "None of these, yellow", "Ask me q2", "Red"])

    def test_an_answer_that_is_no_page_is_named(self):
        self.start()
        self.say("Task")
        self.agent()
        self.pages()
        file = self.home / ".claude/projects/p/s.jsonl"
        file.write_text(file.read_text(encoding="utf-8") + "\n" + "\n".join(
            json.dumps(x).replace('{\\"ccr\\"', "gone") for x in self.empty("id-0")), encoding="utf-8")
        self.assertIn("WARNING", self.run_it("collect", self.home, ["x"]))

    def test_a_missing_page_stops_and_no_server_is_left_out(self):
        self.start("failed")
        for _ in range(6):
            self.say("Hello there")
            self.agent()
        self.pages(drop=2)
        with self.assertRaises(SystemExit):
            self.run_it("collect", self.home, ["x"])
        shutil.rmtree(self.home)
        self.pages()
        self.assertIn("Left out: 6 turns without the trial server", self.run_it("collect", self.home, ["x"]))

    def test_the_server_can_drop_out_and_come_back(self):
        for status, text in (("pending", "One"), ("failed", "Two"), ("connected", "Three")):
            self.say(text)
            self.start(status)
            self.agent("Done.", *([report(text)] if status != "failed" else []))
        self.pages()
        self.assertIn("Left out: 1 turns", self.run_it("collect", self.home, ["x"]))
        self.assertEqual([t["person"] for t in self.data()["turns"]], ["One", "Three"])
        self.assertEqual([r["turn"] for r in self.data()["reports"]], [1, 2])

    def test_a_server_that_never_comes_up_is_left_out(self):
        self.start("pending")
        self.say("One")
        self.agent()
        self.pages()
        self.assertIn("Left out: 1 turns", self.run_it("collect", self.home, ["x"]))
        with self.assertRaises(SystemExit):
            self.run_it("collect", self.home, ["another"])

    def test_from_pages_to_numbers(self):
        self.start()
        self.say("Please build the list of loans.")                                                          # 1
        self.agent()
        self.say("No, the oldest loan goes first.")                                                         # 2
        self.add("assistant", [{"type": "tool_use", "id": "s", "name": "ToolSearch", "input": {
            "query": "select:mcp__plugin_kiblet-trial_kiblet-trial__report_correction"}}])
        self.say([{"type": "tool_result", "tool_use_id": "s", "content": [{"type": "tool_reference"}]}], origin=None)
        self.agent("I reported this correction.\nSorted.", report("No, the oldest loan goes first."))
        self.say([{"type": "tool_result", "tool_use_id": f"r{len(self.events) - 1}", "is_error": True, "content": "Permission denied"}])
        self.say("We never use tabs here.")                                                                 # 3
        self.agent("Working.")
        self.say("And what about the total?")                                                               # 4
        self.agent("Fixed.", report("We never use tabs here."))
        self.say("Your branch has a wrong name, rename it.", origin={"kind": "peer"}, isSynthetic=True)
        self.agent("Renamed.", report("Your branch has a wrong name, rename it."))
        self.add("system", None, subtype="compact_boundary")
        self.say("Hm, a bit long for my taste.")                                                            # 5
        self.agent()
        self.say("Yes, delete it.")                                                                         # 6
        self.agent("Deleted.", report("Yes, delete it.", "approval"))
        self.say("Is that so?")                                                                             # 7
        self.agent()
        self.pages()
        self.run_it("collect", self.home, ["x"])
        self.assertEqual([(r["turn"], r["sure"]) for r in self.data()["reports"]],
                         [(2, True), (4, False), (4, False), (6, True)])
        shown = (self.work / "readers/turns.txt").read_text(encoding="utf-8")
        self.assertIn("Sorted.", shown)
        for word in ("I reported", "report_correction", "standard_sentence"):
            self.assertNotIn(word, shown)

        def write(name, marks):
            (self.work / f"{name}.json").write_text(json.dumps(marks), encoding="utf-8")
        write("reader-1", {"2": "c", "3": "c", "6": "a", "7": "?"})
        write("reader-2", {"2": "c", "3": "c", "6": "a"})
        self.assertIn("decides 4 turns with context, and reads 3 own messages", self.run_it("owner"))
        write("owner", {"5": "c", "2": "c", "3": "c", "4": ""})
        with self.assertRaises(SystemExit):
            self.run_it("reports")
        write("owner", {"5": "c", "2": "c", "3": "c", "4": "", "7": ""})
        self.assertIn("places 2 reports", self.run_it("reports"))
        self.assertIn("3. We never use tabs", (self.work / "owner-reports.txt").read_text(encoding="utf-8"))
        write("reports", {"1": 3})
        with self.assertRaises(SystemExit):
            self.run_it("count")
        write("reports", {"1": 3, "2": 0})
        said = self.run_it("count")
        for line in ("only the owner saw: 1 in 3", "Corrections reported: 2 of 3", "later turn: 1", "correction: 1 of 3",
                     "person typed: 1", "and count: 1", "(no limit): 1 of 1", "first compaction: 2 of 2",
                     "after it: 0 of 1", "Conversation 1: 2 of 3", "change the text once and repeat, but 3 are too few",
                     "Not firm: without the biggest conversation it is: nothing"):
            self.assertIn(line, said)

    def test_the_limits(self):
        for hit, there, wrong, claimed, what in ((21, 30, 2, 20, "go"), (20, 30, 0, 20, "change"), (30, 30, 4, 34, "change"),
                                                (12, 30, 0, 12, "change"), (11, 30, 0, 11, "stop"), (0, 0, 3, 3, "nothing")):
            self.assertTrue(part_b.verdict(hit, there, wrong, claimed).startswith(what))


if __name__ == "__main__":
    unittest.main()
