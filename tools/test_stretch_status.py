#!/usr/bin/env python3
"""tools/stretch-status.sh, a fresh conversation's first command (b1116-tools): it prints main, the CI line and count, every
worktree and the heavy lock, and says when the lock is held, by which job, and which jobs wait (tools/heavy.sh --queue's lines). It holds its own lock file (VR_HEAVY_LOCK) and skips the fetch.
It also shows this machine's last full CI from tools/ci-local.sh's build/ci-last.txt (p1116-ci-result-file), read here from a
CI worktree of its own (VR_CI_WORKTREE): none, a result, a run going, and one cut off.

    python3 tools/test_stretch_status.py
"""
import fcntl
import json
import os
import queue
import re
import shutil
import subprocess
import tempfile
import threading
import time
import unittest

SCRIPT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'stretch-status.sh')


def status(lock, ci_tree=None, fault_file=None, proc_locks=None, summaries_tool=None, summaries_wait=None, count=False):
    env = {k: v for k, v in os.environ.items() if k not in ('VR_HEAVY_JOBLOG', 'VR_HEAVY_JOBLOG_LINES')}
    # The real collector takes seconds: a test that is not about the summaries line points it at no file.
    env.update(VR_HEAVY_LOCK=lock, VR_STATUS_NO_FETCH='1', VR_SUMMARIES_TOOL=summaries_tool or '/nonexistent/summaries.py')
    # So does the count of merges, more with each merge since the last full CI: 19 runs of it went past the CI job's 40 minutes on
    # 2026-12-23. Only the test of its line asks for it.
    if not count:
        env['VR_CI_DUE_TOOL'] = '/nonexistent/ci_due.py'
    if summaries_wait is not None:
        env['VR_SUMMARIES_WAIT'] = str(summaries_wait)
    if proc_locks is not None:
        env['VR_HEAVY_PROC_LOCKS'] = proc_locks
    if ci_tree is not None:
        env['VR_CI_WORKTREE'] = ci_tree
    if fault_file is not None:
        env['VR_FAULT_FILE'] = fault_file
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
            out = status(lock.name, count=True)
            self.assertIn(' | not counted', status(lock.name))
        self.assertRegex(out, r'(?m)^main:   [0-9a-f]{7,} ')
        self.assertRegex(out, r'(?m)^CI:     .*\| Full CI: (not due|due soon|due now|overdue): ')
        here = os.path.basename(subprocess.run(['git', 'rev-parse', '--show-toplevel'], cwd=os.path.dirname(SCRIPT),
                                               capture_output=True, text=True).stdout.strip())
        self.assertRegex(out, r'(?m)^  %s ' % here)
        self.assertIn('lock:   free', out)

    def test_it_shows_the_room_left_under_each_cap(self):
        # tools/progress_fold.py --room's line, after the CI lines (n1203s-i-cap-headroom); its own tests are in test_progress_fold.py.
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name)
        self.assertRegex(out, r'(?m)^room:   chars left: CLAUDE\.md \d+( LOW| OVER)?, HANDOFF\.md \d+( LOW| OVER)?, areas \([a-z_/]+\) '
                              r'\d+( LOW| OVER)?(, \d+ more areas? LOW or OVER)?, ideas \d+( LOW| OVER)?, pending \d+( LOW| OVER)?; the lists after folding \d+ note\(s\)$')
        lines = out.splitlines()
        self.assertTrue(lines[lines.index(next(line for line in lines if line.startswith('room:   chars left:'))) - 1].startswith('CI here: '))

    def test_a_held_lock_says_so(self):
        with tempfile.NamedTemporaryFile() as lock:
            with open(lock.name) as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                out = status(lock.name)
        self.assertIn('lock:   HELD', out)


