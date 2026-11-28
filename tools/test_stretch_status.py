#!/usr/bin/env python3
"""tools/stretch-status.sh, a fresh conversation's first command (b1116-tools): it prints main, the CI line and count, every
worktree and the heavy lock, and says when the lock is held. It holds its own lock file (VR_HEAVY_LOCK) and skips the fetch.
It also shows this machine's last full CI from tools/ci-local.sh's build/ci-last.txt (p1116-ci-result-file), read here from a
CI worktree of its own (VR_CI_WORKTREE): none, a result, a run going, and one cut off.

    python3 tools/test_stretch_status.py
"""
import fcntl
import os
import subprocess
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'stretch-status.sh')


def status(lock, ci_tree=None):
    env = dict(os.environ, VR_HEAVY_LOCK=lock, VR_STATUS_NO_FETCH='1')
    if ci_tree is not None:
        env['VR_CI_WORKTREE'] = ci_tree
    return subprocess.run(['bash', SCRIPT], env=env, capture_output=True, text=True, timeout=120).stdout


def ci_here(out):
    return [line for line in out.splitlines() if line.startswith('CI here: ')]


def ci_tree_with(last):
    tree = tempfile.mkdtemp()
    os.makedirs(os.path.join(tree, 'build'))
    if last is not None:
        with open(os.path.join(tree, 'build', 'ci-last.txt'), 'w') as f:
            f.write(last + '\n')
    return tree


class StretchStatus(unittest.TestCase):
    def test_it_names_main_the_count_and_this_worktree(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name)
        self.assertRegex(out, r'(?m)^main:   [0-9a-f]{7,} ')
        self.assertRegex(out, r'(?m)^CI:     .*\| Full CI: (not due|due soon|due now): ')
        here = os.path.basename(subprocess.run(['git', 'rev-parse', '--show-toplevel'], cwd=os.path.dirname(SCRIPT),
                                               capture_output=True, text=True).stdout.strip())
        self.assertRegex(out, r'(?m)^  %s ' % here)
        self.assertIn('lock:   free', out)

    def test_a_held_lock_says_so(self):
        with tempfile.NamedTemporaryFile() as lock:
            with open(lock.name) as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                out = status(lock.name)
        self.assertIn('lock:   HELD', out)


class LastFullCi(unittest.TestCase):
    def test_no_run_recorded_says_so(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name, ci_tree_with(None))
        self.assertEqual(len(ci_here(out)), 1, out)
        self.assertIn('no run recorded', ci_here(out)[0])

    def test_a_result_is_shown_as_written(self):
        last = 'red on 836b997bd in 2680 s, from 2026-11-16 21:50; failed: gametests'
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name, ci_tree_with(last))
        self.assertEqual(ci_here(out), ['CI here: ' + last])

    def test_a_run_holding_its_lock_is_running(self):
        tree = ci_tree_with('running on 836b997bd since 2026-11-16 21:50')
        with tempfile.NamedTemporaryFile() as lock, open(os.path.join(tree, 'build', 'ci.lock'), 'w') as held:
            fcntl.flock(held, fcntl.LOCK_EX)
            out = status(lock.name, tree)
        self.assertEqual(ci_here(out), ['CI here: running on 836b997bd since 2026-11-16 21:50'])

    def test_a_run_whose_lock_is_free_was_cut_off(self):
        tree = ci_tree_with('running on 836b997bd since 2026-11-16 21:50')
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name, tree)
        self.assertEqual(ci_here(out), ['CI here: stopped before its result (on 836b997bd since 2026-11-16 21:50)'])


if __name__ == '__main__':
    unittest.main()
