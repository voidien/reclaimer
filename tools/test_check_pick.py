#!/usr/bin/env python3
"""tools/client-test/check_pick.py reads `debug flight` right and says PASS or WARN by its rule (mp-check-pick).

    python3 tools/test_check_pick.py
"""
import os
import subprocess
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import check_pick  # noqa: E402

# ShipFrame.describe's wording, under debug flight's other lines.
FRAMED = """Flight of Dev: thrusters on, 2.31 b/s
  the frame of Orbit Test 30, 47.8 blocks away, going 12.4 b/s where the body is; Sable counts the body as on no ship
  dampener: frame"""

UNFRAMED = """Flight of Dev: thrusters on, 0.00 b/s
  no ship's frame; Sable counts the body as on no ship"""


def w(vanilla=0, pulled=0):
    return {'vanilla': vanilla, 'held': 0, 'near': 0, 'pulled': pulled}


class DistanceAndFrame(unittest.TestCase):
    def test_distance_read_from_flight(self):
        self.assertEqual(check_pick.distance(FRAMED), 47.8)

    def test_no_distance_without_a_frame(self):
        self.assertIsNone(check_pick.distance(UNFRAMED))

    def test_frame_line_picks_the_frame_lines(self):
        self.assertTrue(check_pick.frame_line(FRAMED).startswith('the frame of Orbit Test 30, 47.8 blocks away'))

    def test_a_framed_line_is_not_read_as_no_frame(self):
        self.assertNotIn(check_pick.NO_FRAME, check_pick.frame_line(FRAMED))

    def test_no_frame_line_names_no_ship(self):
        self.assertIn(check_pick.NO_FRAME, check_pick.frame_line(UNFRAMED))

    def test_frame_line_of_an_empty_reply(self):
        self.assertEqual(check_pick.frame_line(''), '(no reply)')


class Verdict(unittest.TestCase):
    def test_pass_when_no_press_pulled_back(self):
        self.assertTrue(check_pick.verdict([w(), w(), w()]).startswith('PASS'))

    def test_warn_on_a_vanilla_pull_back(self):
        self.assertEqual(check_pick.verdict([w(), w(vanilla=1)]), 'WARN: a pull back (or no reading) within 3 s of press 2 (of 2)')

    def test_warn_on_the_mods_own_pull_back(self):
        self.assertIn('press 1 ', check_pick.verdict([w(pulled=1), w()]))

    def test_warn_on_a_press_not_read(self):
        self.assertTrue(check_pick.verdict([w(), None]).startswith('WARN'))

    def test_warn_when_nothing_was_read(self):
        self.assertEqual(check_pick.verdict([]), 'WARN: no press was read')


class Wiring(unittest.TestCase):
    def test_mp_sh_lists_and_dispatches_check_pick(self):
        mp = os.path.join(HERE, 'client-test', 'mp.sh')
        usage = subprocess.run([mp], capture_output=True, text=True).stdout
        self.assertIn('check-pick', usage)
        helped = subprocess.run([mp, 'check-pick', '--help'], capture_output=True, text=True)
        self.assertEqual(helped.returncode, 0)
        self.assertIn('--presses', helped.stdout)


if __name__ == '__main__':
    unittest.main()
