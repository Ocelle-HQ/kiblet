"""Planted cases with a known answer. python3 test_score.py"""
import unittest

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
    def test_every_way_to_say_something(self):
        import json
        import pathlib
        import tempfile

        import part_b
        def user(content, **more):
            return {"type": "user", "message": {"content": content}, **more}
        text = lambda x: {"type": "text", "text": x}
        entries = [user("One\u2028more"), user("<system>no</system>"), user([text("<file>x</file>"), text("Two")]),
                   user([{"type": "tool_result", "content": "fine"}]), user("no", isMeta=True),
                   user([{"type": "tool_result", "is_error": True, "content": "Stop. the user said:\nThree"}]),
                   {"type": "attachment", "attachment": {"type": "queued_command", "prompt": "Four"}},
                   {"type": "assistant", "message": {"content": [text("Done.\nI reported it with kiblet."), {
                       "type": "tool_use", "name": "mcp__kiblet__report_correction", "input": report("Four")}]}}]
        with tempfile.TemporaryDirectory() as d:
            path = pathlib.Path(d, "a.jsonl")
            path.write_text("\n".join(json.dumps(e, ensure_ascii=False) for e in entries), encoding="utf-8")
            found = part_b.turns(path)
        self.assertEqual([len(t["reports"]) for t in found], [0, 0, 0, 1])
        for t, words in zip(found, ("One\u2028more", "Two", "Three", "Four")):
            self.assertIn(words, t["person"])


if __name__ == "__main__":
    unittest.main()
