#!/usr/bin/env python3
"""tools/mod_wiki.py: every block and item in the lang gets an entry, a hidden key keeps its text off the page, a recipe shows its
machine and milestone, "used in" is the recipes read backwards, pictures resolve through the models, and --check refuses a section
with no intro. The page is the same each time and never written into the repo.
Run: python3 tools/test_mod_wiki.py"""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import mod_wiki as wiki  # noqa: E402

M = wiki.model()


class Entries(unittest.TestCase):
    def test_every_block_and_item_has_an_entry(self):
        ids = wiki.lang_ids(M['lang'])
        self.assertEqual(sum(k == 'item' for k in ids.values()), len([k for k in M['lang'] if k.startswith('item.void_reclaimer.') and k.count('.') == 2]))
        self.assertEqual(set(ids), set(M['entries']))
        self.assertGreater(len(M['entries']), 300)
        self.assertEqual(wiki.check(M), [])
        sections = {sid for sid, *_ in wiki.SECTIONS}
        self.assertTrue(all(e['section'] in sections for e in M['entries'].values()))

    def test_tooltip_is_the_description(self):
        self.assertEqual(M['entries']['helm']['desc'], M['lang']['block.void_reclaimer.helm.tooltip'])

    def test_a_hidden_prefix_removes_the_description(self):
        hidden = wiki.load_hidden() + [('block.void_reclaimer.helm', 'test')]
        m = wiki.model(hidden=hidden)
        helm = m['entries']['helm']
        self.assertTrue(helm['hidden'])
        self.assertIsNone(helm['desc'])
        page = wiki.entry_html(m, helm)
        self.assertIn('Helm', page, 'a hidden entry keeps its name')
        self.assertNotIn("pilot&#x27;s chair", page)
        self.assertNotIn('How to get it', page)
        self.assertTrue(wiki.model(hidden=[('helm', 'by id')])['entries']['helm']['hidden'], 'a line may name the id alone')
        self.assertFalse(M['entries']['helm']['hidden'])

    def test_the_seeded_story_prefixes(self):
        self.assertTrue(wiki.is_hidden('log.void_reclaimer.anything', wiki.load_hidden()))
        self.assertTrue(all(why for _, why in wiki.load_hidden()))

    def test_a_recipe_shows_its_machine_and_milestone(self):
        helm = M['entries']['helm']
        self.assertEqual([r['how'] for r in helm['made']], ['Replicator'])
        self.assertEqual(helm['ms'], ['starship'])
        page = wiki.entry_html(M, helm)
        self.assertIn('<b>Replicator</b>', page)
        self.assertIn('<a href="#ms-starship">', page)
        self.assertIn('Circuit', page)
        circuit = wiki.entry_html(M, M['entries']['circuit'])
        self.assertIn('<b>Fabricator</b>', circuit)
        self.assertIn('Found in', circuit, 'a loot table is a way to get it too')
        self.assertIn('<b>Spinner</b>', wiki.entry_html(M, M['entries']['carbon_thread']), "progression.py's custom machines count")

    def test_used_in_is_the_reverse_of_the_recipes(self):
        self.assertIn('void_reclaimer:helm', M['entries']['circuit']['used'])
        self.assertIn('void_reclaimer:hull_plating_slab', M['entries']['hull_plating']['used'])
        self.assertIn('<a href="#e-helm">Helm</a>', wiki.entry_html(M, M['entries']['circuit']))
        self.assertNotIn('void_reclaimer:helm', M['entries']['helm']['used'])

    def test_a_tag_input_counts_as_its_members(self):
        for tag, members in wiki.tags().items():
            ours = [x.split(':')[1] for x in members if x.startswith('void_reclaimer:')]
            takers = [r for r in M['rows'] if tag in r['inp'] and r['out'] and r['out'][0].startswith('void_reclaimer:')]
            if ours and takers:
                self.assertIn(takers[0]['out'][0].replace('fluid:', ''), M['entries'][ours[0]]['used'], tag)
                return
        self.fail('no tag of ours is a recipe input any more: pick another test')


class Pictures(unittest.TestCase):
    def test_a_flat_item_uses_layer0(self):
        self.assertTrue(wiki.texture_path('void_reclaimer:item/circuit').endswith('textures/item/circuit.png'))

    def test_a_block_item_uses_its_block_models_face(self):
        path = wiki.texture_path('void_reclaimer:item/hull_plating')
        self.assertIsNotNone(path)
        self.assertIn('/textures/block/', path)

    def test_no_texture_is_no_picture(self):
        self.assertIsNone(wiki.texture_path('void_reclaimer:item/no_such_thing'))
        self.assertIsNone(wiki.picture('no_such_thing'))
        self.assertTrue(wiki.picture('circuit').startswith('data:image/png;base64,iVBOR'))
        self.assertGreater(sum(bool(e['pic']) for e in M['entries'].values()), 250)


