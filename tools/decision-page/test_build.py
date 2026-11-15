#!/usr/bin/env python3
"""Tests for build.py: python3 tools/decision-page/test_build.py"""
import copy
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import json
import tempfile

from build import answer, answered, build, extract, problems

ROW = {"id": "n1-box", "t": "A miner's reach is a box", "have": "<b>Built:</b> a box.", "take": "<b>Why:</b> it is how the drone searches.",
       "opts": ["Keep: a box (recommended)", "A sphere"]}
PAGE = {"title": "Running Decisions", "heading": "Running decisions", "lead": "Tick a box & it saves.",
        "sections": [{"h": "Newest", "s": "One row.", "items": [ROW]},
                     {"h": "Older", "s": "", "items": [dict(ROW, id="n0-key", t="The key is </script> safe")]}],
        "answered": ["An old row: <b>Keep</b> Kept as built."]}


class BuildTest(unittest.TestCase):
    def test_a_built_page_reads_back_as_its_rows(self):
        text = build(PAGE)
        self.assertNotIn("__", text.split("<style>")[0])
        self.assertEqual(text.count("</script>"), 1, "a row's text must not end the script")
        self.assertIn("collection('answers')", text, "the decisions mod watches a page only by this collection")
        self.assertEqual(extract(text), PAGE)

    def test_every_section_has_a_button_that_ticks_its_recommended_options(self):
        text = build(PAGE)
        self.assertTrue("x.append(bar(k))" in text, "each section gets its own button")
        self.assertTrue("filter(o=>o.endsWith(REC))" in text, "the button ticks the options marked recommended")
        self.assertTrue("filter(i=>!answers[i.id]" in text, "the button leaves a row already answered alone")
        self.assertTrue("const REC=' (recommended)'" in text, "the page looks for the same words")
        self.assertIn('RECOMMENDED = " (recommended)"', pathlib.Path(__file__).with_name("build.py").read_text(),
                      "the page and the builder mark a recommendation with the same words")

    def test_a_page_with_nothing_answered_has_no_answered_section(self):
        page = dict(PAGE, answered=[])
        text = build(page)
        self.assertNotIn('<h2 id="s-answered">', text)
        self.assertEqual(extract(text), page)

    def test_rows_that_would_lose_an_answer_are_refused(self):
        twice = copy.deepcopy(PAGE)
        twice["sections"][1]["items"][0]["id"] = "n1-box"
        self.assertTrue(any("used twice" in line for line in problems(twice)))
        one = copy.deepcopy(PAGE)
        one["sections"][0]["items"][0]["opts"] = ["Keep"]
        self.assertTrue(any("under two options" in line for line in problems(one)))
        same = copy.deepcopy(PAGE)
        same["sections"][0]["items"][0]["opts"] = ["Keep", "Keep"]
        self.assertTrue(any("same words" in line for line in problems(same)))
        none = copy.deepcopy(PAGE)
        none["sections"][0]["items"][0]["opts"] = ["Keep: a box", "A sphere"]
        self.assertTrue(any("(recommended)" in line for line in problems(none)), "a section's button needs a recommended option")
        bad = copy.deepcopy(PAGE)
        bad["sections"][0]["items"][0]["id"] = "N1 box"
        self.assertTrue(any("lower-case" in line for line in problems(bad)))
        self.assertEqual(problems(PAGE), [])
        with self.assertRaises(ValueError):
            build(twice)

    def test_an_answered_row_moves_to_the_top_of_the_list_and_its_empty_section_goes(self):
        page = answer(copy.deepcopy(PAGE), "n1-box", "Keep: a box", "Kept as built.")
        self.assertEqual([s["h"] for s in page["sections"]], ["Older"])
        self.assertEqual(page["answered"][0], "A miner&#x27;s reach is a box: <b>Keep: a box</b> Kept as built.")
        self.assertEqual(len(page["answered"]), 2)
        with self.assertRaises(ValueError):
            answer(page, "n1-box", "", "")

    def test_answered_lists_only_open_rows_with_an_answer_and_marks_changes(self):
        page = copy.deepcopy(PAGE)
        page["sections"][1]["items"].append(dict(ROW, id="n2-open", t="Not answered yet"))
        with tempfile.TemporaryDirectory() as folder:
            saved = pathlib.Path(folder) / "answers"
            saved.mkdir()
            (saved / "n1-box.json").write_text(json.dumps({"picks": ["Keep: a box (recommended)"], "note": ""}))
            (saved / "n0-key.json").write_text(json.dumps({"picks": ["Keep: a box (recommended)"], "note": "but rounder"}))
            (saved / "gone-row.json").write_text(json.dumps({"picks": ["Keep"], "note": ""}))
            lines = answered(page, folder)
        self.assertEqual(lines, ["n1-box: as recommended: Keep: a box (recommended)",
                                 'n0-key: CHANGE: Keep: a box (recommended) | note: "but rounder"',
                                 "2 of 3 open rows answered; 1 not as recommended or with a note"],
                         "a note is a change to read; a row with no answer, or an answer to no open row, is left out")

    def test_the_live_running_page_shape_is_read(self):
        live = build(PAGE).replace("<title>", "<!doctype html><html><head></head><body>\n<title>", 1) + "</body></html>"
        self.assertEqual(extract(live), PAGE)
        with self.assertRaises(ValueError):
            extract("<p>not a page</p>")


if __name__ == "__main__":
    unittest.main()
