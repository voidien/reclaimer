#!/usr/bin/env python3
"""tools/client-test/ab_swap.py, a perf PR's before and after in one test client (idea n1202b-framecost-ab-swap-script).

It runs in a scratch git repository with stand-ins for quick.sh and perf-sweep.sh (VR_AB_QUICK, VR_AB_SWEEP): the stand-in swap logs
which code it swapped in, and refuses old code marked as another shape; the stand-in sweep writes a frame-cost table whose cost is the
number in the Java file the game would be running, so no game is needed.

    python3 tools/test_ab_swap.py
"""
import contextlib
import io
import os
import subprocess
import sys
import tempfile
import unittest
import unittest.mock

TOOLS = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(TOOLS, 'client-test'))
import ab_swap  # noqa: E402

A = 'src/main/java/com/x/A.java'
B = 'src/main/java/com/x/B.java'
QUICK = """#!/bin/bash
if [ "$1" = framecost ]; then
    # The stand-in game's table: its whole frame and its own row cost what A's code says.
    n=$(grep -o 'cost [0-9]*' src/main/java/com/x/A.java | cut -d' ' -f2)
    echo "$2" >> frames.log
    mkdir -p "$(dirname "$3")"
    { echo "Frame cost over $2 frames (60.0 a second): the whole frame $((n / 10)).50 ms mean, 30.00 ms worst; the game's drawing of it \
5.00 ms mean, 6.00 ms worst; ours $n.0 µs mean (1.00% of the frame), 900.0 µs worst, in 2 paths"
      echo "  render/A: $n.0 µs mean, $((n * 3)).0 µs worst, 1.00 calls a frame, 1% of the frame"
      echo "  render/Other: 5.0 µs mean, 9.0 µs worst, 1.00 calls a frame, 0.1% of the frame"; } > "$3"
    exit 0
fi
[ "$1" = swap ] || exit 2
if grep -q SHAPE src/main/java/com/x/A.java; then echo "a method was added: restart the game"; exit 1; fi
grep -o 'cost [0-9]*' src/main/java/com/x/A.java >> swaps.log
"""
SWEEP = """#!/bin/bash
[ "$1" = --scenes ] || exit 2
n=$(grep -o 'cost [0-9]*' src/main/java/com/x/A.java | cut -d' ' -f2)
mkdir -p build/perf-sweep/last
{ echo "Frame cost over 120 frames"; echo "  render/Thing: $n.0 µs mean, $((n * 3)).0 µs worst, 1.00 calls a frame, 1% of the frame"
  echo "  render/Other: 5.0 µs mean, 9.0 µs worst, 1.00 calls a frame, 0.1% of the frame"; } > "build/perf-sweep/last/$2.txt"
"""


