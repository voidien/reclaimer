#!/usr/bin/env python3
"""`tools/client-test/quick.sh hud NAME [STATE] [chat]` refuses a state word in NAME's place (t1120e-hud-state-word).

`hud busy` names a sheet "busy" and lights nothing: a three-minute client run that shows an empty HUD. quick.sh now stops with exit 2 when NAME
is a [state] heading in hud_setup.txt and no state was given, or when the state word is not a state but NAME is (the swapped order), before it
asks whether a game runs. HUD_NAME_IS_STATE_OK=1 (only 1) means it. The test runs a copy of quick.sh in a temp tree with a stand-in hud_setup.txt, where
no game of that tree can be running, so a call that gets past the check ends on "no game running" with exit 1.

    python3 tools/test_quick_hud.py
"""
import os
import shutil
import subprocess
import tempfile
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')

SETUP = """# A stand-in for the real file: a note, then two states.
[busy]
/void_reclaimer energy set @s 5

# Another note, naming [busy] in passing.
[calm]
/void_reclaimer weather stop
"""


class QuickHud(unittest.TestCase):
    def setUp(self):
        self.folder = tempfile.mkdtemp()
        tools = os.path.join(self.folder, 'tools', 'client-test')
        os.makedirs(tools)
        shutil.copy(QUICK, os.path.join(tools, 'quick.sh'))
        with open(os.path.join(tools, 'hud_setup.txt'), 'w') as setup:
            setup.write(SETUP)
        self.quick = os.path.join(tools, 'quick.sh')

    def tearDown(self):
        shutil.rmtree(self.folder)

    def hud(self, *words, **extra):
        env = {k: v for k, v in os.environ.items() if k != 'HUD_NAME_IS_STATE_OK'}
        env.update(extra)
        return subprocess.run(['bash', self.quick, 'hud', *words], env=env, capture_output=True, text=True, timeout=60)

    def assertRefused(self, result, *said):
        self.assertEqual(result.returncode, 2, result.stdout + result.stderr)
        self.assertNotIn('no game running', result.stderr, 'the check comes before the game is asked for')
        for words in said:
            self.assertIn(words, result.stderr)

    def assertPastTheCheck(self, result):
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn('no game running', result.stderr)
        self.assertNotIn('is a state', result.stderr)

    def test_a_state_as_the_name_with_no_state_is_refused(self):
        self.assertRefused(self.hud('busy'), '"busy" is a state in hud_setup.txt', 'did you mean quick.sh hud SHEET busy?',
                           'Give the sheet a name first')

    def test_a_state_as_the_name_with_chat_is_refused(self):
        self.assertRefused(self.hud('busy', 'chat'), '"busy" is a state in hud_setup.txt', 'quick.sh hud SHEET busy?')

    def test_the_swapped_order_is_refused_naming_both(self):
        self.assertRefused(self.hud('busy', 'mysheet'), '"busy" is a state in hud_setup.txt and "mysheet" is not',
                           'did you mean quick.sh hud mysheet busy?')

    def test_the_swapped_order_with_chat_is_refused(self):
        self.assertRefused(self.hud('calm', 'mysheet', 'chat'), '"calm" is a state', '"mysheet" is not')

    def test_a_real_state_then_a_misspelled_one_names_the_missing_state(self):
        # `hud busy calmm`: a sheet "busy" showing [calm] was meant; the line must not only send the user to `hud calmm busy`.
        self.assertRefused(self.hud('busy', 'calmm'), '"calmm" is not', 'did you mean quick.sh hud calmm busy?',
                           'if "calmm" was meant as the state: no state [calmm] in tools/client-test/hud_setup.txt')

    def test_the_refusal_says_how_to_go_ahead(self):
        self.assertIn('HUD_NAME_IS_STATE_OK=1', self.hud('busy').stderr)
        self.assertIn('HUD_NAME_IS_STATE_OK=1', self.hud('busy', 'mysheet').stderr)

    def test_a_sheet_name_then_a_state_gets_past_the_check(self):
        self.assertPastTheCheck(self.hud('mysheet', 'busy'))
        self.assertPastTheCheck(self.hud('mysheet', 'busy', 'chat'))

    def test_a_sheet_name_alone_or_with_chat_gets_past_the_check(self):
        self.assertPastTheCheck(self.hud('mysheet'))
        self.assertPastTheCheck(self.hud('mysheet', 'chat'))

    def test_a_state_named_sheet_with_another_state_gets_past_the_check(self):
        # Both words are states: a sheet called "busy" showing [calm] is a choice, not a slip.
        self.assertPastTheCheck(self.hud('busy', 'calm'))

    def test_only_a_whole_heading_counts(self):
        # "bus" is inside "[busy]", and a word in brackets is not the heading's own name.
        self.assertPastTheCheck(self.hud('bus'))
        self.assertPastTheCheck(self.hud('[busy]'))

    def test_the_override_names_the_sheet_anyway(self):
        self.assertPastTheCheck(self.hud('busy', HUD_NAME_IS_STATE_OK='1'))
        self.assertPastTheCheck(self.hud('busy', 'mysheet', HUD_NAME_IS_STATE_OK='1'))

    def test_only_one_means_go_ahead(self):
        # HUD_NAME_IS_STATE_OK=0 or an empty value keeps the check on; only 1, the value the line names, turns it off.
        for value in ('0', '', 'yes', ' 1'):
            with self.subTest(value=value):
                self.assertRefused(self.hud('busy', HUD_NAME_IS_STATE_OK=value), '"busy" is a state')
                self.assertRefused(self.hud('busy', 'mysheet', HUD_NAME_IS_STATE_OK=value), '"mysheet" is not')

    def test_a_heading_with_trailing_space_is_not_a_state_to_either_reader(self):
        # is_state reads headings as the setup awk does ($0 == "[NAME]"): "[odd] " is no state to either.
        with open(os.path.join(self.folder, 'tools', 'client-test', 'hud_setup.txt'), 'a') as setup:
            setup.write('[odd] \n/void_reclaimer weather stop\n')
        self.assertPastTheCheck(self.hud('odd'))
        self.assertRefused(self.hud('busy', 'odd'), '"odd" is not')

    def test_the_usage_checks_still_come_first(self):
        result = self.hud()
        self.assertEqual(result.returncode, 2, result.stderr)
        self.assertIn('usage: quick.sh hud NAME [STATE] [chat]', result.stderr)
        result = self.hud('mysheet', 'busy', 'nonsense')
        self.assertEqual(result.returncode, 2, result.stderr)
        self.assertIn('usage: quick.sh hud NAME [STATE] [chat]', result.stderr)


if __name__ == '__main__':
    unittest.main()