class TheQueue(unittest.TestCase):
    """The lock's lines are tools/heavy.sh --queue's (n1201d-status-shows-queue): the holder by its process id, each waiting job and a
    count. Where --queue cannot tell (no table of locks), the old free-or-HELD line stands."""

    def test_an_empty_queue_says_no_job_waits(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name)
        self.assertRegex(out, r'(?m)^queue:  no jobs waiting$')

    def test_the_holder_is_named(self):
        with tempfile.NamedTemporaryFile() as lock:
            with open(lock.name) as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                out = status(lock.name)
        self.assertRegex(out, r'(?m)^lock:   HELD \(%s\) by pid %d ' % (re.escape(lock.name), os.getpid()))

    def test_a_waiting_job_is_listed(self):
        stand_in = subprocess.Popen(['bash', '-c', 'exec -a heavy-stand-in sleep 60'])
        with tempfile.NamedTemporaryFile() as lock:
            queue = lock.name + '.queue'
            try:
                os.makedirs(queue)
                open(os.path.join(queue, '1000000000000000001-%d' % stand_in.pid), 'w').close()
                out = status(lock.name)
            finally:
                stand_in.kill()
                stand_in.wait()
                shutil.rmtree(queue, ignore_errors=True)
        self.assertRegex(out, r'(?m)^queue:  oldest first ')
        self.assertRegex(out, r'(?m)^  1\. pid %d waiting, asked .* ago, in .*: heavy-stand-in 60$' % stand_in.pid)
        self.assertRegex(out, r'(?m)^total:  1 job waiting$')

    def test_with_no_table_the_old_line_stands(self):
        with tempfile.NamedTemporaryFile() as lock:
            with open(lock.name) as held:
                fcntl.flock(held, fcntl.LOCK_EX)
                out = status(lock.name, proc_locks='/nonexistent/locks')
        self.assertIn('lock:   HELD (%s): tools/heavy.sh jobs wait' % lock.name, out)
        self.assertNotIn('cannot tell', out)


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


class FaultInPlace(unittest.TestCase):
    """A worktree where tools/fault.py has a fault in is marked, and a banner names the files broken on purpose (n1129d-fault-marker).
    The backup is written here under a name of its own (VR_FAULT_FILE), so a real fault run's file is never touched."""

    def test_a_worktree_with_a_fault_in_is_marked_and_its_files_named(self):
        root = subprocess.run(['git', 'rev-parse', '--show-toplevel'], cwd=os.path.dirname(SCRIPT), capture_output=True, text=True).stdout.strip()
        name = '.fault-backup-test-%d.json' % os.getpid()
        path = os.path.join(root, name)
        with open(path, 'w') as f:
            json.dump([{'path': 'src/main/java/A.java', 'original': 'a', 'faulted': 'b'},
                       {'path': 'src/main/java/B.java', 'original': 'c', 'faulted': 'd'}], f)
        try:
            with tempfile.NamedTemporaryFile() as lock:
                out = status(lock.name, fault_file=name)
        finally:
            os.remove(path)
        self.assertRegex(out, r'(?m)^  %s .*FAULT IN PLACE$' % os.path.basename(root))
        self.assertIn('FAULT IN PLACE in %s: tools/fault.py has broken src/main/java/A.java, src/main/java/B.java on purpose' % os.path.basename(root), out)

    def test_no_fault_no_banner(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name, fault_file='.fault-backup-none-%d.json' % os.getpid())
        self.assertNotIn('FAULT IN PLACE', out)


SUMMARIES_LINE = re.compile(r'(?m)^Section summaries: (\d+) due \(the section-summaries skill\)$')


def summaries_stub(body):
    """A stand-in for tools/mission/summaries.py: a python file that runs `body` when asked `due --count --timeout N`."""
    handle, path = tempfile.mkstemp(suffix='.py')
    with os.fdopen(handle, 'w') as f:
        f.write('import sys\nassert sys.argv[1:4] == ["due", "--count", "--timeout"], sys.argv\n' + body + '\n')
    return path


