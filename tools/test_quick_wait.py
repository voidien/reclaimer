#!/usr/bin/env python3
"""`tools/client-test/quick.sh wait WHAT [TIMEOUT]` returns as soon as a thing happens, and exits 1 saying what never came (quick-wait).

Each case runs a copy of quick.sh in a folder of its own, beside stand-ins: an xt.py that writes the open screen's list on F6 while a file
says a screen is open (and counts the presses), and an `import`, `magick`, `identify` and `convert` on the PATH that hand out made-up
pictures. So no game, display or ImageMagick is needed.

    python3 tools/test_quick_wait.py
"""
import os
import shutil
import stat
import subprocess
import tempfile
import threading
import time
import unittest

QUICK = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test', 'quick.sh')

# xt.py: every press is noted; F6 writes the list while `screen-open` holds a title (the real game writes it when the outlines turn on).
FAKE_XT = '''import os, sys
with open('xt-presses.txt', 'a') as out:
    out.write(' '.join(sys.argv[1:]) + '\\n')
if sys.argv[1:] == ['key', 'F6'] and os.path.exists('screen-open'):
    os.makedirs('run/debug', exist_ok=True)
    with open('screen-open') as title, open('run/debug/gui.txt', 'w') as out:
        out.write(title.read().strip() + '\\n  10 10  100 x 20  Done\\nNo overlaps\\n')
'''

# Pictures: `import` writes the next frame named in frames.txt (the last one again once they run out), `magick compare` says how many
# pixels differ (0 for the same frame, 5000 otherwise); `identify` and `convert` say "many colours" and "no loading line" for wait_world.
FAKE_BIN = {
    'import': '''#!/usr/bin/env bash
out=${!#}
case "$out" in png:-) echo frame; exit 0 ;; esac
first=$(head -1 frames.txt)
[ "$(wc -l < frames.txt)" -gt 1 ] && sed -i 1d frames.txt
echo "$first" > "$out"
''',
    'magick': '''#!/usr/bin/env bash
[ "$1" = compare ] || exit 1
if cmp -s "${@: -3:1}" "${@: -2:1}"; then echo 0 >&2; else echo 5000 >&2; exit 1; fi
''',
    'identify': '#!/usr/bin/env bash\ncat >/dev/null; echo 200\n',
    # `loading` holds how much of the "Loading terrain" line shows (none when it is missing).
    'convert': '#!/usr/bin/env bash\ncat >/dev/null; cat loading 2>/dev/null || echo 0\n',
}


