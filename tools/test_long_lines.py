#!/usr/bin/env python3
"""tools/long_lines.py: a warning naming every design doc line over 3,000 characters, never a failure, and tools/verify.sh asking it.
Run: python3 tools/test_long_lines.py"""
import os
import re
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))


def run(*args):
    return subprocess.run([sys.executable, os.path.join(HERE, "long_lines.py"), *args], capture_output=True, text=True, cwd=HERE)


class LongLinesTest(unittest.TestCase):
    def test_a_line_over_the_limit_is_named_with_its_number_and_length_and_one_at_it_is_not(self):
        with tempfile.TemporaryDirectory() as folder:
            doc = os.path.join(folder, "doc.md")
            with open(doc, "w", encoding="utf-8") as handle:
                handle.write("# A doc\n" + "a" * 3000 + "\n" + "b" * 3001 + "\nshort\n" + "c" * 13671 + "\n")
            result = run(doc)
            self.assertEqual(0, result.returncode, result.stderr)
            lines = result.stdout.splitlines()
            self.assertEqual(1, len(lines), "one warning line for the file")
            self.assertTrue(lines[0].startswith(f"long  {doc}: 2 lines over 3,000 characters"), lines[0])
            self.assertIn("3 (3,001), 5 (13,671)", lines[0])
            self.assertNotIn("2 (3,000)", lines[0], "a line of exactly 3,000 characters is within the limit")

    def test_the_limit_counts_characters_not_bytes(self):
        with tempfile.TemporaryDirectory() as folder:
            doc = os.path.join(folder, "doc.md")
            with open(doc, "w", encoding="utf-8") as handle:
                handle.write("é" * 3000 + "\n")
            result = run(doc)
            self.assertEqual(("", 0), (result.stdout, result.returncode), "3,000 characters are 6,000 bytes, and within the limit")

    def test_a_file_without_long_lines_or_one_that_is_gone_says_nothing_and_never_fails(self):
        with tempfile.TemporaryDirectory() as folder:
            doc = os.path.join(folder, "doc.md")
            with open(doc, "w", encoding="utf-8") as handle:
                handle.write("# Short\n- **A label:** a line.\n")
            result = run(doc, os.path.join(folder, "deleted.md"))
            self.assertEqual(("", "", 0), (result.stdout, result.stderr, result.returncode))

    def test_with_no_file_it_reads_the_design_docs(self):
        result = run()
        self.assertEqual(0, result.returncode, result.stderr)
        for line in result.stdout.splitlines():
            self.assertRegex(line, r"^long  docs/design/[\w-]+\.md: ")

    def test_verify_asks_it_as_a_warning_for_the_design_docs_a_branch_changed(self):
        with open(os.path.join(HERE, "verify.sh"), encoding="utf-8") as handle:
            script = handle.read()
        calls = [line.strip() for line in script.splitlines() if "tools/long_lines.py" in line and not line.strip().startswith("#")]
        self.assertTrue(calls, "tools/verify.sh never asks tools/long_lines.py")
        for call in calls:
            self.assertNotRegex(call, r"\brun\b", "a warning, never a check that can fail the run")
        self.assertRegex(script, r"\^docs/design/", "the design docs the branch changed are what it is asked about")


if __name__ == "__main__":
    unittest.main()
