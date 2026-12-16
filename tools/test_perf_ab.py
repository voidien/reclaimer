#!/usr/bin/env python3
"""tools/perf_ab.py, the summary of tools/perf-ab.sh: the ABBA order, the verdict that says faster or slower only clear of the spread,
the bimodal flag (on the 43-ship case's real numbers of 2026-12-15), and a run folder of made-up bench logs and sweep tables read through
bench_report.py's and perf_diff.py's own parsers; and --from-history, the bench half from a made-up bench history (runs grouped by time
and commit, dirty runs and other machines left out, a side with too few runs named, a run folder's sweeps beside it).

    python3 tools/test_perf_ab.py
"""
import io
import json
import os
import subprocess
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


HERE = os.path.dirname(os.path.abspath(__file__))
BEFORE = 'aaaaaaaaaa' + '1' * 30
AFTER = 'bbbbbbbbbb' + '2' * 30


def history_row(when, sha, tick, case='all', machine='omen', dirty=False):
    return json.dumps({'time': when, 'sha': sha[:10], 'branch': 'HEAD', 'dirty': dirty, 'machine': machine, 'case': case, 'ships': 43,
                       'blocks': 7165, 'tick_mean': tick, 'physics_mean': 1.0, 'layer_mean': 0.1})


def write_history(path, rows):
    with open(path, 'w', encoding='utf-8') as f:
        f.write('\n'.join(rows) + '\nnot json\n')


class FromHistoryTest(unittest.TestCase):
    def test_runs_by_time_and_commit(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'h.jsonl')
            write_history(path, [history_row('t1', BEFORE, 2.0), history_row('t1', BEFORE, 0.5, case='quiet'),
                                 history_row('t2', BEFORE, 2.1), history_row('t3', BEFORE, 9.0, dirty=True),
                                 history_row('t4', BEFORE, 9.0, machine='t14'), history_row('t5', AFTER, 9.0)])
            runs, dropped = perf_ab.history_runs(path, 'omen', BEFORE)
            self.assertEqual([when for when, _ in runs], ['t1', 't2'])
            self.assertEqual(runs[0][1]['quiet']['tick_mean'], 0.5)
            self.assertEqual(runs[0][1]['all']['tick_mean'], 2.0)
            self.assertEqual(dropped, 1)
            runs, dropped = perf_ab.history_runs(path, 'omen', BEFORE, dirty=True)
            self.assertEqual(len(runs), 3)
            self.assertEqual(dropped, 0)
            self.assertEqual(perf_ab.history_runs(path, 'omen', 'c' * 40), ([], 0))

    def test_table_and_too_few_runs(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'h.jsonl')
            write_history(path, [history_row('t%d' % n, BEFORE, tick) for n, tick in enumerate((2.0, 2.1, 2.2))]
                          + [history_row('u1', AFTER, 1.5), history_row('u2', AFTER, 9.0, dirty=True)])
            lines = perf_ab.from_history(path, 'omen', (BEFORE, AFTER))
            self.assertTrue(lines[0].startswith('before aaaaaaaaaa: 3 bench runs in the history on omen (t0 to t2)'), lines[0])
            self.assertIn('after bbbbbbbbbb: 1 bench run in the history on omen (u1 to u1), 1 dirty left out', lines[1])
            self.assertIn('too few runs to compare', lines[2])
            self.assertIn('tools/bench.sh in a clean worktree at bbbbbbbbbb', lines[2])
            self.assertFalse(any('too few runs to compare' in line for line in lines[:1]))
            tick = next(line for line in lines if line.startswith('all tick'))
            self.assertIn('too few runs', tick)
            write_history(path, [history_row('t%d' % n, BEFORE, tick) for n, tick in enumerate((2.0, 2.1, 2.2))]
                          + [history_row('u%d' % n, AFTER, tick) for n, tick in enumerate((1.5, 1.6, 1.7))])
            lines = perf_ab.from_history(path, 'omen', (BEFORE, AFTER))
            self.assertFalse(any('too few runs' in line for line in lines), lines)
            self.assertIn('3 runs before, 3 after', '\n'.join(lines))
            tick = next(line for line in lines if line.startswith('all tick'))
            self.assertIn('faster (1 in 20 by chance)', tick)

    def test_sweeps_from_a_run_folder(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'h.jsonl')
            write_history(path, [history_row('t%d' % n, sha, 2.0 + n / 10) for n in range(2) for sha in (BEFORE, AFTER)])
            out = os.path.join(tmp, 'out')
            for side in perf_ab.SIDES:
                for n in (1, 2):
                    sweep = os.path.join(out, side, 'sweep-%d' % n)
                    os.makedirs(sweep)
                    with open(os.path.join(sweep, 'perf_holo.txt'), 'w', encoding='utf-8') as f:
                        f.write(sweep_table(3.0 + n / 10, 300.0))
                # A bench log in the folder is not read: the bench half is the history's.
                with open(os.path.join(out, side, 'bench-1.log'), 'w', encoding='utf-8') as f:
                    f.write(bench_log(50.0))
            text = '\n'.join(perf_ab.from_history(path, 'omen', (BEFORE, AFTER), out=out))
            self.assertIn('Server ticks (tools/bench.sh), 2 runs before, 2 after', text)
            self.assertIn('Frames (perf-sweep.sh), 2 runs before, 2 after', text)
            self.assertNotIn('50.000', text)

    def test_main_resolves_refs(self):
        head = subprocess.run(['git', 'rev-parse', 'HEAD', 'HEAD~1'], capture_output=True, text=True, cwd=HERE).stdout.split()
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'h.jsonl')
            write_history(path, [history_row('t%d' % n, sha, 2.0) for n in range(2) for sha in head])
            old = os.environ.get('VR_BENCH_HISTORY')
            os.environ['VR_BENCH_HISTORY'] = path
            try:
                buffer = io.StringIO()
                with redirect_stdout(buffer):
                    self.assertEqual(perf_ab.main(['--from-history', '--machine', 'omen', 'HEAD~1', 'HEAD']), 0)
                self.assertIn('before %s: 2 bench runs' % head[1][:10], buffer.getvalue())
                self.assertIn('all tick ms', buffer.getvalue())
                with redirect_stdout(io.StringIO()):
                    self.assertEqual(perf_ab.main(['--from-history', '--machine', 'omen', 'HEAD', 'HEAD']), 2)
                    self.assertEqual(perf_ab.main(['--from-history', '--machine', 'omen', 'no-such-ref-x', 'HEAD']), 2)
            finally:
                if old is None:
                    del os.environ['VR_BENCH_HISTORY']
                else:
                    os.environ['VR_BENCH_HISTORY'] = old

    def test_perf_ab_sh_refuses_bench_only(self):
        done = subprocess.run([os.path.join(HERE, 'perf-ab.sh'), '--from-history', '--bench-only', 'a', 'b'], capture_output=True,
                              text=True, env=dict(os.environ, VR_HEAVY_HELD='1'))  # never queues a hold, even broken
        self.assertEqual(done.returncode, 2)
        self.assertIn('the bench comes from the history', done.stderr)


