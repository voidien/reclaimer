#!/usr/bin/env python3
"""tools/run_log.py: a line per check, read back as counts, failing tests and flaky suites. Run: python3 tools/test_run_log.py"""
import json
import os
import subprocess
import sys
import tempfile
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


if __name__ == "__main__":
    unittest.main()
