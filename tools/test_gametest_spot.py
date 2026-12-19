"""Tests of tools/gametest_spot.py: python3 -m unittest tools.test_gametest_spot"""
import contextlib
import io
import os
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gametest_spot  # noqa: E402

SOURCE = "src/main/java/com/voidreclaimer/gametest/FooGameTests.java"


def run(*args, cwd):
    subprocess.run(args, cwd=cwd, check=True, capture_output=True)


def write(root, rel, text):
    path = os.path.join(root, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as out:
        out.write(text)


class GametestSpotTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.top = os.path.join(self.tmp.name, "repo")
        os.makedirs(self.top)
        run("git", "init", "-q", "-b", "main", cwd=self.top)
        run("git", "config", "user.email", "t@example.invalid", cwd=self.top)
        run("git", "config", "user.name", "t", cwd=self.top)
        write(self.top, SOURCE, "BlockPos a = new BlockPos(1_524_000, 120, 8);\nint ticks = 12345;\n")
        run("git", "add", "-A", cwd=self.top)
        run("git", "commit", "-q", "-m", "base", cwd=self.top)
        run("git", "update-ref", "refs/remotes/origin/main", "HEAD", cwd=self.top)
        self.old = os.getcwd()
        os.chdir(self.top)

    def tearDown(self):
        os.chdir(self.old)
        self.tmp.cleanup()

    def spots(self, *args):
        out = io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(io.StringIO()):
            self.assertEqual(0, gametest_spot.main(list(args)))
        return out.getvalue().split()

    def test_reads_java_numbers_with_underscores_and_skips_small_ones(self):
        self.assertEqual({1_524_000, -722_008, 12345}, gametest_spot.numbers("1_524_000 -722008 12345 9999 3.5 x10000"))

    def test_a_spot_in_main_is_not_handed_out(self):
        self.assertEqual(["1_525_000"], self.spots("--dry-run"))

    def test_a_spot_in_a_worktree_s_unsaved_edit_or_new_file_is_not_handed_out(self):
        tree = os.path.join(self.tmp.name, "w2")
        run("git", "worktree", "add", "-q", "--detach", tree, "origin/main", cwd=self.top)
        write(tree, SOURCE, "BlockPos a = new BlockPos(1_525_000, 120, 8);\n")
        write(tree, SOURCE.replace("Foo", "Bar"), "BlockPos b = new BlockPos(1_526_200, 120, 8);\n")
        self.assertEqual(["1_527_000"], self.spots("--dry-run"))

    def test_a_spot_an_unmerged_branch_adds_is_not_handed_out(self):
        run("git", "switch", "-q", "-c", "side", cwd=self.top)
        write(self.top, SOURCE, "BlockPos a = new BlockPos(1_525_000, 120, 8);\n")
        run("git", "commit", "-qam", "side", cwd=self.top)
        run("git", "switch", "-q", "--detach", "origin/main", cwd=self.top)
        self.assertEqual(["1_526_000"], self.spots("--dry-run"))

    def test_a_held_spot_is_not_handed_out_again_until_released(self):
        self.assertEqual(["1_525_000", "1_526_000"], self.spots("2", "--for", "bay test"))
        self.assertEqual(["1_527_000"], self.spots())
        listed = self.spots("--list")
        self.assertIn("1_525_000", listed)
        self.assertIn("bay", listed)
        self.spots("--release", "1525000")
        self.assertEqual(["1_525_000"], self.spots("--dry-run"))

    def test_a_dry_run_holds_nothing(self):
        self.spots("--dry-run")
        self.assertEqual(["1_525_000"], self.spots("--dry-run"))

    def test_a_hold_ends_after_its_days_or_once_main_uses_the_spot(self):
        self.assertEqual(["1_525_000"], self.spots())
        path = gametest_spot.held_path(self.top)
        old = [(x, when - 4 * 86400, folder, what) for x, when, folder, what in gametest_spot.read_held(path)]
        gametest_spot.write_held(path, old)
        self.assertEqual(["1_525_000"], self.spots("--dry-run"))
        self.assertEqual(["1_525_000"], self.spots())
        write(self.top, SOURCE, "BlockPos a = new BlockPos(1_525_000, 120, 8);\n")
        run("git", "commit", "-qam", "use it", cwd=self.top)
        run("git", "update-ref", "refs/remotes/origin/main", "HEAD", cwd=self.top)
        self.assertEqual(["No", "spots", "held."], self.spots("--list"))

    def test_the_margin_keeps_a_spot_off_a_nearby_number(self):
        write(self.top, SOURCE.replace("Foo", "Near"), "int x = 1_525_400;\n")
        self.assertEqual(["1_526_000"], self.spots("--dry-run"))
        self.assertEqual(["1_525_000"], self.spots("--dry-run", "--margin", "300"))

    def test_the_hold_file_lives_in_the_shared_git_folder(self):
        tree = os.path.join(self.tmp.name, "w3")
        run("git", "worktree", "add", "-q", "--detach", tree, "origin/main", cwd=self.top)
        self.assertEqual(gametest_spot.held_path(self.top), gametest_spot.held_path(tree))
        self.assertTrue(gametest_spot.held_path(self.top).startswith(os.path.join(self.top, ".git")))


if __name__ == "__main__":
    unittest.main()
