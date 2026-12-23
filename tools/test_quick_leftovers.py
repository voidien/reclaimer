#!/usr/bin/env python3
"""`tools/client-test/quick.sh leftovers [RADIUS] [list]` names the parked bodies and wrecks near the player and removes them, in the test world alone
(look-leftovers). A copy of quick.sh runs beside a stand-in game (tools/test_quick_measure.py's) that keeps a list of bodies and answers the
two vanilla commands as the real one prints them; a stand-in `ps` says that the client runs. No game is needed.

    python3 tools/test_quick_leftovers.py
"""
import os
import re
import subprocess
import unittest

from test_quick_measure import CHAT, Game

PID = '4194999'  # above the kernel's highest process id, so no real one


class Bodies:
    """What stands near the player: [name, place]. A killed Remote Shell leaves a Wreck, a killed Wreck goes; `stuck` is one nothing kills."""

    def __init__(self, *bodies, stuck=False):
        self.bodies, self.stuck = [list(body) for body in bodies], stuck

    def __call__(self, command, game):
        if re.fullmatch(r'/execute as @e\[.*\] run data get entity @s Pos', command):
            game.append(*(f'{CHAT}{name} has the following entity data: [{place}]' for name, place in self.bodies))
        elif command.startswith('/kill @e['):
            game.append(CHAT + (f'Killed {len(self.bodies)} entities' if self.bodies else 'No entity was found'))
            if not self.stuck:
                self.bodies = [['Wreck', place] for name, place in self.bodies if name != 'Wreck']


def leftovers(bodies, *args, world='vrtest', opened_by=PID, running=True):
    """(exit status, what it said, the commands the game got) of one call."""
    with Game(bodies) as game:
        tools = os.path.join(game.root, 'bin')
        os.makedirs(tools)
        with open(os.path.join(tools, 'ps'), 'w') as out:
            line = f'{PID} java -Dfml.modFolders=x @{os.path.realpath(game.root)}/build/moddev/clientRunVmArgs.txt'
            out.write('#!/bin/sh\n' + (f"echo '{line}'\n" if running else ''))
        os.chmod(os.path.join(tools, 'ps'), 0o755)
        if world:
            with open(os.path.join(game.root, 'build', 'client-test.world'), 'w') as out:
                out.write(f'{opened_by} {world}\n')
        done = subprocess.run(['bash', os.path.join(os.path.realpath(game.root), 'tools', 'client-test', 'quick.sh'), 'leftovers', *args], cwd=game.root,
                              env={**os.environ, 'PATH': tools + os.pathsep + os.environ['PATH'], 'LEFTOVERS_WAIT': '0'}, capture_output=True, text=True, timeout=60)
        return done.returncode, done.stdout + done.stderr, game.commands


class LeftoversTest(unittest.TestCase):
    def test_names_each_then_clears_shells_and_the_wrecks_they_leave(self):
        bodies = Bodies(('Remote Shell', '10.5d, 64.0d, -3.25d'), ('Wreck', '1.0E-4d, 70.0d, 8.0d'))
        status, said, sent = leftovers(bodies)
        self.assertEqual(0, status, said)
        self.assertIn('2 within 48 blocks', said)
        self.assertIn('  Remote Shell at 10.5, 64.0, -3.25\n  Wreck at 1.0E-4, 70.0, 8.0\n', said)
        self.assertIn('leftovers: cleared', said)
        self.assertEqual([], bodies.bodies)
        self.assertEqual(2, sum(command.startswith('/kill') for command in sent))

    def test_only_bodies_in_reach_and_never_the_players_own_stand_in(self):
        _, _, sent = leftovers(Bodies(('Wreck', '1.0d, 2.0d, 3.0d')), '90')
        self.assertTrue(sent)
        for command in sent:
            self.assertIn('@e[type=void_reclaimer:body_host,distance=..90,nbt=!{role:"mirror"}]', command)

    def test_list_only_says(self):
        bodies = Bodies(('Wreck', '1.0d, 2.0d, 3.0d'))
        status, said, sent = leftovers(bodies, 'list')
        self.assertEqual((0, 1), (status, len(bodies.bodies)))
        self.assertIn('Wreck at 1.0, 2.0, 3.0', said)
        self.assertFalse([command for command in sent if '/kill' in command])

    def test_nothing_there(self):
        status, said, sent = leftovers(Bodies())
        self.assertEqual((0, 1), (status, len(sent)))
        self.assertIn('no parked body or wreck within 48 blocks', said)

    def test_one_that_stays_is_told_of(self):
        status, said, _ = leftovers(Bodies(('Wreck', '1.0d, 2.0d, 3.0d'), stuck=True))
        self.assertEqual(1, status)
        self.assertIn('still there:\n  Wreck at 1.0, 2.0, 3.0', said)

    def test_no_world_but_the_test_clients_own(self):
        for case, words in (({'world': 'My World'}, 'in My World'), ({'world': 'the server localhost:25566'}, 'the server localhost:25566'),
                            ({'opened_by': '1'}, 'did not open'), ({'world': None}, 'did not open'), ({'running': False}, 'not running')):
            status, said, sent = leftovers(Bodies(('Wreck', '1.0d, 2.0d, 3.0d')), **case)
            self.assertEqual((1, []), (status, sent), f'{case}: {said}')
            self.assertIn(words, said)

    def test_a_bad_word_is_refused(self):
        for word in ('all', '0', '5000', '-1'):
            self.assertEqual((2, []), leftovers(Bodies(), word)[::2], word)


if __name__ == '__main__':
    unittest.main()
