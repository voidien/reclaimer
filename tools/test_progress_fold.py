#!/usr/bin/env python3
"""Tests for progress_fold.py: python3 tools/test_progress_fold.py"""
import contextlib
import io
import pathlib
import sys
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import tempfile

from progress_fold import fold, known_issues, main, sections, unread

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

    def test_a_closes_line_moves_its_idea_into_the_entry_word_for_word(self):
        progress = PROGRESS.replace("- Old idea.\n", "- Old idea.\n- (n1116z-fuzz) **Fuzz every menu** (mine):\n  each in a few lines.\n- (i113, i150) Two ids.\n")
        out = fold(progress, ["## Fuzz: done\n- Built.\n- Closes: n1116z-fuzz\n"], warn=self.fail)
        ideas = out[out.index("## Ideas"):out.index("## Decisions")]
        self.assertNotIn("Fuzz every menu", ideas)
        self.assertIn("- Old idea.\n- (i113, i150) Two ids.\n", ideas)
        self.assertIn("- Closes: n1116z-fuzz\n  - Closed idea, word for word: (n1116z-fuzz) **Fuzz every menu** (mine):\n    each in a few lines.\n", out)

    def test_a_closes_line_finds_an_id_among_several_and_closes_two(self):
        progress = PROGRESS.replace("- Old idea.\n", "- Old idea.\n- (i113, i150) Two ids.\n- (n1116z-x) X.\n")
        out = fold(progress, ["## Both: done\nCloses: i150, `n1116z-x`.\n"], warn=self.fail)
        ideas = out[out.index("## Ideas"):out.index("## Decisions")]
        self.assertEqual("## Ideas for the owner\nIntro.\n- Old idea.\n\n", ideas)
        self.assertIn("Closed idea, word for word: (i113, i150) Two ids.", out)
        self.assertIn("Closed idea, word for word: (n1116z-x) X.", out)

    def test_an_idea_that_starts_with_its_id_bare_or_in_backticks_closes(self):
        progress = PROGRESS.replace("- Old idea.\n", "- Old idea.\n- `n1120z-walk` (the reviewer's): a walker line.\n- n1117k-free: mining drops it whole.\n"
                                    "- n1117k-freer: another one.\n")
        out = fold(progress, ["## Both: done\n- Closes: n1120z-walk, n1117k-free\n"], warn=self.fail)
        ideas = out[out.index("## Ideas"):out.index("## Decisions")]
        self.assertEqual("## Ideas for the owner\nIntro.\n- Old idea.\n- n1117k-freer: another one.\n\n", ideas)
        self.assertIn("Closed idea, word for word: `n1120z-walk` (the reviewer's): a walker line.", out)
        self.assertIn("Closed idea, word for word: n1117k-free: mining drops it whole.", out)

    def test_an_id_no_idea_carries_is_said_and_nothing_goes(self):
        said = []
        progress = PROGRESS.replace("- Old idea.\n", "- Old idea.\n- (n1116z-fuzzy) Close, not the same.\n- Mentions n1116z-fuzz without brackets.\n")
        out = fold(progress, ["## A: done\n- Closes: n1116z-fuzz\n"], warn=said.append)
        self.assertEqual(len(said), 1)
        self.assertIn("(n1116z-fuzz)", said[0])
        for line in progress.splitlines():
            self.assertIn(line, out)

    def test_a_closes_line_finds_an_idea_a_later_note_of_the_same_fold_brings(self):
        out = fold(PROGRESS, ["## A: done\n- Built.\n- Closes: n1123c-late\n", "## B: done\n- b\n\n## Ideas for the owner\n- (n1123c-late) Comes later.\n- (n1123c-stays) Stays.\n"],
                   warn=self.fail)
        ideas = out[out.index("## Ideas"):out.index("## Decisions")]
        self.assertEqual("## Ideas for the owner\nIntro.\n- Old idea.\n- (n1123c-stays) Stays.\n\n", ideas)
        self.assertIn("## A: done\n- Built.\n- Closes: n1123c-late\n  - Closed idea, word for word: (n1123c-late) Comes later.\n\n## B: done\n- b\n", out)

    def test_a_closes_line_finds_an_idea_of_its_own_note(self):
        out = fold(PROGRESS, ["## A: done\n- Closes: n1123c-own\n\n## Ideas for the owner\n- (n1123c-own) Raised and built in one PR.\n"], warn=self.fail)
        self.assertNotIn("n1123c-own", out[out.index("## Ideas"):out.index("## Decisions")])
        self.assertIn("Closed idea, word for word: (n1123c-own) Raised and built in one PR.", out)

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

    def test_a_list_under_a_lower_heading_is_refused(self):
        for heading in ("### Ideas for the owner", "### Decisions pending (for the owner)", "#### Ideas for the owner", "### ideas for the owner"):
            with self.assertRaises(ValueError, msg=heading):
                sections(f"## A: done\n- Built.\n\n{heading}\n- Something.\n")

    def test_a_lower_heading_that_is_not_a_list_stays(self):
        self.assertEqual(2, len(sections("## A: done\n### What it does\n- Built.\n### Decisions made\n- Taken.\n## Ideas for the owner\n- One.\n")))


