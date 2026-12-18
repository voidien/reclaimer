#!/usr/bin/env python3
"""Tests for progress_fold.py: python3 tools/test_progress_fold.py"""
import contextlib
import io
import subprocess
import pathlib
import shutil
import sys
import unittest
from unittest import mock

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import tempfile

import progress_fold
from progress_fold import CAPS_FILE, add_to_approved, answer_kind, caps, constants, room, java_length, list_length, archive_old, entry_dates, answered_ids, answers, closings, idea_id, prune_ideas, fold, known_issues, main, move_answered, note_date, sections, strike, unread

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


APPROVED = """# Approved ideas

## Build it

- (n1-hint) **A hint.** Words.
- (n2-other) Another, which names (n1-hint) further on.
- ~~(n3-done) Done before.~~ **Built (2026-11-01, `old`).**
- (i113, i150) **Two in one.**
- (n4-later, Later; the owner, 2026-11-17) A switch.
"""


CAPS = """class ContextSizeTest {
    static final int ROOT_MOST = 27_000;
    static final int HANDOFF_MOST = 8_000;
    static final int AREA_MOST = 3_000;
    static final int IDEAS_MOST = %s;
    static final int PENDING_MOST = %s;
}
"""


def write_caps(root, ideas="140_000", pending="45_000"):
    """A scratch repository's ContextSizeTest.java, which the fold reads its caps from (n1203s-i-fold-refuses)."""
    path = pathlib.Path(root) / CAPS_FILE
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(CAPS % (ideas, pending))


class Strike(unittest.TestCase):
    def test_an_open_line_is_struck_with_the_date_and_the_note(self):
        text, struck = strike(APPROVED, [("n1-hint", "2026-11-23", "held-hint")])
        self.assertEqual(["n1-hint"], struck)
        self.assertIn("- ~~(n1-hint) **A hint.** Words.~~ **Built (2026-11-23, `held-hint`).**\n", text)

    def test_only_the_line_that_leads_with_the_id_is_struck(self):
        text, _ = strike(APPROVED, [("n1-hint", "2026-11-23", "held-hint")])
        self.assertIn("- (n2-other) Another, which names (n1-hint) further on.\n", text)

    def test_a_line_already_struck_stays_and_is_not_counted(self):
        text, struck = strike(APPROVED, [("n3-done", "2026-11-23", "again")])
        self.assertEqual([], struck)
        self.assertEqual(APPROVED, text)

    def test_an_id_with_no_line_changes_nothing(self):
        self.assertEqual((APPROVED, []), strike(APPROVED, [("n9-nowhere", "2026-11-23", "x")]))

    def test_an_id_sharing_a_bracket_or_followed_by_a_note_is_found(self):
        text, struck = strike(APPROVED, [("i150", "2026-11-23", "bench"), ("n4-later", "2026-11-23", "switch")])
        self.assertEqual(["i150", "n4-later"], struck)
        self.assertIn("- ~~(i113, i150) **Two in one.**~~ **Built (2026-11-23, `bench`).**", text)
        self.assertIn("- ~~(n4-later, Later; the owner, 2026-11-17) A switch.~~ **Built (2026-11-23, `switch`).**", text)

    def test_an_id_that_only_starts_like_another_is_not_struck(self):
        self.assertEqual([], strike(APPROVED, [("n1-hin", "2026-11-23", "x"), ("i11", "2026-11-23", "x")])[1])

    def test_a_note_s_closings_are_the_ids_of_its_entries_not_of_its_lists(self):
        note = "## A: done (2026-11-20, a)\n- A.\n- Closes: n1-hint, `i150`.\n\n## Ideas for the owner\n- Closes: n9-idea\n"
        self.assertEqual(["n1-hint", "i150"], closings(note))

    def test_a_note_s_date_is_its_heading_s_or_none(self):
        self.assertEqual("2026-11-20", note_date("## Ideas for the owner\n- I.\n\n## A: done (2026-11-20, a)\n- A.\n"))
        self.assertIsNone(note_date("## A: done\n- A (2026-11-20).\n"))
        self.assertIsNone(note_date("## Ideas for the owner\n- I.\n"))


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


class Strays(unittest.TestCase):
    """A paragraph that is not a bullet, written in one of the two lists, goes to the note's entry (n1201a-n-fold-stray-lines)."""

    def test_known_issues_and_mods_row_lines_after_the_decisions_go_to_the_entry(self):
        note = ("## New work: done\n- New.\n\n## Decisions pending (for the owner)\n- New decision.\n\nMods row: n1128d-da-x\n\n"
                "Known issues: none.\n")
        out = fold(PROGRESS, [note])
        self.assertIn("- Old decision.\n- New decision.\n\n## Old work", out)
        self.assertIn("## New work: done\n- New.\n\nMods row: n1128d-da-x\n\nKnown issues: none.\n\n## Phases", out)

    def test_a_label_straight_under_a_bullet_is_taken_too(self):
        out = fold(PROGRESS, ["## New work: done\n- New.\n\n## Decisions pending (for the owner)\n- New decision.\n"
                              "Known issues: it drifts.\n- Second decision.\n"])
        self.assertIn("- Old decision.\n- New decision.\n- Second decision.\n\n## Old work", out)
        self.assertIn("- New.\n\nKnown issues: it drifts.\n\n## Phases", out)

    def test_a_plain_paragraph_goes_and_the_bullets_after_it_stay(self):
        out = fold(PROGRESS, ["## New work: done\n- New.\n\n## Ideas for the owner\nThese came up while testing:\n- New idea.\n"])
        self.assertIn("- Old idea.\n- New idea.\n\n## Decisions", out)
        self.assertIn("- New.\n\nThese came up while testing:\n\n## Phases", out)

    def test_a_bare_known_issues_label_takes_its_bullets(self):
        out = fold(PROGRESS, ["## New work: done\n- New.\n\n## Decisions pending (for the owner)\n- New decision.\n\n"
                              "Known issues:\n- One.\n- Two.\n"])
        self.assertIn("- Old decision.\n- New decision.\n\n## Old work", out)
        self.assertIn("- New.\n\nKnown issues:\n- One.\n- Two.\n\n## Phases", out)

    def test_a_bullet_s_own_lines_stay(self):
        note = ("## New work: done\n- New.\n\n## Ideas for the owner\n- New idea,\nwhich goes on here.\n\n"
                "  And an indented paragraph of it.\n")
        out = fold(PROGRESS, [note])
        self.assertIn("- Old idea.\n- New idea,\nwhich goes on here.\n\n  And an indented paragraph of it.\n\n## Decisions", out)

    def test_a_note_with_no_entry_keeps_a_stray_line_and_says_so(self):
        said = []
        out = fold(PROGRESS, ["## Decisions pending (for the owner)\n- A decision.\n\nKnown issues: none.\n"], said.append)
        self.assertIn("- A decision.\n\nKnown issues: none.\n", out)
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

    def test_a_plain_label_paragraph_counts_its_text_or_each_bullet_under_it(self):
        self.assertEqual(["Known issues: it drifts."], known_issues("## A: done\n- A.\n\nKnown issues: it drifts.\n"))
        self.assertEqual(["- One.", "- Two."], known_issues("## A: done\n- A.\n\nKnown issues:\n- One.\n- Two.\n\n- Not one.\n"))
        self.assertEqual(["Known issues (in `docs/known-issues.md`): one."],
                         known_issues("## A: done\n\nKnown issues (in `docs/known-issues.md`): one.\n"))
        self.assertEqual([], known_issues("## A: done\n\nKnown issues: none.\n\nKnown issues: none new. A note.\n"))

    def test_a_closed_or_older_issue_written_plain_is_not_one(self):
        self.assertEqual([], known_issues("## A: done\n\nKnown issue closed: it drifted.\n\nKnown issue since 1.9: it drifted.\n"))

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


SECTIONS = '{"sections": [{"id": "cc"}, {"id": "ships"}], "aliases": {"cc: tweaked": "cc"}, "retired": {"old": "ships"}}'


