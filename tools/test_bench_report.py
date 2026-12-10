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
# TickCostBench.parkedBigBodiesBench's lines, cut from a real run (2026-12-02, the Omen), with some of its own lines that are not read.
PARKED = """[17:52:14] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies: 8 of 8 bodies parked big, 8 by the hold rule; 8 generators kept running
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies:   space/hold/Holds.travel: 0.155 ms mean, 4.316 ms worst, 8.0 calls a tick
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies:     held bodies: 8.0 mobs and shells a tick, 8.0 of them parked big bodies; 0.0 players a tick, 0.0 of them parked big bodies
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies: Ship cost over the last 200 ticks: tick 1.24 ms mean, 5.80 max; Sable physics 0.21 ms mean, 2.18 max, 17% of the tick, 10.0 steps a tick; the ship layer 0.050 ms mean, 0.073 max
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies: Ships loaded: 8, 13816 blocks in all
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies:   3722 blocks: Held deck 352954 in deep_space at 352954.5 230.5 30954.5
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies: held ticks: 1616, 19.03 us mean, 98.54 us at the 99th percentile, 1513.35 us slowest; 0.1537 ms a tick for all
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH parked big bodies:   a titan, parked: 19 boxes, a build 8.07 us mean, 46.49 us worst; the hold rule's look 4.03 us mean, 12.47 us worst; its held tick 5.9 us mean, 6.1 us worst; its rest 100 answers in a row
[17:52:15] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH twenty ghosted: Ship cost over the last 200 ticks: tick 9.00 ms mean, 9.00 max; Sable physics 1.00 ms mean, 1.00 max, 10% of the tick, 10.0 steps a tick; the ship layer 0.100 ms mean, 0.100 max
"""
# debug tickcost's report as ShipCostBench's cases log it (n1201c-bench-reads-tickcost): handler rows, a held line, the rows by type.
COSTS = """[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose: Tick cost over 200 ticks: the whole tick 1.200 ms mean, 3.000 ms worst; the 4 handlers timed 0.500 ms mean
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   space/ZeroGravity: 0.320 ms mean, 1.100 ms worst, 1.0 calls a tick
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   energy/EnergyTicker: 0.010 ms mean, 0.050 ms worst, 1.0 calls a tick
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   blackhole/BlackHoleGravity.pullLoose (inside space/ZeroGravity): 0.150 ms mean, 0.400 ms worst, 300.0 calls a tick
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   link/Relays: 0.020 ms mean, 0.090 ms worst, 1.0 calls a tick
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:     held bodies: 0.0 mobs and shells a tick, 0.0 of them parked big bodies; 0.0 players a tick, 0.0 of them parked big bodies
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose: Not run in these ticks: ship/HelmBlockEntity
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose: Entities by type, with their passengers, 1 types, 2.000 ms mean (a handler above run inside one is in both):
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   entity minecraft:item: 2.000 ms mean, 4.000 ms worst, 300.0 calls a tick
[11:36:10] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose:   block entity void_reclaimer:helm: 0.900 ms mean, 1.000 ms worst, 1.0 calls a tick
[11:36:11] [Server thread/INFO] [co.vo.VoidReclaimer/]: BENCH loose: Ship cost over the last 200 ticks: tick 1.20 ms mean, 3.00 max; Sable physics 0.10 ms mean, 0.20 max, 8% of the tick, 10.0 steps a tick; the ship layer 0.010 ms mean, 0.020 max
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

    def test_it_reads_each_handler_of_a_case_and_leaves_out_the_rows_by_type(self):
        self.assertEqual(bench_report.handlers(COSTS), {"loose": {
            "space/ZeroGravity": 0.320, "energy/EnergyTicker": 0.010, "link/Relays": 0.020,
            "blackhole/BlackHoleGravity.pullLoose (inside space/ZeroGravity)": 0.150}})

    def test_a_case_whose_tick_cost_is_logged_twice_keeps_only_its_last_run(self):
        again = COSTS.splitlines()[0] + "\n" + COSTS.splitlines()[4] + "\n"
        self.assertEqual(bench_report.handlers(COSTS + again), {"loose": {"link/Relays": 0.020}})

    def test_the_line_under_a_case_names_its_three_costliest_handlers_largest_first(self):
        self.assertEqual(bench_report.costliest(bench_report.handlers(COSTS)["loose"]),
                         "  costliest handlers, ms a tick: space/ZeroGravity 0.320, blackhole/BlackHoleGravity.pullLoose (inside space/ZeroGravity) "
                         "0.150, link/Relays 0.020 (of 4 timed)")
        self.assertIsNone(bench_report.costliest({}))

    def test_the_report_puts_the_costliest_line_under_its_own_case_and_none_under_a_case_with_no_tick_cost(self):
        text = COSTS + SAMPLE
        out = bench_report.lines(bench_report.parse(text), {"loose": BASE["quiet"], "station": BASE["station"]}, bench_report.handlers(text))
        self.assertTrue(out[0].startswith("bench loose"))
        self.assertTrue(out[1].startswith("  costliest handlers, ms a tick: space/ZeroGravity 0.320"))
        self.assertTrue(out[2].startswith("bench station"))
        self.assertTrue(out[3].startswith("bench rocks"))
        self.assertEqual(len(out), 4)

    def test_every_ship_cost_case_logs_its_tick_cost_through_the_shared_window(self):
        # ShipCostBench's two waits (measure, for the scaled and audit cases, and run, for the heavy-ship cases) go through
        # TickCostBench.window, which logs debug tickcost's report and the ship-cost readout over the same ticks; none logs the readout alone.
        path = os.path.join(bench_report.ROOT, "src", "main", "java", "com", "voidreclaimer", "gametest", "perf", "ShipCostBench.java")
        with open(path) as handle:
            source = handle.read()
        self.assertEqual(source.count("TickCostBench.window(helper, space, name, "), 2)
        self.assertNotIn("ShipCost.lines(", source)

    def test_the_backlog_no_longer_lists_the_tick_cost_ideas_as_planned(self):
        with open(os.path.join(bench_report.HERE, "..", "docs", "debug-tools-backlog.md")) as handle:
            text = handle.read()
        self.assertNotIn("(n1201c-bench-reads-tickcost)", text)
        self.assertNotIn("n1201c-bench-tickcost-preset (line", text)

    def test_the_shipped_baseline_has_the_six_cases_for_each_machine_and_the_omen_the_parked_one(self):
        with open(bench_report.BASELINE) as handle:
            machines = json.load(handle)["machines"]
        self.assertIn("reclaimer-t14", machines)
        self.assertIn("omen-cachyos", machines)
        six = {"quiet", "station", "shuttle", "machines", "rocks", "all"}
        for name, entry in machines.items():
            self.assertTrue(entry["note"], name)
            self.assertLessEqual(six, set(entry["cases"]), name)
            self.assertLessEqual(set(entry["cases"]), six | {"parked"}, name)
            for numbers in entry["cases"].values():
                self.assertLessEqual({"ships", "blocks", "tick_mean", "physics_mean", "layer_mean"}, set(numbers), name)
                self.assertLessEqual(set(numbers), set(bench_report.NUMBERS), name)
        # Only the parked bench logs held ticks; the T14 adds its parked numbers on its own run.
        self.assertEqual(set(machines["reclaimer-t14"]["cases"]["rocks"]), set(bench_report.NUMBERS) - {"held_mean"})
        self.assertIn("held_mean", machines["omen-cachyos"]["cases"]["parked"])
        self.assertNotIn("parked", machines["reclaimer-t14"]["cases"])


class Parked(unittest.TestCase):
    """TickCostBench's parked big bodies (n1201d-bench-parked-baseline): its name is three words, and its own number is the held ticks'."""
    WITH = dict(BASE, parked={"ships": 8, "blocks": 13816, "tick_mean": 1.20, "physics_mean": 0.20, "layer_mean": 0.050, "held_mean": 0.100})

    def test_it_reads_the_parked_case_under_its_short_name_with_its_held_ticks(self):
        cases = bench_report.parse(SAMPLE + PARKED)
        self.assertEqual(set(cases), {"station", "rocks", "parked"})
        self.assertEqual(cases["parked"], {"tick_mean": 1.24, "tick_max": 5.80, "physics_mean": 0.21, "physics_max": 2.18, "layer_mean": 0.050,
                                           "ships": 8, "blocks": 13816, "held_mean": 0.1537})
        self.assertNotIn("held_mean", cases["station"])

    def test_a_case_of_more_than_a_word_it_does_not_name_is_not_read(self):
        self.assertNotIn("twenty ghosted", bench_report.parse(PARKED))
        self.assertNotIn("ghosted", bench_report.parse(PARKED))

    def test_held_ticks_a_third_above_their_baseline_are_marked(self):
        cases = bench_report.parse(PARKED)
        self.assertEqual(bench_report.looks(cases["parked"], self.WITH["parked"]), ["held_mean"])
        self.assertEqual(bench_report.looks(dict(cases["parked"], held_mean=0.12), self.WITH["parked"]), [])

    def test_a_baseline_with_the_parked_case_prints_the_held_ticks_beside_it(self):
        out = bench_report.lines(bench_report.parse(SAMPLE + PARKED), self.WITH)
        parked = [line for line in out if line.startswith("bench parked")]
        self.assertEqual(parked, ["bench parked     8 ships 13816 blocks | tick 1.24 (1.20) | physics 0.21 (0.20) | layer 0.050 (0.050)"
                                  " | held 0.154 (0.100)  look: held_mean"])
        self.assertNotIn("held", next(line for line in out if line.startswith("bench station")))

    def test_a_baseline_without_it_says_so_for_that_case_alone(self):
        out = bench_report.lines(bench_report.parse(SAMPLE + PARKED), BASE)
        self.assertEqual(out[-1], "bench parked     8 ships 13816 blocks | tick 1.24 | physics 0.21 | layer 0.050 | held 0.154  (no baseline)")
        self.assertIn("look: tick_mean", out[1])

    def test_a_baseline_with_it_and_a_run_without_it_says_it_did_not_run(self):
        out = bench_report.lines(bench_report.parse(SAMPLE), self.WITH)
        self.assertEqual(out[-1], "bench parked    not run")

    def test_the_bench_runs_the_parked_case(self):
        with open(os.path.join(bench_report.HERE, "bench.sh")) as handle:
            cases = next(line for line in handle if line.startswith("cases=")).strip()[len("cases="):].split(",")
        self.assertIn("parkedBigBodiesBench", cases)
        self.assertEqual(len(cases), 7)

    def test_the_backlog_no_longer_lists_the_parked_case_as_planned(self):
        # docs/debug-tools-backlog.md: a PR that builds an entry deletes its line there.
        with open(os.path.join(bench_report.HERE, "..", "docs", "debug-tools-backlog.md")) as handle:
            entries = [line for line in handle if line.startswith("- (")]
        self.assertTrue(entries)
        self.assertFalse([line for line in entries if "n1201d-bench-parked-baseline" in line.split(")")[0]])

    def test_the_history_shows_the_held_ticks(self):
        rows = bench_report.records(bench_report.parse(PARKED), "fast", "abc", "main", False, "2026-12-02T18:00:00+0100")
        self.assertEqual(rows[0]["held_mean"], 0.1537)
        out = bench_report.history_lines(rows, {"parked": self.WITH["parked"]}, 5)
        self.assertEqual(out[0], "parked: 1 runs (baseline tick 1.20 | physics 0.20 | layer 0.050 | held 0.100)")
        self.assertTrue(out[1].endswith("| held 0.154  look: held_mean"), out[1])


class PerMachine(unittest.TestCase):
    DATA = {"machines": {"fast": {"note": "", "cases": {"rocks": {"tick_mean": 1.0, "physics_mean": 0.5, "layer_mean": 0.2}}},
                         "slow": {"note": "", "cases": {"rocks": {"tick_mean": 4.0, "physics_mean": 2.0, "layer_mean": 0.8}}}}}

    def report(self, machine, *args, text=SAMPLE):
        with tempfile.TemporaryDirectory() as folder:
            log = os.path.join(folder, "gametest-main.log")
            baseline = os.path.join(folder, "bench-baseline.json")
            history = os.path.join(folder, "bench.jsonl")
            with open(log, "w") as handle:
                handle.write(text)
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

    def test_a_machine_whose_baseline_lacks_the_parked_case_is_compared_on_the_rest_and_told_so_for_it(self):
        status, out, written = self.report("fast", "--record", text=SAMPLE + PARKED)
        self.assertEqual(status, 0)
        self.assertIn("(fast's baseline)", out)
        self.assertIn("bench rocks     40 ships  1080 blocks | tick 3.10 (1.00)", out)
        self.assertIn("bench parked     8 ships 13816 blocks | tick 1.24 | physics 0.21 | layer 0.050 | held 0.154  (no baseline)", out)
        self.assertIn("3 cases added to the history", out)
        self.assertEqual(json.loads(next(line for line in written if '"parked"' in line))["held_mean"], 0.1537)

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
