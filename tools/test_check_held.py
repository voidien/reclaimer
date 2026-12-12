#!/usr/bin/env python3
"""tools/client-test/check_held.py reads `debug speedcheck` and `debug held` right and says PASS or WARN by its rule (mp-check-held).

    python3 tools/test_check_held.py
"""
import os
import subprocess
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import check_held  # noqa: E402

NONE_YET = """Speed check for Tester2 (since login or respawn): 0 checks, 0 pulled back
  closest pass: none yet (a check needs a second of thruster flight)
  last pull back: none
  vanilla pull backs: none"""

SOME = """Speed check for Tester2 (since login or respawn): 12 checks, 1 pulled back
  closest pass: 91% of the distance allowed (moved 9.1 of 10.0 blocks in 20 ticks), 3 s ago
  last pull back: moved 12.0 of 10.0 blocks allowed in 20 ticks (120%), 1 s ago
  vanilla pull backs: 5 (4 moved too quickly, 1 moved wrongly; 2 held, 3 within 40 ticks of a let-go)
  last vanilla pull back: moved too quickly, 14.9 blocks off, 6 ticks after a let-go, 0 s ago"""


def reading(**counts):
    base = {'vanilla': 0, 'held': 0, 'near': 0, 'pulled': 0}
    base.update(counts)
    return base


class ParseTest(unittest.TestCase):
    def test_no_pull_backs_reads_zero(self):
        r = check_held.parse_speedcheck(NONE_YET)
        self.assertEqual((r['player'], r['checks'], r['pulled'], r['vanilla'], r['near'], r['last_vanilla']), ('Tester2', 0, 0, 0, 0, None))

    def test_counts_by_kind(self):
        r = check_held.parse_speedcheck(SOME)
        self.assertEqual((r['checks'], r['pulled'], r['vanilla'], r['too_quick'], r['wrongly'], r['held'], r['near']), (12, 1, 5, 4, 1, 2, 3))
        self.assertEqual(r['last_vanilla'], 'moved too quickly, 14.9 blocks off, 6 ticks after a let-go, 0 s ago')

    def test_one_check_singular(self):
        r = check_held.parse_speedcheck(NONE_YET.replace('0 checks', '1 check'))
        self.assertEqual(r['checks'], 1)

    def test_an_error_is_none(self):
        self.assertIsNone(check_held.parse_speedcheck('No player was found'))

    def test_held_by(self):
        self.assertEqual(check_held.held_by('Tester2: held by Orbit Test 30, face up, by the hold rule; pull 0.0800 b/t² (100% of normal)'), 'Orbit Test 30')
        self.assertIsNone(check_held.held_by('Tester2: not held\n  not taken: no field'))

    def test_record_dir(self):
        self.assertEqual(check_held.record_dir('Recording to ./void_reclaimer/playtest/20261211-201500 (2 online). Stop with ...'),
                         './void_reclaimer/playtest/20261211-201500')
        self.assertIsNone(check_held.record_dir('Not recording.'))


class VerdictTest(unittest.TestCase):
    def test_window_is_the_difference(self):
        before = check_held.parse_speedcheck(NONE_YET)
        after = check_held.parse_speedcheck(SOME)
        self.assertEqual(check_held.window(before, after), reading(vanilla=5, held=2, near=3, pulled=1))
        later = check_held.parse_speedcheck(SOME.replace('5 (4 moved', '6 (5 moved').replace('3 within', '4 within'))
        self.assertEqual(check_held.window(after, later), reading(near=1, vanilla=1))

    def test_clean_let_gos_pass(self):
        self.assertTrue(check_held.verdict([reading(), reading(), reading()]).startswith('PASS'))

    def test_a_vanilla_pull_back_warns(self):
        v = check_held.verdict([reading(), reading(vanilla=1, near=1), reading()])
        self.assertTrue(v.startswith('WARN'), v)
        self.assertIn('let-go 2 (of 3)', v)

    def test_a_held_pull_back_in_the_window_warns(self):
        self.assertTrue(check_held.verdict([reading(vanilla=1, held=1)]).startswith('WARN'))

    def test_the_mods_own_pull_back_warns(self):
        self.assertTrue(check_held.verdict([reading(pulled=1)]).startswith('WARN'))

    def test_a_missing_reading_or_none_warns(self):
        self.assertTrue(check_held.verdict([reading(), None]).startswith('WARN'))
        self.assertTrue(check_held.verdict([]).startswith('WARN'))


    def test_a_pull_back_only_the_log_saw_warns(self):
        v = check_held.verdict([reading(), dict(reading(), log=1)])
        self.assertTrue(v.startswith('WARN'), v)
        self.assertIn('let-go 2 (of 2)', v)
        self.assertTrue(check_held.verdict([dict(reading(), log=0)]).startswith('PASS'))

    def test_the_log_is_read_for_the_deck_player_s_warnings_only(self):
        text = ('[07:03:39] [Server thread/WARN] [minecraft/ServerGamePacketListenerImpl]: Tester2 moved too quickly! 1.2,-19.6,0.3\n'
                '[07:03:39] [Server thread/WARN] [minecraft/ServerGamePacketListenerImpl]: Dev moved too quickly! 0.9,-30.4,0.6\n'
                '[07:03:40] [Server thread/WARN] [minecraft/ServerGamePacketListenerImpl]: Tester2 moved wrongly!\n'
                '[07:03:40] [Server thread/WARN] [minecraft/ServerGamePacketListenerImpl]: XTester2 moved too quickly! 1,1,1\n')
        self.assertEqual({'too_quick': 1, 'wrongly': 1}, check_held.log_pullbacks(text, 'Tester2'))
        self.assertEqual({'too_quick': 0, 'wrongly': 0}, check_held.log_pullbacks('', 'Tester2'))