class Reports(unittest.TestCase):
    """A "Seen to fail" or "Reviewer" paragraph in a list goes to the note's entry (p1116-fold-review-notes)."""

    def test_a_seen_to_fail_bullet_after_the_ideas_goes_to_the_entry(self):
        note = ("## New work: done\n- New.\n\n## Ideas for the owner\n- New idea.\n"
                "- **Seen to fail** (`tools/fault.py`, 2 of 2 caught):\n  - the stage left whole;\n  - the cause swapped.\n")
        out = fold(PROGRESS, [note])
        self.assertIn("- Old idea.\n- New idea.\n\n## Decisions", out)
        self.assertIn("## New work: done\n- New.\n\n- **Seen to fail** (`tools/fault.py`, 2 of 2 caught):\n"
                      "  - the stage left whole;\n  - the cause swapped.\n\n## Phases", out)

    def test_a_bare_reviewer_paragraph_takes_its_lines_to_the_blank(self):
        note = ("## Ideas for the owner\n- New idea.\n\nReviewer (Opus, on the diff): three findings, all fixed:\n- one;\n- two.\n\n"
                "- Another idea.\n\n## New work: done\n- New.\n")
        out = fold(PROGRESS, [note])
        self.assertIn("- Old idea.\n- New idea.\n\n- Another idea.\n\n## Decisions", out)
        self.assertIn("- New.\n\nReviewer (Opus, on the diff): three findings, all fixed:\n- one;\n- two.\n\n## Phases", out)

    def test_an_idea_from_the_reviewer_stays_an_idea(self):
        note = ("## New work: done\n- New.\n\n## Ideas for the owner\n- The reviewer asked for a `debug far` command.\n"
                "- **Faults in the hold could be fuzzed** (the reviewer).\n")
        out = fold(PROGRESS, [note])
        self.assertIn("- Old idea.\n- The reviewer asked for a `debug far` command.\n- **Faults in the hold could be fuzzed** (the reviewer).\n",
                      out)

    def test_a_note_with_no_entry_keeps_it_in_the_list_and_says_so(self):
        said = []
        out = fold(PROGRESS, ["## Decisions pending (for the owner)\n- A decision.\n- Faults caught, two of two.\n"], said.append)
        self.assertIn("- Old decision.\n- A decision.\n- Faults caught, two of two.\n", out)
        self.assertEqual(1, len(said))
        self.assertIn("no entry", said[0])


