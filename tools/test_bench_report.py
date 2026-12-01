#!/usr/bin/env python3
import contextlib
import io
import json
import os
import sys
import tempfile
import unittest
from unittest import mock

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bench_report  # noqa: E402

SAMPLE = """[11:36:11] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH station: Ship cost over the last 200 ticks: tick 0.61 ms mean, 32.90 max; Sable physics 0.12 ms mean, 0.89 max, 20% of the tick, 10.0 steps a tick; the ship layer 0.022 ms mean, 0.066 max
[11:36:11] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH station: Ships loaded: 1, 5736 blocks in all
[11:36:12] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH rocks: Ship cost over the last 200 ticks: tick 3.10 ms mean, 3.89 max; Sable physics 1.00 ms mean, 2.17 max, 50% of the tick, 10.0 steps a tick; the ship layer 0.260 ms mean, 0.384 max
[11:36:12] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH rocks: Ships loaded: 40, 1080 blocks in all
[11:36:13] [Server thread/INFO] [co.vo.VoidReclaimer/]: something else
"""
BASE = {
    "station": {"tick_mean": 0.61, "physics_mean": 0.12, "layer_mean": 0.022},
    "rocks": {"tick_mean": 1.97, "physics_mean": 0.99, "layer_mean": 0.253},
    "quiet": {"tick_mean": 0.34, "physics_mean": 0.12, "layer_mean": 0.009},
}


class BenchReport(unittest.TestCase):
    def test_it_reads_the_numbers_a_case_logs(self):
        cases = bench_report.parse(SAMPLE)
        self.assertEqual(set(cases), {"station", "rocks"})
        self.assertEqual(cases["station"], {"tick_mean": 0.61, "tick_max": 32.90, "physics_mean": 0.12, "physics_max": 0.89, "layer_mean": 0.022,
                                            "ships": 1, "blocks": 5736})
        self.assertEqual(cases["rocks"]["ships"], 40)

    def test_a_case_logged_twice_keeps_its_last_run(self):
        later = SAMPLE + SAMPLE.splitlines()[2].replace("tick 3.10", "tick 2.00") + "\n"
        self.assertEqual(bench_report.parse(later)["rocks"]["tick_mean"], 2.00)

    def test_a_mean_a_third_above_its_baseline_is_marked_and_a_steady_one_is_not(self):
        cases = bench_report.parse(SAMPLE)
        self.assertEqual(bench_report.looks(cases["rocks"], BASE["rocks"]), ["tick_mean"])
        self.assertEqual(bench_report.looks(cases["station"], BASE["station"]), [])

    def test_a_tiny_number_that_doubles_is_noise_not_a_look(self):
        self.assertEqual(bench_report.looks({"layer_mean": 0.020}, {"layer_mean": 0.009}), [])
        self.assertEqual(bench_report.looks({"tick_mean": 0.9}, {"tick_mean": 0.34}), ["tick_mean"])

    def test_a_faster_run_is_not_marked(self):
        self.assertEqual(bench_report.looks({"tick_mean": 0.5}, {"tick_mean": 2.0}), [])

    def test_the_report_has_a_line_a_case_in_the_baselines_order_and_says_what_did_not_run(self):
        out = bench_report.lines(bench_report.parse(SAMPLE), BASE)
        self.assertEqual(len(out), 3)
        self.assertTrue(out[0].startswith("bench station"))
        self.assertIn("look: tick_mean", out[1])
        self.assertIn("not run", out[2])

    def test_the_shipped_baseline_has_the_six_cases_for_each_machine(self):
        with open(bench_report.BASELINE) as handle:
            machines = json.load(handle)["machines"]
        self.assertIn("reclaimer-t14", machines)
        self.assertIn("omen-cachyos", machines)
        for name, entry in machines.items():
            self.assertTrue(entry["note"], name)
            self.assertEqual(set(entry["cases"]), {"quiet", "station", "shuttle", "machines", "rocks", "all"}, name)
            for numbers in entry["cases"].values():
                self.assertLessEqual({"ships", "blocks", "tick_mean", "physics_mean", "layer_mean"}, set(numbers), name)
                self.assertLessEqual(set(numbers), set(bench_report.NUMBERS), name)
        self.assertEqual(set(machines["reclaimer-t14"]["cases"]["rocks"]), set(bench_report.NUMBERS))


