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
        self.assertEqual(set(ids) - wiki.left_out(M['hidden']), set(M['entries']))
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
        self.assertTrue(wiki.picture('circuit').endswith('textures/item/circuit.png'))
        self.assertGreater(sum(bool(e['pic']) for e in M['entries'].values()), 250)

    def test_one_sheet_holds_every_picture(self):
        page = wiki.html_page(M)
        self.assertLessEqual(page.count('data:'), 3, 'a handful of data URIs at most: the page can be checked for sharing')
        self.assertEqual(page.count(M['sheet']), 1)
        pictured = [e for e in M['entries'].values() if e['pic']]
        self.assertEqual(set(M['cells']), {e['pic'] for e in pictured})
        self.assertEqual(len(set(M['cells'].values())), len(M['cells']), 'one cell a picture')
        for e in pictured:
            x, y = M['cells'][e['pic']]
            self.assertIn(f'<i class="pic" style="background-position:-{x}px -{y}px"></i>', wiki.entry_html(M, e), e['id'])
        self.assertIn('<span class="nopic"></span>', wiki.entry_html(M, next(e for e in M['entries'].values() if not e['pic'])))

    def test_a_cell_is_the_picture_at_32_px(self):
        import base64
        import io
        from PIL import Image
        sheet, cells = wiki.sprite_sheet([wiki.picture('circuit'), wiki.picture('circuit')])
        self.assertEqual(list(cells), [wiki.picture('circuit')])
        image = Image.open(io.BytesIO(base64.b64decode(sheet.split(',', 1)[1]))).convert('RGBA')
        self.assertEqual(image.size, (32, 32))
        with Image.open(wiki.picture('circuit')) as source:
            source = source.convert('RGBA')
            self.assertEqual(source.size, (16, 16))
            for x, y in ((0, 0), (5, 9), (15, 15), (8, 3)):
                self.assertEqual(image.getpixel((2 * x, 2 * y)), source.getpixel((x, y)))
                self.assertEqual(image.getpixel((2 * x + 1, 2 * y + 1)), source.getpixel((x, y)))
        # A strip of its own: which of the game's pictures are animated changes with the art.
        colours = [(200, 30, 30, 255), (30, 200, 30, 255), (30, 30, 200, 255), (200, 200, 30, 255)]
        strip = Image.new('RGBA', (16, 64))
        for frame, colour in enumerate(colours):
            strip.paste(colour, (0, 16 * frame, 16, 16 * frame + 16))
            strip.putpixel((3 + frame, 16 * frame + 5), (0, 0, 0, 0))
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'strip.png')
            strip.save(path)
            top = wiki.cell(path)
        self.assertEqual(top.size, (32, 32))
        first = strip.crop((0, 0, 16, 16)).resize((32, 32), Image.NEAREST)
        self.assertEqual(top.tobytes(), first.tobytes(), 'an animated strip shows its first frame')
        self.assertEqual(wiki.sprite_sheet([]), (None, {}))
        many, places = wiki.sprite_sheet(sorted(M['cells'])[:40])
        self.assertEqual(places[sorted(M['cells'])[33]], (32, 32), 'the next row after 32 columns')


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
        self.assertNotIn('has no entry', ' '.join(wiki.check(wiki.model(hidden=M['hidden'] + [('!helm', 'test')]))))
        self.assertTrue(wiki.check(dict(m, hidden=M['hidden'] + [('helm', 'test')])), 'a plain id line keeps the entry')

    def test_a_hidden_line_needs_a_reason(self):
        self.assertTrue(wiki.check(dict(M, hidden=[('log.', '')])))

    def test_a_placeholder_intro_fails(self):
        with tempfile.TemporaryDirectory() as tmp:
            shutil.copytree(wiki.WIKI, tmp, dirs_exist_ok=True)
            with open(os.path.join(tmp, 'hud.md'), 'w') as f:
                f.write('Placeholder: the HUD (written later).\n')
            problems = wiki.check(M, tmp)
        self.assertEqual(problems, ['section "The HUD and waypoints": docs/wiki/hud.md is still a placeholder: write its intro'])

    def test_every_written_intro_is_a_real_one(self):
        for _sid, _title, name in wiki.SECTIONS:
            with open(os.path.join(wiki.WIKI, name)) as f:
                text = f.read()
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


