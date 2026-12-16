#!/usr/bin/env python3
"""`tools/client-test/quick.sh ccput FILE [NAME] [ID]` puts a program on a CC computer in the test world, so a look script types only its name
(typing long code key by key is slow; 2026-12-15, the owner's yes). With no ID it types a marker `mkdir` at the open prompt and finds the
computer whose folder holds the marker. A copy of quick.sh runs in a folder of its own beside a stand-in xt.py that acts as computer 7's
shell would, so no game is needed.

    python3 tools/test_quick_ccput.py
"""
import os
import shutil
import subprocess
import tempfile
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')
COMPUTERS = os.path.join('run', 'saves', 'vrtest', 'computercraft', 'computer')

# xt.py as computer 7's shell prompt: `type "mkdir X"` makes the folder X in computer 7's folder (when FAKE_PROMPT is set); keys do nothing.
FAKE_XT = '''import os, sys
if sys.argv[1] == 'type' and os.environ.get('FAKE_PROMPT') and sys.argv[2].startswith('mkdir '):
    os.makedirs(os.path.join(%r, '7', sys.argv[2][6:]), exist_ok=True)
''' % COMPUTERS


def ccput(*args, prompt=True):
    """Runs `quick.sh ccput ARGS` in a fresh folder holding a program prog.lua and an older computer 3; returns the run and the folder's files."""
    with tempfile.TemporaryDirectory() as root:
        os.makedirs(os.path.join(root, 'tools', 'client-test'))
        shutil.copy(QUICK, os.path.join(root, 'tools', 'client-test', 'quick.sh'))
        with open(os.path.join(root, 'tools', 'client-test', 'xt.py'), 'w') as xt:
            xt.write(FAKE_XT)
        os.makedirs(os.path.join(root, COMPUTERS, '3'))
        with open(os.path.join(root, 'prog.lua'), 'w') as prog:
            prog.write('print("hi")\n')
        env = {k: v for k, v in os.environ.items() if k != 'FAKE_PROMPT'}
        if prompt:
            env['FAKE_PROMPT'] = '1'
        result = subprocess.run(['bash', os.path.join(root, 'tools', 'client-test', 'quick.sh'), 'ccput', *args], env=env, cwd=root,
                                capture_output=True, text=True, timeout=60)
        files = sorted(os.path.relpath(os.path.join(d, f), os.path.join(root, COMPUTERS))
                       for d, dirs, fs in os.walk(os.path.join(root, COMPUTERS)) for f in fs + dirs)
        return result, files


class QuickCcput(unittest.TestCase):
    def test_the_open_computer_gets_the_program_under_its_name_and_the_marker_goes(self):
        result, files = ccput('prog.lua')
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn('computer 7 as prog', result.stdout)
        self.assertEqual(files, ['3', '7', '7/prog'], 'the program on computer 7, no marker folder left, computer 3 untouched')

    def test_a_name_and_an_id_skip_the_marker(self):
        result, files = ccput('prog.lua', 'stress', '3', prompt=False)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(files, ['3', '3/stress'])

    def test_no_prompt_open_says_so_and_puts_nothing(self):
        result, files = ccput('prog.lua', prompt=False)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("shell prompt", result.stderr)
        self.assertEqual(files, ['3'])

    def test_a_missing_file_is_refused(self):
        result, _ = ccput('nope.lua')
        self.assertNotEqual(result.returncode, 0)
        self.assertIn('usage', result.stderr)


if __name__ == '__main__':
    unittest.main()
