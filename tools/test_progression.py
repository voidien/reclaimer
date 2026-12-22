#!/usr/bin/env python3
"""Tests for progression.py on made-up recipe data: python3 tools/test_progression.py"""
import json
import os
import pathlib
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import progression  # noqa: E402


def recipe(cost, **more):
    return dict({'type': 'void_reclaimer:replicator', 'category': 'void_reclaimer:blocks', 'milestone': 'void_reclaimer:awakening', 'ticks': 200,
                 'cost': {'void_reclaimer:' + kind: amount for kind, amount in zip(progression.DUST, cost)},
                 'result': {'count': 1, 'id': 'void_reclaimer:made_up'}}, **more)


class TwoPrices(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.data = progression.DATA
        progression.DATA = self.dir.name
        os.makedirs(os.path.join(self.dir.name, 'recipe/replicator'))

    def tearDown(self):
        progression.DATA = self.data
        self.dir.cleanup()

    def write(self, name, body):
        with open(os.path.join(self.dir.name, 'recipe/replicator', name + '.json'), 'w') as file:
            json.dump(body, file)

    def test_a_recipe_that_takes_components_shows_its_price_in_dust_alone_too(self):
        self.write('with_parts', recipe((64, 41, 20, 60), inputs=[{'count': 2, 'ingredient': {'tag': 'void_reclaimer:components/circuit'}}],
                                        dust_only={'void_reclaimer:metallic': 90.0, 'void_reclaimer:silicate': 65.0, 'void_reclaimer:ice': 20.0, 'void_reclaimer:carbon': 70.0}))
        self.write('plain', recipe((8, 0, 0, 2)))
        rows = {row['id']: row for row in progression.replicator_rows({})}
        self.assertEqual([90, 65, 20, 70], rows['with_parts']['alone'])
        self.assertEqual([64, 41, 20, 60], rows['with_parts']['cost'])
        self.assertIsNone(rows['plain']['alone'])
        text = progression.render({})
        self.assertIn('| 64 / 41 / 20 / 60 | 10 s | 2 #void_reclaimer:components/circuit | 90 / 65 / 20 / 70 |', text)
        self.assertIn('| 8 / 0 / 0 / 2 | 10 s |  |  |', text)
        self.assertIn('| Dust | Time | Also takes | Or dust alone |', text)


class PartFacts(unittest.TestCase):
    def test_a_modules_least_body_is_read_from_the_item(self):
        facts = progression.part_facts()
        self.assertEqual('Colossus', facts['ion_drive']['body'])
        self.assertEqual('Mech', facts['uplink_module']['body'])
        self.assertIsNone(facts['mag_boots']['body'])


if __name__ == '__main__':
    unittest.main()