class PerMachine(unittest.TestCase):
    DATA = {"machines": {"fast": {"note": "", "cases": {"rocks": {"tick_mean": 1.0, "physics_mean": 0.5, "layer_mean": 0.2}}},
                         "slow": {"note": "", "cases": {"rocks": {"tick_mean": 4.0, "physics_mean": 2.0, "layer_mean": 0.8}}}}}

    def report(self, machine, *args):
        with tempfile.TemporaryDirectory() as folder:
            log = os.path.join(folder, "gametest-main.log")
            baseline = os.path.join(folder, "bench-baseline.json")
            history = os.path.join(folder, "bench.jsonl")
            with open(log, "w") as handle:
                handle.write(SAMPLE)
            with open(baseline, "w") as handle:
                json.dump(self.DATA, handle)
            out = io.StringIO()
            with mock.patch.object(bench_report, "BASELINE", baseline), mock.patch.object(bench_report, "machine", lambda: machine), \
                    mock.patch.dict(os.environ, {"VR_BENCH_HISTORY": history}), contextlib.redirect_stdout(out):
                status = bench_report.main(["bench_report.py", log, *args])
            written = []
            if os.path.exists(history):
                with open(history) as handle:
                    written = handle.read().splitlines()
        return status, out.getvalue(), written

    def test_a_machine_finds_its_own_baseline_and_not_the_others(self):
        self.assertEqual(bench_report.baseline_for(self.DATA, "slow")["rocks"]["tick_mean"], 4.0)
        self.assertIsNone(bench_report.baseline_for(self.DATA, "elsewhere"))
        status, out, _ = self.report("fast")
        self.assertEqual(status, 0)
        self.assertIn("tick 3.10 (1.00)", out)
        self.assertIn("look: tick_mean", out)
        status, out, _ = self.report("slow")
        self.assertIn("tick 3.10 (4.00)", out)
        self.assertNotIn("look", out)

    def test_a_machine_with_no_baseline_is_told_so_and_nothing_is_marked(self):
        status, out, _ = self.report("elsewhere")
        self.assertEqual(status, 0)
        self.assertIn("no baseline for this machine (elsewhere)", out)
        self.assertIn("fast, slow", out)
        self.assertNotIn("look", out)
        self.assertIn("bench rocks     40 ships  1080 blocks | tick 3.10", out)

    def test_a_recorded_run_adds_a_dated_line_a_case_and_a_report_alone_adds_none(self):
        _, _, written = self.report("fast")
        self.assertEqual(written, [])
        _, out, written = self.report("fast", "--record")
        self.assertIn("2 cases added to the history", out)
        rows = [json.loads(line) for line in written]
        self.assertEqual(sorted(row["case"] for row in rows), ["rocks", "station"])
        for row in rows:
            self.assertEqual(row["machine"], "fast")
            self.assertRegex(row["time"], r"^\d{4}-\d\d-\d\dT")
            self.assertTrue(row["sha"])
        self.assertEqual(rows[0]["tick_max"] if rows[0]["case"] == "station" else rows[1]["tick_max"], 32.90)

    def test_the_history_keeps_every_run_and_reads_the_last_few_of_one_machine(self):
        with tempfile.TemporaryDirectory() as folder:
            history = os.path.join(folder, "bench.jsonl")
            cases = bench_report.parse(SAMPLE)
            with mock.patch.dict(os.environ, {"VR_BENCH_HISTORY": history}), contextlib.redirect_stdout(io.StringIO()):
                for tick in (1.0, 1.1, 1.2):
                    cases["rocks"]["tick_mean"] = tick
                    with mock.patch.object(bench_report, "machine", lambda: "fast"):
                        bench_report.record(cases)
                with mock.patch.object(bench_report, "machine", lambda: "slow"):
                    bench_report.record(cases)
            with open(history, "a") as handle:
                handle.write("not json\n")
            rows = bench_report.read_history(history, "fast")
        self.assertEqual(len(rows), 6)
        self.assertEqual([row["tick_mean"] for row in rows if row["case"] == "rocks"], [1.0, 1.1, 1.2])
        out = bench_report.history_lines(rows, self.DATA["machines"]["fast"]["cases"], 2)
        self.assertEqual(out[0], "rocks: 2 runs (baseline tick 1.00 | physics 0.50 | layer 0.200)")
        self.assertIn("tick 1.10", out[1])
        self.assertIn("tick 1.20", out[2])
        self.assertTrue(out[2].endswith("look: physics_mean"), out[2])
        self.assertEqual(out[3], "station: 2 runs (no baseline)")
        self.assertEqual(len(out), 6)
        self.assertEqual(bench_report.read_history(os.path.join(folder, "gone.jsonl"), "fast"), [])


if __name__ == "__main__":
    unittest.main()
