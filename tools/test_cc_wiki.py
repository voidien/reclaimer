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
        for path in list(wiki.java_files(wiki.CC)) + list(wiki.java_files(wiki.FUNCTIONS)):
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
        self.assertEqual(method('void_reclaimer:hull_door', 'open')['blocks'], ['hull_door', 'hull_hatch', 'pressure_door'])
        self.assertIsNotNone(method('void_reclaimer:iris_hatch', 'isOpen'), "an abstract class's functions go to each subclass's type")
        self.assertIsNotNone(method('void_reclaimer:ore_prospector', 'scan'), 'two nested classes named Peripheral keep their own types')
        self.assertIsNotNone(method('void_reclaimer:cortex', 'getBody'))
        self.assertIsNotNone(method('modem', 'open'), "the Relay's additional modem type")

    def test_a_shared_function_is_its_peripherals(self):
        heat = method('void_reclaimer:heater', 'getHeat')
        self.assertIn('/compat/functions/', heat['file'], 'written where any computer mod may call it')
        self.assertEqual((heat['target'], heat['args']), ('HeaterBlockEntity', []))
        shared = [x for x in M['methods'] if '/compat/functions/' in x['file']]
        self.assertGreaterEqual(len(shared), 130)
        self.assertEqual([x['name'] for x in shared if not x['types']], [], 'shared functions with no block to call them on')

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

    def test_a_generic_peripheral_has_its_block_entitys_type(self):
        types = {x['name']: set() for x in M['methods']}
        for x in M['methods']:
            types[x['name']].update(x['types'])
        self.assertIn('void_reclaimer:gyroscope', types['getTurn'])
        self.assertEqual({'void_reclaimer:cover_frame'}, types['getCover'])
        self.assertEqual({'wired_hull_plate', 'wired_hull_plate_shaped', 'wired_conduit'}, M['type_blocks']['void_reclaimer:wired_plate'])
        everything = set().union(*types.values())
        for block in ('reaction_wheel_gyroscope', 'hull_lamp', 'light_strip', 'nav_light', 'wired_hull_plate', 'cover_frames'):
            self.assertNotIn('void_reclaimer:' + block, everything)

    def test_coverage(self):
        cov = wiki.coverage(M)
        # Which blocks have none is the page's to say (EveryBlockEntityHasAPeripheralOrAReasonTest); here, that the tool finds them and their reasons.
        self.assertLessEqual({'dense_core', 'dust', 'relic_core', 'relic_locker'}, {t for t, *_ in cov['missing']})
        self.assertEqual([t for t, *_, r in cov['missing'] if r == 'NO REASON ON THE PAGE'], [])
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
        self.assertEqual(self.check('| Lamps | `void_reclaimer:ship_light`, `helm` | lights |\n'), [])
        self.assertEqual(len(self.check('| Lamps | `void_reclaimer:ship_light`, `hull_lamp` | lights |\n')), 1, 'a block is not a type')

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