class SectionSummariesDue(unittest.TestCase):
    """n1204p-da-section-summaries-run-4: one line saying how many written summaries are out of date, silent when none are, when
    the tool is missing, when it prints no number and when it is too slow."""

    def out_of(self, body, wait=None):
        tool = summaries_stub(body)
        self.addCleanup(os.remove, tool)
        with tempfile.NamedTemporaryFile() as lock:
            return status(lock.name, summaries_tool=tool, summaries_wait=wait)

    def test_the_line_shows_the_due_count(self):
        out = self.out_of('print(7)')
        self.assertEqual(SUMMARIES_LINE.findall(out), ['7'])

    def test_nothing_due_is_silent(self):
        self.assertNotIn('Section summaries', self.out_of('print(0)'))

    def test_a_missing_tool_is_silent(self):
        with tempfile.NamedTemporaryFile() as lock:
            out = status(lock.name)
        self.assertNotIn('Section summaries', out)
        self.assertIn('lock:   free', out)

    def test_a_tool_that_prints_nothing_or_fails_is_silent(self):
        self.assertNotIn('Section summaries', self.out_of('pass'))
        self.assertNotIn('Section summaries', self.out_of('print("not a number")'))
        self.assertNotIn('Section summaries', self.out_of('sys.exit(1)'))

    def test_the_count_runs_beside_the_other_checks_and_prints_last(self):
        # review r3 of section-summaries-run: the count took ~8 s in series before the worktrees and the lock printed. The stand-in
        # waits for a go file the test makes only once the lock line is out: run in series, the lock line could not come first.
        folder = tempfile.mkdtemp()
        self.addCleanup(shutil.rmtree, folder, True)
        started, go = os.path.join(folder, 'started'), os.path.join(folder, 'go')
        tool = summaries_stub('import os, time\nopen(%r, "w").close()\nend = time.time() + 40\n'
                              'while not os.path.exists(%r) and time.time() < end:\n    time.sleep(0.05)\nprint(3)' % (started, go))
        self.addCleanup(os.remove, tool)
        lock = tempfile.NamedTemporaryFile()
        self.addCleanup(lock.close)
        env = {k: v for k, v in os.environ.items() if k not in ('VR_HEAVY_JOBLOG', 'VR_HEAVY_JOBLOG_LINES')}
        env.update(VR_HEAVY_LOCK=lock.name, VR_STATUS_NO_FETCH='1', VR_SUMMARIES_TOOL=tool, VR_SUMMARIES_WAIT='50')
        proc = subprocess.Popen(['bash', SCRIPT], env=env, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True)
        lines = queue.Queue()
        reader = threading.Thread(target=lambda: [lines.put(line) for line in proc.stdout], daemon=True)
        reader.start()
        seen, end = [], time.time() + 30
        while not any(line.startswith('lock') for line in seen) and time.time() < end:
            try:
                seen.append(lines.get(timeout=1))
            except queue.Empty:
                pass
        lock_first = any(line.startswith('lock') for line in seen)
        open(go, 'w').close()
        proc.wait(timeout=60)
        reader.join(10)
        proc.stdout.close()
        while not lines.empty():
            seen.append(lines.get())
        self.assertTrue(os.path.exists(started), 'the count never started')
        self.assertTrue(lock_first, 'the lock line waited for the summaries count: ' + ''.join(seen))
        self.assertEqual(SUMMARIES_LINE.findall(''.join(seen)), ['3'])
        self.assertTrue(seen[-1].startswith('Section summaries: 3 due'), seen[-1])

    def test_a_tool_over_its_timeout_is_silent_and_the_rest_still_prints(self):
        out = self.out_of('import time; time.sleep(60); print(5)', wait=1)
        self.assertNotIn('Section summaries', out)
        self.assertRegex(out, r'(?m)^main:   ')
        self.assertIn('lock:   free', out)


if __name__ == '__main__':
    unittest.main()
