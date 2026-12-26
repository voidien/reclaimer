#!/usr/bin/env python3
"""tools/wiki_look.py: the wiki pages' colours are the game's (Kit.java, the dust kinds' data), the script on the CC wiki's first screen calls
only functions the Helm has, coloured code keeps its text, and the drawings are the same each time.
Run: python3 tools/test_wiki_look.py"""
import html
import json
import os
import re
import sys
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import cc_wiki  # noqa: E402
import mod_wiki  # noqa: E402
import wiki_look as look  # noqa: E402

ROOT = os.path.dirname(HERE)


def read(path):
    with open(os.path.join(ROOT, path)) as file:
        return file.read()


class Colours(unittest.TestCase):
    def test_the_kits_colours_are_the_games(self):
        kit = dict(re.findall(r'int ([A-Z_]+) = 0xFF([0-9A-Fa-f]{6});', read('src/main/java/com/voidreclaimer/client/screen/Kit.java')))
        for name, colour in look.KIT.items():
            self.assertEqual(colour.upper(), '#' + kit[name].upper(), name)

    def test_the_art_colours_are_the_style_guides(self):
        guide = read('docs/design/ui.md')
        self.assertIn(f'| Panel middle (the kit 2 sprite) | `{look.PANEL}` |', guide)
        self.assertIn(f'| Corners | `{look.BRASS}` brass |', guide)

    def test_a_dust_has_its_own_colour(self):
        for kind, colour in look.DUST.items():
            data = json.loads(read(f'src/generated/resources/data/void_reclaimer/void_reclaimer/dust_kind/{kind}.json'))
            self.assertEqual(colour, f'#{data["color"]:06X}', kind)
        self.assertEqual(set(look.DUST), set(mod_wiki.prog.DUST))


class Drawings(unittest.TestCase):
    def test_the_same_each_time(self):
        self.assertEqual(look.asteroid(), look.asteroid())
        self.assertEqual(look.stars(), look.stars())
        for fill in [colour for faces in look.BLOCKS.values() for colour in faces[:1]]:
            self.assertIn(fill, look.asteroid(), 'every kind of block shows')

    def test_the_name_is_read_out_and_drawn(self):
        mark = look.wordmark(("RECLAIMER'S", 'HANDBOOK'), "Reclaimer's Handbook")
        self.assertTrue(mark.startswith('<h1 aria-label="Reclaimer&#x27;s Handbook">'), mark[:60])
        with self.assertRaises(KeyError):
            look.wordmark(('Z',), 'Z')

    def test_everything_adrift_and_every_section_has_its_picture(self):
        m = mod_wiki.model()
        self.assertEqual(mod_wiki.adrift(m).count('class="pic"'), len(mod_wiki.ADRIFT))
        self.assertEqual(set(mod_wiki.SECTION_PICS), {sid for sid, *_ in mod_wiki.SECTIONS})
        for item in mod_wiki.SECTION_PICS.values():
            self.assertTrue(mod_wiki.small(m, item), item)


class Code(unittest.TestCase):
    def test_coloured_code_keeps_its_text(self):
        code = 'local a = "x < y" -- not "text"\nif a then print(\'end\') end'
        out = look.lua(code)
        self.assertEqual(html.unescape(re.sub(r'<[^>]+>', '', out)), code)
        self.assertIn('<span class="lt">&quot;x &lt; y&quot;</span>', out)
        self.assertIn('<span class="lc">-- not &quot;text&quot;</span>', out)
        self.assertEqual(out.count('class="lw"'), 4, 'local, if, then, end: not the one in a text')

    def test_the_first_script_calls_what_the_helm_has(self):
        helm = {x['name'] for x in cc_wiki.by_type(cc_wiki.model()['methods'])['void_reclaimer:helm']}
        called = set(re.findall(r'helm\.(\w+)\(', cc_wiki.FIRST_SCRIPT))
        self.assertGreaterEqual(len(called), 4)
        self.assertLessEqual(called, helm)

    def test_the_opening_says_nothing_to_editors(self):
        out = cc_wiki.for_players(cc_wiki.read('docs/CC_PERIPHERALS.md').split('\n## Events\n')[0])
        self.assertNotIn('python3', out)
        self.assertIn('peripheral.wrap(side)', out)
        self.assertIn('(#guide)', out)


if __name__ == '__main__':
    unittest.main()