def stress_table(stage, builds=None, uploads=None, draw=1.2):
    """A /vrclient framecost table with the AR stage (none when stage is None) and, when given, its builds and uploads (mean, worst)."""
    lines = ["Frame cost over 300 frames (60.0 a second): the whole frame 16.67 ms mean, 19.33 ms worst; the game's drawing of it %.2f ms "
             "mean, 3.00 ms worst; ours 307.2 µs mean" % draw,
             '  render/SpaceSpecksRenderer stage: 73.9 µs mean, 287.6 µs worst, 13.00 calls a frame, 0.44% of the frame']
    for name, value in (('stage', stage), ('builds in stage', builds), ('uploads in stage', uploads)):
        if value is not None:
            lines.append('  render/ar/ArRenderer %s: %.1f µs mean, %.1f µs worst, 1.00 calls a frame, 0.25%% of the frame' % (name, *value))
    return '\n'.join(lines) + '\n'


class StressTest(unittest.TestCase):
    def test_paths_of_a_table(self):
        paths = perf_ab.stress_paths(stress_table((40.9, 174.3), (9.2, 122.1)) + '  slow/Thing tick: 1.50 ms mean, 2.00 ms worst, x\n')
        self.assertEqual(paths['render/ar/ArRenderer stage'], (40.9, 174.3))
        self.assertEqual(paths['slow/Thing tick'], (1500.0, 2000.0))
        self.assertEqual(paths[perf_ab.DRAWING], (1.2, 3.0))
        self.assertIsNone(perf_ab.stress_paths('BUILD FAILED\n'))

    def test_a_stress_run_folder(self):
        with tempfile.TemporaryDirectory() as out:
            # The 2026-12-16 AR instancing runs, moving case: the stage about halved, the builds and uploads mostly gone.
            runs = {'before': [((81.6, 501.3), (54.1, 436.2), (24.3, 163.9)), ((81.6, 443.7), (53.1, 387.8), (24.2, 151.5))],
                    'after': [((40.9, 174.3), (9.2, 122.1), (1.5, 20.7)), ((39.6, 225.2), (9.2, 163.5), (1.6, 23.2))]}
            for side, cases in runs.items():
                for n, (stage, builds, uploads) in enumerate(cases, 1):
                    folder = os.path.join(out, side, 'stress-%d' % n)
                    os.makedirs(folder)
                    with open(os.path.join(folder, 'moving-frame.txt'), 'w', encoding='utf-8') as f:
                        f.write(stress_table(stage, builds, uploads))
                    with open(os.path.join(folder, 'tris-frame.txt'), 'w', encoding='utf-8') as f:
                        f.write(stress_table((25.0 + n, 50.0)))
                with open(os.path.join(out, side, 'stress-%d.log' % (len(cases) + 1)), 'w', encoding='utf-8') as f:
                    f.write('a log beside the folders is no run\n')
            # A case that drew nothing (no AR stage in its frames) is left out of its run, not read as 0.
            with open(os.path.join(out, 'after', 'stress-2', 'shapes-frame.txt'), 'w', encoding='utf-8') as f:
                f.write(stress_table(None))
            # A run where every case drew nothing is no run at all.
            os.makedirs(os.path.join(out, 'after', 'stress-3'))
            with open(os.path.join(out, 'after', 'stress-3', 'moving-frame.txt'), 'w', encoding='utf-8') as f:
                f.write(stress_table(None))
            lines = perf_ab.report(perf_ab.collect(out))
            self.assertIn('2 runs before, 2 after', lines[0])
            row = {line.split(' µs ')[0].split(' ms ')[0]: line for line in lines[1:-1]}
            self.assertIn('-41.3 µs (-51%)', row['moving AR stage mean'])
            self.assertIn('faster (1 in 6 by chance)', row['moving AR stage mean'])
            self.assertIn('faster (1 in 6 by chance)', row['moving AR uploads worst'])
            self.assertIn('within noise', row['moving drawing mean'])
            self.assertIn('tris AR stage mean', row)
            self.assertNotIn('tris AR builds mean', row, 'builds that ran in no frame on either side are no row')
            self.assertFalse([name for name in row if name.startswith('shapes')], 'a case that drew nothing is not measured')
            self.assertEqual(len(row), 12, 'moving: drawing and 3 AR paths; tris: drawing and the stage; mean and worst each')

    def test_perf_ab_sh_stress_refusals(self):
        env = dict(os.environ, VR_HEAVY_HELD='1')  # never queues a hold, even broken
        for args, said in ((['--stress', '--bench-only'], 'runs only the display stress'),
                           (['--stress', '--scenes', 'x'], 'runs only the display stress'),
                           (['--cases', 'tris'], '--cases goes with --stress'),
                           (['--stress', '--cases', 'tris,lots'], 'no case lots')):
            done = subprocess.run([os.path.join(HERE, 'perf-ab.sh')] + args + ['a', 'b'], capture_output=True, text=True, env=env)
            self.assertEqual(done.returncode, 2, args)
            self.assertIn(said, done.stderr, args)

    def test_display_stress_never_plays_its_source(self):
        script = os.path.join(HERE, 'client-test', 'display-stress.sh')
        with tempfile.TemporaryDirectory() as checkout:
            os.makedirs(os.path.join(checkout, 'tools', 'client-test'))
            quick = os.path.join(checkout, 'tools', 'client-test', 'quick.sh')
            with open(quick, 'w', encoding='utf-8') as f:
                f.write('#!/bin/sh\necho started >> "$(dirname "$0")/ran"\n')
            os.chmod(quick, 0o755)
            copy = os.path.join(checkout, 'run', 'saves', 'vrstress')
            os.makedirs(copy)
            done = subprocess.run([script, checkout, os.path.join(checkout, 'out')], capture_output=True, text=True,
                                  env=dict(os.environ, VR_STRESS_SAVE=copy))
            self.assertEqual(done.returncode, 2)
            self.assertIn('is the copy itself', done.stderr)
            self.assertTrue(os.path.isdir(copy), 'the world named as the source is never deleted')
            self.assertFalse(os.path.exists(os.path.join(checkout, 'tools', 'client-test', 'ran')), 'no client started')
            done = subprocess.run([script, '--cases', 'tris,lots', checkout, os.path.join(checkout, 'out')], capture_output=True, text=True)
            self.assertEqual(done.returncode, 2)
            self.assertIn('no case lots', done.stderr)


if __name__ == '__main__':
    unittest.main()