class SectionTag(unittest.TestCase):
    """An idea may end with (section: ID); the check refuses an unknown one only in a note the branch adds
    (n1204q-da-fold-idea-section-1, -2)."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "docs" / "history").mkdir(parents=True)
        (self.root / "tools" / "mission").mkdir(parents=True)
        (self.root / "tools" / "mission" / "sections.json").write_text(SECTIONS)
        (self.root / "PROGRESS.md").write_text(PROGRESS)
        write_caps(self.root)
        self.note = self.root / "docs" / "progress" / "a.md"

    def write(self, idea):
        self.note.write_text("## A: done (2026-12-04, a)\n- A.\n\n## Ideas for the owner\n" + idea + "\n")

    def run_main(self, args, added=()):
        err = io.StringIO()
        with contextlib.redirect_stderr(err), contextlib.redirect_stdout(io.StringIO()), \
                mock.patch.object(progress_fold, "branch_added", lambda root: {p.resolve() for p in added}):
            status = main(args, self.root, today="2026-12-04")
        return status, err.getvalue()

    def test_a_known_section_folds_and_the_tag_is_kept(self):
        for tag in ("cc", "CC: Tweaked", "old"):
            self.write(f"- (n1204q-i-x) **An idea.** Words. (section: {tag})")
            (self.root / "PROGRESS.md").write_text(PROGRESS)
            self.assertEqual((0, ""), self.run_main(["--check", str(self.note)], [self.note]), tag)
            status, said = self.run_main([])
            self.assertEqual((0, ""), (status, said), tag)
            self.assertIn(f"- (n1204q-i-x) **An idea.** Words. (section: {tag})\n", (self.root / "PROGRESS.md").read_text())

    def test_an_unknown_section_in_a_note_the_branch_adds_fails_the_check(self):
        self.write("- (n1204q-i-x) **An idea.** Words. (section: nowhere)")
        status, said = self.run_main(["--check", str(self.note)], [self.note])
        self.assertEqual(1, status)
        self.assertIn("a.md", said)
        self.assertIn("(section: nowhere)", said)
        self.assertIn("refuses", said)

    def test_a_tag_on_the_last_line_of_a_longer_idea_is_read(self):
        self.write("- (n1204q-i-x) **An idea.** Words\n  and more. (section: nowhere).")
        self.assertEqual(1, self.run_main(["--check", str(self.note)], [self.note])[0])

    def test_the_same_tag_in_a_note_already_on_main_only_warns_and_the_fold_runs(self):
        self.write("- (n1204q-i-x) **An idea.** Words. (section: nowhere)")
        status, said = self.run_main(["--check", str(self.note)], [])
        self.assertEqual(0, status)
        self.assertIn("said only", said)
        status, said = self.run_main([])
        self.assertEqual(0, status)
        self.assertIn("(section: nowhere)", said)
        self.assertFalse(self.note.exists())
        self.assertIn("(section: nowhere)", (self.root / "PROGRESS.md").read_text())

    def test_the_fold_warns_even_of_a_note_the_branch_adds(self):
        self.write("- (n1204q-i-x) **An idea.** Words. (section: nowhere)")
        self.assertEqual(0, self.run_main([], [self.note])[0])

    def test_an_idea_with_no_short_id_in_a_note_the_branch_adds_fails_the_check(self):
        self.write("- **An idea.** Words.\n  More words.\n- (n1204q-i-y) **One with an id.** Words.")
        status, said = self.run_main(["--check", str(self.note)], [self.note])
        self.assertEqual(1, status)
        self.assertIn("a.md", said)
        self.assertIn("no short id", said)
        self.assertIn("**An idea.**", said)
        self.assertNotIn("One with an id", said)
        self.assertIn("refuses", said)

    def test_an_idea_with_no_short_id_in_a_note_already_on_main_only_warns(self):
        self.write("- **An idea.** Words.")
        status, said = self.run_main(["--check", str(self.note)], [])
        self.assertEqual(0, status)
        self.assertIn("no short id", said)
        self.assertIn("said only", said)

    def write_pending(self, pending):
        self.note.write_text("## A: done (2026-12-04, a)\n- A.\n\n## Decisions pending (for the owner)\n" + pending + "\n")

    def test_a_pending_bullet_naming_no_row_in_a_note_the_branch_adds_fails_the_check(self):
        self.write_pending("- Decided alone (wording): the words.\n  More words.\n- (n1204q-da-y) **One with a row.** Words.")
        status, said = self.run_main(["--check", str(self.note)], [self.note])
        self.assertEqual(1, status)
        self.assertIn("a.md", said)
        self.assertIn("names no Running page row", said)
        self.assertIn("Decided alone (wording)", said)
        self.assertNotIn("One with a row", said)
        self.assertIn("refuses", said)

    def test_a_pending_bullet_naming_no_row_in_a_note_already_on_main_only_warns(self):
        self.write_pending("- Decided alone (wording): the words.")
        status, said = self.run_main(["--check", str(self.note)], [])
        self.assertEqual(0, status)
        self.assertIn("names no Running page row", said)
        self.assertIn("said only", said)

    def test_a_row_anywhere_in_a_pending_bullet_or_none_passes_the_check(self):
        for pending in ("- None.", "- (n1204q-da-x) Words.", "- Words (row `n1204q-da-x`).", "- Words\n  on the row n1204q-da-x.",
                        "- `n1204q-da-x` (decided alone): words."):
            self.write_pending(pending)
            self.assertEqual((0, ""), self.run_main(["--check", str(self.note)], [self.note]), pending)

    def test_ids_bare_or_in_backticks_pass_the_check(self):
        for idea in ("- `n1204q-i-x`: **An idea.**", "- n1204q-i-x: **An idea.**", "- (n1204q-i-x, i113) **An idea.**"):
            self.write(idea)
            self.assertEqual((0, ""), self.run_main(["--check", str(self.note)], [self.note]), idea)

    def test_a_tag_that_is_not_at_the_end_or_not_on_an_idea_is_not_read(self):
        self.note.write_text("## A: done (2026-12-04, a)\n- A (section: nowhere) here.\n\n## Ideas for the owner\n"
                             "- (n1204q-i-x) **An idea** (section: nowhere) with words after.\n")
        self.assertEqual((0, ""), self.run_main(["--check", str(self.note)], [self.note]))

    def test_a_map_that_cannot_be_read_skips_the_check(self):
        (self.root / "tools" / "mission" / "sections.json").unlink()
        self.write("- (n1204q-i-x) **An idea.** Words. (section: nowhere)")
        self.assertEqual((0, ""), self.run_main(["--check", str(self.note)], [self.note]))

    def test_prune_ideas_carries_the_tag_word_for_word_to_the_approved_list(self):
        idea = "- (n1204q-i-x) **An idea.** Words. (section: cc)"
        (self.root / "PROGRESS.md").write_text("# Progress\n\n## Ideas for the owner\n" + idea + "\n\n## Decisions pending (for the owner)\n\n## Phases\n")
        (self.root / "docs" / "approved-ideas.md").write_text("# Approved ideas\n\n## Build it\n\n## Waiting on the owner\n\n## Later\n")
        dump = self.root / "dump"
        dump.mkdir()
        (dump / "n1204q-i-x.json").write_text('{"picks": ["Build it"], "note": ""}')
        status, _ = self.run_main(["--prune-ideas", str(dump)])
        self.assertEqual(0, status)
        self.assertNotIn(idea, (self.root / "PROGRESS.md").read_text())
        self.assertIn(idea + "\n", (self.root / "docs" / "approved-ideas.md").read_text())


class MainTest(unittest.TestCase):
    """main() run on a scratch repository, never on this one."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self.tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "PROGRESS.md").write_text(PROGRESS)
        write_caps(self.root)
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

    def test_a_note_still_holding_a_placeholder_is_refused_by_the_check_and_the_fold(self):
        # n1129j-ship-refuses-placeholders: a note written before its results were in never lands with the gap, nor is folded.
        for held in ("- **Fault checks (`tools/fault.py`):** to run before the ship.", "- **Tests:** RESULTS_LINE", "FAULTS_LINE",
                     "- Client look: CLIENT_LINE", "- **Fault checks (`tools/fault.py`):** FAULTS_RESULT",
                     "- **Review:** REVIEW_RESULT", "- Client look: CLIENT_PENDING"):
            bad = self.root / "docs" / "progress" / "b.md"
            bad.write_text("## B: done\n- B.\n" + held + "\n")
            said = io.StringIO()
            with contextlib.redirect_stderr(said):
                self.assertEqual(1, main(["--check", str(bad)], self.root), held)
                self.assertEqual(1, main([], self.root), held)
            self.assertIn("placeholder", said.getvalue(), held)
            self.assertTrue(bad.exists())
            self.untouched()
        # Filled in, it folds.
        bad.write_text("## B: done\n- B.\n- **Fault checks (`tools/fault.py`):** 2 of 2 caught.\n")
        with contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(0, main(["--check", str(bad)], self.root))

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

    def test_the_fold_strikes_the_approved_line_a_note_closes(self):
        approved = self.root / "docs" / "approved-ideas.md"
        approved.write_text(APPROVED)
        self.note.write_text("## A hint (2026-11-20, a)\n- A.\n\n- Closes: n1-hint, n9-not-approved\n")
        said = io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(0, main([], self.root, today="2026-11-23"))
        text = approved.read_text()
        self.assertIn("- ~~(n1-hint) **A hint.** Words.~~ **Built (2026-11-20, `a`).**\n", text)
        self.assertIn("- (n2-other) Another, which names (n1-hint) further on.\n", text)
        self.assertIn("struck 1 built line(s) in docs/approved-ideas.md: n1-hint", said.getvalue())

    def test_the_fold_strikes_an_approved_line_that_starts_with_the_bare_id(self):
        text, struck = strike("- n1-bare: a debug command.\n- `n2-tick` (idea): a flag.\n- n3-other names n1-bare further on.\n- n1-barely: not it.\n",
                              [("n1-bare", "2026-12-13", "a"), ("n2-tick", "2026-12-13", "b")])
        self.assertEqual(["n1-bare", "n2-tick"], struck)
        self.assertIn("- ~~n1-bare: a debug command.~~ **Built (2026-12-13, `a`).**\n", text)
        self.assertIn("- ~~`n2-tick` (idea): a flag.~~ **Built (2026-12-13, `b`).**\n", text)
        self.assertIn("- n3-other names n1-bare further on.\n- n1-barely: not it.\n", text)

    def test_a_fold_that_closes_no_approved_line_leaves_the_list_as_it_was(self):
        approved = self.root / "docs" / "approved-ideas.md"
        approved.write_text(APPROVED)
        said = io.StringIO()
        with contextlib.redirect_stdout(said):
            self.assertEqual(0, main([], self.root))
        self.assertEqual(APPROVED, approved.read_text())
        self.assertNotIn("struck", said.getvalue())

    def test_no_arguments_folds(self):
        self.assertEqual(0, main([], self.root))
        self.assertFalse(self.note.exists())
        self.assertIn("## A: done", (self.root / "PROGRESS.md").read_text())


PENDING_LIST = """# Progress

## Ideas for the owner
- (n1-idea) An idea, answered, which stays.

## Decisions pending (for the owner)
Choices taken alone. The intro stays.
- (n1128a-done) **Answered.** Default taken: one.
  - Its own sub-line.
- **`n1128b-open`:** still open, though it names n1128a-done.
- A bullet with no row id, or only a family like `n1129j-catchup-*`.
- Row `n1128c-also` and row `n1128a-done`, both answered,
which goes on here.

  And an indented paragraph of it.

Known issues: none.
- (n1128d-fourth) **Answered too.**

Mods row: n1128e-da-x

## Old work: done
- Old.

## Phases
1. One.
"""
ARCHIVE = """# Running Decisions: answered, archived

## Moved 2026-11-30: 2 answers

- `n1128a-done` Answered?: **Keep** Kept, and n1128b-open is only named here.
- `n1-idea` An idea: **Later**
"""


