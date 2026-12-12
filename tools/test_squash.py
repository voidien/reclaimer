#!/usr/bin/env python3
"""Tests of tools/squash.sh in a throwaway git repository: it squashes onto the merge base, never stages main's later work, and
refuses with nothing changed when the diff brings in a file the branch's own commits never touched."""
import os
import subprocess
import sys
import tempfile
import unittest

SQUASH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "squash.sh")


def git(repo, *args):
    return subprocess.run(["git", *args], cwd=repo, check=True, capture_output=True, text=True).stdout.strip()


def write(repo, name, text):
    with open(os.path.join(repo, name), "w") as f:
        f.write(text)


def commit(repo, name, text, msg):
    write(repo, name, text)
    git(repo, "add", name)
    git(repo, "commit", "-q", "-m", msg)


def squash(repo, msg="one change"):
    env = dict(os.environ, SQUASH_ONTO="main")
    return subprocess.run([SQUASH, msg], cwd=repo, capture_output=True, text=True, env=env)


class SquashTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.repo = self.tmp.name
        git(self.repo, "init", "-q", "-b", "main")
        git(self.repo, "config", "user.email", "t@example.invalid")
        git(self.repo, "config", "user.name", "t")
        commit(self.repo, "a.txt", "a\n", "start")
        git(self.repo, "checkout", "-q", "-b", "work")
        commit(self.repo, "mine.txt", "1\n", "first")
        commit(self.repo, "mine.txt", "2\n", "second")
        git(self.repo, "checkout", "-q", "main")
        commit(self.repo, "theirs.txt", "main moved\n", "main's later work")
        git(self.repo, "checkout", "-q", "work")

    def tearDown(self):
        self.tmp.cleanup()

    def testSquashesOntoTheMergeBaseAndLeavesMainsLaterWorkOut(self):
        base = git(self.repo, "merge-base", "HEAD", "main")
        run = squash(self.repo)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(base, git(self.repo, "rev-parse", "HEAD~1"))
        self.assertEqual("mine.txt", git(self.repo, "diff", "--name-only", "HEAD~1", "HEAD"))
        self.assertEqual("one change", git(self.repo, "log", "-1", "--format=%s"))

    def testAMergeOfMainMovesTheBaseUp(self):
        git(self.repo, "merge", "-q", "--no-edit", "main")
        run = squash(self.repo)
        self.assertEqual(0, run.returncode, run.stderr)
        self.assertEqual(git(self.repo, "rev-parse", "main"), git(self.repo, "rev-parse", "HEAD~1"))
        self.assertEqual("mine.txt", git(self.repo, "diff", "--name-only", "HEAD~1", "HEAD"))

    def testRefusesAFileNoOwnCommitChanged(self):
        git(self.repo, "merge", "-q", "--no-commit", "main")
        write(self.repo, "a.txt", "changed in the merge\n")
        git(self.repo, "add", "a.txt")
        git(self.repo, "commit", "-q", "-m", "merge main")
        head = git(self.repo, "rev-parse", "HEAD")
        run = squash(self.repo)
        self.assertEqual(1, run.returncode)
        self.assertIn("a.txt", run.stderr)
        self.assertEqual(head, git(self.repo, "rev-parse", "HEAD"))
        self.assertEqual("", git(self.repo, "diff", "--cached", "--name-only"))

    def testRefusesADirtyWorkTree(self):
        write(self.repo, "mine.txt", "uncommitted\n")
        run = squash(self.repo)
        self.assertEqual(1, run.returncode)
        self.assertIn("work tree", run.stderr)


if __name__ == "__main__":
    sys.exit(0 if unittest.main(exit=False).result.wasSuccessful() else 1)
