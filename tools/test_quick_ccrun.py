#!/usr/bin/env python3
"""`tools/client-test/quick.sh ccrun NAME [ARGS...]` runs a program at the open CC computer's prompt and prints what it showed (quick-ccrun).

quick.sh puts the runner tools/client-test/vrrun.lua on the computer as `vrrun`, types `vrrun NAME ARGS` and waits for the runner's
/vrrun.done in the computer's folder, then prints /vrrun.out. The script runs in a copy beside a stand-in xt.py that acts as computer 7's
shell would (FAKE_RUN says how the program ends), so no game is needed. The runner itself runs under a plain Lua (lua5.4 or lua, skipped
when neither is installed) with stand-ins for CC's fs, term and shell.

    python3 tools/test_quick_ccrun.py
"""
import os
import shutil
import subprocess
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
QUICK = os.path.join(HERE, 'client-test', 'quick.sh')
RUNNER = os.path.join(HERE, 'client-test', 'vrrun.lua')
CC_TEXT = os.path.join(HERE, 'client-test', 'cc_text.py')
COMPUTERS = os.path.join('run', 'saves', 'vrtest', 'computercraft', 'computer')

# xt.py as computer 7's shell: `type "mkdir X"` makes X in its folder; `type` refuses a text with a tab (as the real one refuses what it
# cannot type); every call is noted; Return after a `vrrun` line "runs" it as FAKE_RUN says: ok, failed, or hang (output, no end).
FAKE_XT = '''import os, sys
computer = os.path.join(%r, '7')
with open('xt-calls.txt', 'a') as calls:
    calls.write(' '.join(sys.argv[1:]) + '\\n')
if sys.argv[1] == 'type':
    if '\\t' in sys.argv[2]:
        sys.exit('xt.py: cannot type a tab')
    if sys.argv[2].startswith('mkdir '):
        os.makedirs(os.path.join(computer, sys.argv[2][6:]), exist_ok=True)
    with open('typed.txt', 'w') as typed:
        typed.write(sys.argv[2])
elif sys.argv[1:] == ['key', 'Return'] and open('typed.txt').read().startswith('vrrun '):
    run = os.environ.get('FAKE_RUN', 'ok')
    where = os.path.join(%r, os.environ.get('VR_CC_ID') or '7')
    if run == 'frame':
        # CC's own bytes: two drawing characters (128 + 12 and 128 + 28), a word and an ISO-8859-1 e acute.
        with open(os.path.join(where, 'vrrun.out'), 'wb') as out:
            out.write(b'\\x8c\\x9c bad\\xe9\\n')
        run = 'ok'
    else:
        with open(os.path.join(where, 'vrrun.out'), 'w') as out:
            out.write('ran ' + open('typed.txt').read()[6:] + '\\n' + ('No such program' if run == 'failed' else 'second line'))
    if run != 'hang':
        with open(os.path.join(where, 'vrrun.done'), 'w') as done:
            done.write(run)
''' % (COMPUTERS, COMPUTERS)


def read(path):
    """A file's text, or None when there is none."""
    if not os.path.exists(path):
        return None
    with open(path) as text:
        return text.read()


