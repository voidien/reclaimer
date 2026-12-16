#!/usr/bin/env python3
"""The look regression check's pure part (tools/client-test/look_regress.py): the looks read from `/vrphoto screen`'s list, the patterns,
the tolerance, quick.sh compare's words, and the report and its verdict. No client, no ImageMagick: a stand-in comparer.

    python3 tools/test_look_regress.py
"""
import json
import os
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test'))
import look_regress as lr  # noqa: E402

CATALOGUE = """[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen] shell_picker: the Uplink Seat's list
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen] far_screens: an alias of control: the far screens list's machines
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen] control: the terminal's Control tab: a named vessel
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen]     control no_readout: the Artificial Mass picked: a block
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen]     control empty: not aboard a grid
[22:01:02] [Render thread/INFO] [minecraft/ChatComponent]: [CHAT] control: the terminal's Control tab
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen] vanilla_chest: a chest
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen]     vanilla_chest 1: one row
[22:01:02] [Render thread/INFO] [void_reclaimer/]: [screen] control: the terminal's Control tab: a named vessel
"""


def png(path, w, h):
    raw = b''.join(b'\x00' + b'\x00' * (3 * w) for _ in range(h))
    chunk = lambda t, d: struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d))
    with open(path, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw))
                + chunk(b'IEND', b''))


class CatalogueTest(unittest.TestCase):
    def test_screens_and_states_in_order_once_without_aliases(self):
        self.assertEqual(lr.parse_catalogue(CATALOGUE.splitlines()),
                         ['shell_picker', 'control', 'control:no_readout', 'control:empty', 'vanilla_chest', 'vanilla_chest:1'])

    def test_patterns_take_a_screen_with_its_states_or_one_state(self):
        looks = lr.parse_catalogue(CATALOGUE.splitlines()) + lr.SCENES
        self.assertEqual(lr.select(looks, ['control']), ['control', 'control:no_readout', 'control:empty'])
        self.assertEqual(lr.select(looks, ['control:empty']), ['control:empty'])
        self.assertEqual(lr.select(looks, ['vanilla_*']), ['vanilla_chest', 'vanilla_chest:1'])
        self.assertEqual(lr.select(looks, ['scene:*']), lr.SCENES)
        self.assertEqual(lr.select(looks, ['scene']), [])
        self.assertEqual(lr.select(looks, []), looks)

    def test_file_names(self):
        self.assertEqual(lr.file_name('control:empty'), 'control-empty.png')
        self.assertEqual(lr.file_name('scene:arena-mech'), 'scene-arena-mech.png')


class ToleranceTest(unittest.TestCase):
    def test_pixels_and_shares(self):
        self.assertEqual(lr.parse_tolerance('200'), ('px', 200))
        self.assertEqual(lr.allowed_pixels(lr.parse_tolerance('0.02%'), 1280, 720), 184)
        self.assertEqual(lr.allowed_pixels(lr.parse_tolerance('200'), 1280, 720), 200)
        for bad in ('-1', 'abc', '101%', '1.5'):
            with self.assertRaises(ValueError):
                lr.parse_tolerance(bad)

    def test_verdict_at_the_edge(self):
        t = lr.parse_tolerance('100')
        self.assertEqual(lr.verdict(100, 1280, 720, t), 'same')
        self.assertEqual(lr.verdict(101, 1280, 720, t), 'changed')
        self.assertEqual(lr.verdict(0, 1280, 720, lr.parse_tolerance('0')), 'same')

    def test_an_animated_look_allows_its_animation(self):
        t = lr.parse_tolerance('0.02%')
        self.assertEqual(lr.verdict(921, 1280, 720, t, 'scene:arena-drone'), 'same')
        self.assertEqual(lr.verdict(922, 1280, 720, t, 'scene:arena-drone'), 'changed')
        self.assertEqual(lr.verdict(300, 1280, 720, t, 'control'), 'changed')
        self.assertEqual(lr.verdict(300, 1280, 720, t, 'assembly'), 'same')
        self.assertEqual(lr.verdict(300, 1280, 720, t, 'assembly:small'), 'same')
        self.assertEqual(lr.verdict(300, 1280, 720, t, 'assembly_x'), 'changed')
        self.assertEqual(lr.verdict(2000, 1280, 720, lr.parse_tolerance('2000'), 'scene:arena-mech'), 'same')


