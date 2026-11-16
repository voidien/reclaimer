#!/usr/bin/env python3
"""Tests for progress_fold.py: python3 tools/test_progress_fold.py"""
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import tempfile

from progress_fold import fold, main, sections

PROGRESS = """# Progress

## Ideas for the owner
Intro.
- Old idea.

## Decisions pending (for the owner)
- Old decision.

## Old work: done
- Old.

## Phases
1. One.
"""


class Fold(unittest.TestCase):
    def test_a_work_section_goes_before_phases(self):
        out = fold(PROGRESS, ["## New work: done\n- New.\n"])
        self.assertLess(out.index("## Old work"), out.index("## New work"))
        self.assertLess(out.index("## New work"), out.index("## Phases"))

    def test_lists_grow_at_their_end(self):
        out = fold(PROGRESS, ["## Ideas for the owner\n- New idea.\n\n## Decisions pending (for the owner)\n- New decision.\n"])
        self.assertIn("- Old idea.\n- New idea.\n\n## Decisions", out)
        self.assertIn("- Old decision.\n- New decision.\n\n## Old work", out)

    def test_a_bare_none_is_left_out(self):
        out = fold(PROGRESS, ["## Decisions pending (for the owner)\n- None.\n\n## Ideas for the owner\n- None\n- New idea.\n"])
        self.assertIn("- Old decision.\n\n## Old work", out)
        self.assertIn("- Old idea.\n- New idea.\n\n## Decisions", out)
        self.assertNotIn("- None", out)

    def test_a_none_without_its_dash_is_left_out(self):
        out = fold(PROGRESS, ["## Decisions pending (for the owner)\nNone.\n\n## Ideas for the owner\nNone\n- New idea.\n"])
        self.assertIn("- Old decision.\n\n## Old work", out)
        self.assertIn("- Old idea.\n- New idea.\n\n## Decisions", out)

    def test_a_fold_drops_the_nones_already_in_the_list(self):
        progress = PROGRESS.replace("- Old decision.\n", "- Old decision.\nNone.\n- None.\n")
        out = fold(progress, ["## Decisions pending (for the owner)\n- New decision.\n"])
        self.assertIn("- Old decision.\n- New decision.\n\n## Old work", out)

    def test_a_bare_none_new_is_left_out(self):
        out = fold(PROGRESS, ["## Ideas for the owner\n- None new.\n\n## Decisions pending (for the owner)\nNone new\n- New call.\n"])
        self.assertNotIn("None new", out)
        self.assertIn("- New call.\n", out)

    def test_a_fold_drops_the_none_news_already_in_the_list(self):
        progress = PROGRESS.replace("- Old decision.\n", "- Old decision.\n- None new.\n")
        out = fold(progress, ["## Decisions pending (for the owner)\n- New call.\n"])
        self.assertNotIn("None new", out)

    def test_a_none_new_with_words_stays(self):
        out = fold(PROGRESS, ["## Ideas for the owner\n- None new. The row stays open for the owner.\n"])
        self.assertIn("- None new. The row stays open for the owner.\n", out)

    def test_a_none_with_words_stays(self):
        out = fold(PROGRESS, ["## Decisions pending (for the owner)\n- None: the owner chose 512.\n"])
        self.assertIn("- Old decision.\n- None: the owner chose 512.\n", out)

    def test_fragments_keep_their_order(self):
        out = fold(PROGRESS, ["## A\n- a\n", "## B\n- b\n"])
        self.assertLess(out.index("## A"), out.index("## B"))

    def test_only_additions(self):
        out = fold(PROGRESS, ["## A\n- a\n"])
        for line in PROGRESS.splitlines():
            self.assertIn(line, out)

    def test_text_before_a_heading_is_refused(self):
        with self.assertRaises(ValueError):
            sections("no heading\n## A\n")


class MainTest(unittest.TestCase):
    """main() run on a scratch repository, never on this one."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self.tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "PROGRESS.md").write_text(PROGRESS)
        self.note = self.root / "docs" / "progress" / "a.md"
        self.note.write_text("## A: done\n- A.\n")

    def tearDown(self):
        self.tmp.cleanup()

    def untouched(self):
        self.assertTrue(self.note.exists())
        self.assertEqual(PROGRESS, (self.root / "PROGRESS.md").read_text())

    def test_help_folds_nothing(self):
        self.assertEqual(0, main(["--help"], self.root))
        self.assertEqual(0, main(["-h"], self.root))
        self.untouched()

    def test_an_argument_is_refused_before_a_file_is_touched(self):
        self.assertEqual(2, main(["docs/progress/a.md"], self.root))
        self.untouched()

    def test_no_arguments_folds(self):
        self.assertEqual(0, main([], self.root))
        self.assertFalse(self.note.exists())
        self.assertIn("## A: done", (self.root / "PROGRESS.md").read_text())


if __name__ == "__main__":
    unittest.main()
