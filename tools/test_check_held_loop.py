#!/usr/bin/env python3
"""tools/client-test/check_held_loop.py counts each check-held run's pull backs right, per player, and says what carried Dev before one
(check-pullback).

    python3 tools/test_check_held_loop.py
"""
import json
import os
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, os.path.join(HERE, 'client-test'))
import check_held_loop as loop  # noqa: E402


def ev(tick, player, type_, **data):
    return json.dumps({'t': tick * 50, 'tick': tick, 'player': player, 'type': type_, 'data': data})


# Shaped on the 09:22 run of the known issue: Dev teleported, carried by Sable a while, then the speed check and vanilla pull it back.
RECORDING = '\n'.join([
    ev(0, '', 'start', folder='void_reclaimer/playtest/x'),
    ev(1380, 'Dev', 'teleport', cause='command', site='ModCommands.teleport', distance=30000.0),
    ev(1389, 'Dev', 'sable_track', ship='s'),
    ev(1398, 'Dev', 'sable_track', ship='s'),
    ev(1487, 'Dev', 'teleport', cause='speed_check', site='ServerFlightHandler.pullBack', distance=17.1),
    ev(1493, 'Dev', 'pullback', kind='moved_too_quickly', gap=12.5, held=False, since_let_go_ticks=-1, total=1),
    ev(1500, 'Dev', 'pullback', kind='moved_wrongly', gap=0.2, held=False, since_let_go_ticks=-1, total=2),
    ev(1548, 'Tester2', 'release', speed_bps=55.5),
    ev(1549, 'Tester2', 'pullback', kind='moved_too_quickly', gap=16.0, held=False, since_let_go_ticks=1, total=1),
    'not json',
])
LOG = '[Server thread/WARN]: Dev moved too quickly! 0.1,12.5,0.0\n[Server thread/WARN]: Tester2 moved too quickly! 1,2,3\n' \
      '[Server thread/WARN]: Dev2 moved too quickly! 1,2,3\n'


class ScoreTest(unittest.TestCase):
    def setUp(self):
        self.events = loop.read_events(RECORDING)

    def test_not_json_is_skipped(self):
        self.assertEqual(len(self.events), 9)

    def test_counts_per_player(self):
        s = loop.score(self.events, LOG)
        self.assertEqual(s['Dev'], {'quick': 1, 'wrongly': 1, 'mod': 1, 'log': 1, 'pullbacks': 2})
        self.assertEqual(s['Tester2'], {'quick': 1, 'wrongly': 0, 'mod': 0, 'log': 1, 'pullbacks': 1})

    def test_a_command_teleport_is_no_pull_back(self):
        s = loop.score(self.events[:3], '')
        self.assertEqual(s['Dev']['pullbacks'], 0)

    def test_what_carried_dev(self):
        lines = loop.carried_before(self.events)
        self.assertEqual(lines, ['tick 1487: speed check, 17.1 blocks; last sable_track at 1398, last teleport at 1380',
                                 'tick 1493: vanilla too quick, gap 12.5, held False; last sable_track at 1398, last teleport at 1380'])

    def test_run_line_and_total(self):
        s = loop.score(self.events, LOG)
        line = loop.run_line(3, s, 'PASS: no pull back', '/x/run-03')
        self.assertEqual(line, 'run 3: Dev 2 (1 too quick, 1 speed check, 1 wrongly); Tester2 1 (1 too quick, 0 speed check, 0 wrongly); '
                               'PASS: no pull back; /x/run-03')
        clean = loop.score([], '')
        self.assertEqual(loop.total_line([s, clean, clean]), 'total: Dev 2 pull backs in 1 of 3 runs; Tester2 1 pull backs in 1 of 3 runs')

    def test_log_disagreeing_is_shown(self):
        s = loop.score(self.events, '')
        self.assertIn('1 too quick (log 0)', loop.run_line(1, s, None, 'f'))

    def test_reads_check_helds_output(self):
        out = 'check-held: lag 150 ms\nServer recording: /w/run-server/void_reclaimer/playtest/20261212-102450\nWARN: a pull back within 2 s\n'
        self.assertEqual(loop.server_folder(out), '/w/run-server/void_reclaimer/playtest/20261212-102450')
        self.assertEqual(loop.verdict_of(out), 'WARN: a pull back within 2 s')
        self.assertIsNone(loop.server_folder('mp.sh server start failed'))


if __name__ == '__main__':
    unittest.main()