class MoveAnswered(unittest.TestCase):
    """Bullets of answered rows leave "Decisions pending" for docs/history/, word for word (n1201a-n-pending-move)."""

    def moved(self, answered):
        lines = PENDING_LIST.splitlines()
        bullets, others = move_answered(lines, answered)
        return "\n".join(lines) + "\n", bullets, others

    def test_a_bullet_whose_rows_are_all_answered_goes_with_its_own_lines(self):
        out, bullets, others = self.moved({"n1128a-done", "n1128c-also", "n1128d-fourth"})
        self.assertEqual([["- (n1128a-done) **Answered.** Default taken: one.", "  - Its own sub-line."],
                          ["- Row `n1128c-also` and row `n1128a-done`, both answered,", "which goes on here.", "",
                           "  And an indented paragraph of it."],
                          ["- (n1128d-fourth) **Answered too.**"]], bullets)
        self.assertIn("## Decisions pending (for the owner)\nChoices taken alone. The intro stays.\n"
                      "- **`n1128b-open`:** still open, though it names n1128a-done.\n"
                      "- A bullet with no row id, or only a family like `n1129j-catchup-*`.\n\n## Old work", out)
        self.assertIn("- (n1-idea) An idea, answered, which stays.", out)

    def test_lines_that_are_not_decisions_go_too(self):
        out, _, others = self.moved(set())
        self.assertEqual([["Known issues: none."], ["Mods row: n1128e-da-x"]], others)
        self.assertNotIn("Known issues: none.", out)
        self.assertNotIn("Mods row", out)

    def test_a_bullet_with_one_row_open_stays_and_so_does_one_with_none(self):
        out, bullets, _ = self.moved({"n1128a-done", "n1128c-also"})
        self.assertIn("- (n1128d-fourth) **Answered too.**\n", out)
        self.assertIn("still open", out)
        self.assertEqual(2, len(bullets))

    def test_a_bullet_that_says_it_was_answered_goes_with_or_without_a_row_id(self):
        lines = ["## Decisions pending (for the owner)", "Intro.",
                 "- Answered (the owner, 2026-12-03, in chat; was decided alone): a body gone for good.",
                 "- (n1203r-relief-depth) Answered: the owner, 2026-12-03, in chat: 0.001.",
                 "- Answered 2026-12-06: rename `Number` to `Slider`. Done here.",
                 "- (n1128d-fourth) **Answered too.**", "- Decided alone: still waiting, though Answered later in the line.",
                 "", "## Old work", "- Old."]
        bullets, _ = move_answered(lines, set())
        self.assertEqual(3, len(bullets))
        self.assertEqual("- (n1203r-relief-depth) Answered: the owner, 2026-12-03, in chat: 0.001.", bullets[1][0])
        out = "\n".join(lines)
        self.assertIn("- (n1128d-fourth) **Answered too.**", out)
        self.assertIn("- Decided alone: still waiting", out)
        self.assertNotIn("a body gone for good", out)

    def test_a_family_written_with_a_star_names_no_row(self):
        from progress_fold import ROW_ID
        self.assertEqual([], ROW_ID.findall("the `n1129j-catchup-*` rows"))
        self.assertEqual(["n1128a-done"], ROW_ID.findall("rows `n1128a-done` and `n1129j-catchup-*`"))
        out, _, _ = self.moved({"n1129j-catchup"})
        self.assertIn("- A bullet with no row id, or only a family like `n1129j-catchup-*`.", out)

    def test_nothing_answered_and_nothing_stray_changes_nothing(self):
        lines = PROGRESS.splitlines()
        self.assertEqual(([], []), move_answered(lines, {"n9-x"}))
        self.assertEqual(PROGRESS, "\n".join(lines) + "\n")

    def test_the_answered_ids_are_the_archive_s_leading_ids_and_the_dump_s_files(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = pathlib.Path(tmp.name)
        (root / "docs" / "history").mkdir(parents=True)
        (root / "docs" / "history" / "running-decisions-answered.md").write_text(ARCHIVE)
        (root / "dump").mkdir()
        (root / "dump" / "n1128d-fourth.json").write_text('{"picks": ["Keep"], "note": ""}')
        self.assertEqual({"n1128a-done", "n1-idea"}, answered_ids(root))
        self.assertEqual({"n1128a-done", "n1-idea", "n1128d-fourth"}, answered_ids(root, root / "dump"))
        self.assertEqual(set(), answered_ids(root / "nowhere"))


class MoveAnsweredMain(unittest.TestCase):
    """--move-answered [DUMP] on a scratch repository, and the regular fold's own move from the archive."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "docs" / "history").mkdir(parents=True)
        (self.root / "docs" / "history" / "running-decisions-answered.md").write_text(ARCHIVE)
        (self.root / "PROGRESS.md").write_text(PENDING_LIST)
        write_caps(self.root)
        self.dump = self.root / "dump"
        self.dump.mkdir()
        for ident in ("n1128c-also", "n1128d-fourth"):
            (self.dump / (ident + ".json")).write_text('{"picks": ["Keep"], "note": ""}')
        self.history = self.root / "docs" / "history" / "decisions-pending-answered.md"

    def run_main(self, args, today):
        said = io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(io.StringIO()):
            status = main(args, self.root, today=today)
        return status, said.getvalue()

    def test_move_answered_with_a_dump_moves_and_keeps_each_move_newest_first(self):
        status, said = self.run_main(["--move-answered", str(self.dump)], "2026-12-01")
        self.assertEqual(0, status)
        self.assertIn("moved 3 answered bullet(s) and 2 line(s)", said)
        self.assertIn("n1128a-done, n1128c-also, n1128d-fourth", said)
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertNotIn("n1128d-fourth", progress)
        self.assertIn("n1128b-open", progress)
        kept = self.history.read_text()
        self.assertTrue(kept.startswith("# Decisions pending: answered, moved\n"))
        self.assertIn("## Moved 2026-12-01: 3 bullet(s) of answered rows, 2 line(s) that were not decisions\n\n### Answered rows\n\n"
                      "- (n1128a-done) **Answered.** Default taken: one.\n  - Its own sub-line.\n", kept)
        self.assertIn("### Lines that were not decisions\n\nKnown issues: none.\n\nMods row: n1128e-da-x\n", kept)
        (self.dump / "n1128b-open.json").write_text('{"picks": ["Keep"], "note": ""}')
        self.run_main(["--move-answered", str(self.dump)], "2026-12-02")
        kept = self.history.read_text()
        self.assertLess(kept.index("## Moved 2026-12-02: 1 bullet(s)"), kept.index("## Moved 2026-12-01"))
        self.assertEqual(1, kept.count("# Decisions pending: answered, moved"))

    def test_move_answered_without_a_dump_reads_the_archive_alone(self):
        self.run_main(["--move-answered"], "2026-12-01")
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertNotIn("(n1128a-done)", progress)
        self.assertIn("(n1128d-fourth)", progress)

    def test_move_answered_refuses_a_missing_folder_and_moves_nothing(self):
        status, _ = self.run_main(["--move-answered", str(self.root / "nowhere")], "2026-12-01")
        self.assertEqual(2, status)
        self.assertEqual(PENDING_LIST, (self.root / "PROGRESS.md").read_text())
        self.assertFalse(self.history.exists())

    def test_the_fold_moves_what_the_archive_has_answered_and_says_so(self):
        (self.root / "docs" / "progress" / "a.md").write_text("## A: done\n- A.\n")
        status, said = self.run_main([], "2026-12-01")
        self.assertEqual(0, status)
        self.assertIn("moved 1 answered bullet(s) and 2 line(s)", said)
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertNotIn("(n1128a-done)", progress)
        self.assertIn("## A: done", progress)
        self.assertIn("(n1128a-done)", self.history.read_text())


IDEAS_LIST = """# Progress

## Ideas for the owner
The intro stays.
- (n1124a-said-no) **A thing the owner said no to.** Words.
  - Its own sub-line.
- (n1124b-later-debug) **A `debug later` readout.** Later.
- (n1124c-later-odd) **Something with no topic.** Later.
- (n1124d-build) **Build this.** Yes.
- (n1124e-built-since) **Built since.** A commit names it.
- (n1124f-listed) **On the approved list.** Already.
- (n1124g-kept) **Kept as it is.**
- (n1124h-note-only) **Only a note came back.**
- `n1124i-archived`: **An older one, answered in the archive and built.**
- (n1124j-open) **Not answered.**
- **No id (2026-11-07):** a `debug issued` command.
- **No id and no date.**

## Decisions pending (for the owner)
- None open.

## Phases
1. One.
"""
IDEA_ANSWERS = {"n1124a-said-no": "**No**", "n1124b-later-debug": "**Later (recommended)**", "n1124c-later-odd": "**Later**",
                "n1124d-build": "**Build it**", "n1124e-built-since": "**Build it (recommended)**", "n1124f-listed": "**Build it**",
                "n1124g-kept": "**Keep: as built (recommended)**", "n1124h-note-only": "**** Note: can we do it another way?",
                "n1124i-archived": "Build one?: **Build it (recommended)** Built (abc1234)."}
IDEA_APPROVED = """# Approved ideas

## Build it

### Debug tools

- (n1124f-listed) **On the approved list.**

## Waiting on the owner

## Later

### Debug tools

- (n0-old) Old later.

### Tests and CI

## Build it,Later,No
"""


class PruneIdeas(unittest.TestCase):
    """Answered and built ideas leave "Ideas for the owner", word for word (n1201a-n-ideas-prune)."""

    def prune(self, built=()):
        lines = IDEAS_LIST.splitlines()
        named = {"n1124e-built-since": "abc1234 Merge built-since: built-since: it is built"}.get
        taken = prune_ideas(lines, IDEA_ANSWERS, IDEA_APPROVED, built, named)
        return "\n".join(lines) + "\n", taken

    def ids(self, taken, kind):
        return [idea_id(idea[0]) or idea[0][2:20] for idea, _ in taken.get(kind, [])]

    def test_each_answered_idea_goes_by_its_answer(self):
        _, taken = self.prune()
        self.assertEqual(["n1124a-said-no"], self.ids(taken, "no"))
        self.assertEqual(["n1124b-later-debug", "n1124c-later-odd"], self.ids(taken, "later"))
        self.assertEqual(["n1124d-build"], self.ids(taken, "build"))
        self.assertEqual(["n1124e-built-since", "n1124i-archived"], self.ids(taken, "built"))
        self.assertEqual(["n1124f-listed"], self.ids(taken, "listed"))
        self.assertEqual(["n1124g-kept"], self.ids(taken, "other"))
        self.assertIn("named in abc1234 Merge built-since", taken["built"][0][1])

    def test_open_ideas_a_note_only_answer_and_ideas_with_no_id_stay_with_the_intro(self):
        out, taken = self.prune()
        self.assertIn("## Ideas for the owner\nThe intro stays.\n- (n1124h-note-only) **Only a note came back.**\n"
                      "- (n1124j-open) **Not answered.**\n- **No id (2026-11-07):** a `debug issued` command.\n"
                      "- **No id and no date.**\n\n## Decisions pending", out)
        self.assertEqual(["- (n1124a-said-no) **A thing the owner said no to.** Words.", "  - Its own sub-line."], taken["no"][0][0])

    def test_an_idea_a_person_names_as_built_goes_too(self):
        out, taken = self.prune([("**No id (2026-11-07):**", "built: debug issued")])
        self.assertNotIn("No id (2026", out)
        self.assertIn(("built: debug issued"), [why for idea, why in taken["built"] if idea[0].startswith("- **No id (")])

    def test_later_ideas_go_under_their_topic_or_a_heading_of_the_day_and_build_ones_to_build_it(self):
        _, taken = self.prune()
        text = add_to_approved(IDEA_APPROVED, taken, "2026-12-01")
        later = text[text.index("## Later"):text.index("## Build it,Later,No")]
        self.assertIn("### Debug tools\n\n- (n0-old) Old later.\n- (n1124b-later-debug) **A `debug later` readout.** Later.\n"
                      "  - *Moved 2026-12-01 from \"Ideas for the owner\":* the owner's answer", later)
        self.assertIn("### Tests and CI\n\n### Moved from \"Ideas for the owner\" on 2026-12-01\n\n"
                      "- (n1124c-later-odd) **Something with no topic.** Later.\n", later)
        build = text[text.index("## Build it\n"):text.index("## Waiting on the owner")]
        self.assertIn("- (n1124f-listed) **On the approved list.**\n\n### Moved from \"Ideas for the owner\" on 2026-12-01\n\n"
                      "- (n1124d-build) **Build this.** Yes.\n", build)
        self.assertTrue(build.endswith("\n\n"))

    def test_an_idea_s_id_is_its_leading_bracket_s_or_its_leading_bare_id(self):
        self.assertEqual("n1116z-x", idea_id("- (n1116z-x) **A.**"))
        self.assertEqual("n1116z-x", idea_id("- (i113, n1116z-x) **A.**"))
        self.assertEqual("n1120z-y", idea_id("- `n1120z-y`: a thing"))
        self.assertEqual("n1117k-z", idea_id("- n1117k-z: a thing"))
        self.assertIsNone(idea_id("- **A thing** (n1116z-x)"))
        self.assertIsNone(idea_id("- (the reviewer) **A thing**"))

    def test_an_answer_s_kind_is_what_came_of_it_or_its_pick(self):
        self.assertEqual("built", answer_kind("Q?: **Later** Built since (abc)."))
        self.assertEqual("build", answer_kind("**Build it: 80 seconds**"))
        self.assertEqual("later", answer_kind("**Later (recommended)**"))
        self.assertEqual("no", answer_kind("**No: leave it**"))
        self.assertEqual("other", answer_kind("**Not now** Kept."))
        self.assertEqual("note", answer_kind("**** Note: why?"))

    def test_the_answers_are_the_dump_s_picks_and_notes_and_the_archive_s_lines(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        root = pathlib.Path(tmp.name)
        (root / "docs" / "history").mkdir(parents=True)
        (root / "docs" / "history" / "running-decisions-answered.md").write_text(ARCHIVE)
        (root / "dump").mkdir()
        (root / "dump" / "n1-x.json").write_text('{"picks": ["Later", "Also"], "note": "soon"}')
        (root / "dump" / "n1128a-done.json").write_text('{"picks": ["Keep"], "note": ""}')
        found = answers(root, root / "dump")
        self.assertEqual("**Later; Also** Note: soon", found["n1-x"])
        self.assertEqual("Answered?: **Keep** Kept, and n1128b-open is only named here.", found["n1128a-done"])


class PruneIdeasMain(unittest.TestCase):
    """--prune-ideas on a scratch repository (no git there, so no commit names an id)."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "history").mkdir(parents=True)
        (self.root / "PROGRESS.md").write_text(IDEAS_LIST)
        (self.root / "docs" / "approved-ideas.md").write_text(IDEA_APPROVED)
        self.dump = self.root / "dump"
        self.dump.mkdir()
        for ident in ("n1124a-said-no", "n1124c-later-odd"):
            (self.dump / (ident + ".json")).write_text('{"picks": ["%s"], "note": ""}' % ("No" if "no" in ident else "Later"))
        self.history = self.root / "docs" / "history" / "ideas-answered-and-built.md"

    def run_main(self, args):
        said, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(err):
            status = main(args, self.root, today="2026-12-01")
        return status, said.getvalue() + err.getvalue()

    def test_prune_ideas_moves_each_kind_where_it_goes_and_says_so(self):
        built = self.root / "built.tsv"
        built.write_text("# checked by hand\n**No id (2026-11-07):**\tbuilt: debug issued\n")
        status, said = self.run_main(["--prune-ideas", str(self.dump), "--built", str(built)])
        self.assertEqual(0, status)
        self.assertIn("moved 1 idea(s), No: n1124a-said-no", said)
        self.assertIn("moved 1 idea(s), Later, to the approved list: n1124c-later-odd", said)
        progress = (self.root / "PROGRESS.md").read_text()
        for gone in ("n1124a-said-no", "n1124c-later-odd", "No id (2026"):
            self.assertNotIn(gone, progress)
        self.assertIn("(n1124b-later-debug)", progress)
        kept = self.history.read_text()
        self.assertTrue(kept.startswith("# Ideas for the owner: answered or built, moved\n"))
        self.assertIn("## Moved 2026-12-01: 2 idea(s)\n\n### Answered No\n\n- (n1124a-said-no) **A thing the owner said no to.** Words.\n"
                      "  - Its own sub-line.\n  - *Moved 2026-12-01 from \"Ideas for the owner\":* the owner's answer on the Running page "
                      "(`n1124a-said-no`): **No**\n", kept)
        self.assertIn("### Built\n\n- **No id (2026-11-07):** a `debug issued` command.\n", kept)
        self.assertIn("- (n1124c-later-odd)", (self.root / "docs" / "approved-ideas.md").read_text())

    def test_a_built_line_that_starts_no_idea_or_two_stops_everything(self):
        built = self.root / "built.tsv"
        built.write_text("**Nothing like it**\tbuilt\n")
        status, said = self.run_main(["--prune-ideas", str(self.dump), "--built", str(built)])
        self.assertEqual(1, status)
        self.assertIn("starts 0 ideas", said)
        built.write_text("**No id\tbuilt\n")
        self.assertEqual(1, self.run_main(["--prune-ideas", "--built", str(built)])[0])
        self.assertEqual(IDEAS_LIST, (self.root / "PROGRESS.md").read_text())
        self.assertFalse(self.history.exists())

    def test_prune_ideas_refuses_a_missing_folder_or_file(self):
        self.assertEqual(2, self.run_main(["--prune-ideas", str(self.root / "nowhere")])[0])
        self.assertEqual(2, self.run_main(["--prune-ideas", "--built", str(self.root / "nowhere.tsv")])[0])
        self.assertEqual(IDEAS_LIST, (self.root / "PROGRESS.md").read_text())


DATED = """# Progress

## Ideas for the owner
- An idea.

## Decisions pending (for the owner)
- A decision.

## Fix: one (2026-11-07)
- One.

## Known issues
- Of one.

## 2026-11-10: two, answered 2026-11-02
- Two.

## Three (2026-11-17, three)
- Three.

## Late but old (2026-11-09, late)
- Late.

## Phases
1. One.
"""


class Archive(unittest.TestCase):
    """Folded entries older than two weeks leave PROGRESS.md for docs/history/, word for word (n1201a-n-progress-growth)."""

    def test_an_entry_s_date_is_its_heading_s_last_and_a_section_with_none_goes_with_the_one_before(self):
        lines = DATED.splitlines()
        self.assertEqual(["2026-11-07", "2026-11-07", "2026-11-10", "2026-11-17", "2026-11-09"],
                         [date for _, _, date in entry_dates(lines)])

    def test_entries_before_the_day_go_in_their_order_and_the_rest_stay(self):
        lines = DATED.splitlines()
        taken = archive_old(lines, "2026-11-17")
        self.assertEqual(["## Fix: one (2026-11-07)", "- One.", "", "## Known issues", "- Of one.", "",
                          "## 2026-11-10: two, answered 2026-11-02", "- Two.", "", "## Late but old (2026-11-09, late)", "- Late.", ""],
                         taken)
        self.assertIn("## Decisions pending (for the owner)\n- A decision.\n\n## Three (2026-11-17, three)\n- Three.\n\n## Phases",
                      "\n".join(lines))

    def test_nothing_old_changes_nothing(self):
        lines = DATED.splitlines()
        self.assertEqual([], archive_old(lines, "2026-11-01"))
        self.assertEqual(DATED, "\n".join(lines) + "\n")


class ArchiveMain(unittest.TestCase):
    """--archive-before DAY, and the regular fold's own move of what is older than two weeks."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "PROGRESS.md").write_text(DATED)
        write_caps(self.root)

    def run_main(self, args, today):
        said = io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(io.StringIO()):
            status = main(args, self.root, today=today)
        return status, said.getvalue()

    def test_archive_before_moves_the_old_entries_and_leaves_a_line_naming_the_file(self):
        status, said = self.run_main(["--archive-before", "2026-11-17"], "2026-12-01")
        self.assertEqual(0, status)
        self.assertIn("moved 4 section(s) dated 2026-11-07 to 2026-11-10 from PROGRESS.md to docs/history/progress-2026-11-07-to-10.md",
                      said)
        kept = (self.root / "docs" / "history" / "progress-2026-11-07-to-10.md").read_text()
        self.assertTrue(kept.startswith("# Progress archive: 2026-11-07 to 2026-11-10\n\nMoved out of `PROGRESS.md` word for word on "
                                        "2026-12-01"))
        self.assertIn("\n\n## Fix: one (2026-11-07)\n- One.\n\n## Known issues\n- Of one.\n\n## 2026-11-10: two, answered 2026-11-02\n"
                      "- Two.\n\n## Late but old (2026-11-09, late)\n- Late.\n", kept)
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertIn("- A decision.\n\n## Archived entries\nEntries older than two weeks leave this file", progress)
        self.assertIn("\n- Entries dated 2026-11-07 to 2026-11-10 (4 sections) moved word for word to "
                      "`docs/history/progress-2026-11-07-to-10.md` on 2026-12-01.\n\n## Three (2026-11-17, three)", progress)
        self.assertNotIn("- Late.", progress)

    def test_a_second_archive_adds_its_line_and_never_moves_the_archived_section(self):
        self.run_main(["--archive-before", "2026-11-17"], "2026-12-01")
        self.run_main(["--archive-before", "2026-11-18"], "2026-12-02")
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertIn("on 2026-12-01.\n- Entries dated 2026-11-17 to 2026-11-17 (1 sections) moved word for word to "
                      "`docs/history/progress-2026-11-17.md` on 2026-12-02.\n\n## Phases", progress)
        self.assertEqual(1, progress.count("## Archived entries"))

    def test_archive_before_refuses_anything_but_a_day(self):
        self.assertEqual(2, self.run_main(["--archive-before", "soon"], "2026-12-01")[0])
        self.assertEqual(2, self.run_main(["--archive-before"], "2026-12-01")[0])
        self.assertEqual(DATED, (self.root / "PROGRESS.md").read_text())

    def test_the_fold_moves_what_is_older_than_two_weeks(self):
        (self.root / "docs" / "progress" / "a.md").write_text("## A: done (2026-12-01, a)\n- A.\n")
        status, said = self.run_main([], "2026-11-24")
        self.assertEqual(0, status)
        self.assertIn("moved 3 section(s) dated 2026-11-07 to 2026-11-09", said)
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertNotIn("## Fix: one", progress)
        self.assertIn("## 2026-11-10: two, answered 2026-11-02", progress)
        self.assertIn("## Three (2026-11-17, three)", progress)
        self.assertIn("## A: done (2026-12-01, a)", progress)


class VerifyReadsTheNotes(unittest.TestCase):
    """tools/verify.sh reads the branch's own notes with --check (n1203s-i-ki-file-check-in-verify): a known issue with no file in
    docs/known-issues/ is said while the branch can still be edited, not first while tools/ship.sh lands it. Its step, cut out of
    verify.sh (from its notes= line to the fi after it), is run by bash in a scratch checkout with this progress_fold.py."""

    def setUp(self):
        here = pathlib.Path(__file__).resolve().parent
        script = (here / "verify.sh").read_text().splitlines()
        start = next((i for i, line in enumerate(script) if line.startswith("notes=$(grep -E '^docs/progress/")), None)
        self.assertIsNotNone(start, "tools/verify.sh no longer reads the branch's notes with progress_fold.py --check")
        self.step = "\n".join(script[start:script.index("fi", start) + 1])
        self.assertIn("python3 tools/progress_fold.py --check", self.step)
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "tools").mkdir()
        (self.root / "tools" / "progress_fold.py").write_text((here / "progress_fold.py").read_text())
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "docs" / "known-issues.md").write_text("# Known issues\n- Other. (b, 2026-11-19)\n")
        (self.root / "docs" / "progress" / "README.md").write_text("# Notes\n## Known issues\n- Not a note.\n")

    def verify(self, *changed):
        result = subprocess.run(["bash", "-c", "set -u\nchanged=$1\n" + self.step, "verify", "\n".join(changed)],
                                cwd=self.root, capture_output=True, text=True)
        self.assertEqual("", result.stderr)
        self.assertEqual(0, result.returncode, "a warning, never a failure")
        return result.stdout

    def test_a_known_issue_with_no_file_is_said_naming_the_note_and_the_file(self):
        (self.root / "docs" / "progress" / "drift.md").write_text("## Drift: done\n- A.\n\n## Known issues\n- It drifts.\n")
        said = self.verify("docs/progress/drift.md", "docs/progress/README.md", "tools/x.py")
        self.assertIn("warn  notes: progress_fold: drift.md lists 1 known issue(s)", said)
        self.assertIn("docs/known-issues/drift.md", said)
        self.assertNotIn("README", said)
        self.assertNotIn("will stop", said)

    def test_a_note_with_its_issue_listed_or_with_none_or_gone_is_not_said(self):
        (self.root / "docs" / "known-issues.md").write_text("# Known issues\n- It drifts. (drift, 2026-12-03)\n")
        (self.root / "docs" / "progress" / "drift.md").write_text("## Drift: done\n- A.\n\n## Known issues\n- It drifts.\n")
        (self.root / "docs" / "progress" / "calm.md").write_text("## Calm: done\n- A.\n\nKnown issues: none.\n")
        self.assertEqual("", self.verify("docs/progress/drift.md", "docs/progress/calm.md", "docs/progress/folded.md"))
        self.assertEqual("", self.verify("src/main/java/A.java"))

    def test_a_note_the_fold_would_refuse_is_said_and_does_not_fail_the_run(self):
        (self.root / "docs" / "progress" / "bad.md").write_text("## Bad: done\n- B.\n\n### Ideas for the owner\n- An idea.\n")
        said = self.verify("docs/progress/bad.md")
        self.assertIn("warn  notes: progress_fold: bad.md:", said)
        self.assertIn("tools/ship.sh will stop on the note named above", said)


class Caps(unittest.TestCase):
    """The fold works out its lists' sizes first and refuses one that would go over its cap (n1203s-i-fold-refuses)."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "docs" / "history").mkdir(parents=True)
        (self.root / "docs" / "history" / "running-decisions-answered.md").write_text(ARCHIVE)
        (self.root / "PROGRESS.md").write_text(PROGRESS)
        self.note = self.root / "docs" / "progress" / "a.md"
        self.note.write_text("## A: done\n- A.\n\n## Ideas for the owner\n- A new idea.\n\n"
                             "## Decisions pending (for the owner)\n- (n1203z-open) A new default, its row still open.\n")
        # What the fold leaves the two lists at, measured as ContextSizeTest.section() cuts them.
        self.ideas = len("## Ideas for the owner\nIntro.\n- Old idea.\n- A new idea.\n\n")
        self.pending = len("## Decisions pending (for the owner)\n- Old decision.\n- (n1203z-open) A new default, its row still open.\n\n")

    def run_main(self, args):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            status = main(args, self.root, today="2026-12-03")
        return status, out.getvalue(), err.getvalue()

    def untouched(self):
        self.assertTrue(self.note.exists())
        self.assertEqual(PROGRESS, (self.root / "PROGRESS.md").read_text())
        self.assertFalse((self.root / "docs" / "history" / "decisions-pending-answered.md").exists())

    def test_a_fold_that_would_push_decisions_pending_over_its_cap_writes_nothing_and_says_what_to_run(self):
        write_caps(self.root, pending=self.pending - 1)
        status, _, said = self.run_main([])
        self.assertEqual(1, status)
        self.assertIn(f"\"Decisions pending (for the owner)\" at {self.pending} characters, 1 over its cap of {self.pending - 1} "
                      "(PENDING_MOST in ContextSizeTest.java)", said)
        self.assertIn("python3 tools/progress_fold.py --move-answered ANSWERS_DIR", said)
        self.assertIn("or move the bullets older than three weeks with --archive-pending; then fold again", said)
        self.assertIn("Nothing was folded", said)
        self.assertNotIn("Ideas for the owner", said)
        self.untouched()

    def test_a_fold_that_would_push_the_ideas_over_their_cap_says_prune(self):
        write_caps(self.root, ideas=self.ideas - 1)
        status, _, said = self.run_main([])
        self.assertEqual(1, status)
        self.assertIn(f"\"Ideas for the owner\" at {self.ideas} characters, 1 over its cap of {self.ideas - 1} (IDEAS_MOST", said)
        self.assertIn("--prune-ideas ANSWERS_DIR", said)
        self.untouched()

    def test_a_fold_that_reaches_its_caps_exactly_folds(self):
        write_caps(self.root, ideas=self.ideas, pending=self.pending)
        status, _, _ = self.run_main([])
        self.assertEqual(0, status)
        self.assertFalse(self.note.exists())
        self.assertIn("- (n1203z-open) A new default", (self.root / "PROGRESS.md").read_text())

    def test_the_bullets_of_answered_rows_the_fold_moves_out_are_not_counted(self):
        # The note's bullet names a row the archive answers, so the fold moves it straight on: the list ends as it began.
        self.note.write_text("## A: done\n- A.\n\n## Decisions pending (for the owner)\n- (n1128a-done) Answered already, and long "
                             + "words " * 40 + "\n")
        write_caps(self.root, pending=len("## Decisions pending (for the owner)\n- Old decision.\n\n"))
        status, _, said = self.run_main([])
        self.assertEqual(0, status, said)
        self.assertNotIn("n1128a-done", (self.root / "PROGRESS.md").read_text())

    def test_sizes_prints_each_capped_part_now_and_after_and_writes_nothing(self):
        (self.root / "CLAUDE.md").write_text("# Rules\n")
        write_caps(self.root)
        status, out, _ = self.run_main(["--sizes"])
        self.assertEqual(0, status)
        now = len("## Decisions pending (for the owner)\n- Old decision.\n\n")
        self.assertIn(f"Decisions pending (for the owner): {now} now, {self.pending} after the fold of 1 note(s); cap 45000 "
                      f"(PENDING_MOST), {45000 - self.pending} left\n", out)
        self.assertIn(f"Ideas for the owner: {len('## Ideas for the owner' + chr(10) + 'Intro.' + chr(10) + '- Old idea.' + chr(10) * 2)}"
                      f" now, {self.ideas} after the fold of 1 note(s); cap 140000 (IDEAS_MOST), {140000 - self.ideas} left\n", out)
        self.assertIn("CLAUDE.md: 8; cap 27000 (ROOT_MOST), 26992 left; the fold does not touch it\n", out)
        self.assertNotIn("HANDOFF.md", out)
        self.untouched()

    def test_sizes_says_over_and_exits_one_when_the_fold_would_refuse(self):
        write_caps(self.root, pending=self.pending - 5)
        status, out, said = self.run_main(["--sizes"])
        self.assertEqual(1, status)
        self.assertIn(f"cap {self.pending - 5} (PENDING_MOST), 5 OVER\n", out)
        self.assertIn("--move-answered", said)
        self.assertIn("--archive-pending", said)
        self.untouched()

    def page_answers(self):
        """A folder of the Running page's answers as export_answers saves them, answering the note's row, which the archive doesn't."""
        dump = self.root / "page-answers"
        dump.mkdir(exist_ok=True)
        (dump / "n1203z-open.json").write_text('{"picks": ["Keep"], "note": ""}')
        return str(dump)

    def test_a_bullet_answered_only_on_the_page_is_moved_by_the_fold_given_answers_and_not_counted(self):
        # The page keeps its newer answers, not the archive (n1203s-da-fold-reads-page-answers): with them, the note's bullet is
        # moved out after folding, and the size plan the refusal checks leaves it out, so a cap it alone would pass lets it fold.
        now = len("## Decisions pending (for the owner)\n- Old decision.\n\n")
        write_caps(self.root, pending=now)
        dump = self.page_answers()
        status, out, _ = self.run_main(["--sizes", "--answers", dump])
        self.assertEqual(0, status, out)
        self.assertIn(f"Decisions pending (for the owner): {now} now, {now} after the fold of 1 note(s); cap {now} (PENDING_MOST), "
                      "0 left\n", out)
        self.untouched()
        status, out, said = self.run_main(["--answers", dump])
        self.assertEqual(0, status, said)
        self.assertFalse(self.note.exists())
        self.assertNotIn("n1203z-open", (self.root / "PROGRESS.md").read_text())
        self.assertIn("- (n1203z-open) A new default, its row still open.",
                      (self.root / "docs" / "history" / "decisions-pending-answered.md").read_text())
        self.assertIn("their rows: n1203z-open", out)

    def test_without_the_page_s_answers_that_bullet_counts_and_stays(self):
        now = len("## Decisions pending (for the owner)\n- Old decision.\n\n")
        write_caps(self.root, pending=now)
        self.page_answers()
        status, out, _ = self.run_main(["--sizes"])
        self.assertEqual(1, status)
        self.assertIn(f"{self.pending} after the fold of 1 note(s); cap {now} (PENDING_MOST), {self.pending - now} OVER\n", out)
        status, _, said = self.run_main([])
        self.assertEqual(1, status)
        self.assertIn("Nothing was folded", said)
        self.untouched()
        write_caps(self.root)
        status, _, said = self.run_main([])
        self.assertEqual(0, status, said)
        self.assertIn("- (n1203z-open) A new default", (self.root / "PROGRESS.md").read_text())

    def test_near_cap_given_the_page_s_answers_counts_the_answered_bullet_out(self):
        # Both lists here sit within NEAR_CAP of the cap, so each warns: with the page's answers the note's bullet adds nothing.
        now = len("## Decisions pending (for the owner)\n- Old decision.\n\n")
        write_caps(self.root, pending=self.pending)
        mine = len("- (n1203z-open) A new default, its row still open.\n")
        status, out, _ = self.run_main(["--near-cap", "docs/progress/a.md"])
        self.assertEqual(1, status)
        self.assertIn(f"\"Decisions pending (for the owner)\" at {self.pending} characters, 0 under its cap of {self.pending} "
                      f"(PENDING_MOST), and this branch's notes add {mine} of them", out)
        status, out, _ = self.run_main(["--near-cap", "docs/progress/a.md", "--answers", self.page_answers()])
        self.assertIn(f"\"Decisions pending (for the owner)\" at {now} characters, {self.pending - now} under its cap of "
                      f"{self.pending} (PENDING_MOST), and this branch's notes add 0 of them", out)
        self.untouched()

    def test_answers_is_refused_with_another_command_twice_bare_or_missing_and_nothing_is_touched(self):
        dump = self.page_answers()
        for args, said_part in ((["--answers", dump, "--room"], "goes with the fold, --sizes or --near-cap"),
                                (["--move-answered", "--answers", dump], "goes with the fold, --sizes or --near-cap"),
                                (["--answers", dump, "--answers", dump], "is given once"),
                                (["--answers"], "takes a folder"),
                                (["--sizes", "--answers", "--near-cap"], "takes a folder"),
                                (["--answers", str(self.root / "gone")], "no such folder of answers")):
            status, _, said = self.run_main(args)
            self.assertEqual(2, status, args)
            self.assertIn(said_part, said, args)
        self.untouched()

    def test_a_cap_missing_from_the_test_is_refused_by_the_fold_and_by_sizes(self):
        path = self.root / CAPS_FILE
        write_caps(self.root)
        path.write_text(path.read_text().replace("PENDING_MOST", "PENDING_CAP"))
        for args in ([], ["--sizes"]):
            status, _, said = self.run_main(args)
            self.assertEqual(2, status, args)
            self.assertIn("has no PENDING_MOST", said)
        path.unlink()
        status, _, said = self.run_main([])
        self.assertEqual(2, status)
        self.assertIn("ContextSizeTest.java is not there", said)
        self.untouched()

    def test_the_caps_are_read_from_this_repository_s_context_size_test(self):
        root = pathlib.Path(__file__).resolve().parent.parent
        java = (root / CAPS_FILE).read_text()
        found = caps(root)
        self.assertEqual({"IDEAS_MOST", "PENDING_MOST", "ROOT_MOST", "HANDOFF_MOST"}, set(found))
        for name, value in found.items():
            self.assertIn(f"static final int {name} = {value:_};", java)

    def test_a_list_is_measured_as_context_size_test_cuts_it_in_utf_16_units(self):
        # ContextSizeTest.sectionIsTheTextUnderItsHeadingToTheNext's own example.
        text = "# P\n\n## Ideas for the owner\n- One.\n\n## Decisions pending (for the owner)\n- Two.\n"
        self.assertEqual(len("## Ideas for the owner\n- One.\n\n"), list_length(text, "## Ideas for the owner"))
        self.assertEqual(len("## Decisions pending (for the owner)\n- Two.\n"), list_length(text, "## Decisions pending (for the owner)"))
        self.assertIsNone(list_length(text, "## Phases"))
        self.assertEqual(4, java_length("a\U0001F680é"))

    # --near-cap, which tools/ship.sh shows a branch (n1203s-i-ship-pending-warn): a list the fold leaves within 1,000 characters of
    # its cap, or over it, is named in a line with the branch's own share and what clears it; with more room, nothing.
    def other_note(self):
        other = self.root / "docs" / "progress" / "b.md"
        other.write_text("## B: done\n- B.\n\n## Decisions pending (for the owner)\n- (n1203z-else) Another branch's default.\n")
        return len("- (n1203z-else) Another branch's default.\n")

    def test_near_cap_names_the_list_its_size_the_cap_this_branch_s_share_and_what_clears_it(self):
        self.pending += self.other_note()
        write_caps(self.root, pending=self.pending + 1000)
        status, out, _ = self.run_main(["--near-cap", "docs/progress/a.md"])
        self.assertEqual(1, status)
        mine = len("- (n1203z-open) A new default, its row still open.\n")
        self.assertEqual(f"warning: the fold of the 2 note(s) waiting would leave PROGRESS.md's \"Decisions pending (for the owner)\" at "
                         f"{self.pending} characters, 1000 under its cap of {self.pending + 1000} (PENDING_MOST), and this branch's "
                         f"notes add {mine} of them. Clear it: python3 tools/progress_fold.py --move-answered ANSWERS_DIR (the Running "
                         "page's answers, saved with export_answers), which moves the answered rows' bullets to docs/history/ (the "
                         "fold, --sizes and --near-cap take --answers ANSWERS_DIR for the bullets of the notes waiting), or move the bullets "
                         "older than three weeks with --archive-pending\n", out)
        self.untouched()

    def test_near_cap_says_nothing_with_more_than_a_thousand_characters_of_room(self):
        write_caps(self.root, pending=self.pending + 1001)
        status, out, said = self.run_main(["--near-cap", str(self.note)])
        self.assertEqual((0, "", ""), (status, out, said))

    def test_near_cap_says_over_and_counts_only_the_notes_named(self):
        self.pending += self.other_note()
        write_caps(self.root, pending=self.pending - 7)
        status, out, _ = self.run_main(["--near-cap"])
        self.assertEqual(1, status)
        self.assertIn(f"at {self.pending} characters, 7 over its cap of {self.pending - 7} (PENDING_MOST), and this branch's notes add 0 "
                      "of them", out)
        status, out, _ = self.run_main(["--near-cap", "docs/progress/a.md", "docs/progress/b.md", "docs/progress/gone.md"])
        added = self.pending - len("## Decisions pending (for the owner)\n- Old decision.\n\n")
        self.assertIn(f"and this branch's notes add {added} of them", out)

    def test_near_cap_warns_of_the_ideas_too_with_the_prune_to_run(self):
        write_caps(self.root, ideas=self.ideas + 10)
        status, out, _ = self.run_main(["--near-cap", "docs/progress/a.md"])
        self.assertEqual(1, status)
        self.assertEqual(1, out.count("warning:"), out)
        self.assertIn(f"\"Ideas for the owner\" at {self.ideas} characters, 10 under its cap of {self.ideas + 10} (IDEAS_MOST), and this "
                      f"branch's notes add {len('- A new idea.' + chr(10))} of them. Clear it: python3 tools/progress_fold.py --prune-ideas", out)

    def test_near_cap_that_can_t_count_says_so_in_a_line(self):
        status, out, _ = self.run_main(["--near-cap"])
        self.assertEqual(2, status)
        self.assertRegex(out, r"^warning: the lists' sizes after the fold can't be counted: .*ContextSizeTest\.java is not there.*\n$")



class Room(unittest.TestCase):
    """--room, the line tools/stretch-status.sh shows: the characters left under every cap ContextSizeTest checks, LOW under 3%
    of the cap left, OVER past it (n1203s-i-cap-headroom)."""

    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "docs" / "progress").mkdir(parents=True)
        (self.root / "docs" / "history").mkdir(parents=True)
        (self.root / "docs" / "history" / "running-decisions-answered.md").write_text(ARCHIVE)
        (self.root / "PROGRESS.md").write_text(PROGRESS)
        (self.root / "CLAUDE.md").write_text("# Rules\n")
        (self.root / "HANDOFF.md").write_text("h" * 100)
        self.note = self.root / "docs" / "progress" / "a.md"
        self.note.write_text("## A: done\n- A.\n\n## Ideas for the owner\n- A new idea.\n\n"
                             "## Decisions pending (for the owner)\n- (n1203z-open) A new default, its row still open.\n")
        self.ideas = len("## Ideas for the owner\nIntro.\n- Old idea.\n- A new idea.\n\n")
        self.pending = len("## Decisions pending (for the owner)\n- Old decision.\n- (n1203z-open) A new default, its row still open.\n\n")
        self.area("ship/motion", 100)
        self.area("link", 2000)

    def area(self, folder, size):
        path = self.root / "src" / "main" / "java" / "com" / "voidreclaimer" / folder / "CLAUDE.md"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text("a" * size)

    def run_main(self):
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            status = main(["--room"], self.root, today="2026-12-03")
        return status, out.getvalue(), err.getvalue()

    def untouched(self):
        self.assertTrue(self.note.exists())
        self.assertEqual(PROGRESS, (self.root / "PROGRESS.md").read_text())

    def test_one_line_names_each_part_s_room_the_tightest_area_and_the_lists_after_the_fold(self):
        write_caps(self.root)
        status, out, said = self.run_main()
        self.assertEqual(0, status, said)
        self.assertEqual(f"chars left: CLAUDE.md 26992, HANDOFF.md 7900, areas (link) 1000, ideas {140000 - self.ideas}, "
                         f"pending {45000 - self.pending}; the lists after folding 1 note(s)\n", out)
        self.untouched()

    def test_a_part_under_three_percent_of_its_cap_left_is_low_and_one_at_it_is_not(self):
        write_caps(self.root)
        self.area("link", 3000 - 90)
        status, out, _ = self.run_main()
        self.assertEqual(0, status)
        self.assertIn(", areas (link) 90, ", out)
        self.assertEqual(1, len(out.splitlines()), out)
        self.area("link", 3000 - 89)
        status, out, _ = self.run_main()
        self.assertEqual(0, status)
        self.assertIn(", areas (link) 89 LOW, ", out)
        self.assertRegex(out, r"\nLOW: under 3% of its cap left; OVER fails ContextSizeTest at a verify\. Make room .*--sizes\)\n$")

    def test_a_part_over_its_cap_says_by_how_much_and_exits_one(self):
        write_caps(self.root, pending=self.pending - 5)
        status, out, _ = self.run_main()
        self.assertEqual(1, status)
        self.assertIn(", pending 5 OVER; ", out)
        self.assertEqual(2, len(out.splitlines()), out)
        (self.root / "HANDOFF.md").write_text("h" * 8001)
        write_caps(self.root)
        status, out, _ = self.run_main()
        self.assertEqual(1, status)
        self.assertIn(", HANDOFF.md 1 OVER, ", out)
        self.untouched()

    def test_the_other_areas_low_or_over_are_counted_beside_the_tightest(self):
        write_caps(self.root)
        self.area("link", 3000 - 89)
        self.area("ship/motion", 3001)
        self.area("helper", 3000 - 90)
        status, out, _ = self.run_main()
        self.assertEqual(1, status)
        self.assertIn(", areas (ship/motion) 1 OVER, 1 more area LOW or OVER, ideas ", out)
        self.area("helper", 3000)
        _, out, _ = self.run_main()
        self.assertIn(", areas (ship/motion) 1 OVER, 2 more areas LOW or OVER, ideas ", out)

    def test_no_area_file_leaves_the_areas_out(self):
        write_caps(self.root)
        shutil.rmtree(self.root / "src" / "main")
        status, out, _ = self.run_main()
        self.assertEqual(0, status)
        self.assertIn("HANDOFF.md 7900, ideas ", out)

    def test_it_says_when_it_can_t_count(self):
        write_caps(self.root)
        path = self.root / CAPS_FILE
        path.write_text(path.read_text().replace("AREA_MOST", "AREA_CAP"))
        status, out, _ = self.run_main()
        self.assertEqual(2, status)
        self.assertIn("can't be counted: src/test/java/com/voidreclaimer/ContextSizeTest.java has no AREA_MOST", out)
        write_caps(self.root)
        self.note.write_text("No heading at all.\n")
        status, out, _ = self.run_main()
        self.assertEqual(2, status)
        self.assertIn("can't be counted: a.md: ", out)

    def test_this_repository_s_parts_are_all_counted(self):
        root = pathlib.Path(__file__).resolve().parent.parent
        self.assertIn("static final int AREA_MOST = %s;" % f"{constants(root)['AREA_MOST']:_}",
                      (root / CAPS_FILE).read_text())
        parts, _ = room(root)
        labels = [label for label, _, _, _ in parts]
        self.assertEqual(["CLAUDE.md", "HANDOFF.md"], labels[:2])
        self.assertRegex(labels[2], r"^areas \([a-z_/]+\)$")
        self.assertEqual(["ideas", "pending"], labels[3:])


