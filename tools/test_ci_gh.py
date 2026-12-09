#!/usr/bin/env python3
"""tools/ci_gh.py (gh-ci-record, 2026-12-09): reading the GitHub mirror's Build runs, offline from a file of runs.

    python3 tools/test_ci_gh.py
"""
import contextlib
import datetime
import io
import json
import os
import shutil
import sys
import tempfile
import unittest

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import ci_gh  # noqa: E402

NOW = datetime.datetime(2026, 12, 9, 16, 0, tzinfo=datetime.timezone.utc)


def run(number, sha, conclusion="success", status="completed", event="push", title="Merge x: y", start="15:00:00", end="15:20:00"):
    return {"databaseId": number, "headSha": sha, "status": status, "conclusion": conclusion, "event": event, "displayTitle": title,
            "startedAt": f"2026-12-09T{start}Z", "updatedAt": f"2026-12-09T{end}Z", "url": f"https://github.com/r/actions/runs/{number}"}


GREEN = run(3, "aaaaaaaa1" + "0" * 31)
RED = run(4, "bbbbbbbb2" + "0" * 31, conclusion="failure", start="15:30:00", end="15:45:00")
CANCELLED = run(5, "cccccccc3" + "0" * 31, conclusion="cancelled", start="15:40:00", end="15:41:00")
QUEUED = run(6, "dddddddd4" + "0" * 31, conclusion="", status="queued", start="15:50:00", end="15:50:00")


class Seeds(unittest.TestCase):
    def test_a_push_run_takes_its_seed_from_the_first_8_hex_digits_of_its_commit(self):
        self.assertEqual(ci_gh.seed_of(GREEN), 0xaaaaaaaa)

    def test_a_run_started_with_a_seed_takes_it_from_its_title(self):
        self.assertEqual(ci_gh.seed_of(run(7, "ab" * 20, event="workflow_dispatch", title="Build on main, seed 750354543")), 750354543)

    def test_a_run_started_without_a_seed_takes_its_commits(self):
        self.assertEqual(ci_gh.seed_of(run(7, "0000000f" + "0" * 32, event="workflow_dispatch", title="Build")), 15)

    def test_a_push_whose_title_names_a_seed_still_takes_its_commits(self):
        self.assertEqual(ci_gh.seed_of(run(7, "00000010" + "0" * 32, title="Merge seed 5: the seed 5 fix")), 16)


class Status(unittest.TestCase):
    def test_the_last_finished_run_is_read_past_a_cancelled_one_with_what_runs_now(self):
        line, red = ci_gh.status_line([QUEUED, CANCELLED, RED, GREEN], NOW)
        self.assertTrue(red)
        self.assertEqual(line, "GitHub: RED (failure) on bbbbbbbb2, 900 s, seed %d, 15 min ago: https://github.com/r/actions/runs/4; "
                         "running: dddddddd4 (queued)" % 0xbbbbbbbb)

    def test_a_green_last_run_is_not_red(self):
        line, red = ci_gh.status_line([CANCELLED, GREEN], NOW)
        self.assertFalse(red)
        self.assertTrue(line.startswith("GitHub: green on aaaaaaaa1, 1200 s, seed %d, 40 min ago" % 0xaaaaaaaa), line)

    def test_no_finished_run_says_so(self):
        line, red = ci_gh.status_line([QUEUED], NOW)
        self.assertFalse(red)
        self.assertEqual(line, "GitHub: no finished run on main; running: dddddddd4 (queued)")


class Record(unittest.TestCase):
    def test_the_newest_green_run_is_recorded_past_a_red_and_a_cancelled_one(self):
        self.assertEqual(ci_gh.record([QUEUED, CANCELLED, RED, GREEN]),
                         ["--seed", str(0xaaaaaaaa), GREEN["headSha"], "1200", "GitHub Actions", "run 3"])

    def test_a_named_run_is_recorded_only_when_it_is_green(self):
        self.assertEqual(ci_gh.record([RED, GREEN], 3)[-1], "run 3")
        with self.assertRaisesRegex(ci_gh.GhError, "run 4 is not a green run"):
            ci_gh.record([RED, GREEN], 4)
        with self.assertRaisesRegex(ci_gh.GhError, "run 9 is not a green run"):
            ci_gh.record([RED, GREEN], 9)

    def test_no_green_run_records_nothing(self):
        with self.assertRaisesRegex(ci_gh.GhError, "no green run"):
            ci_gh.record([RED, CANCELLED])


class CommandLine(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, self.tmp, ignore_errors=True)
        self.addCleanup(os.environ.pop, "VR_GH_RUNS", None)

    def main(self, runs, *argv):
        path = os.path.join(self.tmp, "runs.json")
        if runs is not None:
            with open(path, "w", encoding="utf-8") as handle:
                json.dump(runs, handle)
        os.environ["VR_GH_RUNS"] = path
        out, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(out), contextlib.redirect_stderr(err):
            code = ci_gh.main(list(argv))
        return code, out.getvalue(), err.getvalue()

    def test_status_exits_3_on_a_red_run_and_0_on_a_green_one(self):
        self.assertEqual(self.main([RED, GREEN])[0], 3)
        self.assertEqual(self.main([GREEN], "--status")[0], 0)

    def test_runs_that_cannot_be_read_say_so_with_exit_2(self):
        code, out, _err = self.main(None)
        self.assertEqual(code, 2)
        self.assertTrue(out.startswith("GitHub: not read ("), out)

    def test_record_with_no_green_run_writes_nothing(self):
        code, _out, err = self.main([RED], "--record")
        self.assertEqual(code, 1)
        self.assertIn("nothing recorded: no green run", err)

    def test_a_bad_argument_prints_the_usage(self):
        for argv in (["--start", "--seed", "x"], ["--record", "--run"], ["--what"]):
            code, _out, err = self.main([GREEN], *argv)
            self.assertEqual(code, 2, argv)
            self.assertIn("usage: python3 tools/ci_gh.py", err)


if __name__ == "__main__":
    unittest.main()
