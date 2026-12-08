#!/usr/bin/env python3
"""tools/integration_report.py: it finds a planted id in a temp data tree under its use, skips other namespaces, and prints the
machine table from the design doc. Run: python3 tools/test_integration_report.py"""
import io
import os
import sys
import tempfile
import unittest
from contextlib import redirect_stdout

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import integration_report as report  # noqa: E402


def write(root, path, text):
    full = os.path.join(root, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, 'w', encoding='utf-8') as handle:
        handle.write(text)


class IntegrationReportTest(unittest.TestCase):
    def tree(self, folder):
        data = 'src/generated/resources/data/void_reclaimer/'
        write(folder, data + 'recipe/press_a.json',
              '{"type": "create:pressing", "ingredients": [{"item": "tfmg:steel_ingot"}], "results": [{"id": "minecraft:stone"}]}')
        write(folder, data + 'tags/item/components/plate.json', '{"values": ["#c:plates/iron", {"id": "#tfmg:plates", "required": false}]}')
        write(folder, data + 'loot_table/blocks/ore.json', '{"name": "createaddition:copper_wire"}')
        write(folder, 'src/main/java/com/x/A.java', 'var id = ResourceLocation.parse("createpropulsion:thruster");\n')
        write(folder, 'src/main/resources/assets/x/models/block/b.json', '{"textures": {"all": "create:block/brass_casing"}}')
        write(folder, data + 'recipe/plain.json', '{"type": "minecraft:crafting_shaped", "x": "notcreate:thing", "y": "sable:z"}')

    def test_a_planted_id_is_found_under_its_use(self):
        with tempfile.TemporaryDirectory() as folder:
            self.tree(folder)
            found = report.scan(folder)
            self.assertIn('create:pressing', found[('create', 'recipe type')])
            self.assertIn('tfmg:steel_ingot', found[('tfmg', 'recipe')])
            self.assertIn('#tfmg:plates', found[('tfmg', 'tag')])
            self.assertIn('createaddition:copper_wire', found[('createaddition', 'loot table')])
            self.assertIn('createpropulsion:thruster', found[('createpropulsion', 'code')])
            self.assertIn('create:block/brass_casing', found[('create', 'model or texture')])
            every = {i for ids in found.values() for i in ids}
            self.assertNotIn('create:thing', every)
            self.assertFalse(any(i.startswith('sable:') for i in every))

    def test_the_report_counts_ids_and_lists_files_on_request(self):
        with tempfile.TemporaryDirectory() as folder:
            self.tree(folder)
            out = io.StringIO()
            with redirect_stdout(out):
                report.main(['--root', folder, '--ns', 'tfmg', '--files'])
            text = out.getvalue()
            self.assertIn('tfmg: 2 distinct ids, 2 mentions', text)
            self.assertIn('tag (1):', text)
            self.assertIn('press_a.json', text)
            self.assertNotIn('create:pressing', text)

    def test_machines_prints_the_design_docs_table(self):
        with tempfile.TemporaryDirectory() as folder:
            write(folder, 'docs/design/ships-and-stations.md',
                  '## X\n\n%s (test)\n\n| Ours | Theirs |\n|---|---|\n| Electrolyzer | none |\n\n## Next\n' % report.MACHINES_HEADING)
            out = io.StringIO()
            with redirect_stdout(out):
                self.assertEqual(0, report.main(['--root', folder, '--machines']))
            self.assertIn('| Electrolyzer | none |', out.getvalue())
            self.assertNotIn('## Next', out.getvalue())

    def test_the_real_design_doc_has_the_table(self):
        self.assertIsNotNone(report.machines())


if __name__ == '__main__':
    unittest.main()