class KnownIssues(unittest.TestCase):
    """A note's known issues, as the fold counts them against docs/known-issues.md (n1118c-ki-fold-feeds)."""

    def test_each_bullet_under_a_known_issues_heading_counts_and_none_does_not(self):
        self.assertEqual(["- One.", "- Two."], known_issues("## A: done\n- A.\n\n## Known issues\n- One.\n- Two.\n- None else.\n"))
        self.assertEqual(["- One."], known_issues("## A: done\n- A.\n### Known issues\n- One.\n\n## Ideas for the owner\n- An idea.\n"))
        self.assertEqual([], known_issues("## A: done\n- A.\n\n## Known issues\n- None.\n"))
        self.assertEqual([], known_issues("## A: done\n- A.\n\n## Known issues\nNone.\n"))

    def test_a_heading_with_a_paragraph_and_no_bullets_counts_one(self):
        self.assertEqual(["It drifts."], known_issues("## Known issues\nIt drifts.\nAt night.\n"))

    def test_a_bold_label_counts_its_text_or_each_bullet_under_it(self):
        self.assertEqual(["- **Known issue:** it drifts."], known_issues("## A: done\n- A.\n- **Known issue:** it drifts.\n- B.\n"))
        self.assertEqual(["- One.", "- Two."], known_issues("## A: done\n- **Known issues:**\n  - One.\n  - Two.\n- Not one.\n"))
        self.assertEqual(["- One.", "- Two."], known_issues("## A: done\n- A.\n\n**Known issues.**\n- One.\n- Two.\n\n- Not one.\n"))
        self.assertEqual([], known_issues("## A: done\n- **Known issues:** none.\n- **Known issues:** None known.\n"))

    def test_a_plain_mention_is_not_an_issue(self):
        self.assertEqual([], known_issues("## A: done\n- Known issue: a body is never struck yet (`docs/known-issues.md`).\n"
                                          "- The known issue \"X\" is gone from `docs/known-issues.md`.\n"))

    def scratch(self, listed):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = pathlib.Path(tmp.name)
        (root / "progress").mkdir()
        if listed is not None:
            (root / "known-issues.md").write_text(listed)
        return root / "progress" / "drift-warn.md"

    def test_a_note_with_more_issues_than_lines_naming_it_is_said(self):
        note = self.scratch("# Known issues\n- Other. (drift-lift, 2026-11-19)\n- One. (drift-warn, 2026-11-19)\n")
        said = unread(note, "## Drift: done\n## Known issues\n- One.\n- Two.\n")
        self.assertIn("drift-warn.md lists 2 known issue(s)", said)
        self.assertIn("has 1 line(s)", said)

    def test_a_note_whose_issues_are_all_listed_or_with_none_is_not_said(self):
        note = self.scratch("# Known issues\n- One. (drift-warn, 2026-11-19)\n- Two. (drift-warn, 2026-11-19)\n")
        self.assertIsNone(unread(note, "## Drift: done\n## Known issues\n- One.\n- Two.\n"))
        self.assertIsNone(unread(self.scratch(""), "## Drift: done\n## Known issues\n- None.\n"))
        self.assertIsNone(unread(self.scratch(None), "## Drift: done\n## Known issues\n- One.\n"))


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

    def test_a_list_under_a_lower_heading_is_refused_naming_the_file_and_nothing_is_touched(self):
        bad = self.root / "docs" / "progress" / "b.md"
        bad.write_text("## B: done\n- B.\n\n### Ideas for the owner\n- An idea.\n")
        said = io.StringIO()
        with contextlib.redirect_stderr(said):
            self.assertEqual(1, main([], self.root))
        self.assertIn("b.md", said.getvalue())
        self.assertNotIn("a.md", said.getvalue())
        self.assertTrue(bad.exists())
        self.untouched()

    def test_check_reads_the_notes_named_and_folds_nothing(self):
        bad = self.root / "docs" / "progress" / "b.md"
        bad.write_text("## B: done\n- B.\n\n### Ideas for the owner\n- An idea.\n")
        said = io.StringIO()
        with contextlib.redirect_stderr(said):
            self.assertEqual(0, main(["--check", str(self.note)], self.root))
            self.assertEqual(1, main(["--check", str(self.note), str(bad)], self.root))
        self.assertIn("b.md", said.getvalue())
        self.assertIn("would refuse", said.getvalue())
        self.assertNotIn("a.md", said.getvalue())
        self.assertTrue(bad.exists())
        self.untouched()

    def test_check_refuses_no_note_or_a_missing_one(self):
        said = io.StringIO()
        with contextlib.redirect_stderr(said):
            self.assertEqual(2, main(["--check"], self.root))
            self.assertEqual(2, main(["--check", str(self.root / "docs" / "progress" / "gone.md")], self.root))
        self.untouched()

    def test_known_issues_not_in_the_list_are_said_and_neither_check_nor_fold_refuses(self):
        (self.root / "docs" / "known-issues.md").write_text("# Known issues\n- Other. (b, 2026-11-19)\n")
        self.note.write_text("## A: done\n- A.\n\n## Known issues\n- It drifts.\n")
        said = io.StringIO()
        with contextlib.redirect_stderr(said):
            self.assertEqual(0, main(["--check", str(self.note)], self.root))
            self.assertIn("a.md lists 1 known issue(s)", said.getvalue())
            self.assertTrue(self.note.exists())
            said.seek(0)
            said.truncate()
            self.assertEqual(0, main([], self.root))
        self.assertIn("a.md lists 1 known issue(s)", said.getvalue())
        self.assertFalse(self.note.exists())
        self.assertIn("- It drifts.", (self.root / "PROGRESS.md").read_text())

    def test_no_arguments_folds(self):
        self.assertEqual(0, main([], self.root))
        self.assertFalse(self.note.exists())
        self.assertIn("## A: done", (self.root / "PROGRESS.md").read_text())


if __name__ == "__main__":
    unittest.main()
