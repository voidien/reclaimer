#!/usr/bin/env python3
"""tools/merge_lines.py, the line-set merge driver of docs/debug-tools-backlog.md, and git running it through .gitattributes.
Run: python3 tools/test_merge_lines.py"""
import os
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import merge_lines  # noqa: E402


def lines(text):
    return text.splitlines(keepends=True)


def merged(base, ours, theirs):
    return "".join(merge_lines.merge(lines(base), lines(ours), lines(theirs)))


BASE = "# List\n\n## Built\n\nold\n\n## Next\n\n- a\n- b\n- c\n- d\n"


class MergeLinesTest(unittest.TestCase):
    def test_neighbouring_deletions_both_stay_deleted_and_each_built_line_is_kept(self):
        ours = BASE.replace("- b\n", "").replace("old\n", "old\nbuilt b\n")
        theirs = BASE.replace("- c\n", "").replace("old\n", "old\nbuilt c\n")
        self.assertEqual("# List\n\n## Built\n\nold\nbuilt b\nbuilt c\n\n## Next\n\n- a\n- d\n", merged(BASE, ours, theirs))

    def test_both_adding_at_one_spot_keeps_both_ours_first(self):
        self.assertEqual(BASE.replace("- d\n", "- d\n- e\n- f\n"), merged(BASE, BASE + "- e\n", BASE + "- f\n"))

    def test_a_line_both_sides_add_is_kept_once(self):
        self.assertEqual(BASE + "- e\n", merged(BASE, BASE + "- e\n", BASE + "- e\n"))

    def test_a_line_both_delete_is_gone_and_one_side_alone_changes_the_file(self):
        gone = BASE.replace("- a\n", "")
        self.assertEqual(gone, merged(BASE, gone, gone))
        self.assertEqual(gone, merged(BASE, BASE, gone))
        self.assertEqual(gone, merged(BASE, gone, BASE))

    def test_a_last_line_with_no_newline_stays_apart_from_what_follows(self):
        self.assertEqual("x\ny\nz", merged("x\n", "x\ny", "x\nz"))

    def test_git_runs_it_for_a_file_marked_merge_lines_and_the_merge_is_clean(self):
        script = os.path.join(HERE, "merge_lines.py")
        with tempfile.TemporaryDirectory() as repo:
            def git(*args):
                return subprocess.run(["git", "-c", "user.name=t", "-c", "user.email=t@t", *args], cwd=repo, capture_output=True, text=True)

            def write(text):
                with open(os.path.join(repo, "list.md"), "w", encoding="utf-8") as handle:
                    handle.write(text)

            git("init", "-q", "-b", "main")
            git("config", "merge.lines.driver", f"{sys.executable} {script} %O %A %B")
            with open(os.path.join(repo, ".gitattributes"), "w", encoding="utf-8") as handle:
                handle.write("list.md merge=lines\n")
            write(BASE)
            git("add", ".")
            git("commit", "-q", "-m", "base")
            git("checkout", "-q", "-b", "other")
            write(BASE.replace("- c\n", ""))
            git("commit", "-q", "-am", "c built")
            git("checkout", "-q", "main")
            write(BASE.replace("- b\n", ""))
            git("commit", "-q", "-am", "b built")
            result = git("merge", "-q", "--no-edit", "other")
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
            with open(os.path.join(repo, "list.md"), encoding="utf-8") as handle:
                self.assertEqual(BASE.replace("- b\n- c\n", ""), handle.read())

    LISTS = ("docs/debug-tools-backlog.md", "src/test/resources/config_defaults.txt", "tools/restart-batch.txt")

    def test_the_lists_are_marked_merge_lines(self):
        root = os.path.dirname(HERE)
        for path in self.LISTS:
            with self.subTest(path=path):
                self.assertTrue(os.path.isfile(os.path.join(root, path)), path + " is gone: move its .gitattributes line with it")
                result = subprocess.run(["git", "check-attr", "merge", path], cwd=root, capture_output=True, text=True)
                self.assertEqual(path + ": merge: lines", result.stdout.strip())


if __name__ == "__main__":
    unittest.main()
