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
        env = {'VR_AB_QUICK': os.path.join(self.root, 'quick.sh'), 'VR_AB_SWEEP': os.path.join(self.root, 'sweep.sh')}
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


if __name__ == '__main__':
    unittest.main()
