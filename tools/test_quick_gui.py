#!/usr/bin/env python3
"""`tools/client-test/quick.sh gui` prints the open screen's list, and says so when no screen is open (it printed the last screen's old list as if it were this one).

F6 writes run/debug/gui.txt only for a screen. With none open the two presses write nothing and the old file stays, so the script compares the file's
time before and after its presses. This runs a copy of quick.sh in a folder of its own, beside a stand-in for tools/client-test/xt.py that either
rewrites the report on a key press (a screen is open) or does nothing (none is), so it never needs the game.

    python3 tools/test_quick_gui.py
"""
import os
import shutil
import subprocess
import tempfile
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')

# What xt.py does for `key F6`: with a screen open (FAKE_SCREEN set) the second press, or the first, writes the list; otherwise nothing.
FAKE_XT = '''import os, sys
if os.environ.get('FAKE_SCREEN'):
    os.makedirs('run/debug', exist_ok=True)
    with open('run/debug/gui.txt', 'w') as out:
        out.write(os.environ['FAKE_SCREEN'] + '\\n  10 10  100 x 20  Respawn\\nNo overlaps\\n')
'''


def gui(old=None, screen=None):
    """Runs `quick.sh gui` in a fresh folder: `old` is a report left by an earlier screen (or none), `screen` the title of one open now (or none)."""
    with tempfile.TemporaryDirectory() as root:
        os.makedirs(os.path.join(root, 'tools', 'client-test'))
        shutil.copy(QUICK, os.path.join(root, 'tools', 'client-test', 'quick.sh'))
        with open(os.path.join(root, 'tools', 'client-test', 'xt.py'), 'w') as xt:
            xt.write(FAKE_XT)
        report = os.path.join(root, 'run', 'debug', 'gui.txt')
        if old is not None:
            os.makedirs(os.path.dirname(report))
            with open(report, 'w') as out:
                out.write(old + ' in a 427 x 240 GUI\n  1 1  2 x 2  Old button\nNo overlaps\n')
            os.utime(report, (1_000_000, 1_000_000))
        env = {k: v for k, v in os.environ.items() if k != 'FAKE_SCREEN'}
        if screen is not None:
            env['FAKE_SCREEN'] = screen
        return subprocess.run(['bash', os.path.join(root, 'tools', 'client-test', 'quick.sh'), 'gui'], env=env, cwd=root, capture_output=True, text=True, timeout=60)


# What xt.py does for a click here: writes its arguments down, so the test reads where the click went.
RECORDING_XT = '''import sys
with open('xt-args.txt', 'w') as out:
    out.write(' '.join(sys.argv[1:]))
'''


def gclick(options=None):
    """Runs `quick.sh gclick 100 50` in a fresh folder whose run/options.txt holds `options` (or is missing), and returns what xt.py was asked."""
    with tempfile.TemporaryDirectory() as root:
        os.makedirs(os.path.join(root, 'tools', 'client-test'))
        shutil.copy(QUICK, os.path.join(root, 'tools', 'client-test', 'quick.sh'))
        with open(os.path.join(root, 'tools', 'client-test', 'xt.py'), 'w') as xt:
            xt.write(RECORDING_XT)
        if options is not None:
            os.makedirs(os.path.join(root, 'run'))
            with open(os.path.join(root, 'run', 'options.txt'), 'w') as out:
                out.write(options)
        result = subprocess.run(['bash', os.path.join(root, 'tools', 'client-test', 'quick.sh'), 'gclick', '100', '50'], cwd=root, capture_output=True, text=True, timeout=60)
        assert result.returncode == 0, result.stdout + result.stderr
        with open(os.path.join(root, 'xt-args.txt')) as args:
            return args.read()


class QuickGclick(unittest.TestCase):
    def test_a_click_counts_by_the_run_directorys_gui_scale(self):
        self.assertEqual(gclick('fov:0.0\nguiScale:2\nmaxFps:60\n'), 'click 200 100')

    def test_a_click_counts_by_three_with_no_options_or_an_auto_scale(self):
        self.assertEqual(gclick(), 'click 300 150')
        self.assertEqual(gclick('guiScale:0\n'), 'click 300 150')
        self.assertEqual(gclick('guiScale:3\n'), 'click 300 150')


class QuickGui(unittest.TestCase):
    def test_a_screen_open_prints_its_own_list(self):
        result = gui(old='OldScreen', screen='NewScreen in a 427 x 240 GUI')
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn('NewScreen', result.stdout)
        self.assertIn('Respawn', result.stdout)
        self.assertNotIn('Old button', result.stdout)

    def test_a_screen_open_with_no_earlier_report_prints_its_list(self):
        result = gui(screen='NewScreen in a 427 x 240 GUI')
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn('NewScreen', result.stdout)

    def test_no_screen_open_says_so_and_does_not_print_the_old_list(self):
        result = gui(old='OldScreen')
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn('no screen open', result.stdout)
        self.assertNotIn('OldScreen', result.stdout)
        self.assertNotIn('Old button', result.stdout)

    def test_no_screen_open_and_no_report_says_so_too(self):
        result = gui()
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn('no screen open', result.stdout)


if __name__ == '__main__':
    unittest.main()
