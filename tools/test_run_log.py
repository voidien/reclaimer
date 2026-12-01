#!/usr/bin/env python3
"""tools/run_log.py: a line per check, read back as counts, failing tests and flaky suites. Run: python3 tools/test_run_log.py"""
import json
import os
import socket
import subprocess
import sys
import tempfile
import time
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))


def run(log, *args, seed=None):
    env = dict(os.environ, VR_RUN_LOG=log)
    env.pop("VR_SHUFFLE", None)
    if seed is not None:
        env["VR_SHUFFLE"] = seed
    return subprocess.run([sys.executable, os.path.join(HERE, "run_log.py"), *args], capture_output=True, text=True, env=env, cwd=HERE)


class RunLogTest(unittest.TestCase):
    def test_a_failed_check_names_its_tests_and_a_flaky_suite_is_found(self):
        with tempfile.TemporaryDirectory() as folder:
            log = os.path.join(folder, "runs.jsonl")
            check = os.path.join(folder, "verify-main.log")
            with open(check, "w") as handle:
                handle.write("[12:00:00] [Server thread/ERROR] [minecraft/LogTestReporter]: apigfalls failed at 1, 2, 3! it fell\n")
            run(log, "append", "verify", "main", "fail", "337", check, "--sha", "HEAD")
            run(log, "append", "verify", "main", "ok", "329", check, "--sha", "HEAD")
            run(log, "append", "verify", "build", "ok", "27")
            with open(log) as handle:
                lines = [json.loads(line) for line in handle]
            self.assertEqual(3, len(lines))
            self.assertEqual(["apigfalls"], lines[0]["failing"])
            self.assertEqual([], lines[1]["failing"], "a passing check lists no failures, whatever its log holds")
            for key in ("time", "sha", "branch", "machine", "tool", "suite", "seed", "seconds", "result", "failing"):
                self.assertIn(key, lines[0])
            for line in lines:
                line["dirty"] = False
            with open(log, "w") as handle:
                handle.writelines(json.dumps(line) + "\n" for line in lines)
            result = json.loads(run(log, "read", "--json").stdout)
            main = next(row for row in result["suites"] if row["suite"] == "main")
            self.assertEqual((2, 1), (main["runs"], main["failed"]))
            self.assertEqual([["apigfalls", 1]], result["failing_tests"])
            self.assertEqual(1, len(result["flaky"]))

    def test_a_shuffled_run_keeps_its_seed_and_a_run_in_the_fixed_order_has_none(self):
        with tempfile.TemporaryDirectory() as folder:
            log = os.path.join(folder, "runs.jsonl")
            run(log, "append", "ci", "gametests-lane1", "ok", "215", seed="574626712")
            run(log, "append", "ci", "aeronautics", "ok", "127", seed="")
            with open(log) as handle:
                lines = [json.loads(line) for line in handle]
            self.assertEqual(["574626712", None], [line["seed"] for line in lines])

    def test_a_line_that_cannot_be_written_does_not_fail_the_run(self):
        self.assertEqual(0, run("/nonexistent-folder/runs.jsonl", "append", "verify", "main", "ok", "1").returncode)


class SlowTest(unittest.TestCase):
    """tools/verify.sh asks run_log.py slow main SECONDS after a passing main suite (n1201a-i-tests): a warning, never a failure."""

    def slow(self, seconds, *extra, runs=10, at=300):
        with tempfile.TemporaryDirectory() as folder:
            log = os.path.join(folder, "runs.jsonl")
            here = socket.gethostname()
            hour_ago = time.strftime("%Y-%m-%dT%H:%M:%S%z", time.localtime(time.time() - 3600))
            base = {"time": hour_ago, "machine": here, "tool": "verify", "suite": "main", "seconds": at, "result": "ok"}
            rows = [base] * runs + [dict(base, **row) for row in extra]
            with open(log, "w") as handle:
                handle.writelines(json.dumps(row) + "\n" for row in rows)
            result = run(log, "slow", "main", str(seconds))
            self.assertEqual(0, result.returncode, result.stderr)
            return result.stdout.strip()

    def test_a_run_well_over_the_median_warns_with_its_numbers_and_the_hint(self):
        warning = self.slow(400)
        self.assertIn("main took 400 s", warning)
        self.assertIn("33% over its median of 300 s", warning)
        self.assertIn("10 passing runs", warning)
        self.assertIn("build/gametest-main.log", warning)

    def test_a_run_under_the_line_says_nothing(self):
        self.assertEqual("", self.slow(360), "20% over is not more than 20% over")
        self.assertEqual("", self.slow(250))

    def test_too_few_runs_say_nothing(self):
        self.assertEqual("", self.slow(900, runs=9))

    def test_other_machines_failed_runs_other_suites_and_old_runs_are_left_out(self):
        week_ago = time.strftime("%Y-%m-%dT%H:%M:%S%z", time.localtime(time.time() - 8 * 86400))
        others = [{"machine": "another-machine", "seconds": 60}, {"result": "fail", "seconds": 60}, {"suite": "aero", "seconds": 60},
                  {"tool": "ci", "seconds": 60}, {"time": week_ago, "seconds": 60}]
        self.assertEqual("", self.slow(900, *[dict(row) for row in others for _ in range(3)], runs=9),
                         "only this machine's passing verify runs of the suite in the last week count")
        self.assertEqual("", self.slow(350, *[dict(row) for row in others for _ in range(20)]),
                         "the fast runs elsewhere must not pull the median down")

    def test_a_log_that_cannot_be_read_says_nothing_and_does_not_fail(self):
        result = run("/nonexistent-folder/runs.jsonl", "slow", "main", "900")
        self.assertEqual((0, ""), (result.returncode, result.stdout))


if __name__ == "__main__":
    unittest.main()
