#!/usr/bin/env python3
"""Tests for build.py: python3 tools/decision-page/test_build.py"""
import copy
import pathlib
import sys
import unittest
from unittest import mock

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))

import json
import tempfile

from build import answer, answered, build, extract, known_sections, main, markdown, problems, section_notes, trim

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


KNOWN = {"ships", "held", "held bodies", "world", "tooling"}


def with_section(name, row_id="n1204a-sec"):
    page = copy.deepcopy(PAGE)
    page["sections"][0]["items"].append(dict(ROW, id=row_id, section=name))
    return page


class SectionTest(unittest.TestCase):
    def test_a_known_section_builds_and_shows_as_a_tag(self):
        page = with_section("ships")
        text = build(page, new={"n1204a-sec"}, known=KNOWN)
        self.assertIn('"section": "ships"', text)
        self.assertIn("if(it.section)head.append(el('span','sec',it.section))", text, "the page shows the tag after the title")
        self.assertEqual(extract(text), page, "a rebuilt page keeps the field")

    def test_an_alias_and_a_retired_id_build(self):
        self.assertEqual(problems(with_section("held bodies"), {"n1204a-sec"}, KNOWN), [])
        self.assertEqual(problems(with_section("Held"), {"n1204a-sec"}, KNOWN), [], "the case does not matter")
        with tempfile.TemporaryDirectory() as folder:
            (pathlib.Path(folder) / "tools/mission").mkdir(parents=True)
            (pathlib.Path(folder) / "tools/mission/sections.json").write_text(json.dumps(
                {"sections": [{"id": "ships"}], "aliases": {"stations": "ships"}, "retired": {"gone": "ships"}}))
            known = known_sections(folder)
        self.assertEqual(known, {"ships", "stations", "gone"}, "ids, aliases and retired ids; no git here, so the disk file is read")
        self.assertEqual(problems(with_section("gone"), {"n1204a-sec"}, known), [], "a retired id still builds")

    def test_a_new_row_with_an_unknown_section_is_refused_and_the_known_ids_are_named(self):
        page = with_section("nowhere")
        wrong = problems(page, {"n1204a-sec"}, KNOWN)
        self.assertEqual(len(wrong), 1)
        self.assertIn("nowhere", wrong[0])
        self.assertIn("ships", wrong[0], "the known ids are named")
        with self.assertRaises(ValueError):
            build(page, new={"n1204a-sec"}, known=KNOWN)

    def test_a_row_already_on_the_page_only_warns(self):
        page = with_section("nowhere")
        warnings = []
        text = build(page, new=set(), known=KNOWN, warnings=warnings)
        self.assertEqual(len(warnings), 1)
        self.assertIn("nowhere", warnings[0])
        self.assertIn('"section": "nowhere"', text, "the page still builds, with the row as it was")

    def test_an_empty_section_is_refused(self):
        self.assertTrue(problems(with_section(""), (), KNOWN))
        self.assertTrue(problems(with_section(5), (), KNOWN))

    def test_a_missing_map_skips_the_check_with_a_warning(self):
        with tempfile.TemporaryDirectory() as folder:
            self.assertIsNone(known_sections(folder, ref="no-such-ref"), "no git ref and no file: nothing to check against")
        with mock.patch("build.known_sections", return_value=None):
            errors, warnings = section_notes(with_section("nowhere"), {"n1204a-sec"})
        self.assertEqual(errors, [])
        self.assertEqual(len(warnings), 1, "the page still builds, with one line saying the sections were not checked")

    def test_answered_keeps_the_section_tag(self):
        page = with_section("ships")
        with tempfile.TemporaryDirectory() as folder:
            (pathlib.Path(folder) / "n1204a-sec.json").write_text(json.dumps({"picks": ["Keep: a box (recommended)"], "note": ""}))
            self.assertEqual(answered(page, folder)[0], "n1204a-sec [ships]: as recommended: Keep: a box (recommended)")

    def test_the_command_line_takes_new_rows_and_refuses_a_stray_flag(self):
        with tempfile.TemporaryDirectory() as folder:
            src, out = pathlib.Path(folder) / "page.json", pathlib.Path(folder) / "out.html"
            src.write_text(json.dumps(with_section("nowhere-at-all")))
            self.assertEqual(main(["build", str(src), str(out)]), 0, "a rebuild only warns")
            self.assertEqual(main(["build", str(src), str(out), "--new", "n1204a-sec"]), 1, "a new row is refused")
            self.assertEqual(main(["build", str(src), str(out), "--old", "n1204a-sec"]), 2)

    def test_decided_alone_sections_start_folded_and_titles_wrap(self):
        """Only a "Decided alone" section folds its rows (they are kept unless ticked); its button stays outside the fold, and a
        link to a row unfolds it. A long title wraps at a phone's width."""
        text = build(dict(PAGE, sections=PAGE["sections"] + [{"h": "Decided alone, yours to undo: Tools", "s": "", "items": [
            dict(ROW, id="n1204v-da-tool", opts=["Keep (recommended)", "Undo it"])]}]))
        script = text.split("const SECTIONS=")[1]
        self.assertIn("if(/^Decided alone/.test(s.h)){box=el('details','fold')", script)
        self.assertIn("x.append(bar(k));let box=x;", script, "the section's button is drawn before the fold, so it shows folded")
        self.assertIn("s.items.forEach(i=>box.append(row(i)))", script)
        self.assertIn("closest('details.fold')", script, "a link to a folded row must open its fold")
        self.assertRegex(text, r"\.t\{[^}]*overflow-wrap:anywhere")


if __name__ == "__main__":
    unittest.main()
