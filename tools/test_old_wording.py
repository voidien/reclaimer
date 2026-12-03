#!/usr/bin/env python3
"""Tests tools/old_wording.py, which looks for the wording a branch's note says it retired still left in the docs (the owner's idea
n1203s-i-ship-old-wording, 2026-12-03), on a throwaway repository: copies found where they are and not where they are not, a phrase
across a javadoc's line break, the hint for a reworded rule with no Old wording line, "none", a line quoting nothing, and --phrase."""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

TOOL = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'old_wording.py')
API = 'src/main/java/com/voidreclaimer/api/'


def git(cwd, *args):
    subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@t', *args], cwd=cwd, check=True, capture_output=True)


class OldWordingTest(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.mkdtemp()
        git(self.dir, 'init', '-q', '-b', 'main')
        self.write('docs/design/extension-points.md', '# Points\n\nOur death listeners run at the highest priority.\n')
        self.write('docs/design/more/deep.md', 'Nothing here.\n')
        self.write('docs/testing.md', 'Tests.\n')
        self.write(API + 'event/DeathEvent.java',
                   '/**\n * Fired first in\n * line, before any other listener.\n */\npublic class DeathEvent {}\n')
        git(self.dir, 'add', '-A')
        git(self.dir, 'commit', '-q', '-m', 'root')
        git(self.dir, 'checkout', '-q', '-b', 'work')

    def tearDown(self):
        shutil.rmtree(self.dir)

    def write(self, path, text):
        full = os.path.join(self.dir, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, 'w', encoding='utf-8') as f:
            f.write(text)

    def commit(self):
        git(self.dir, 'add', '-A')
        git(self.dir, 'commit', '-q', '-m', 'change')

    def run_tool(self, *args):
        r = subprocess.run([sys.executable, TOOL, *args], cwd=self.dir, capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stderr)
        return r.stdout

    def test_copies_are_named_by_file_and_line(self):
        self.write('docs/known-issues.md', 'Known.\n\nIt runs at Highest   Priority today.\n')
        # Copies outside the searched places are history or the note itself, and are left alone.
        self.write('docs/history/old.md', 'Once the highest priority.\n')
        self.write('docs/progress/death.md', '## Death\n- Moved to HIGH.\n\nOld wording: "highest priority"; "first in line"\n')
        self.commit()
        out = self.run_tool('main')
        self.assertIn('"highest priority" is still in docs/design/extension-points.md:3', out)
        self.assertIn('"highest priority" is still in docs/known-issues.md:3', out)
        self.assertIn('"first in line" is still in ' + API + 'event/DeathEvent.java:2', out)
        self.assertNotIn('is still in docs/history', out)
        self.assertNotIn('is still in docs/progress', out)
        self.assertIn('3 left', out)
        self.assertNotIn('hint:', out)

    def test_nothing_left_says_nothing(self):
        self.write('docs/progress/death.md', '## Death\n- Moved.\n- Old wording: "runs last of all"\n')
        self.commit()
        self.assertEqual(self.run_tool('main'), '')

    def test_reworded_rule_with_no_line_gets_a_hint(self):
        self.write('docs/design/extension-points.md', '# Points\n\nOur death listeners run at high priority.\n')
        self.write('docs/progress/death.md', '## Death\n- Moved.\n')
        self.commit()
        out = self.run_tool('main')
        self.assertIn('hint: this branch rewords docs/design/extension-points.md', out)
        self.write('docs/progress/death.md', '## Death\n- Moved.\n\nOld wording: none.\n')
        self.commit()
        self.assertEqual(self.run_tool('main'), '')

    def test_reworded_javadoc_gets_a_hint_and_code_does_not(self):
        self.write(API + 'event/DeathEvent.java',
                   '/**\n * Fired early, before any other listener.\n */\npublic class DeathEvent {}\n')
        self.commit()
        self.assertIn('hint: this branch rewords ' + API + 'event/DeathEvent.java', self.run_tool('main'))
        git(self.dir, 'checkout', '-q', '-b', 'code', 'main')
        self.write(API + 'event/DeathEvent.java',
                   '/**\n * Fired first in\n * line, before any other listener.\n */\npublic final class DeathEvent {}\n')
        self.commit()
        self.assertEqual(self.run_tool('main'), '')

    def test_a_line_quoting_nothing_is_warned(self):
        self.write('docs/progress/death.md', '## Death\n- Old wording: highest priority\n')
        self.commit()
        out = self.run_tool('main')
        self.assertIn('quotes no words', out)
        self.assertNotIn('is still in', out)

    def test_a_mention_inside_a_sentence_is_not_a_line(self):
        self.write('docs/progress/death.md', '## Death\n- A note says `Old wording: "highest priority"` on a line of its own.\n'
                   '- **Old wording:** "first in line"\n')
        self.commit()
        out = self.run_tool('main')
        self.assertNotIn('"highest priority" is still', out)
        self.assertIn('"first in line" is still in', out)

    def test_phrase_by_hand(self):
        out = self.run_tool('--phrase', 'HIGHEST priority', '--phrase', 'not there')
        self.assertIn('docs/design/extension-points.md:3', out)
        self.assertIn('1 copy of 2 phrase(s) found.', out)

    def test_bad_arguments_are_refused(self):
        r = subprocess.run([sys.executable, TOOL, '--phrase'], cwd=self.dir, capture_output=True, text=True)
        self.assertEqual(r.returncode, 2)
        r = subprocess.run([sys.executable, TOOL, 'main', 'extra'], cwd=self.dir, capture_output=True, text=True)
        self.assertEqual(r.returncode, 2)


if __name__ == '__main__':
    unittest.main()
