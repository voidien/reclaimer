#!/usr/bin/env python3
"""Tests for ci_reset.py on a throwaway repository: python3 tools/test_ci_reset.py"""
import datetime
import os
import pathlib
import subprocess
import sys
import tempfile
import unittest

TOOL = pathlib.Path(__file__).resolve().parent / "ci_reset.py"
JAVA = "src/main/java/com/voidreclaimer/"
HANDOFF = ("# Handoff\n\n**Full CI** last ran green on 0657ff322 (2026-11-19, on the ThinkPad T14, 3047 s: the final run). "
           "When it runs, who runs it, how the count moves and the record of runs: `docs/testing.md`, \"CI\". The count is read from git.\n")
TESTING = ("# Testing\n- **The full CI's record (moved, `HANDOFF.md` keeps the last run and the count):** **Full CI** last ran on "
           "0657ff322, green in 3047 s (2026-11-19, on the ThinkPad T14); the run before, on 10b92163c, green in 2992 s. "
           "The older runs, newest first: `docs/history/full-ci-record.md`.\n- **Setting the count back:** the next bullet.\n")
HISTORY = "# The full CI's record: the older runs\n\nMoved word for word.\n\n- 5e5e5e5e5, green in 900 s (the oldest; a run)\n"


class Reset(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.cwd = os.getcwd()
        os.chdir(self.dir.name)
        self.git("init", "-q", "-b", "main")
        self.write("HANDOFF.md", HANDOFF)
        self.write("docs/testing.md", TESTING)
        self.write("docs/history/full-ci-record.md", HISTORY)
        self.write(JAVA + "body/Body.java", "class Body {}\n")
        self.commit("root")
        self.run_on = self.out("rev-parse", "HEAD")

    def tearDown(self):
        os.chdir(self.cwd)
        self.dir.cleanup()

    def git(self, *args):
        subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *args], check=True, capture_output=True)

    def out(self, *args):
        return subprocess.run(["git", *args], check=True, capture_output=True, text=True).stdout.strip()

    def write(self, path, text):
        pathlib.Path(path).parent.mkdir(parents=True, exist_ok=True)
        pathlib.Path(path).write_text(text)

    def commit(self, message):
        self.git("add", "-A")
        self.git("commit", "-q", "-m", message)

    def merge(self, name, path, text):
        """A branch with one change, merged into main with a merge commit, as tools/land.sh does."""
        self.git("checkout", "-q", "-b", name)
        self.write(path, text)
        self.commit(name)
        self.git("checkout", "-q", "main")
        self.git("merge", "-q", "--no-ff", "-m", f"Merge {name}", name)

    def publish(self):
        self.git("update-ref", "refs/remotes/origin/main", "main")

    def reset(self, *args):
        return subprocess.run([sys.executable, str(TOOL), *args], capture_output=True, text=True)

    def test_it_writes_the_run_and_counts_only_the_game_code_merges_since(self):
        self.merge("game-one", JAVA + "body/Body.java", "class Body { int a; }\n")
        self.merge("docs-only", "docs/notes.md", "notes\n")
        self.merge("test-only", JAVA + "gametest/BodyGameTests.java", "class BodyGameTests {}\n")
        self.merge("game-two", "src/generated/resources/data/x.json", "{}\n")
        self.publish()
        done = self.reset(self.run_on, "2990", "the Omen", "the run owed after greenhouse")
        self.assertEqual(0, done.returncode, done.stderr)
        short = self.run_on[:9]
        day = datetime.date.today().isoformat()
        handoff = pathlib.Path("HANDOFF.md").read_text()
        self.assertIn(f"**Full CI** last ran green on {short} ({day}, on the Omen, 2990 s: the run owed after greenhouse). When it runs", handoff)
        self.assertIn("code merges since: 2.", done.stdout, "two merges changed game code; docs and GameTests alone don't count")
        self.assertIn("The count is read from git.", handoff, "the rest of the paragraph stays")
        self.assertNotRegex(handoff, r"Code merges since: \d", "no number is written into HANDOFF.md")
        self.assertNotIn("0657ff322", handoff, "the old run left HANDOFF.md")
        testing = pathlib.Path("docs/testing.md").read_text()
        self.assertIn(f"count):** **Full CI** last ran on {short}, green in 2990 s ({day}, on the Omen, the run owed after greenhouse); "
                      "the run before, on 0657ff322, green in 3047 s (2026-11-19, on the ThinkPad T14); the run before, on 10b92163c", testing)

    def test_the_seed_of_the_batch_order_goes_into_both_records(self):
        self.merge("game-one", JAVA + "body/Body.java", "class Body { int a; }\n")
        self.publish()
        done = self.reset("--seed", "481516", self.run_on, "1190", "the Omen", "the run owed after greenhouse")
        self.assertEqual(0, done.returncode, done.stderr)
        self.assertIn("on the Omen, 1190 s: batch order seed 481516; the run owed after greenhouse). When it runs", pathlib.Path("HANDOFF.md").read_text())
        self.assertIn("green in 1190 s (" + datetime.date.today().isoformat() + ", on the Omen, batch order seed 481516; the run owed after greenhouse); the run before",
                      pathlib.Path("docs/testing.md").read_text())
        self.assertEqual(2, self.reset("--seed", "new", self.run_on, "1190", "the Omen").returncode, "a seed that is no number is refused")

    def test_a_run_on_main_now_sets_the_count_to_nothing(self):
        self.merge("game-one", JAVA + "body/Body.java", "class Body { int a; }\n")
        self.publish()
        done = self.reset("main", "3000", "the ThinkPad T14")
        self.assertEqual(0, done.returncode, done.stderr)
        self.assertIn("code merges since: 0.", done.stdout)
        self.assertIn("3000 s (" + datetime.date.today().isoformat() + ", on the ThinkPad T14); the run before, on 0657ff322",
                      pathlib.Path("docs/testing.md").read_text(), "no what, no comma")

    def test_it_refuses_a_hash_off_main_and_a_run_twice(self):
        self.git("checkout", "-q", "-b", "side")
        self.write("docs/side.md", "side\n")
        self.commit("side")
        side = self.out("rev-parse", "HEAD")
        self.git("checkout", "-q", "main")
        self.publish()
        refused = self.reset(side, "3000", "the Omen")
        self.assertEqual(2, refused.returncode)
        self.assertIn("not a commit on origin/main", refused.stderr)
        self.assertEqual(HANDOFF, pathlib.Path("HANDOFF.md").read_text(), "a refused run writes nothing")
        self.assertEqual(0, self.reset(self.run_on, "3000", "the Omen").returncode)
        twice = self.reset(self.run_on, "3000", "the Omen")
        self.assertNotEqual(0, twice.returncode)
        self.assertIn("already starts its record", twice.stderr)

    def test_it_refuses_a_run_older_than_the_last_green_one(self):
        # n1128o-ci-reset-older: recording the older run would move the count's start back before the newer green one.
        older = self.run_on
        self.merge("feature", JAVA + "body/Body.java", "class Body { int x; }\n")
        self.publish()
        newer = self.out("rev-parse", "HEAD")
        self.assertEqual(0, self.reset(newer, "3000", "the Omen").returncode)
        handoff = pathlib.Path("HANDOFF.md").read_text()
        refused = self.reset(older, "3000", "the T14")
        self.assertEqual(2, refused.returncode)
        self.assertIn("is older than " + newer[:9], refused.stderr)
        self.assertEqual(handoff, pathlib.Path("HANDOFF.md").read_text(), "a refused run writes nothing")

    def full_record(self):
        """A record already holding five runs, the last one with a semicolon of its own inside its brackets."""
        runs = ["0657ff322, green in 3047 s (2026-11-19, on the ThinkPad T14)", "11111111a, green in 1100 s (2026-11-18)",
                "22222222b, was green in 1200 s (2026-11-17)", "33333333c, green in 1300 s (2026-11-16, on the Omen)",
                "44444444d, green in 1400 s (2026-11-15, seed 7; the run before it, on 99999999f, was red)"]
        self.write("docs/testing.md", TESTING.replace(
            "0657ff322, green in 3047 s (2026-11-19, on the ThinkPad T14); the run before, on 10b92163c, green in 2992 s",
            "; the run before, on ".join(runs)))
        self.commit("five runs")
        self.publish()
        return runs

    def test_the_record_keeps_five_runs_and_the_sixth_moves_to_the_history_file(self):
        # n1201a-t-tool-gaps: the record had grown to one line of 16,000 characters; the older runs go to docs/history.
        runs = self.full_record()
        done = self.reset(self.run_on, "1000", "the Omen", "the next run")
        self.assertEqual(0, done.returncode, done.stderr)
        self.assertIn("docs/history/full-ci-record.md", done.stdout, "the ship takes the history file too")
        said = f"{self.run_on[:9]}, green in 1000 s ({datetime.date.today().isoformat()}, on the Omen, the next run)"
        record = "**Full CI** last ran on " + "; the run before, on ".join([said] + runs[:4]) + ". The older runs, newest first"
        testing = pathlib.Path("docs/testing.md").read_text()
        self.assertIn("count):** " + record, testing, "the new run in front, then the four newest of the old five")
        self.assertNotIn("44444444d", testing, "the fifth old run left the record")
        self.assertIn("`docs/history/full-ci-record.md`.\n- **Setting the count back:** the next bullet.\n", testing, "the rest stays")
        self.assertEqual(HISTORY.replace("\n- 5e5e", "\n- " + runs[4] + "\n- 5e5e"), pathlib.Path("docs/history/full-ci-record.md").read_text(),
                         "the fifth old run goes word for word to the front of the history file's list, above the older ones")
        later = self.reset("main", "1001", "the Omen")
        self.assertEqual(0, later.returncode, later.stderr)
        history = pathlib.Path("docs/history/full-ci-record.md").read_text()
        self.assertIn("\n- " + runs[3] + "\n- " + runs[4] + "\n- 5e5e", history, "the next run pushes the next one down, newest first")
        self.assertEqual(5, pathlib.Path("docs/testing.md").read_text().count("green in"), "still five runs in the record")

    def test_a_short_record_moves_nothing(self):
        self.publish()
        self.assertEqual(0, self.reset(self.run_on, "1000", "the Omen").returncode)
        self.assertEqual(HISTORY, pathlib.Path("docs/history/full-ci-record.md").read_text(), "three runs fit the record")

    def test_it_refuses_a_record_with_no_end_or_no_history_file(self):
        self.publish()
        pathlib.Path("docs/history/full-ci-record.md").unlink()
        gone = self.reset(self.run_on, "1000", "the Omen")
        self.assertEqual(2, gone.returncode)
        self.assertIn("full-ci-record.md is missing", gone.stderr)
        self.assertEqual(HANDOFF, pathlib.Path("HANDOFF.md").read_text(), "a refused run writes nothing")
        self.write("docs/history/full-ci-record.md", HISTORY)
        self.write("docs/testing.md", TESTING.replace(" The older runs, newest first: `docs/history/full-ci-record.md`.", ""))
        endless = self.reset(self.run_on, "1000", "the Omen")
        self.assertNotEqual(0, endless.returncode)
        self.assertIn("does not end with", endless.stderr)
        self.assertEqual(HANDOFF, pathlib.Path("HANDOFF.md").read_text(), "a refused run writes nothing")

    def test_it_says_how_to_use_it(self):
        self.publish()
        for args in ([], [self.run_on, "fast", "the Omen"], [self.run_on]):
            done = self.reset(*args)
            self.assertEqual(2, done.returncode, args)
            self.assertIn("usage:", done.stderr)


if __name__ == "__main__":
    unittest.main()