ARCHIVE_IDEAS = """# Progress

## Ideas for the owner
The list's intro, which stays.
- **An old one (2026-11-07):** words.
  - its sub-line.
- **No day of its own:** goes with the one above.

From the reviewer:
- (n1112a-reviewed) **A reviewed one.** Words.
- n1125b-newer: a newer one, where the move stops.
- (n1110c-folded-late) **Older, but folded after the newer one:** stays.

## Decisions pending (for the owner)
- None.
"""


class ArchiveIdeas(unittest.TestCase):
    """--archive-ideas: the oldest ideas at the top of the list leave for docs/history/ word for word (n1210s-q-ideas-cap)."""

    def test_an_idea_s_day_is_its_row_id_s_else_the_earliest_written(self):
        self.assertEqual("2026-11-18", progress_fold.idea_date(["- (n1118g-ox-co2) **A thing.** On 2026-11-20."], "2026-12-10"))
        self.assertEqual("2026-11-23", progress_fold.idea_date(["- `t1123b-lost-shell`: words"], "2026-12-10"))
        # An id's month and day after today are last year's.
        self.assertEqual("2026-12-03", progress_fold.idea_date(["- n1203s-x: words"], "2027-01-05"))
        self.assertEqual("2026-11-07", progress_fold.idea_date(["- **Two days (2026-11-09):**", "  - and 2026-11-07."], "2026-12-10"))
        self.assertIsNone(progress_fold.idea_date(["- **No day at all.**"], "2026-12-10"))

    def test_the_top_run_before_the_day_leaves_with_the_lines_between(self):
        lines = ARCHIVE_IDEAS.splitlines()
        taken, count, first, last = progress_fold.archive_ideas(lines, "2026-11-20", "2026-12-10")
        self.assertEqual(3, count)
        self.assertEqual(("2026-11-07", "2026-11-12"), (first, last))
        self.assertEqual(["- **An old one (2026-11-07):** words.", "  - its sub-line.", "- **No day of its own:** goes with the one above.",
                          "", "From the reviewer:", "- (n1112a-reviewed) **A reviewed one.** Words."], taken)
        rest = "\n".join(lines)
        self.assertIn("## Ideas for the owner\nThe list's intro, which stays.\n- n1125b-newer", rest)
        self.assertIn("(n1110c-folded-late)", rest)

    def test_an_undated_idea_at_the_top_stops_the_move(self):
        lines = ARCHIVE_IDEAS.replace("- **An old one (2026-11-07):** words.", "- **An old one:** words.").splitlines()
        self.assertEqual(([], 0, None, None), progress_fold.archive_ideas(lines, "2026-11-20", "2026-12-10"))
        self.assertEqual(ARCHIVE_IDEAS.replace("- **An old one (2026-11-07):** words.", "- **An old one:** words."), "\n".join(lines) + "\n")


