#!/usr/bin/env python3
"""tools/cc_wiki.py: it finds every @LuaFunction and turns its Java signature into Lua arguments and returns, gives each the peripheral
types of the blocks it serves, reads which bundled programs call what, counts the blocks with no peripheral, checks a guide's Lua against
the functions that exist, and writes a page that is the same each time, never into the repo.
Run: python3 tools/test_cc_wiki.py"""
import os
import re
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cc_wiki as wiki  # noqa: E402

M = wiki.model()


def method(peripheral_type, name):
    found = [x for x in wiki.by_type(M['methods']).get(peripheral_type, []) if x['name'] == name]
    return found[0] if found else None


class ReadsTheCode(unittest.TestCase):
    def test_every_lua_function_is_found(self):
        count = 0
        for path in wiki.java_files(wiki.CC):
            count += len(re.findall(r'@LuaFunction\b', wiki.blank(wiki.slurp(path))))
        self.assertEqual(count, len(M['methods']), 'a @LuaFunction the parser missed, or one it found twice')
        self.assertGreater(count, 400)

    def test_signature_becomes_lua(self):
        self.assertEqual(wiki.signature(method('void_reclaimer:helm', 'setInput')),
                         'setInput(surge: number, sway: number, heave: number, roll: number, pitch: number, yaw: number)')
        self.assertEqual(wiki.signature(method('void_reclaimer:helm', 'holdPosition')),
                         'holdPosition([x: number], [y: number], [z: number]) -> boolean')
        self.assertEqual(method('void_reclaimer:helm', 'getAutopilot')['lua_ret'], 'table or nil', 'a @Nullable return is "or nil"')
        self.assertEqual(wiki.signature(method('void_reclaimer:vessel_sensor', 'range')),
                         'range(dx: number, dy: number, dz: number, [reach: number]) -> table')

    def test_the_target_and_cc_context_are_no_arguments(self):
        listen = method('void_reclaimer:helm', 'listen')
        self.assertEqual(listen['target'], 'HelmBlockEntity')
        self.assertEqual(listen['args'], [], 'the block entity and the IComputerAccess CC hands in are not Lua arguments')

    def test_types_come_from_the_blocks(self):
        self.assertIn('void_reclaimer:bio_engine', method('void_reclaimer:chemical_thruster', 'getThrottle')['types'],
                      'a block entity that extends the target is served too')
        self.assertEqual(method('void_reclaimer:hull_door', 'open')['blocks'], ['hull_door', 'hull_hatch'])
        self.assertIsNotNone(method('void_reclaimer:iris_hatch', 'isOpen'), "an abstract class's functions go to each subclass's type")
        self.assertIsNotNone(method('void_reclaimer:ore_prospector', 'scan'), 'two nested classes named Peripheral keep their own types')
        self.assertIsNotNone(method('void_reclaimer:cortex', 'getBody'))
        self.assertIsNotNone(method('modem', 'open'), "the Relay's additional modem type")

    def test_events(self):
        names = {e['name'] for e in M['events']}
        self.assertIn('vr_autopilot_done', names)
        self.assertGreaterEqual(len(names), 40)
        done = [e for e in M['events'] if e['name'] == 'vr_autopilot_done'][0]
        self.assertTrue(any(s.startswith('Helm') for s in done['told_at']), done['told_at'])

    def test_used_by_follows_the_variable(self):
        self.assertEqual(M['lua'][('void_reclaimer:helm', 'getLastAutopilotEnd')], ['programs/dock.lua', 'programs/goto.lua', 'programs/intercept.lua'])
        self.assertIn('programs/vessels.lua', M['lua'][('void_reclaimer:vessel_sensor', 'scan')], 'pcall(sensor.scan) is a call')
        self.assertNotIn(('void_reclaimer:vessel_sensor', 'getPosition'), M['lua'], "here's helm.getPosition() is the Helm's, not the sensor's")

    def test_coverage(self):
        cov = wiki.coverage(M)
        self.assertEqual(sorted(t for t, *_ in cov['missing']), ['dense_core', 'relic_core', 'relic_locker'])
        self.assertTrue(all(r != 'NO REASON ON THE PAGE' for *_, r in cov['missing']))
        self.assertIn('vessel_sensor', cov['plain'])
        self.assertIn(('pocket', 'cortex', 'void_reclaimer:cortex', 'void_reclaimer:cortex'), cov['upgrades'])


