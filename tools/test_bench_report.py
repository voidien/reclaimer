#!/usr/bin/env python3
import os
import sys
import unittest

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

    def test_the_shipped_baseline_names_the_six_cases(self):
        import json
        with open(bench_report.BASELINE) as handle:
            cases = json.load(handle)["cases"]
        self.assertEqual(set(cases), {"quiet", "station", "shuttle", "machines", "rocks", "all"})
        for numbers in cases.values():
            self.assertEqual(set(numbers), {"ships", "blocks", "tick_mean", "tick_max", "physics_mean", "physics_max", "layer_mean"})


if __name__ == "__main__":
    unittest.main()
