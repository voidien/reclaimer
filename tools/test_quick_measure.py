#!/usr/bin/env python3
"""`tools/client-test/quick.sh framecost [N] [OUT]` and `tickcost [N] [OUT]` run a measurement, wait for its report and print its summary (quick-measure).

Each case runs a copy of quick.sh in a folder of its own beside a stand-in game: a thread that takes the command from run/debug/commands.txt
(as client/debug/CommandFile does) and, a moment later, writes what the real game would: the framecost table to run/logs, or the tick cost
report into the client's log as the server's logger and the chat print it. So no game is needed.

    python3 tools/test_quick_measure.py
"""
import os
import shutil
import subprocess
import tempfile
import threading
import time
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')

TABLE = '''Void Reclaimer frame cost, 2026-12-15T21:25:16, Minecraft 1.21.1
In void_reclaimer:deep_space at 0 100 0, 4 entities in the client's world
Frame cost over 120 frames (60.0 a second): the whole frame 16.67 ms mean, 18.15 ms worst; the game's drawing of it 2.83 ms mean, 11.20 ms worst; ours 1532.8 µs mean (9.20% of the frame), 9558.2 µs worst, in 12 paths
''' + ''.join(f'  render/Path{n:02d}: {100 - n}.0 µs mean, 200.0 µs worst, 1.00 calls a frame, 0.5% of the frame\n' for n in range(12)) + \
    'Not run in these frames: 3 of the 15 covered\n'

SERVER = '[21:34:53] [Server thread/INFO] [co.vo.VoidReclaimer/]: '
CHAT = '[21:34:53] [Render thread/INFO] [minecraft/ChatComponent]: [System] [CHAT] '
REPORT = ['Tick cost over 200 ticks: the whole tick 1.941 ms mean, 14.596 ms worst; the 7 handlers timed 0.038 ms mean'] + \
    [f'  space/Handler{n}: 0.00{9 - n} ms mean, 0.010 ms worst, 1.0 calls a tick' for n in range(7)] + \
    ['Not run in these ticks: energy/EnergyTicker',
     'Our block entities by type, 1 types, 0.066 ms mean (a handler above run inside one is in both):',
     '  block entity void_reclaimer:solar_panel: 0.066 ms mean, 0.450 ms worst, 1.0 calls a tick',
     "The rest of the server tick, what no row names (vanilla's own work): 0.618 ms mean = the whole 1.101 - Sable's physics 0.282"]