def ccrun(*args, env_add=None, stale=False):
    """Runs `quick.sh ccrun ARGS` in a fresh folder with an older computer 3; returns the run, computer 7's and 3's files and the xt calls."""
    with tempfile.TemporaryDirectory() as root:
        os.makedirs(os.path.join(root, 'tools', 'client-test'))
        shutil.copy(QUICK, os.path.join(root, 'tools', 'client-test', 'quick.sh'))
        shutil.copy(RUNNER, os.path.join(root, 'tools', 'client-test', 'vrrun.lua'))
        shutil.copy(CC_TEXT, os.path.join(root, 'tools', 'client-test', 'cc_text.py'))
        with open(os.path.join(root, 'tools', 'client-test', 'xt.py'), 'w') as xt:
            xt.write(FAKE_XT)
        os.makedirs(os.path.join(root, COMPUTERS, '3'))
        if stale:
            # The last run's end, left on computer 3.
            for name, text in (('vrrun.out', 'an old run'), ('vrrun.done', 'ok')):
                with open(os.path.join(root, COMPUTERS, '3', name), 'w') as old:
                    old.write(text)
        with open(os.path.join(root, 'typed.txt'), 'w'):
            pass
        env = {k: v for k, v in os.environ.items() if k not in ('FAKE_RUN', 'VR_CC_ID', 'VR_CC_WAIT')}
        env.update(env_add or {})
        result = subprocess.run(['bash', os.path.join(root, 'tools', 'client-test', 'quick.sh'), 'ccrun', *args], env=env, cwd=root,
                                capture_output=True, text=True, timeout=60)
        files = sorted(os.path.relpath(os.path.join(d, f), os.path.join(root, COMPUTERS))
                       for d, dirs, fs in os.walk(os.path.join(root, COMPUTERS)) for f in fs + dirs)
        calls_path = os.path.join(root, 'xt-calls.txt')
        calls = (read(calls_path) or '').splitlines()
        return result, files, calls


class QuickCcrun(unittest.TestCase):
    def test_cc_drawing_characters_print_as_the_sextants_with_the_same_cells_lit(self):
        result, files, calls = ccrun('frame', env_add={'FAKE_RUN': 'frame'})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        # 12 lights the middle row (cells 3 and 4), 28 the middle row and the bottom left (3, 4 and 5).
        self.assertEqual(result.stdout, '\U0001FB0B\U0001FB1A bad\u00e9\n')

    def test_every_drawing_character_is_the_unicode_block_with_its_cells(self):
        import sys
        import unicodedata
        sys.path.insert(0, os.path.join(HERE, 'client-test'))
        import cc_text
        self.assertEqual(cc_text.drawing(0), ' ')
        for n in range(1, 32):
            cells = ''.join(str(k + 1) for k in range(5) if n >> k & 1)
            want = 'LEFT HALF BLOCK' if cells == '135' else 'BLOCK SEXTANT-' + cells
            self.assertEqual(unicodedata.name(cc_text.drawing(n)), want, 'drawing character %d' % (128 + n))
        self.assertEqual(cc_text.cc_text(b'a\xa9\x80\x9f'), 'a\u00a9 \U0001FB1D', 'ISO-8859-1 above 159, plain below 128, 128 and 159 drawn')

    def test_a_program_that_ends_well_prints_what_it_showed(self):
        result, files, calls = ccrun('hello', 'a', 'b')
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertEqual(result.stdout, 'ran hello a b\nsecond line\n')
        self.assertIn('7/vrrun', files, 'the runner is on the open computer')
        self.assertNotIn('7/vrput', ' '.join(files), 'the marker folder went')
        self.assertEqual(calls[-2:], ['type vrrun hello a b', 'key Return'])

    def test_a_program_that_fails_prints_its_error_and_exits_1(self):
        result, _, _ = ccrun('nothing', env_add={'FAKE_RUN': 'failed'})
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn('No such program', result.stdout)
        self.assertIn('nothing failed on computer 7', result.stderr)

    def test_a_program_that_never_ends_times_out_with_what_it_showed(self):
        result, _, _ = ccrun('loop', env_add={'FAKE_RUN': 'hang', 'VR_CC_WAIT': '1'})
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertIn('ran loop', result.stdout)
        self.assertIn('did not end in 1s', result.stderr)

    def test_the_last_runs_end_does_not_count(self):
        result, _, _ = ccrun('loop', env_add={'FAKE_RUN': 'hang', 'VR_CC_ID': '3', 'VR_CC_WAIT': '1'}, stale=True)
        self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
        self.assertNotIn('an old run', result.stdout)
        self.assertIn('did not end in 1s', result.stderr)

    def test_an_id_skips_the_marker(self):
        result, files, calls = ccrun('hello', env_add={'VR_CC_ID': '3'})
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn('3/vrrun', files)
        self.assertFalse(any(call.startswith('type mkdir') for call in calls), calls)

    def test_a_line_xt_cannot_type_runs_nothing(self):
        result, _, calls = ccrun('hello', 'a\tb')
        self.assertNotEqual(result.returncode, 0)
        self.assertEqual(calls[-1], 'type vrrun hello a\tb', 'no Return after the refused line')

    def test_no_prompt_open_says_so(self):
        # Computer 7's folder is never made when the marker is typed nowhere: the stand-in makes it only for a prompt, so point it elsewhere.
        result, _, _ = ccrun('hello', env_add={'VR_WORLD': 'other'})
        self.assertEqual(result.returncode, 1)
        self.assertIn("shell prompt", result.stderr)

    def test_no_name_is_a_usage_error(self):
        result, _, _ = ccrun()
        self.assertEqual(result.returncode, 2)