REPORT = """# Play-test recording

## Server
- TPS min 19.8

## Players
### Dev
- online 120 s
- left: 1 (1 quit)
### Tester2
- online 118 s
- let-go grace: asked 3, spared 1, refused 2 (not_back_along 1, used_up 1)
  - t_ms 5100: used_up, gap 18.20 (carry 0.90 b/t, slack 4.00, 12 ticks after the let-go); pull back +50 ms, gap 18.20
  - t_ms 5150: not_back_along, gap 3.10 (carry 0.90 b/t, slack 4.00, 13 ticks after the let-go); no pull back within 1000 ms
- snaps: 0
- left: 1 (1 kick)
  - **KICK** t_ms 9000: "Flying is not enabled on this server" (multiplayer.disconnect.flying)
### Tester3
- online 5 s

## Marks
- left: 9 (not a player's line)
"""


class DigestTest(unittest.TestCase):
    def test_the_digest_keeps_each_players_grace_and_leaves_with_their_lines(self):
        self.assertEqual(['### Dev', '- left: 1 (1 quit)',
                          '### Tester2',
                          '- let-go grace: asked 3, spared 1, refused 2 (not_back_along 1, used_up 1)',
                          '  - t_ms 5100: used_up, gap 18.20 (carry 0.90 b/t, slack 4.00, 12 ticks after the let-go); pull back +50 ms, gap 18.20',
                          '  - t_ms 5150: not_back_along, gap 3.10 (carry 0.90 b/t, slack 4.00, 13 ticks after the let-go); no pull back within 1000 ms',
                          '- left: 1 (1 kick)',
                          '  - **KICK** t_ms 9000: "Flying is not enabled on this server" (multiplayer.disconnect.flying)'],
                         check_held.report_digest(REPORT))

    def test_a_report_with_neither_gives_nothing(self):
        self.assertEqual([], check_held.report_digest('## Players\n### Dev\n- online 3 s\n- snaps: 0\n'))


class UsageTest(unittest.TestCase):
    def test_mp_sh_lists_and_dispatches_check_held(self):
        mp = os.path.join(HERE, 'client-test', 'mp.sh')
        usage = subprocess.run([mp], capture_output=True, text=True).stdout
        self.assertIn('check-held', usage)
        help_text = subprocess.run([mp, 'check-held', '--help'], capture_output=True, text=True).stdout
        self.assertIn('--letgos', help_text)


class SpinTest(unittest.TestCase):
    """--spin turns the deck by debug shipspin after setting its speed; with none the deck is not turned."""

    class Stop(Exception):
        pass

    def deck_commands(self, *argv):
        args = check_held.build_parser().parse_args(list(argv))
        sent = []
        saved = {n: getattr(check_held, n) for n in ('as_deck', 'wait_held', 'rcon', 'speedcheck')}
        saved_sleep = check_held.time.sleep

        def stop():
            raise self.Stop()
        try:
            check_held.as_deck = lambda cmd: sent.append(cmd) or 'ok\n'
            check_held.wait_held = lambda seconds: 'frame'
            check_held.rcon = lambda cmd: ''
            check_held.speedcheck = stop
            check_held.time.sleep = lambda s: None
            with self.assertRaises(self.Stop):
                check_held.one_letgo(2, args)
        finally:
            for n, f in saved.items():
                setattr(check_held, n, f)
            check_held.time.sleep = saved_sleep
        return sent

    def test_spin_turns_the_deck_about_up(self):
        sent = self.deck_commands('--spin', '20')
        self.assertEqual(['scene orbit aboard 30', 'debug shipspeed 0 60 0', 'debug shipspin 0 20 0'], sent)

    def test_no_spin_by_default(self):
        self.assertNotIn('shipspin', ' '.join(self.deck_commands()))


if __name__ == '__main__':
    unittest.main()
