#!/usr/bin/env python3
"""`xt.py type` plans every key before pressing one (tools/client-test/xt_keys.py): any printable ASCII character types, Shift comes from the
keyboard map, and a character no key types stops the whole text before the first key, never halfway (2026-12-15: '%' and '+' stopped a Lua
line midway, and the Return after it sent the half). A stand-in US keyboard map, so no X display is needed.

    python3 tools/test_xt_keys.py
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), 'client-test'))
import xt_keys  # noqa: E402

PLAIN = set("abcdefghijklmnopqrstuvwxyz0123456789 `-=[]\;',./")
SHIFTED = set('ABCDEFGHIJKLMNOPQRSTUVWXYZ~!@#$%^&*()_+{}|:"<>?')


def us_keyboard(ks):
    if ks in (0xFF0D, 0xFF09):
        return False
    ch = chr(ks) if ks < 0x110000 else ''
    return False if ch in PLAIN else True if ch in SHIFTED else None


class XtKeysTest(unittest.TestCase):
    def test_every_printable_ascii_character_types(self):
        text = ''.join(chr(c) for c in range(0x20, 0x7F))
        steps = xt_keys.plan(text, us_keyboard)
        self.assertEqual(len(steps), len(text))
        self.assertEqual([chr(ks) for ks, _ in steps], list(text), 'each keysym is the character itself')

    def test_shift_comes_from_the_keyboard_map(self):
        self.assertEqual(xt_keys.plan('a+b%', us_keyboard), [(ord('a'), False), (ord('+'), True), (ord('b'), False), (ord('%'), True)])

    def test_return_and_tab_are_named_keys(self):
        self.assertEqual(xt_keys.plan('\n\t', us_keyboard), [(0xFF0D, False), (0xFF09, False)])

    def test_a_character_no_key_types_stops_the_whole_text_first(self):
        with self.assertRaises(ValueError) as e:
            xt_keys.plan('print(1) é ☃', us_keyboard)
        self.assertIn("'☃'", str(e.exception))
        self.assertIn("'é'", str(e.exception))
        self.assertIn('nothing was typed', str(e.exception))


if __name__ == '__main__':
    unittest.main()