class RomPages(unittest.TestCase):
    """The ROM help pages (help vr/index, help vr/<topic>): every shown function in the index, the story left out, kept current."""
    HIDDEN = wiki.hidden_list()
    PAGES = wiki.rom_pages(M, HIDDEN)

    def test_the_pages_in_the_repo_are_current(self):
        self.assertEqual([], wiki.rom_stale(M), 'run python3 tools/cc_wiki.py --rom')

    def test_a_changed_or_extra_page_is_stale(self):
        with tempfile.TemporaryDirectory() as root:
            wiki.write_rom(M, root)
            folder = os.path.join(root, wiki.ROM_HELP)
            with open(os.path.join(folder, 'helm.md'), 'a') as f:
                f.write('more\n')
            open(os.path.join(folder, 'gone.md'), 'w').close()
            self.assertEqual(['helm.md', 'gone.md'], wiki.rom_stale(M, root))

    def test_the_cc_sheet_is_a_page_and_stale_when_changed_or_missing(self):
        self.assertEqual(wiki.read(wiki.CC_SHEET), self.PAGES['cc-api.md'])
        self.assertIn('`help vr/cc-api`', self.PAGES['index.md'])
        with tempfile.TemporaryDirectory() as root:
            wiki.write_rom(M, root)
            page = os.path.join(root, wiki.ROM_HELP, 'cc-api.md')
            with open(page, 'a') as f:
                f.write('more\n')
            self.assertEqual(['cc-api.md'], wiki.rom_stale(M, root))
            os.remove(page)
            self.assertEqual(['cc-api.md'], wiki.rom_stale(M, root))

    def test_the_index_lists_every_function_of_a_shown_page(self):
        kept, topics = wiki.rom_sections(M, self.HIDDEN[0])
        shown = {t for t, _, _ in kept}
        index = self.PAGES['index.md']
        missing = [wiki.signature(x) for x in M['methods'] if topics.get(x['cls']) in shown and wiki.signature(x) not in index]
        self.assertEqual([], missing)
        self.assertIn('setInput(', index)
        self.assertIn('## helm: Helm', index)

    def test_a_section_whose_blocks_are_all_left_out_stays_out(self):
        pages = wiki.rom_pages(M, ({'helm'}, []))
        self.assertNotIn('helm.md', pages)
        self.assertNotIn('setInput(', pages['index.md'])
        self.assertIn('helm.md', self.PAGES)

    def test_the_left_out_sections_are_not_pages(self):
        for name in ('data-cores-and-log-shards-as-disks.md', 'blocks-with-no-peripheral.md', 'coming-next.md'):
            self.assertNotIn(name, self.PAGES)
        self.assertNotIn('Programs saved', ''.join(self.PAGES.values()))

    def test_no_story_word_or_left_out_name_reaches_the_rom(self):
        words = self.HIDDEN[1]
        self.assertTrue(words)
        hits = [(name, w) for name, text in self.PAGES.items() for w in words if re.search(r'\b' + re.escape(w), text, re.I)]
        self.assertEqual([], hits)

    def test_scrub_drops_a_story_sentence_and_a_story_item(self):
        self.assertEqual('Makes oxygen. Uses water.', wiki.scrub('Makes oxygen. Feeds the Spires. Uses water.', ['Spire']))
        self.assertEqual('- kept', wiki.scrub('- kept\n- `setGlobe("earth")`: the Earth', ['Earth']))

    def test_a_table_becomes_a_list(self):
        text = wiki.rom_text('| Function | Returns |\n|---|---|\n| `f(a)` | the [thing](x.md) **now** |')
        self.assertEqual('- `f(a)`: the thing now\n', text)

    def test_no_heading_in_the_rom_has_code(self):
        # CC's help draws a heading's `code` span twice ("The `hud` APIhud API"), so headings go plain
        self.assertEqual('## The dock program\n', wiki.rom_text('### The `dock` program'))
        hits = [(name, line) for name, text in self.PAGES.items() for line in text.split('\n') if line.startswith('#') and '`' in line]
        self.assertEqual([], hits)

    def test_check_fails_on_a_stale_page(self):
        real = wiki.rom_stale
        wiki.rom_stale = lambda m, root=wiki.ROOT: ['helm.md']
        try:
            self.assertEqual(1, wiki.main(['--check']))
        finally:
            wiki.rom_stale = real

    def test_history_notes_are_left_out(self):
        self.assertEqual('A Relay is a modem: it works.\n', wiki.rom_text("A Relay is a modem (since 2026-11-16): it works."))
        self.assertEqual('Sets power.\n', wiki.rom_text("Sets power (the owner's answers, `n1214e-q-thr-*`)."))
        self.assertEqual('Takes (a few) FE.\n', wiki.rom_text('Takes (a few) FE.'))


if __name__ == '__main__':
    unittest.main()