class CompareWordsTest(unittest.TestCase):
    def test_identical_and_differ(self):
        self.assertEqual(lr.parse_compare('identical (within 3% colour difference)\n'), (0, '', None))
        self.assertEqual(lr.parse_compare('5417 pixels differ, of a 1280x720 picture, inside 300x200+10+20\n/r/build/client-shots/compare.png\n'),
                         (5417, '300x200+10+20', '/r/build/client-shots/compare.png'))

    def test_words_it_cannot_read_stop_it(self):
        with self.assertRaises(ValueError):
            lr.parse_compare('no shot called x\n')


class CheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        t = self.tmp.name
        self.base, self.now, self.out = (os.path.join(t, n) for n in ('base', 'now', 'out'))
        os.makedirs(self.base)
        os.makedirs(self.now)
        for name in ('a.png', 'b.png', 'c.png', 'gone.png', 'd-one.png'):
            png(os.path.join(self.base, name), 4, 4)
        with open(os.path.join(self.base, 'looks.txt'), 'w') as f:
            f.write('a\nb\nc\ngone\nd:one\n')
        lr.write_manifest(self.base, 'abc1234', ['a', 'b', 'c', 'gone', 'd:one'])
        for name in ('a.png', 'b.png', 'd-one.png', 'new.png'):
            png(os.path.join(self.now, name), 4, 4)
        png(os.path.join(self.now, 'c.png'), 5, 4)
        with open(os.path.join(self.now, 'looks.txt'), 'w') as f:
            f.write('a\nb\nc\nd:one\nnew\n')
        self.marked = os.path.join(t, 'compare.png')

    def tearDown(self):
        self.tmp.cleanup()

    def compare(self, quick, a, b):
        name = os.path.basename(a)
        if name == 'a.png':
            return 'identical (within 3% colour difference)\n'
        png(self.marked, 4, 4)
        return {'b.png': '9 pixels differ, of a 4x4 picture, inside 3x3+0+0\n',
                'd-one.png': '1 pixels differ, of a 4x4 picture, inside 1x1+0+0\n'}[name] + self.marked + '\n'

    def test_each_look_gets_its_verdict(self):
        rows, meta = lr.check(self.base, self.now, self.out, '1', compare=self.compare)
        got = {look: status for look, status, _ in rows}
        self.assertEqual(got, {'a': 'same', 'b': 'changed', 'c': 'changed', 'gone': 'missing', 'd:one': 'same', 'new': 'new'})
        self.assertEqual(meta['commit'], 'abc1234')
        self.assertTrue(lr.failed(rows))
        detail = dict((look, d) for look, _, d in rows)
        self.assertIn('size 5x4, was 4x4', detail['c'])
        self.assertIn(os.path.join(self.out, 'b-diff.png'), detail['b'])
        self.assertTrue(os.path.exists(os.path.join(self.out, 'b-diff.png')))
        self.assertIn('9 pixels (56.250%)', detail['b'])
        with open(os.path.join(self.out, 'report.txt')) as f:
            report = f.read()
        self.assertIn('baseline of abc1234', report)
        self.assertIn('2 changed, 1 missing, 1 new, 2 same', report)
        self.assertLess(report.index('changed  b'), report.index('same     a'))

    def test_patterns_limit_what_counts_as_missing(self):
        rows, _ = lr.check(self.base, self.now, self.out, '1', patterns=['a'], compare=self.compare)
        self.assertNotIn('gone', [look for look, _, _ in rows])

    def test_only_a_new_look_does_not_fail(self):
        self.assertFalse(lr.failed([('a', 'same', ''), ('n', 'new', 'no baseline')]))
        self.assertTrue(lr.failed([('a', 'same', ''), ('g', 'missing', '')]))

    def test_manifest_keeps_the_commit_and_looks(self):
        with open(os.path.join(self.base, 'manifest.json')) as f:
            meta = json.load(f)
        self.assertEqual(meta['looks'], ['a', 'b', 'c', 'gone', 'd:one'])
        self.assertRegex(meta['recorded'], r'^\d{4}-\d\d-\d\d \d\d:\d\d$')


if __name__ == '__main__':
    unittest.main()
