#!/usr/bin/env python3
"""`look_goggles off|on` (tools/client-test/look_lib.sh) hides Jade's panel and Create's goggle lines for a shot and gives them back.

Jade's show-overlay key is a toggle that saves its state to run/config/jade/jade.json, so the key is pressed only while that file says
the panel shows (the known issue look-scene-camera: a look starting with the panel hidden turned it on for the shot). The function runs in
bash with look_lib.sh sourced, a stand-in quick.sh noting each call, and a client toml and jade.json in a fresh folder.

    python3 tools/test_look_goggles.py
"""
import json
import os
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
LIB = os.path.join(HERE, 'client-test', 'look_lib.sh')


def goggles(jade=None, steps=('off', 'on')):
    """Runs look_goggles STEP for each step; returns the stand-in quick.sh's calls, the toml after the first step and the run."""
    with tempfile.TemporaryDirectory() as root:
        calls = os.path.join(root, 'calls.txt')
        fake = os.path.join(root, 'quick.sh')
        with open(fake, 'w') as f:
            f.write('#!/usr/bin/env bash\necho "$*" >> %s\n' % calls)
        os.chmod(fake, 0o755)
        toml = os.path.join(root, 'client.toml')
        with open(toml, 'w') as f:
            f.write('[hud]\n    hiddenLayers = []\n')
        jade_json = os.path.join(root, 'jade.json')
        if jade is not None:
            with open(jade_json, 'w') as f:
                json.dump(jade, f)
        os.makedirs(os.path.join(root, 'tmp'))
        script = 'source %s\nQ=%s\nLOOK_TMP=%s\n' % (LIB, fake, os.path.join(root, 'tmp'))
        script += 'look_goggles %s || exit 1\ncp %s %s\n' % (steps[0], toml, os.path.join(root, 'toml-after'))
        for step in steps[1:]:
            script += 'look_goggles %s || exit 1\n' % step
        env = dict(os.environ, LOOK_FAST='1', LOOK_CLIENT_TOML=toml, LOOK_JADE_JSON=jade_json, LOOK_ROOT=root)
        env.pop('LOOK_JADE_KEY', None)
        result = subprocess.run(['bash', '-c', script], env=env, capture_output=True, text=True, timeout=30)
        called = open(calls).read().splitlines() if os.path.exists(calls) else []
        after = open(os.path.join(root, 'toml-after')).read() if os.path.exists(os.path.join(root, 'toml-after')) else ''
        return called, after, result


class LookGoggles(unittest.TestCase):
    def test_a_shown_panel_is_toggled_off_for_the_shot_and_back_on(self):
        called, after, result = goggles({'general': {'displayTooltip': True, 'displayMode': 'TOGGLE'}})
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(called, ['key KP_1', 'key KP_1'])
        self.assertIn('"create:goggle_info"', after, 'the goggle lines are hidden for the shot')

    def test_a_hidden_panel_is_left_hidden(self):
        called, after, result = goggles({'general': {'displayTooltip': False, 'displayMode': 'TOGGLE'}})
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(called, [], 'the toggle would have shown the panel for the shot')
        self.assertIn('"create:goggle_info"', after)

    def test_no_jade_file_is_jades_default_shown(self):
        called, after, result = goggles(None)
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(called, ['key KP_1', 'key KP_1'])

    def test_a_mode_with_no_toggle_presses_nothing(self):
        called, after, result = goggles({'general': {'displayTooltip': True, 'displayMode': 'HOLD_KEY'}})
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(called, [])


if __name__ == '__main__':
    unittest.main()