LUA = shutil.which('lua5.4') or shutil.which('lua')

# Stand-ins for CC's APIs: fs on a real folder, a terminal that tracks its cursor, and a shell whose programs are Lua functions.
STUBS = r'''
local root = os.getenv("ROOT")
fs = {
    open = function(path, mode)
        local f = assert(io.open(root .. path, mode))
        return { write = function(s) f:write(s) end, flush = function() f:flush() end, close = function() f:close() end }
    end,
    delete = function(path) os.remove(root .. path) end,
}
local y = 1
local screen = {}
local native = {
    write = function(s) screen[#screen + 1] = s end,
    blit = function(s) screen[#screen + 1] = s end,
    scroll = function(n) end,
    getCursorPos = function() return 1, y end,
    setCursorPos = function(_, ny) y = ny end,
    getSize = function() return 51, 19 end,
}
local current = native
term = {
    current = function() return current end,
    redirect = function(t) local old = current; current = t; return old end,
}
function printError(s) native.write(tostring(s)) end
local programs = {
    hello = function(...)
        local t = term.current()
        t.write("hello " .. table.concat({ ... }, " "))
        t.setCursorPos(1, 2)
        t.write("at the bottom")
        t.scroll(1)
        t.setCursorPos(1, 2)
        t.blit("blitted", "0000000", "fffffff")
        return true
    end,
    bad = function() return false end,
    boom = function() error("boom", 0) end,
}
shell = { run = function(name, ...) return programs[name](...) end }
'''


@unittest.skipUnless(LUA, 'no Lua installed to run the runner under')
class Runner(unittest.TestCase):
    def run_runner(self, *args):
        with tempfile.TemporaryDirectory() as root:
            script = os.path.join(root, 'main.lua')
            with open(script, 'w') as out:
                out.write(STUBS + '\nlocal chunk = assert(loadfile(%r))\nchunk(...)\n' % RUNNER)
            result = subprocess.run([LUA, script, *args], env=dict(os.environ, ROOT=root), capture_output=True, text=True, timeout=30)
            self.assertEqual(result.returncode, 0, result.stderr)
            return read(os.path.join(root, 'vrrun.out')), read(os.path.join(root, 'vrrun.done'))

    def test_what_the_program_shows_is_written_line_by_line(self):
        out, done = self.run_runner('hello', 'a', 'b')
        self.assertEqual(out, 'hello a b\nat the bottom\nblitted')
        self.assertEqual(done, 'ok')

    def test_a_program_that_fails_is_failed(self):
        self.assertEqual(self.run_runner('bad')[1], 'failed')

    def test_a_program_that_errors_is_failed_with_its_error(self):
        out, done = self.run_runner('boom')
        self.assertEqual(done, 'failed')
        self.assertIn('boom', out)


if __name__ == '__main__':
    unittest.main()