class ArchiveIdeasMain(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "PROGRESS.md").write_text(ARCHIVE_IDEAS)

    def run_main(self, args, today="2026-12-10"):
        said, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(err):
            status = main(args, self.root, today=today)
        return status, said.getvalue() + err.getvalue()

    def test_three_weeks_ago_by_default_word_for_word_with_a_line_naming_the_file(self):
        # Three weeks before 2026-12-10 is 2026-11-19.
        status, said = self.run_main(["--archive-ideas"])
        self.assertEqual(0, status)
        self.assertIn("moved 3 idea(s) dated 2026-11-07 to 2026-11-12", said)
        moved = (self.root / "docs" / "history" / "ideas-2026-11-07-to-12.md").read_text()
        self.assertTrue(moved.startswith("# Ideas for the owner: 2026-11-07 to 2026-11-12\n\nMoved out of"))
        self.assertTrue(moved.endswith("\n\n- **An old one (2026-11-07):** words.\n  - its sub-line.\n- **No day of its own:** goes with the "
                                       "one above.\n\nFrom the reviewer:\n- (n1112a-reviewed) **A reviewed one.** Words.\n"))
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertIn("The list's intro, which stays.\nIdeas dated 2026-11-07 to 2026-11-12 (3) moved word for word to "
                      "`docs/history/ideas-2026-11-07-to-12.md` on 2026-12-10.\n- n1125b-newer", progress)
        self.assertEqual(sorted(ARCHIVE_IDEAS.splitlines()),
                         sorted([line for line in progress.splitlines() if not line.startswith("Ideas dated ")]
                                + moved.split("\n\n", 2)[2].splitlines()))

    def test_a_day_given_moves_up_to_it_and_nothing_is_said_once_moved(self):
        self.assertEqual(0, self.run_main(["--archive-ideas", "2026-11-08"])[0])
        self.assertTrue((self.root / "docs" / "history" / "ideas-2026-11-07.md").is_file())
        self.assertIn("(n1112a-reviewed)", (self.root / "PROGRESS.md").read_text())
        status, said = self.run_main(["--archive-ideas", "2026-11-08"])
        self.assertEqual(0, status)
        self.assertIn("nothing to move", said)

    def test_a_bad_day_is_refused_before_anything_is_written(self):
        self.assertEqual(2, self.run_main(["--archive-ideas", "soon"])[0])
        self.assertEqual(2, self.run_main(["--archive-ideas", "2026-11-08", "more"])[0])
        self.assertEqual(ARCHIVE_IDEAS, (self.root / "PROGRESS.md").read_text())
        self.assertFalse((self.root / "docs").exists())


