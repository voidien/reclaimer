#!/usr/bin/env python3
"""What `tools/client-test/quick.sh start` copies into a checkout that never ran the client (client-options-seed): the test world, and
options.txt also when the world is there already. With no options the game stops at the first-launch screen and never joins.

    python3 tools/test_quick_seed.py
"""
import os
import re
import subprocess
import tempfile
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')


def function(name):
    with open(QUICK) as script:
        body = re.search(r'(?m)^%s\(\) \{\n.*?^\}\n' % name, script.read(), re.S)
    assert body is not None, name + '() is not in quick.sh'
    return body.group(0)


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as out:
        out.write(text)


def read(path):
    with open(path) as source:
        return source.read()


class QuickSeed(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        root = os.path.realpath(folder.name)
        self.primary, self.tree = os.path.join(root, 'primary'), os.path.join(root, 'tree')
        os.mkdir(self.primary)
        git = ['git', '-C', self.primary, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'commit.gpgsign=false']
        for args in (['init', '-q'], ['commit', '-q', '--allow-empty', '-m', 'x'], ['worktree', 'add', '-q', '--detach', self.tree]):
            subprocess.run(git + args, check=True, capture_output=True)
        write(os.path.join(self.primary, 'run/options.txt'), 'guiScale:2\n')
        write(os.path.join(self.primary, 'run/saves/vrtest/level.dat'), 'primary')

    def seed(self):
        return subprocess.run(['bash', '-c', 'ROOT=$PWD\n' + function('seed') + 'seed vrtest'], cwd=self.tree, capture_output=True, text=True, timeout=60)

    def test_a_checkout_with_neither_gets_both(self):
        self.assertEqual(self.seed().returncode, 0)
        self.assertEqual(read(os.path.join(self.tree, 'run/options.txt')), 'guiScale:2\n')
        self.assertEqual(read(os.path.join(self.tree, 'run/saves/vrtest/level.dat')), 'primary')

    def test_a_checkout_with_the_world_alone_gets_the_options_and_keeps_its_world(self):
        write(os.path.join(self.tree, 'run/saves/vrtest/level.dat'), 'own')
        self.assertEqual(self.seed().returncode, 0)
        self.assertEqual(read(os.path.join(self.tree, 'run/options.txt')), 'guiScale:2\n')
        self.assertEqual(read(os.path.join(self.tree, 'run/saves/vrtest/level.dat')), 'own')

    def test_a_checkout_keeps_its_own_options(self):
        write(os.path.join(self.tree, 'run/options.txt'), 'guiScale:3\n')
        self.assertEqual(self.seed().returncode, 0)
        self.assertEqual(read(os.path.join(self.tree, 'run/options.txt')), 'guiScale:3\n')


if __name__ == '__main__':
    unittest.main()