class Folder:
    """A fresh folder with quick.sh, the stand-ins and an empty client log."""

    def __enter__(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = self.tmp.name
        os.makedirs(os.path.join(self.root, 'tools', 'client-test'))
        os.makedirs(os.path.join(self.root, 'build'))
        os.makedirs(os.path.join(self.root, 'bin'))
        shutil.copy(QUICK, os.path.join(self.root, 'tools', 'client-test', 'quick.sh'))
        self.write('tools/client-test/xt.py', FAKE_XT)
        for name, body in FAKE_BIN.items():
            path = self.write('bin/' + name, body)
            os.chmod(path, os.stat(path).st_mode | stat.S_IXUSR)
        self.write('build/client-test.log', '')
        self.write('frames.txt', 'one\n')
        return self

    def __exit__(self, *exc):
        self.tmp.cleanup()

    def write(self, name, text, mode='w'):
        path = os.path.join(self.root, name)
        with open(path, mode) as out:
            out.write(text)
        return path

    def later(self, seconds, name, text, mode='w'):
        """Writes a file after a while, as the game would while the wait runs."""
        timer = threading.Timer(seconds, self.write, (name, text, mode))
        timer.start()
        return timer

    def presses(self):
        path = os.path.join(self.root, 'xt-presses.txt')
        if not os.path.exists(path):
            return 0
        with open(path) as presses:
            return presses.read().count('key F6')

    def wait(self, *args):
        env = dict(os.environ, PATH=os.path.join(self.root, 'bin') + os.pathsep + os.environ['PATH'])
        began = time.monotonic()
        result = subprocess.run(['bash', os.path.join(self.root, 'tools', 'client-test', 'quick.sh'), 'wait', *args],
                                env=env, cwd=self.root, capture_output=True, text=True, timeout=60)
        result.took = time.monotonic() - began
        return result


CHAT = '[12:00:00] [Render thread/INFO] [net.minecraft.client.gui.components.ChatComponent/]: [CHAT] '


class WaitChat(unittest.TestCase):
    def test_a_new_line_ends_the_wait_and_is_printed(self):
        with Folder() as f:
            f.later(0.8, 'build/client-test.log', CHAT + 'Built test scene arena\n', 'a')
            result = f.wait('chat', 'Built test scene', '10')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(result.stdout.strip(), 'Built test scene arena')
            self.assertLess(result.took, 5)

    def test_a_line_from_before_the_call_does_not_count(self):
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'Built test scene arena\n')
            result = f.wait('chat', 'Built test scene', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no chat line with "Built test scene" in 1s', result.stderr)
            # The limit is kept to the fraction: whole seconds (bash's SECONDS) once ended a 2 s wait after 1.6 s.
            self.assertGreaterEqual(result.took, 1)

    def test_a_log_line_that_is_not_chat_does_not_count(self):
        with Folder() as f:
            f.later(0.3, 'build/client-test.log', '[Server thread/INFO]: Built test scene arena\n', 'a')
            self.assertEqual(f.wait('chat', 'Built test scene', '1').returncode, 1)

    def test_no_text_is_a_usage_error(self):
        with Folder() as f:
            self.assertEqual(f.wait('chat').returncode, 2)


class WaitChatSince(unittest.TestCase):
    """--since-cmd and --since (quick-wait-since): a reply that came after the command was sent, before the wait began, counts."""

    def test_a_reply_after_the_last_cmd_counts(self):
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'Built test scene old\n')
            # quick.sh cmd notes the log's size as it sends: here, after the old line.
            f.write('build/client-test.cmd-mark', '%d\n' % os.path.getsize(os.path.join(f.root, 'build/client-test.log')))
            f.write('build/client-test.log', CHAT + 'Built test scene arena\n', 'a')
            result = f.wait('chat', '--since-cmd', 'Built test scene', '5')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(result.stdout.strip(), 'Built test scene arena')
            self.assertLess(result.took, 2)

    def test_a_line_before_the_last_cmd_does_not_count(self):
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'Built test scene old\n')
            f.write('build/client-test.cmd-mark', '%d\n' % os.path.getsize(os.path.join(f.root, 'build/client-test.log')))
            result = f.wait('chat', '--since-cmd', 'Built test scene', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)

    def test_no_cmd_counts_from_now_and_says_so(self):
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'Built test scene old\n')
            result = f.wait('chat', '--since-cmd', 'Built test scene', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no cmd sent since the client started; counting from now', result.stderr)
            # A mark past the log's end (the log emptied by a restart) is no mark.
            f.write('build/client-test.cmd-mark', '99999\n')
            result = f.wait('chat', '--since-cmd', 'Built test scene', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('counting from now', result.stderr)
            f.later(0.5, 'build/client-test.log', CHAT + 'Built test scene new\n', 'a')
            self.assertEqual(f.wait('chat', '--since-cmd', 'Built test scene', '5').stdout.strip(), 'Built test scene new')

    def test_since_an_offset(self):
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'Built test scene one\n')
            middle = os.path.getsize(os.path.join(f.root, 'build/client-test.log'))
            f.write('build/client-test.log', CHAT + 'Built test scene two\n', 'a')
            self.assertEqual(f.wait('chat', '--since', '0', 'Built test scene', '2').stdout.strip(), 'Built test scene one')
            self.assertEqual(f.wait('chat', '--since', str(middle), 'Built test scene', '2').stdout.strip(), 'Built test scene two')
            result = f.wait('chat', '--since', '99999', 'Built test scene', '1')
            self.assertEqual(result.returncode, 2)
            self.assertIn('past the log', result.stderr)
            self.assertEqual(f.wait('chat', '--since', 'x', 'Built', '1').returncode, 2)
            self.assertEqual(f.wait('chat', '--bogus', 'Built', '1').returncode, 2)
            self.assertEqual(f.wait('chat', '--since-cmd').returncode, 2)

    def test_cmd_notes_the_size_and_start_clears_it(self):
        quick = open(QUICK).read()
        cmd = quick[quick.index('\nask() {'):]
        self.assertLess(cmd.index('> "$CMD_MARK"'), cmd.index('send "$1"'), 'the mark is the size before the command goes')
        self.assertTrue(quick[quick.index('\ncmd)'):].startswith('\ncmd)\n    ask "$2"'), '`cmd` goes through ask')
        start = quick[quick.index(': > "$LOG"'):]
        self.assertLess(start.index('rm -f "$CMD_MARK"'), start.index('./gradlew'))
        with Folder() as f:
            f.write('build/client-test.log', CHAT + 'hello\n')
            # The stand-in game takes the command at once: the file is gone as the real game reads and removes it.
            os.makedirs(os.path.join(f.root, 'run', 'debug'))
            remover = threading.Thread(target=self._take, args=(f,))
            remover.start()
            env = dict(os.environ, PATH=os.path.join(f.root, 'bin') + os.pathsep + os.environ['PATH'])
            subprocess.run(['bash', os.path.join(f.root, 'tools', 'client-test', 'quick.sh'), 'cmd', '/say x'], env=env, cwd=f.root,
                           capture_output=True, text=True, timeout=30)
            remover.join()
            with open(os.path.join(f.root, 'build/client-test.cmd-mark')) as mark:
                self.assertEqual(mark.read().strip(), str(len(CHAT + 'hello\n')))

    @staticmethod
    def _take(f):
        path = os.path.join(f.root, 'run', 'debug', 'commands.txt')
        for _ in range(100):
            if os.path.exists(path):
                os.remove(path)
                return
            time.sleep(0.05)


class WaitScreen(unittest.TestCase):
    def test_a_screen_that_opens_ends_the_wait(self):
        with Folder() as f:
            f.later(0.8, 'screen-open', 'ShellPickerScreen in a 640 x 360 GUI')
            result = f.wait('screen', 'shellpicker', '10')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(result.stdout.strip(), 'ShellPickerScreen')

    def test_any_screen_will_do_with_no_name(self):
        with Folder() as f:
            f.write('screen-open', 'InventoryScreen in a 640 x 360 GUI')
            result = f.wait('screen')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertEqual(result.stdout.strip(), 'InventoryScreen')

    def test_a_lone_number_is_the_timeout(self):
        with Folder() as f:
            result = f.wait('screen', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no screen open in 1s', result.stderr)
            self.assertLess(result.took, 10)

    def test_no_screen_leaves_the_hud_mode_as_it_was(self):
        # With no screen a look steps the HUD's four modes on by two and back by two: four presses. A limit this short gives one look.
        with Folder() as f:
            self.assertEqual(f.wait('screen', '0.1').returncode, 1)
            self.assertEqual(f.presses(), 4)

    def test_another_screen_does_not_count_and_is_named(self):
        with Folder() as f:
            f.write('screen-open', 'InventoryScreen in a 640 x 360 GUI')
            result = f.wait('screen', 'Replicator', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('with "Replicator" in its title', result.stderr)
            self.assertIn('the last open: InventoryScreen', result.stderr)


class WaitStill(unittest.TestCase):
    def test_a_picture_that_settles_ends_the_wait(self):
        with Folder() as f:
            f.write('frames.txt', 'a\nb\nc\nd\nd\n')
            result = f.wait('still', '0.6', '10')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('still for 0.6s', result.stdout)
            # Four changes a quarter second apart, then 0.6 s unchanged.
            self.assertGreater(result.took, 1.2)

    def test_a_picture_that_keeps_changing_times_out(self):
        with Folder() as f:
            f.write('frames.txt', ''.join(f'{n}\n' for n in range(200)))
            result = f.wait('still', '1', '2')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('kept changing', result.stderr)

    def test_a_change_under_the_allowance_counts_as_still(self):
        with Folder() as f:
            f.write('frames.txt', ''.join(f'{n}\n' for n in range(200)))
            env_allow = os.environ.get('VR_STILL_PIXELS')
            os.environ['VR_STILL_PIXELS'] = '6000'
            try:
                result = f.wait('still', '0.5', '5')
            finally:
                if env_allow is None:
                    del os.environ['VR_STILL_PIXELS']
                else:
                    os.environ['VR_STILL_PIXELS'] = env_allow
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


class WaitWorld(unittest.TestCase):
    def test_a_joined_world_on_screen_ends_the_wait(self):
        with Folder() as f:
            f.later(0.5, 'build/client-test.log', '[Server thread/INFO]: Dev joined the game\n', 'a')
            result = f.wait('world', '10')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('in the world', result.stdout)

    def test_a_world_that_never_settles_fails(self):
        with Folder() as f:
            f.write('build/client-test.log', '[Server thread/INFO]: Dev joined the game\n')
            f.write('loading', '500\n')
            result = f.wait('world', '2')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('the world did not settle in 2 s', result.stderr)

    def test_no_join_times_out(self):
        with Folder() as f:
            result = f.wait('world', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn("no 'joined the game' after 1 s", result.stderr)


class WaitFile(unittest.TestCase):
    def test_a_file_that_comes_ends_the_wait(self):
        with Folder() as f:
            f.later(0.6, 'done.txt', 'ok')
            result = f.wait('file', 'done.txt', '10')
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertLess(result.took, 5)

    def test_no_file_times_out(self):
        with Folder() as f:
            result = f.wait('file', 'done.txt', '1')
            self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
            self.assertIn('no done.txt in 1s', result.stderr)


class WaitUsage(unittest.TestCase):
    def test_an_unknown_thing_is_a_usage_error(self):
        with Folder() as f:
            result = f.wait('rain')
            self.assertEqual(result.returncode, 2)
            self.assertIn('usage: quick.sh wait', result.stderr)


if __name__ == '__main__':
    unittest.main()
