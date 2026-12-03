#!/usr/bin/env python3
"""The test client does not start beside a heavy job (i180): `tools/client-test/quick.sh idle`, which `start` and `window` ask first.

A client started beside a verify, a GameTest run or the full CI ran the machine out of memory (docs/machine.md). tools/heavy.sh runs one heavy job
at a time through a lock; quick.sh now refuses to start the game while that lock is held. VR_HEAVY_LOCK moves the lock, so this test holds its own
and never depends on what the machine is doing.

    python3 tools/test_quick_idle.py
"""
import fcntl
import os
import re
import subprocess
import tempfile
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')


def idle(lock, **extra):
    env = {k: v for k, v in os.environ.items() if k not in ('VR_HEAVY_HELD', 'VR_CLIENT_ANYWAY', 'VR_HEAVY_JOBLOG', 'VR_HEAVY_JOBLOG_LINES')}
    env.update(VR_HEAVY_LOCK=lock, **extra)
    return subprocess.run(['bash', QUICK, 'idle'], env=env, capture_output=True, text=True, timeout=60)


def body_of(command):
    """The lines of one `command)` case in quick.sh."""
    with open(QUICK) as script:
        source = script.read()
    body = re.search(r'(?m)^%s\)\n(.*?)^    ;;' % command, source, re.S)
    assert body is not None, command + ') is not in quick.sh'
    return body.group(1)


class QuickIdle(unittest.TestCase):
    def test_a_free_lock_is_idle(self):
        with tempfile.TemporaryDirectory() as folder:
            result = idle(os.path.join(folder, 'heavy.lock'))
            self.assertEqual(result.returncode, 0, result.stderr)

    def test_a_held_lock_refuses_and_a_released_one_does_not(self):
        with tempfile.TemporaryDirectory() as folder:
            lock = os.path.join(folder, 'heavy.lock')
            with open(lock, 'w') as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                result = idle(lock)
                self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
                self.assertIn('heavy job', result.stderr)
            self.assertEqual(idle(lock).returncode, 0)

    def test_a_start_inside_heavy_sh_holds_the_lock_itself_and_goes_ahead(self):
        # tools/heavy.sh sets VR_HEAVY_HELD=1 for its command, which holds the lock: the client must not refuse its own caller.
        with tempfile.TemporaryDirectory() as folder:
            lock = os.path.join(folder, 'heavy.lock')
            with open(lock, 'w') as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                result = idle(lock, VR_HEAVY_HELD='1')
                self.assertEqual(result.returncode, 0, result.stderr)

    def test_the_owner_can_start_one_beside_a_job_anyway(self):
        with tempfile.TemporaryDirectory() as folder:
            lock = os.path.join(folder, 'heavy.lock')
            with open(lock, 'w') as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                result = idle(lock, VR_CLIENT_ANYWAY='1')
                self.assertEqual(result.returncode, 0, result.stderr)

    def test_the_refusal_says_how_to_go_ahead(self):
        with tempfile.TemporaryDirectory() as folder:
            lock = os.path.join(folder, 'heavy.lock')
            with open(lock, 'w') as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                self.assertIn('VR_CLIENT_ANYWAY', idle(lock).stderr)

    def test_start_and_window_ask_before_they_compile_or_run_anything(self):
        for command in ('start', 'window'):
            body = body_of(command)
            self.assertIn('idle || exit 1', body, command + ' starts the game without asking whether a heavy job runs')
            self.assertLess(body.index('idle || exit 1'), body.index('./gradlew'), command + ' compiles before it asks whether a heavy job runs')


if __name__ == '__main__':
    unittest.main()