class Page(unittest.TestCase):
    def test_same_each_time_and_kept_out_of_the_repo(self):
        with tempfile.TemporaryDirectory() as tmp:
            a, b = os.path.join(tmp, 'a.html'), os.path.join(tmp, 'b.html')
            for path in (a, b):
                self.assertEqual(wiki.main(['--html', path]), 0)
            with open(a) as fa, open(b) as fb:
                page = fa.read()
                self.assertEqual(page, fb.read())
        has = lambda part: self.assertTrue(part in page, part)  # noqa: E731 (a short failure, not the whole page)
        has("<title>Reclaimer's Handbook</title>")
        for sid, *_ in wiki.SECTIONS:
            has(f'<h2 id="{sid}">')
        self.assertLess(page.index('id="start"'), page.index('id="progression"'))
        self.assertLess(page.index('id="mods"'), page.index('id="index"'))
        has('id="q"')
        has('image-rendering:pixelated')
        has('id="ms-first_dust"')
        has('<li class="s"><a href="#e-helm">Helm</a></li>')
        inside = os.path.join(wiki.ROOT, 'docs', 'mod-wiki-test.html')
        self.addCleanup(lambda: os.path.exists(inside) and os.remove(inside))
        self.assertEqual(wiki.main(['--html', inside]), 2)
        self.assertFalse(os.path.exists(inside))


class Check(unittest.TestCase):
    def test_a_missing_intro_fails(self):
        with tempfile.TemporaryDirectory() as tmp:
            shutil.copytree(wiki.WIKI, tmp, dirs_exist_ok=True)
            self.assertEqual(wiki.check(M, tmp), [])
            os.remove(os.path.join(tmp, 'ships.md'))
            problems = wiki.check(M, tmp)
        self.assertEqual(len(problems), 1)
        self.assertIn('Ships and stations', problems[0])

    def test_an_id_with_no_entry_fails(self):
        m = dict(M, entries={k: v for k, v in M['entries'].items() if k != 'helm'})
        self.assertEqual(wiki.check(m), ['block void_reclaimer:helm has no entry and no line in docs/wiki/hidden.txt'])
        self.assertEqual(wiki.check(dict(m, hidden=M['hidden'] + [('helm', 'test')])), [])

    def test_a_hidden_line_needs_a_reason(self):
        self.assertTrue(wiki.check(dict(M, hidden=[('log.', '')])))

    def test_a_placeholder_intro_fails(self):
        with tempfile.TemporaryDirectory() as tmp:
            shutil.copytree(wiki.WIKI, tmp, dirs_exist_ok=True)
            with open(os.path.join(tmp, 'hud.md'), 'w') as f:
                f.write('Placeholder: the HUD (written later).\n')
            with open(os.path.join(tmp, 'mods.md'), 'w') as f:
                f.write('Placeholder: the other mods (written in mod-wiki-mods).\n')
            problems = wiki.check(M, tmp)
        self.assertEqual(problems, ['section "The HUD and waypoints": docs/wiki/hud.md is still a placeholder: write its intro'])

    def test_every_written_intro_is_a_real_one(self):
        for _sid, _title, name in wiki.SECTIONS:
            with open(os.path.join(wiki.WIKI, name)) as f:
                text = f.read()
            if name not in wiki.NOT_YET:
                self.assertNotIn(wiki.PLACEHOLDER, text, name)
                self.assertGreaterEqual(len(text.split()), 60, name)

    def test_a_sources_line_is_how_to_get_it(self):
        e = M['entries']['crystal_ice']
        self.assertEqual(e['made'], [])
        self.assertIn(wiki.load_sources()['crystal_ice'], e['other'])
        self.assertIn(wiki.load_sources()['crystal_ice'], wiki.entry_html(M, e))
        bare = wiki.model(sources={})
        self.assertEqual(bare['entries']['crystal_ice']['other'], [])

    def test_an_entry_with_no_way_to_get_it_fails(self):
        sources = {k: v for k, v in M['sources'].items() if k != 'crystal_ice'}
        m = wiki.model(sources=sources)
        self.assertEqual(wiki.check(m),
                         ['block void_reclaimer:crystal_ice shows no way to get it: add a line to docs/wiki/sources.txt (or hidden.txt)'])
        self.assertEqual(wiki.check(wiki.model(sources=sources, hidden=M['hidden'] + [('crystal_ice', 'test')])), [])

    def test_a_sources_line_needs_an_entry(self):
        self.assertEqual(wiki.check(dict(M, sources=dict(M['sources'], no_such_block='Nowhere.'))),
                         ['docs/wiki/sources.txt: void_reclaimer:no_such_block has no entry'])

    def test_sources_file_format(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'sources.txt')
            with open(path, 'w') as f:
                f.write('# a comment\n\nvoid_reclaimer:a_block  Found here.\nb_item Made there.\n')
            self.assertEqual(wiki.load_sources(path), {'a_block': 'Found here.', 'b_item': 'Made there.'})

    def test_command_line(self):
        out = subprocess.run([sys.executable, os.path.join(HERE, 'mod_wiki.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(out.returncode, 0, out.stdout + out.stderr)


if __name__ == '__main__':
    unittest.main()
