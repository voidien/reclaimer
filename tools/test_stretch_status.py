#!/usr/bin/env python3
"""tools/stretch-status.sh, a fresh conversation's first command (b1116-tools): it prints main, the CI line and count, every
worktree and the heavy lock, and says when the lock is held. It holds its own lock file (VR_HEAVY_LOCK) and skips the fetch.

    python3 tools/test_stretch_status.py
"""
import fcntl
import os
import subprocess
import tempfile
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'stretch-status.sh')


def status(lock):
    env = dict(os.environ, VR_HEAVY_LOCK=lock, VR_STATUS_NO_FETCH='1')
    return subprocess.run(['bash', SCRIPT], env=env, capture_output=True, text=True, timeout=120).stdout


class StretchStatus(unittest.TestCase):
    def test_it_names_main_the_count_and_this_worktree(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name)
        self.assertRegex(out, r'(?m)^main:   [0-9a-f]{7,} ')
        self.assertRegex(out, r'(?m)^CI:     .*Code merges since: \d+')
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


if __name__ == '__main__':
    unittest.main()