class NoStory(unittest.TestCase):
    PAGE = wiki.html_page(M)

    def test_the_real_page_has_no_story(self):
        self.assertEqual(wiki.leaks(M, self.PAGE), [])
        self.assertGreaterEqual(len(wiki.story_words(M['hidden'])), 5)
        for word in ('Earthfall', 'Terraforming Spire', 'Data Monolith', 'Ashen Slag'):
            self.assertNotIn(word, self.PAGE)

    def test_a_left_out_id_is_gone_with_its_recipes(self):
        self.assertIn('void_reclaimer:gravimeter', [i for r in M['rows'] for i in r['out']])
        m = wiki.model(hidden=M['hidden'] + [('!gravimeter', 'test')])
        self.assertNotIn('gravimeter', m['entries'])
        self.assertFalse([r for r in m['rows'] if 'void_reclaimer:gravimeter' in r['inp'] + r['out']])
        page = wiki.html_page(m)
        self.assertNotIn('href="#e-gravimeter"', page)
        self.assertNotIn('Gravimeter', page)
        self.assertEqual(wiki.leaks(m, page), [])
        self.assertTrue(wiki.leaks(m, page.replace('</main>', '<p>Gravimeter</p></main>')), 'a left-out name is story at any length')
        self.assertNotIn('void_reclaimer:monolith_stone', M['entries']['micro_alloy_sheet']['used'], 'nor what uses it')
        self.assertIn('terraforming_spire', wiki.left_out(M['hidden']))
        self.assertNotIn('terraforming_spire', M['entries'])

    def test_a_tooltip_line_hides_the_text_only(self):
        greenhouse = M['entries']['greenhouse']
        self.assertIsNone(greenhouse['desc'])
        self.assertFalse(greenhouse['hidden'])
        self.assertIn('How to get it', wiki.entry_html(M, greenhouse))
        self.assertTrue(wiki.model(hidden=[])['entries']['greenhouse']['desc'])

    def test_progression_ends_at_the_portal(self):
        prog_html = wiki.progression_html(M)
        self.assertIn('id="ms-beyond"', prog_html)
        self.assertIn(wiki.BEYOND[1], prog_html)
        self.assertNotIn('id="ms-earthfall"', prog_html)
        self.assertNotIn('id="ms-restoration"', prog_html)
        self.assertIn('id="ms-dyson_tier_2"', prog_html)
        self.assertLess(prog_html.index('id="ms-dyson_tier_2"'), prog_html.index('id="ms-beyond"'))
        self.assertEqual(prog_html.count('<section'), wiki.prog.ORDER.index('earthfall') + 1)
        shown = {ms for e in M['entries'].values() for ms in e['ms']}
        self.assertNotIn('earthfall', shown)
        self.assertTrue(all(wiki.milestone_shown(ms, M['hidden']) for ms in shown))
        everything = wiki.progression_html(wiki.model(hidden=[]))
        self.assertNotIn('ms-beyond', everything)
        self.assertIn('id="ms-earthfall"', everything)

    def test_a_seeded_story_key_is_refused(self):
        text = M['lang']['block.void_reclaimer.helm.tooltip']
        m = dict(M, lang=dict(M['lang'], **{'log.void_reclaimer.seeded': text}))
        self.assertEqual(wiki.leaks(m, self.PAGE), [f'the page holds the text of hidden key log.void_reclaimer.seeded: "{text[:60]}"'])
        short = dict(M, lang=dict(M['lang'], **{'log.void_reclaimer.seeded': 'Helm'}))
        self.assertEqual(wiki.leaks(short, self.PAGE), [], 'a short hidden text is only a name')

    def test_a_story_word_in_a_hand_written_file_is_refused(self):
        for name in ('hud.md', 'mods.md', 'sources.txt'):
            with tempfile.TemporaryDirectory() as tmp:
                shutil.copytree(wiki.WIKI, tmp, dirs_exist_ok=True)
                with open(os.path.join(tmp, name), 'a') as f:
                    f.write('\nThe Spires wait.\n')
                self.assertEqual(wiki.leaks(M, self.PAGE, tmp), [f'docs/wiki/{name}: story word "Spire"'], name)
                self.assertIn(f'docs/wiki/{name}: story word "Spire"', wiki.check(M, tmp), '--check runs it')

    def test_a_story_word_on_the_page_is_refused(self):
        problems = wiki.leaks(M, self.PAGE.replace('</main>', '<p>Back to EARTH.</p></main>'))
        self.assertEqual(len(problems), 1)
        self.assertTrue(problems[0].startswith('the page: story word "Earth"'), problems)
        self.assertEqual(wiki.leaks(M, self.PAGE.replace('</main>', '<p>unearthed</p></main>')), [], 'a word matches at its start')

    def test_hidden_file_kinds(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'hidden.txt')
            with open(path, 'w') as f:
                f.write('# head\nlog.  # story\n!spire  # whole\nword: Earth  # a word\n')
            hidden = wiki.load_hidden(path)
        self.assertEqual(wiki.left_out(hidden), {'spire'})
        self.assertEqual(wiki.story_words(hidden), ['Earth'])
        self.assertTrue(wiki.is_hidden('block.void_reclaimer.spire', hidden))
        self.assertFalse(wiki.is_hidden('word: Earth', hidden))