class Game:
    """A stand-in game in a fresh folder: `answer(command, root)` runs in a thread for each command the script leaves."""

    def __init__(self, answer):
        self.answer = answer

    def __enter__(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        os.makedirs(os.path.join(self.root, 'tools', 'client-test'))
        os.makedirs(os.path.join(self.root, 'build'))
        os.makedirs(os.path.join(self.root, 'run', 'logs'))
        shutil.copy(QUICK, os.path.join(self.root, 'tools', 'client-test', 'quick.sh'))
        self.log = os.path.join(self.root, 'build', 'client-test.log')
        with open(self.log, 'w') as out:
            out.write('[21:00:00] [Server thread/INFO] [minecraft/MinecraftServer]: Dev joined the game\n')
        self.stop = threading.Event()
        self.commands = []
        self.thread = threading.Thread(target=self.run, daemon=True)
        self.thread.start()
        return self

    def __exit__(self, *exc):
        self.stop.set()
        self.thread.join()
        self.tmp.cleanup()

    def run(self):
        path = os.path.join(self.root, 'run', 'debug', 'commands.txt')
        while not self.stop.is_set():
            if os.path.exists(path):
                with open(path) as taken:
                    lines = taken.read().splitlines()
                os.remove(path)
                for line in lines:
                    self.commands.append(line)
                    self.answer(line, self)
            time.sleep(0.05)

    def append(self, *lines):
        with open(self.log, 'a') as out:
            out.write(''.join(line + '\n' for line in lines))

    def quick(self, *args, wait=None):
        env = {k: v for k, v in os.environ.items() if k != 'VR_MEASURE_WAIT'}
        if wait is not None:
            env['VR_MEASURE_WAIT'] = str(wait)
        return subprocess.run(['bash', os.path.join(self.root, 'tools', 'client-test', 'quick.sh'), *args], env=env, cwd=self.root,
                              capture_output=True, text=True, timeout=60)


def frames_answer(command, game):
    """The client's framecost: the table a little later, written in two parts as a slow disk might."""
    if command.startswith('/vrclient framecost'):
        def later():
            time.sleep(0.5)
            path = os.path.join(game.root, 'run', 'logs', 'framecost-2026-12-15_21.25.16.txt')
            with open(path, 'w') as out:
                out.write(TABLE[:200])
            time.sleep(0.1)
            with open(path, 'a') as out:
                out.write(TABLE[200:])
        threading.Thread(target=later, daemon=True).start()


def ticks_answer(command, game):
    """The server's tickcost: the chat's first line at once, the report a little later, from the logger and in chat."""
    if command.startswith('/void_reclaimer debug tickcost'):
        game.append(CHAT + 'Timing 28 of our tick handlers over 200 ticks; the report follows')

        def later():
            time.sleep(0.5)
            for line in REPORT:
                game.append(SERVER + line)
            for line in REPORT:
                game.append(CHAT + line)
        threading.Thread(target=later, daemon=True).start()


class FrameCostCommand(unittest.TestCase):
    def test_the_table_is_waited_for_summed_up_and_copied(self):
        with Game(frames_answer) as game:
            out = os.path.join(game.root, 'kept', 'arena.txt')
            result = game.quick('framecost', '120', out)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(game.commands, ['/vrclient framecost 120'])
            lines = result.stdout.splitlines()
            self.assertTrue(lines[0].startswith('Frame cost over 120 frames'), lines[0])
            self.assertIn("the game's drawing of it 2.83 ms mean", lines[0])
            self.assertEqual(lines[1], '  render/Path00: 100.0 µs mean, 200.0 µs worst, 1.00 calls a frame, 0.5% of the frame')
            # Ten paths, then where the table is.
            self.assertEqual(sum(1 for line in lines if line.startswith('  render/')), 10)
            self.assertIn('framecost-2026-12-15_21.25.16.txt (copied to ' + out + ')', lines[-1])
            with open(out, encoding='utf-8') as kept:
                self.assertEqual(kept.read(), TABLE)

    def test_it_says_what_drew_the_frames_the_card_or_the_cpu(self):
        for renderer, said in (('llvmpipe (LLVM 17.0.6, 256 bits)', 'in software on the CPU (quick.sh start --gpu'),
                               ('NVIDIA GeForce RTX 3080/PCIe/SSE2', 'the graphics card')):
            with Game(frames_answer) as game:
                with open(os.path.join(game.root, 'run', 'logs', 'latest.log'), 'w') as log:
                    log.write('[21:00:00] [Render thread/INFO] [minecraft/Minecraft]: OpenGL Renderer: ' + renderer + '\n')
                result = game.quick('framecost', '120')
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                drawn = [line for line in result.stdout.splitlines() if line.startswith('drawn on: ')]
                self.assertEqual(len(drawn), 1, result.stdout)
                self.assertTrue(drawn[0].startswith('drawn on: ' + renderer + ', ' + said), drawn[0])
                self.assertTrue(result.stdout.splitlines()[-1].startswith('table: '))

    def test_no_renderer_logged_says_nothing_of_it(self):
        with Game(frames_answer) as game:
            result = game.quick('framecost', '120')
            self.assertNotIn('drawn on:', result.stdout)

    def test_no_frames_given_runs_the_games_default(self):
        with Game(frames_answer) as game:
            result = game.quick('framecost')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(game.commands, ['/vrclient framecost'])

    def test_a_table_from_before_the_call_is_not_taken(self):
        with Game(lambda command, game: None) as game:
            stale = os.path.join(game.root, 'run', 'logs', 'framecost-9999-99-99_99.99.99.txt')
            with open(stale, 'w') as out:
                out.write(TABLE)
            os.utime(stale, (1_000_000_000, 1_000_000_000))
            result = game.quick('framecost', '120', wait=2)
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no framecost file in run/logs after 2s', result.stderr)

    def test_a_refusal_ends_it_at_once(self):
        def refuse(command, game):
            game.append(CHAT + 'A frame cost measurement is already running: 80 of 300 frames left')
        with Game(refuse) as game:
            began = time.monotonic()
            result = game.quick('framecost', '120', wait=20)
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('framecost: A frame cost measurement is already running', result.stderr)
            self.assertLess(time.monotonic() - began, 10)

    def test_a_word_for_frames_is_a_usage_error(self):
        with Game(frames_answer) as game:
            self.assertEqual(game.quick('framecost', 'many').returncode, 2)


class TickCostCommand(unittest.TestCase):
    def test_the_report_is_waited_for_summed_up_and_copied(self):
        with Game(ticks_answer) as game:
            out = os.path.join(game.root, 'kept', 'tick.txt')
            result = game.quick('tickcost', '200', out)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(game.commands, ['/void_reclaimer debug tickcost 200'])
            lines = result.stdout.splitlines()
            self.assertEqual(lines[0], REPORT[0])
            self.assertEqual(lines[1:6], REPORT[1:6])
            self.assertTrue(lines[6].startswith('The rest of the server tick'), lines[6])
            self.assertEqual(lines[7], 'report: ' + out)
            with open(out) as kept:
                self.assertEqual(kept.read().splitlines(), REPORT)

    def test_a_report_from_before_the_call_is_not_taken(self):
        with Game(lambda command, game: None) as game:
            game.append(*(SERVER + line for line in REPORT))
            result = game.quick('tickcost', '200', wait=2)
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no tick cost report in the log after 2s', result.stderr)

    def test_a_refusal_ends_it_at_once(self):
        def refuse(command, game):
            game.append(CHAT + 'A tick cost measurement is already running: 40 of 200 ticks left')
        with Game(refuse) as game:
            result = game.quick('tickcost', '200', wait=20)
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('tickcost: A tick cost measurement is already running', result.stderr)


class CommandNoGameTook(unittest.TestCase):
    def test_it_does_not_wait_for_the_next_client(self):
        with Game(lambda command, game: None) as game:
            game.stop.set()
            game.thread.join()
            result = game.quick('cmd', '/vrphoto sheet drone')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('the game took no command', result.stderr)
            self.assertFalse(os.path.exists(os.path.join(game.root, 'run', 'debug', 'commands.txt')))


if __name__ == '__main__':
    unittest.main()