ARCHIVE_PENDING = """# Progress

## Ideas for the owner
- (n1101a-idea) **An old idea (2026-11-01):** stays, as only the pending list moves.

## Decisions pending (for the owner)
Choices taken alone, the list's intro, which stays.
Older ones are in `docs/history/`: its second line, which stays too.
- **An old default (2026-11-07):** words.
  - its sub-line.
- **No day of its own:** goes with the one above.

Mods row: n1109a-da-mods
- Decided alone, yours to undo: n1112a-da-named-late, its row named after the words. On 2026-12-01.
- (n1125b-da-newer) A newer one, where the move stops.
- (n1110c-da-folded-late) Older, but folded after the newer one: stays.

## Archived entries
"""


class ArchivePending(unittest.TestCase):
    """--archive-pending: the oldest "Decisions pending" bullets leave for docs/history/ word for word (n1218h-q-pending-archive)."""

    def test_a_bullet_s_day_is_its_first_dated_row_id_s_anywhere_else_the_earliest_written(self):
        self.assertEqual("2026-11-18", progress_fold.pending_date(["- (n1118g-da-x) Words. On 2026-11-20."], "2026-12-10"))
        self.assertEqual("2026-12-04", progress_fold.pending_date(["- Decided alone, yours to undo: n1204j-da-x: words"], "2026-12-10"))
        # A row id with no day (p1116-x) is passed over for the next one that has one.
        self.assertEqual("2026-11-23", progress_fold.pending_date(["- p1116-fold-x, then", "  t1123b-y and n1201a-z."], "2026-12-10"))
        self.assertEqual("2026-12-03", progress_fold.pending_date(["- (n1203s-da-x) words"], "2027-01-05"))
        self.assertEqual("2026-11-07", progress_fold.pending_date(["- **Two days (2026-11-09):**", "  - and 2026-11-07."], "2026-12-10"))
        self.assertIsNone(progress_fold.pending_date(["- **No day at all.**"], "2026-12-10"))

    def test_the_top_run_before_the_day_leaves_with_the_lines_between(self):
        lines = ARCHIVE_PENDING.splitlines()
        taken, count, first, last = progress_fold.archive_pending(lines, "2026-11-20", "2026-12-10")
        self.assertEqual(3, count)
        self.assertEqual(("2026-11-07", "2026-11-12"), (first, last))
        self.assertEqual(["- **An old default (2026-11-07):** words.", "  - its sub-line.", "- **No day of its own:** goes with the one "
                          "above.", "", "Mods row: n1109a-da-mods", "- Decided alone, yours to undo: n1112a-da-named-late, its row "
                          "named after the words. On 2026-12-01."], taken)
        rest = "\n".join(lines)
        self.assertIn("Older ones are in `docs/history/`: its second line, which stays too.\n- (n1125b-da-newer)", rest)
        self.assertIn("(n1110c-da-folded-late)", rest)
        self.assertIn("(n1101a-idea) **An old idea (2026-11-01):** stays", rest)

    def test_undated_bullets_at_the_top_take_the_day_of_the_first_dated_one_below(self):
        undated = ARCHIVE_PENDING.replace("- **An old default (2026-11-07):** words.", "- **An old default:** words.")
        lines = undated.splitlines()
        taken, count, first, last = progress_fold.archive_pending(lines, "2026-11-20", "2026-12-10")
        self.assertEqual((3, "2026-11-12", "2026-11-12"), (count, first, last))
        self.assertEqual("- **An old default:** words.", taken[0])
        # The first dated one below is on or after the day: nothing moves.
        lines = undated.splitlines()
        self.assertEqual(([], 0, None, None), progress_fold.archive_pending(lines, "2026-11-10", "2026-12-10"))
        self.assertEqual(undated, "\n".join(lines) + "\n")

    def test_with_no_dated_bullet_at_all_nothing_moves(self):
        text = "## Decisions pending (for the owner)\nThe intro.\n- **No day.**\n- **Nor here.**\n"
        lines = text.splitlines()
        self.assertEqual(([], 0, None, None), progress_fold.archive_pending(lines, "2026-11-20", "2026-12-10"))
        self.assertEqual(text, "\n".join(lines) + "\n")