class OtherMods(unittest.TestCase):
    MODS = wiki.load_mods()[1]

    def test_the_dependencies_come_from_the_mods_toml(self):
        deps = wiki.mod_dependencies()
        self.assertEqual(deps['create'], 'required')
        self.assertEqual(deps['jei'], 'optional')
        self.assertNotIn('minecraft', deps)
        self.assertNotIn('neoforge', deps)
        self.assertEqual(M['deps'], deps)
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'mods.toml')
            with open(path, 'w') as f:
                f.write('[[dependencies.${mod_id}]]\nmodId = "a"\ntype = "required"\n[[dependencies.${mod_id}]]\nmodId="b" #x\n'
                        'type="optional"\n[[dependencies.${mod_id}]]\nmodId = "c"\ntype = "incompatible"\n')
            self.assertEqual(wiki.mod_dependencies(path), {'a': 'required', 'b': 'optional'})

    def test_one_entry_per_mod_on_the_page(self):
        self.assertEqual(sorted(m['id'] for m in self.MODS), sorted(M['deps']))
        self.assertTrue(all(m['text'] for m in self.MODS))
        page = wiki.intro('mods.md')
        for mod in self.MODS:
            self.assertIn(f'id="mod-{mod["id"]}"', page)
        self.assertIn('Its own page: <a href="https://tweaked.cc">https://tweaked.cc</a>', page)
        self.assertNotIn('id: create', page)

    def test_an_entry_with_no_link_says_so(self):
        page = wiki.mods_html([dict(name='A Mod', id='a', needed='required', link=None, text='For things.')])
        self.assertIn('No link', page)
        self.assertNotIn('href', page)

    def test_a_dependency_with_no_entry_fails(self):
        self.assertEqual(wiki.check(dict(M, deps=dict(M['deps'], new_mod='optional'))),
                         ['optional mod new_mod in neoforge.mods.toml has no entry in docs/wiki/mods.md'])

    def test_an_entry_for_a_mod_not_in_the_toml_fails(self):
        deps = {k: v for k, v in M['deps'].items() if k != 'jade'}
        self.assertEqual(wiki.check(dict(M, deps=deps)),
                         ['docs/wiki/mods.md: jade is not a required or optional dependency in neoforge.mods.toml'])

    def test_required_or_optional_must_match_the_toml(self):
        self.assertEqual(wiki.check(dict(M, deps=dict(M['deps'], jade='required'))),
                         ['docs/wiki/mods.md: jade says optional, neoforge.mods.toml says required'])

    def test_mods_file_format(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'mods.md')
            with open(path, 'w') as f:
                f.write('# The other mods\n\nIntro.\n\n## A Mod\nid: a\nneeded: required\nlink: https://a.example\nFor things.\n'
                        'More.\n\n## B Mod\nid: b\nneeded: optional\nFor b.\nneeded: everything\n\n## Bad\nid: c\n')
            text, mods = wiki.load_mods(path)
        self.assertIn('Intro.', text)
        self.assertEqual(mods[0], dict(name='A Mod', id='a', needed='required', link='https://a.example', text='For things. More.'))
        self.assertEqual((mods[1]['needed'], mods[1]['text']), ('optional', 'For b. needed: everything'), 'after the text, text')
        self.assertIsNone(mods[1]['link'])
        problems = wiki.check_mods({'a': 'required', 'b': 'optional', 'c': 'required'}, mods)
        self.assertEqual(problems, ['docs/wiki/mods.md: "Bad" needs an "id:" line, a "needed:" line and a line on what it is for',
                                    'required mod c in neoforge.mods.toml has no entry in docs/wiki/mods.md'])


if __name__ == '__main__':
    unittest.main()
