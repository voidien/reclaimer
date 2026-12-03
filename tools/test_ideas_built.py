#!/usr/bin/env python3
"""tools/ideas_built.py (p1116-ideas-built-tool) on a scratch git repository: an idea counts by a command's literal added after
its date, or a name a later commit message names; a name built before the idea, on its own day, or an idea with no date, does not.

    python3 tools/test_ideas_built.py
"""
import contextlib
import io
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import ideas_built  # noqa: E402

IDEAS = """# Progress
## Ideas for the owner
- **Count issued parts (2026-11-07):** a `debug issued <player>` command.
- **Old context (2026-11-07):** `debug held` could say more.
- **A spin event (2026-11-08):** a `BodySpinEvent` for addons.
- **Same day (2026-11-09):** a `SameDayThing` helper and a `debug sameday` command.
- **No date:** a `debug undated` command and `UndatedThing`.
## Decisions pending (for the owner)
- **Not an idea (2026-11-07):** `debug decided`.
"""


def commit(repo, date, message, path=None, text=None):
    if path:
        file = pathlib.Path(repo, path)
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text or "")
        subprocess.run(["git", "add", path], cwd=repo, check=True)
    env = dict(os.environ, GIT_AUTHOR_DATE=date + "T12:00:00", GIT_COMMITTER_DATE=date + "T12:00:00")
    subprocess.run(["git", "commit", "-q", "--allow-empty", "-m", message], cwd=repo, env=env, check=True)


class IdeasBuilt(unittest.TestCase):
    def setUp(self):
        self.repo = tempfile.mkdtemp()
        subprocess.run(["git", "init", "-q"], cwd=self.repo, check=True)
        subprocess.run(["git", "config", "user.email", "t@t"], cwd=self.repo, check=True)
        subprocess.run(["git", "config", "user.name", "t"], cwd=self.repo, check=True)
        java = "src/main/java/Cmd.java"
        commit(self.repo, "2026-11-01", "start", java, 'literal("held")\n')
        commit(self.repo, "2026-11-09", "SameDayThing written down", java, 'literal("held")\nliteral("decided")\nliteral("sameday")\n')
        commit(self.repo, "2026-11-12", "debug-issued: counts parts", java,
               'literal("held")\nliteral("decided")\nliteral("sameday")\nliteral("issued")\nliteral("undated")\n')
        commit(self.repo, "2026-11-13", "spin: fires BodySpinEvent; UndatedThing too")
        pathlib.Path(self.repo, "PROGRESS.md").write_text(IDEAS)

    def run_tool(self):
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            ideas_built.main([], cwd=self.repo)
        return out.getvalue()

    def test_a_command_added_after_the_idea_counts(self):
        out = self.run_tool()
        self.assertIn("Count issued parts", out)
        self.assertRegex(out, r'debug issued: literal\("issued"\) added in [0-9a-f]+ \(2026-11-12\)')

    def test_a_name_in_a_later_commit_message_counts(self):
        self.assertRegex(self.run_tool(), r"BodySpinEvent: named in [0-9a-f]+ \(2026-11-13\)")

    def test_context_built_before_the_same_day_and_no_date_do_not(self):
        out = self.run_tool()
        self.assertNotIn("Old context", out)
        self.assertNotIn("SameDayThing", out)
        self.assertNotIn("debug sameday", out)
        self.assertNotIn("UndatedThing", out)
        self.assertNotIn("debug undated", out)
        self.assertNotIn("Not an idea", out)
        self.assertIn("2 of 5 ideas look built; 0 carry an answered row id (none); 1 have no date and no answered id and were left out.",
                      out)

    def test_a_short_id_dates_an_undated_idea(self):
        pathlib.Path(self.repo, "PROGRESS.md").write_text(
            "# Progress\n## Ideas for the owner\n"
            "- (n1110a-short-day) **Dated by its id:** a `debug undated` command.\n"
            "- (n1113a-same-day) **Its id's own day:** an `UndatedThing`.\n"
            "- **No date, no id:** `BodySpinEvent`.\n"
            "## Decisions pending (for the owner)\n")
        out = self.run_tool()
        self.assertRegex(out, r'debug undated: literal\("undated"\) added in [0-9a-f]+ \(2026-11-12\)')
        self.assertNotIn("UndatedThing", out)
        self.assertNotIn("BodySpinEvent", out)
        self.assertIn("1 of 3 ideas look built; 0 carry an answered row id (none); 1 have no date and no answered id and were left out.", out)

    def test_a_short_ids_day_is_this_year_or_the_last(self):
        today = ideas_built.datetime.date(2027, 1, 5)
        self.assertEqual("2027-01-02", ideas_built.day("- (n0102a-x) **New year.**", today))
        self.assertEqual("2026-12-03", ideas_built.day("- `n1203e-y`: late last year.", today))
        self.assertEqual("2026-11-07", ideas_built.day("- (n1203e-y) **Dated (2026-11-07):** its date wins.", today))
        self.assertIsNone(ideas_built.day("- (i113) **An old number:** no day.", today))
        self.assertIsNone(ideas_built.day("- (n1340a-z) **No such day.**", today))

    def test_an_answered_row_id_counts_dated_or_not(self):
        pathlib.Path(self.repo, "PROGRESS.md").write_text(IDEAS.replace("- **No date:**", "- (n1124z-undated) **No date:**"))
        history = pathlib.Path(self.repo, "docs", "history")
        history.mkdir(parents=True)
        (history / "running-decisions-answered.md").write_text("- `n1124z-undated` Q?: **No** Not built.\n")
        dump = pathlib.Path(self.repo, "dump")
        dump.mkdir()
        out = io.StringIO()
        with contextlib.redirect_stdout(out):
            ideas_built.main(["--answers", str(dump)], cwd=self.repo)
        self.assertIn("(n1124z-undated) answered no: Q?: **No** Not built.", out.getvalue())
        self.assertIn("1 carry an answered row id (1 no); 0 have no date and no answered id", out.getvalue())


if __name__ == "__main__":
    unittest.main()