class ArchivePendingMain(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = pathlib.Path(tmp.name)
        (self.root / "PROGRESS.md").write_text(ARCHIVE_PENDING)

    def run_main(self, args, today="2026-12-10"):
        said, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(err):
            status = main(args, self.root, today=today)
        return status, said.getvalue() + err.getvalue()

    def test_three_weeks_ago_by_default_word_for_word_with_a_line_naming_the_file(self):
        status, said = self.run_main(["--archive-pending"])
        self.assertEqual(0, status)
        self.assertIn("moved 3 bullet(s) dated 2026-11-07 to 2026-11-12 from \"Decisions pending (for the owner)\" to "
                      "docs/history/decisions-pending-2026-11-07-to-12.md", said)
        moved = (self.root / "docs" / "history" / "decisions-pending-2026-11-07-to-12.md").read_text()
        self.assertTrue(moved.startswith("# Decisions pending (for the owner): 2026-11-07 to 2026-11-12\n\nMoved out of \"Decisions "
                                         "pending (for the owner)\" in `PROGRESS.md` word for word on 2026-12-10 by `python3 "
                                         "tools/progress_fold.py --archive-pending`"))
        self.assertTrue(moved.endswith("\n\n- **An old default (2026-11-07):** words.\n  - its sub-line.\n- **No day of its own:** goes "
                                       "with the one above.\n\nMods row: n1109a-da-mods\n- Decided alone, yours to undo: "
                                       "n1112a-da-named-late, its row named after the words. On 2026-12-01.\n"))
        progress = (self.root / "PROGRESS.md").read_text()
        self.assertIn("its second line, which stays too.\nDecisions dated 2026-11-07 to 2026-11-12 (3) moved word for word to "
                      "`docs/history/decisions-pending-2026-11-07-to-12.md` on 2026-12-10.\n- (n1125b-da-newer)", progress)
        self.assertEqual(sorted(ARCHIVE_PENDING.splitlines()),
                         sorted([line for line in progress.splitlines() if not line.startswith("Decisions dated ")]
                                + moved.split("\n\n", 2)[2].splitlines()))
        self.assertFalse((self.root / "docs" / "history" / "ideas-2026-11-01.md").exists())

    def test_a_day_given_moves_up_to_it_a_second_run_adds_to_the_same_file_and_nothing_is_said_once_moved(self):
        self.assertEqual(0, self.run_main(["--archive-pending", "2026-11-08"])[0])
        path = self.root / "docs" / "history" / "decisions-pending-2026-11-07.md"
        self.assertTrue(path.is_file())
        self.assertIn("n1112a-da-named-late", (self.root / "PROGRESS.md").read_text())
        status, said = self.run_main(["--archive-pending", "2026-11-08"])
        self.assertEqual(0, status)
        self.assertIn("nothing to move: no bullet at the top of \"Decisions pending (for the owner)\" is dated before 2026-11-08", said)
        # The same span again (the list put back by hand): added at the file's end, under the one head.
        (self.root / "PROGRESS.md").write_text(ARCHIVE_PENDING)
        self.assertEqual(0, self.run_main(["--archive-pending", "2026-11-08"])[0])
        moved = path.read_text()
        self.assertEqual(1, moved.count("# Decisions pending (for the owner): "))
        self.assertEqual(2, moved.count("- **No day of its own:** goes with the one above."))

    def test_a_bad_day_is_refused_before_anything_is_written(self):
        self.assertEqual(2, self.run_main(["--archive-pending", "soon"])[0])
        self.assertEqual(2, self.run_main(["--archive-pending", "2026-11-08", "more"])[0])
        self.assertEqual(ARCHIVE_PENDING, (self.root / "PROGRESS.md").read_text())
        self.assertFalse((self.root / "docs").exists())


if __name__ == "__main__":
    unittest.main()
