#!/usr/bin/env python3
"""Tests for build.py: python3 tools/decision-page/test_build.py"""
import copy
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import json
import tempfile

from build import answer, answered, build, extract, markdown, problems, trim

ROW = {"id": "n1116a-box", "t": "A miner's reach is a box", "have": "<b>Built:</b> a box.", "take": "<b>Why:</b> it is how the drone searches.",
       "opts": ["Keep: a box (recommended)", "A sphere"]}
PAGE = {"title": "Running Decisions", "heading": "Running decisions", "lead": "Tick a box & it saves.",
        "sections": [{"h": "Newest", "s": "One row.", "items": [ROW]},
                     {"h": "Older", "s": "", "items": [dict(ROW, id="n1116a-key", t="The key is </script> safe")]}],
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
        twice["sections"][1]["items"][0]["id"] = "n1116a-box"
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

    def test_an_id_carries_the_machine_the_day_and_the_batch(self):
        for good in ("n1116z-batch-readouts", "t1117a-cable-reach"):
            page = copy.deepcopy(PAGE)
            page["sections"][0]["items"][0]["id"] = good
            self.assertEqual(problems(page), [], good)
        for bad in ("p1116-line-width", "n1116-no-batch", "x1116a-other-machine", "n116a-short-day", "n1116a"):
            page = copy.deepcopy(PAGE)
            page["sections"][0]["items"][0]["id"] = bad
            self.assertTrue(any("machine's mark" in line for line in problems(page)), bad)
            self.assertEqual(problems(dict(page, legacy_ids=True)), [], bad + " on a page from before the rule")

    def test_an_answered_row_moves_to_the_top_of_the_list_and_its_empty_section_goes(self):
        page = answer(copy.deepcopy(PAGE), "n1116a-box", "Keep: a box", "Kept as built.")
        self.assertEqual([s["h"] for s in page["sections"]], ["Older"])
        self.assertEqual(page["answered"][0], "<code>n1116a-box</code> A miner&#x27;s reach is a box: <b>Keep: a box</b> Kept as built.",
                         "an answered line starts with its row's id (p1116-answered-ids)")
        self.assertEqual(len(page["answered"]), 2)
        with self.assertRaises(ValueError):
            answer(page, "n1116a-box", "", "")

    def test_answering_a_row_keeps_a_section_of_text_with_no_rows(self):
        # The Running page's "Last night" holds a stretch's report and no rows: answering a row elsewhere dropped it (2026-11-29).
        page = copy.deepcopy(PAGE)
        page["sections"].insert(0, {"h": "Last night", "s": "The stretch's report.", "items": []})
        page = answer(page, "n1116a-box", "Keep: a box", "Kept as built.")
        self.assertEqual([s["h"] for s in page["sections"]], ["Last night", "Older"])

    def test_answered_lists_only_open_rows_with_an_answer_and_marks_changes(self):
        page = copy.deepcopy(PAGE)
        page["sections"][1]["items"].append(dict(ROW, id="n1116a-open", t="Not answered yet"))
        with tempfile.TemporaryDirectory() as folder:
            saved = pathlib.Path(folder) / "answers"
            saved.mkdir()
            (saved / "n1116a-box.json").write_text(json.dumps({"picks": ["Keep: a box (recommended)"], "note": ""}))
            (saved / "n1116a-key.json").write_text(json.dumps({"picks": ["Keep: a box (recommended)"], "note": "but rounder"}))
            (saved / "gone-row.json").write_text(json.dumps({"picks": ["Keep"], "note": ""}))
            lines = answered(page, folder)
        self.assertEqual(lines, ["n1116a-box: as recommended: Keep: a box (recommended)",
                                 'n1116a-key: CHANGE: Keep: a box (recommended) | note: "but rounder"',
                                 "2 of 3 open rows answered; 1 not as recommended or with a note"],
                         "a note is a change to read; a row with no answer, or an answer to no open row, is left out")

    def test_the_live_running_page_shape_is_read(self):
        live = build(PAGE).replace("<title>", "<!doctype html><html><head></head><body>\n<title>", 1) + "</body></html>"
        self.assertEqual(extract(live), PAGE)
        with self.assertRaises(ValueError):
            extract("<p>not a page</p>")


    def test_trim_moves_older_and_undated_lines_to_the_archive_word_for_word(self):
        page = copy.deepcopy(PAGE)
        page["answered"] = ["<code>n1121b-a</code> New: <b>Keep</b> Kept as built.",
                            "<code>n1119j-c</code> On the day: <b>Keep</b> Kept.",
                            "<code>t1118c-b</code> Fish &amp; chips: <b>A sphere (recommended)</b> Built (abc123).",
                            "An old row: <b>Keep</b> Kept as built."]
        page, text = trim(page, "", "1119", "2026-11-21")
        self.assertEqual(page["answered"], ["<code>n1121b-a</code> New: <b>Keep</b> Kept as built.",
                                            "<code>n1119j-c</code> On the day: <b>Keep</b> Kept."], "the day itself stays")
        self.assertIn("## Moved 2026-11-21: 2 answers from before 11-19\n\n"
                      "- `t1118c-b` Fish & chips: **A sphere (recommended)** Built (abc123).\n"
                      "- An old row: **Keep** Kept as built.\n", text)
        self.assertTrue(text.startswith("# Running Decisions: answered, archived\n"))
        page["archive"] = "docs/history/running-decisions-answered.md"
        built = build(page)
        self.assertIn("kept word for word in <code>docs/history/running-decisions-answered.md</code>", built)
        self.assertEqual(extract(built), page, "the page keeps naming its archive through an extract")
        # A later trim goes on top of the earlier batch, under the same header.
        page, text = trim(page, text, "1122", "2026-11-28")
        self.assertEqual(page["answered"], [])
        self.assertLess(text.index("## Moved 2026-11-28"), text.index("## Moved 2026-11-21"))
        self.assertEqual(text.count("# Running Decisions: answered, archived"), 1)
        self.assertIn("- `n1121b-a` New: **Keep** Kept as built.", text)

    def test_trim_all_empties_the_page_and_it_points_at_the_archive(self):
        page = copy.deepcopy(PAGE)
        page["answered"] = ["<code>n1203s-a</code> Today: <b>Keep</b> Kept.", "An old row: <b>Keep</b> Kept as built."]
        page, text = trim(page, "", "all", "2026-12-03")
        self.assertEqual(page["answered"], [], "every answered line leaves the page")
        self.assertIn("## Moved 2026-12-03: 2 answers\n\n- `n1203s-a` Today: **Keep** Kept.\n- An old row:", text)
        page["archive"] = "docs/history/running-decisions-answered.md"
        built = build(page)
        self.assertNotIn('<ul class="done">', built, "no answered list on the page")
        self.assertIn("Answered rows leave this page", built)
        self.assertIn("kept word for word in <code>docs/history/running-decisions-answered.md</code>", built)
        self.assertEqual(extract(built), page, "the page keeps naming its archive with no list")

    def test_trim_with_nothing_old_changes_nothing(self):
        page = copy.deepcopy(PAGE)
        page["answered"] = ["<code>n1121b-a</code> New: <b>Keep</b> Kept."]
        self.assertEqual(trim(page, "kept", "1119", "2026-11-21"), (page, "kept"))
        self.assertEqual(markdown("<code>a&lt;b</code> <b>x</b>"), "`a<b` **x**")


if __name__ == "__main__":
    unittest.main()
