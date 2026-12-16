#!/usr/bin/env python3
"""tools/perf_ab.py, the summary of tools/perf-ab.sh: the ABBA order, the verdict that says faster or slower only clear of the spread,
the bimodal flag (on the 43-ship case's real numbers of 2026-12-15), and a run folder of made-up bench logs and sweep tables read through
bench_report.py's and perf_diff.py's own parsers.

    python3 tools/test_perf_ab.py
"""
import io
import os
import sys
import tempfile
import unittest
from contextlib import redirect_stdout

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import perf_ab  # noqa: E402

# The `all` case, tick ms, 7 runs each side (perf-1215/RESULTS.md): after reads ~2.0 or ~2.4, never between.
BASE = [1.96, 2.11, 1.91, 2.10, 1.96, 2.01, 1.96]
NOW = [2.41, 2.02, 2.41, 2.02, 2.02, 2.00, 2.34]


def bench_log(tick):
    return ('[12:00:00] BENCH all: Ships loaded: 43, 7165 blocks in all\n'
            '[12:00:01] BENCH all: Ship cost over the last 200 ticks: tick %.2f ms mean, 3.00 max; Sable physics 1.00 ms mean, 2.00 max; '
            'the ship layer 0.100 ms mean\n' % tick)


def sweep_table(draw, ours):
    return ("Frame cost over 120 frames (x): the whole frame 8.40 ms mean, 9.00 ms worst; the game's drawing of it %.2f ms mean, "
            "4.00 ms worst; ours %.1f µs mean\n  BodyRenderer: 10.0 µs mean, 20.0 µs worst, 1.00 calls a frame, x\n" % (draw, ours))


class PerfAbTest(unittest.TestCase):
    def test_order_is_abba(self):
        self.assertEqual(perf_ab.order(3), ['before', 'after', 'after', 'before', 'before', 'after'])
        self.assertEqual(perf_ab.order(4).count('before'), 4)

    def test_verdict_only_clear_of_the_spread(self):
        self.assertEqual(perf_ab.verdict([2.0, 2.1, 2.2], [1.7, 1.8, 1.9]), 'faster (1 in 20 by chance)')
        self.assertEqual(perf_ab.verdict([2.0, 2.1, 2.2], [2.3, 2.4]), 'slower (1 in 10 by chance)')
        self.assertEqual(perf_ab.verdict([2.0, 2.1, 2.2], [1.8, 2.05]), 'within noise')
        self.assertEqual(perf_ab.verdict(BASE, NOW), 'within noise')
        self.assertEqual(perf_ab.verdict([2.0], [3.0]), 'too few runs')

    def test_chance_of_a_clean_split(self):
        self.assertAlmostEqual(perf_ab.chance([0] * 3, [0] * 3), 1 / 20)
        self.assertAlmostEqual(perf_ab.chance([0] * 5, [0] * 5), 1 / 252)

    def test_bimodal_on_the_real_runs(self):
        self.assertTrue(perf_ab.bimodal(NOW))
        self.assertFalse(perf_ab.bimodal(BASE))
        self.assertFalse(perf_ab.bimodal([2.0, 2.0, 2.0, 3.0]), 'one outlier is not a second mode')
        self.assertFalse(perf_ab.bimodal([1.000, 1.001, 1.010, 1.011]), 'a gap under 3% of the mean is not')
        self.assertFalse(perf_ab.bimodal([1.0, 2.0, 3.0]), 'three runs never are')

    def test_spread(self):
        mean, low, high, sd = perf_ab.spread([1.0, 2.0, 3.0])
        self.assertEqual((mean, low, high, sd), (2.0, 1.0, 3.0, 1.0))
        self.assertEqual(perf_ab.spread([4.0])[3], 0.0)

    def test_row(self):
        line = perf_ab.row('all tick', 'ms', BASE, NOW)
        self.assertIn('2.001 (1.910-2.110', line)
        self.assertIn('within noise', line)
        self.assertIn('bimodal: after', line)
        self.assertIn('not measured after', perf_ab.row('x', 'ms', [1.0], []))

    def test_a_run_folder(self):
        with tempfile.TemporaryDirectory() as out:
            for side, ticks, draws in (('before', (2.0, 2.1), (3.0, 3.1)), ('after', (1.5, 1.6), (3.05, 3.02))):
                os.makedirs(os.path.join(out, side))
                for n, (tick, draw) in enumerate(zip(ticks, draws), 1):
                    with open(os.path.join(out, side, 'bench-%d.log' % n), 'w', encoding='utf-8') as f:
                        f.write(bench_log(tick))
                    sweep = os.path.join(out, side, 'sweep-%d' % n)
                    os.makedirs(sweep)
                    with open(os.path.join(sweep, 'perf_holo.txt'), 'w', encoding='utf-8') as f:
                        f.write(sweep_table(draw, 300.0 + n))
            # A failed run leaves a log with no numbers: it is not counted.
            with open(os.path.join(out, 'after', 'bench-3.log'), 'w', encoding='utf-8') as f:
                f.write('BUILD FAILED\n')
            lines = perf_ab.report(perf_ab.collect(out))
            text = '\n'.join(lines)
            self.assertIn('2 runs before, 2 after', lines[0])
            tick = next(line for line in lines if line.startswith('all tick'))
            self.assertIn('faster (1 in 6 by chance)', tick)
            self.assertEqual(lines[-1], '1 of 5 rows read faster or slower; chance alone makes about 1.7 of them so: a lone one is a reason '
                             'to run more, not a finding')
            draw = next(line for line in lines if line.startswith('perf_holo drawing'))
            self.assertIn('within noise', draw)
            self.assertIn('perf_holo ours', text)
            buffer = io.StringIO()
            with redirect_stdout(buffer):
                self.assertEqual(perf_ab.main([out]), 0)

    def test_nothing_measured(self):
        with tempfile.TemporaryDirectory() as out:
            buffer = io.StringIO()
            with redirect_stdout(buffer):
                self.assertEqual(perf_ab.main([out]), 2)
            self.assertIn('nothing measured', buffer.getvalue())


if __name__ == '__main__':
    unittest.main()