class ChecksAGuide(unittest.TestCase):
    def check(self, text):
        return wiki.check_guide(M, text)

    def test_the_ships_guide_names_only_what_exists(self):
        self.assertEqual(self.check(wiki.read(wiki.GUIDE)), [], 'docs/cc/ships-guide.md names a function or event the code has not')
        self.assertGreater(len(re.findall(r'```lua', wiki.read(wiki.GUIDE))), 8, 'the guide lost its code blocks, so the check checks little')

    def test_a_right_guide_passes(self):
        self.assertEqual(self.check('Call `getAutopilot()`, then wait for `vr_autopilot_done`.\n\n```lua\n'
                                    'local helm = peripheral.find("void_reclaimer:helm")\nhelm.listen()\nprint(helm.getLastAutopilotEnd())\n'
                                    'local screen = peripheral.find("monitor")\nscreen.blit("a")\n```\n'), [])

    def test_a_function_the_block_has_not(self):
        problems = self.check('```lua\nlocal helm = peripheral.find("void_reclaimer:helm")\nhelm.jump("Home")\n```\n')
        self.assertEqual(len(problems), 1)
        self.assertIn('helm.jump()', problems[0])

    def test_a_function_no_block_has(self):
        self.assertTrue(self.check('```lua\nlocal p = peripheral.wrap("back")\np.flyToTheMoon()\n```\n'))
        self.assertTrue(self.check('Then call `flyToTheMoon()`.\n'))

    def test_an_event_or_type_that_is_not_ours(self):
        self.assertTrue(self.check('Wait for `vr_ship_exploded`.\n'))
        self.assertTrue(self.check('```lua\nlocal x = peripheral.find("void_reclaimer:warp_core")\n```\n'))

    def test_the_guides_own_functions_and_cc_libraries_are_left_alone(self):
        self.assertEqual(self.check('```lua\nlocal function steer(x) return x end\nsteer(1)\nos.pullEvent("timer")\n```\n'
                                    'It calls `steer()`, `os.startTimer()` and `print()`.\n'), [])


class WritesThePage(unittest.TestCase):
    def test_same_each_time_and_kept_out_of_the_repo(self):
        with tempfile.TemporaryDirectory() as tmp:
            a, b = os.path.join(tmp, 'a.html'), os.path.join(tmp, 'b.html')
            for path in (a, b):
                self.assertEqual(wiki.main(['--html', path]), 0)
            self.assertEqual(wiki.slurp(a), wiki.slurp(b))
            page = wiki.slurp(a)
        for part in ('id="start"', 'id="guide"', 'id="events"', 'id="programs"', 'id="reference"', 'id="index"', 'id="coverage"', 'id="q"'):
            self.assertIn(part, page)
        self.assertIn('getLastAutopilotEnd', page)
        self.assertIn('name="viewport" content="width=device-width', page)
        self.assertIn('<meta name="claude:search"', page)
        self.assertEqual(page.count('<table'), page.count('<div class="scroll"><table'))
        self.assertEqual(page.count('</table>'), page.count('</table></div>'))
        self.assertIn('<table class="stack"><tr class="h"><th>Function</th>', page)
        inside = os.path.join(wiki.ROOT, 'docs', 'cc-wiki-test.html')
        self.addCleanup(lambda: os.path.exists(inside) and os.remove(inside))
        self.assertEqual(wiki.main(['--html', inside]), 2)
        self.assertFalse(os.path.exists(inside))

    def test_markdown(self):
        out = wiki.markdown('## A b\n| x | y |\n|---|---|\n| `f()` | **z** |\n\n- one\n  more\n\n```lua\na < b\n```\n', 'p-')
        self.assertIn('<section class="s" id="p-a-b">', out)
        self.assertIn('<td><code>f()</code></td><td><b>z</b></td>', out)
        self.assertIn('<li>one more</li>', out)
        self.assertIn('a &lt; b', out)

    def test_command_line(self):
        out = subprocess.run([sys.executable, os.path.join(HERE, 'cc_wiki.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(out.returncode, 0, out.stdout + out.stderr)


if __name__ == '__main__':
    unittest.main()