class AbSwap(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = tmp.name
        run = lambda *a: subprocess.run(a, cwd=self.root, check=True, capture_output=True)
        run('git', 'init', '-q', '-b', 'main')
        os.makedirs(os.path.join(self.root, 'src/main/java/com/x'))
        self.write(A, 'class A { int cost 100; }\n')
        self.write('src/main/java/com/x/Gone.java', 'class Gone {}\n')
        run('git', 'add', '-A')
        run('git', '-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '-m', 'base')
        # A base whose A has another shape than the branch's.
        run('git', 'checkout', '-q', '-b', 'shaped')
        self.write(A, 'class A { int cost 100; void SHAPE() {} }\n')
        run('git', '-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '-am', 'shape')
        run('git', 'checkout', '-q', 'main')
        run('git', 'checkout', '-q', '-b', 'branch')
        self.write(B, 'class B {}\n')
        run('git', 'add', B)
        run('git', '-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '-m', 'a new class')
        # The branch's A is uncommitted, as a perf change being measured often is.
        self.write(A, 'class A { int cost 40; }\n')
        for name, text in (('quick.sh', QUICK), ('sweep.sh', SWEEP)):
            path = os.path.join(self.root, name)
            self.write(name, text)
            os.chmod(path, 0o755)
        env = {'VR_AB_QUICK': os.path.join(self.root, 'quick.sh'), 'VR_AB_SWEEP': os.path.join(self.root, 'sweep.sh'),
               'VR_AB_SETTLE': '0'}
        patcher = unittest.mock.patch.dict(os.environ, env)
        patcher.start()
        self.addCleanup(patcher.stop)

    def write(self, path, text):
        with open(os.path.join(self.root, path), 'w') as f:
            f.write(text)

    def read(self, path):
        with open(os.path.join(self.root, path)) as f:
            return f.read()

    def run_main(self, args):
        said, err = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(said), contextlib.redirect_stderr(err):
            status = ab_swap.main(args, self.root)
        return status, said.getvalue() + err.getvalue()

    def test_rounds_alternate_and_the_medians_compare_old_and_new(self):
        status, said = self.run_main(['perf_x', 'Thing', '--rounds', '3', '--base', 'main', '--jitter', '0'])
        self.assertEqual(0, status, said)
        # old first, then new first, then old first; and the branch's code swapped in at the end.
        self.assertEqual(['cost 100', 'cost 40', 'cost 40', 'cost 100', 'cost 100', 'cost 40', 'cost 40'], self.read('swaps.log').split('\n')[:-1])
        self.assertIn('round 1, old:\n  render/Thing: 100.0 µs mean, 300.0 µs worst', said)
        self.assertIn('round 2, new:\n  render/Thing: 40.0 µs mean, 120.0 µs worst', said)
        self.assertNotIn('render/Other', said)
        self.assertIn('render/Thing: old 100.0 µs mean, 300.0 µs worst (3 rounds); new 40.0 µs mean, 120.0 µs worst (3 rounds), mean -60%', said)
        self.assertIn('1 new file(s) stay: ' + B, said)
        self.assertEqual('class A { int cost 40; }\n', self.read(A))
        self.assertEqual('class B {}\n', self.read(B))

    def test_too_few_rounds_for_a_verdict_are_said_before_the_run(self):
        # framecost-ab's own try: two rounds a side, a row 18% lower in every round, still read as noise (n1218h-idea-ab-few-rounds).
        status, said = self.run_main(['perf_x', 'Thing', '--rounds', '3', '--base', 'main', '--jitter', '0'])
        self.assertEqual(0, status, said)
        self.assertIn('3 round(s) a side is too few for a verdict', said)
        status, said = self.run_main(['perf_x', 'Thing', '--rounds', '4', '--base', 'main', '--jitter', '0'])
        self.assertEqual(0, status, said)
        self.assertNotIn('too few for a verdict', said)

    def test_old_code_of_another_shape_is_refused_and_the_files_put_back(self):
        status, said = self.run_main(['perf_x', 'Thing', '--base', 'shaped', '--jitter', '0'])
        self.assertEqual(1, status)
        self.assertIn('`quick.sh swap` to the old code failed:\na method was added: restart the game', said)
        self.assertEqual('class A { int cost 40; }\n', self.read(A))
        self.assertNotIn('medians:', said)

    def test_a_file_this_checkout_deleted_is_refused_before_any_swap(self):
        os.remove(os.path.join(self.root, 'src/main/java/com/x/Gone.java'))
        status, said = self.run_main(['perf_x', 'Thing', '--base', 'main', '--jitter', '0'])
        self.assertEqual(2, status)
        self.assertIn('deleted src/main/java/com/x/Gone.java', said)
        self.assertFalse(os.path.exists(os.path.join(self.root, 'swaps.log')))

    def test_nothing_to_swap_and_bad_arguments_are_refused(self):
        self.write(A, 'class A { int cost 100; }\n')
        self.assertEqual(2, self.run_main(['perf_x', 'Thing', '--base', 'main'])[0])
        self.assertEqual(2, self.run_main(['perf_x', 'Thing', '--rounds', '0'])[0])
        self.assertEqual(2, self.run_main(['perf_x', '(unclosed'])[0])
        self.assertEqual(2, self.run_main(['perf_x'])[0])
        self.assertEqual(2, self.run_main(['perf_x', 'Thing', '--jitter', 'some'])[0])

    def test_rows_read_the_table_s_lines_by_the_pattern(self):
        table = ('Frame cost over 120 frames: the whole frame 16.66 ms mean\n'
                 '  hold/HeldClient tick: 32.7 µs mean, 137.5 µs worst, 0.33 calls a frame, 0.29% of the frame\n'
                 '  render/body/BodyRenderer: 696.6 µs mean, 894.0 µs worst, 7.00 calls a frame, 4.18% of the frame\n')
        self.assertEqual([('hold/HeldClient tick', 32.7, 137.5)], [r[:3] for r in ab_swap.rows(table, 'HeldClient tick')])
        self.assertEqual(2, len(ab_swap.rows(table, 'HeldClient|BodyRenderer:')))


    def test_here_measures_one_file_where_the_player_stands(self):
        # Gone.java is changed too, but only A is named: Gone keeps this checkout's text throughout and is never swapped.
        self.write('src/main/java/com/x/Gone.java', 'class Gone { int mine; }\n')
        status, said = self.run_main(['here', 'render/A:', '--file', A, '--base', 'main', '--rounds', '2', '--frames', '120',
                                      '--jitter', '0'])
        self.assertEqual(0, status, said)
        self.assertIn('1 file(s) swapped between main and this checkout: ' + A + '\n', said)
        self.assertIn('2 round(s) a side is too few for a verdict', said)
        self.assertEqual(['cost 100', 'cost 40', 'cost 40', 'cost 100', 'cost 40'], self.read('swaps.log').split('\n')[:-1])
        self.assertEqual(['120'] * 4, self.read('frames.log').split())
        self.assertEqual('class Gone { int mine; }\n', self.read('src/main/java/com/x/Gone.java'))
        self.assertEqual('class A { int cost 40; }\n', self.read(A))
        self.assertIn('round 1, old:\n  the whole frame 10.50 ms mean, 30.00 ms worst\n', said)
        self.assertNotIn('render/Other', said)
        self.assertIn("(the whole frame): old 10500.0 ± 0.0 µs, new 4500.0 ± 0.0 µs (2 and 2 rounds); new - old -6000.0 µs (-57.1%): "
                      'clear (no spread)', said)
        self.assertIn("(the game's drawing): old 5000.0 ± 0.0 µs, new 5000.0 ± 0.0 µs (2 and 2 rounds); new - old +0.0 µs (+0.0%): "
                      'no change', said)
        self.assertIn('(ours): old 100.0 ± 0.0 µs, new 40.0 ± 0.0 µs', said)
        self.assertIn('render/A: old 100.0 ± 0.0 µs, new 40.0 ± 0.0 µs', said)

    def test_a_named_file_this_checkout_did_not_change_is_refused(self):
        status, said = self.run_main(['here', 'A', '--file', 'src/main/java/com/x/Gone.java', '--base', 'main'])
        self.assertEqual(2, status)
        self.assertIn('Gone.java is no Java file under src/main/java that this checkout changed from main', said)
        self.assertEqual(2, self.run_main(['here', 'A', '--frames', '0'])[0])

    def test_ctrl_c_puts_the_file_back_and_swaps_it_in_again(self):
        def interrupt(seconds):
            raise KeyboardInterrupt
        with unittest.mock.patch.object(ab_swap.time, 'sleep', interrupt):
            with self.assertRaises(KeyboardInterrupt):
                self.run_main(['here', 'A', '--file', A, '--base', 'main'])
        self.assertEqual('class A { int cost 40; }\n', self.read(A))
        self.assertEqual(['cost 100', 'cost 40'], self.read('swaps.log').split('\n')[:-1])

    def test_compare_gives_the_mean_the_spread_and_the_verdict(self):
        # The four rounds a side holo-normal-once took by hand (2026-12-02): about 380 µs less against a spread of about 20.
        mo, so, mn, sn, diff, t, verdict = ab_swap.compare([3232, 3208, 3189, 3188], [2838, 2823, 2828, 2810])
        self.assertAlmostEqual(3204.25, mo)
        self.assertAlmostEqual(20.66, so, places=2)
        self.assertAlmostEqual(2824.75, mn)
        self.assertAlmostEqual(11.64, sn, places=2)
        self.assertAlmostEqual(-379.5, diff)
        self.assertAlmostEqual(-32.0, t, places=1)
        self.assertEqual('clear', verdict)
        # Overlapping rounds: t 0.71 against the bound of 4.30 for two degrees of freedom.
        self.assertEqual('within the noise', ab_swap.compare([10, 12], [11, 13])[6])
        # t 3.67 with four degrees of freedom is past 2.78: clear; t 3.00 with about one (one side's spread is all) is not past 12.71.
        self.assertAlmostEqual(3.67, ab_swap.compare([10, 11, 12], [13, 14, 15])[5], places=2)
        self.assertEqual('clear', ab_swap.compare([10, 11, 12], [13, 14, 15])[6])
        self.assertEqual('within the noise', ab_swap.compare([10, 30], [50, 50.0001])[6])
        self.assertEqual('too few rounds', ab_swap.compare([10], [20, 21])[6])
        self.assertEqual(4.30, ab_swap.bound(2.0))
        self.assertEqual(3.18, ab_swap.bound(3.9))
        self.assertEqual(2.04, ab_swap.bound(1000))

    def test_heading_reads_the_whole_frame_the_drawing_and_ours(self):
        table = ("Frame cost over 120 frames (118.4 a second): the whole frame 8.44 ms mean, 12.51 ms worst; the game's drawing of it "
                 '5.48 ms mean, 6.75 ms worst; ours 972.8 µs mean (11.52% of the frame), 1510.0 µs worst, in 40 paths\n'
                 '  render/X: 1.0 µs mean, 2.0 µs worst, 1.00 calls a frame, 0.01% of the frame\n')
        got = [r[:3] for r in ab_swap.heading(table)]
        self.assertEqual([('(the whole frame)', 8440.0, 12510.0), ("(the game's drawing)", 5480.0, 6750.0), ('(ours)', 972.8, 1510.0)],
                         [(p, round(m, 1), round(w, 1)) for p, m, w in got])


if __name__ == '__main__':
    unittest.main()
