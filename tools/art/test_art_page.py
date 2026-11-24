"""Tests for art_page.py: the commands the art page prints pick the rows the page counts for them.

Offline: the real list (docs/art/assets.csv) and small made-up lists.
Run: python3 tools/art/test_art_page.py
"""
import contextlib
import io
import json
import os
import re
import shlex
import shutil
import subprocess
import sys
import tempfile
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import art_page as page  # noqa: E402
import rd_generate as rd  # noqa: E402

HERE = os.path.dirname(os.path.abspath(__file__))
PLACEHOLDERS = ('__DATA__', '__GROUPS__', '__COMMANDS__', '__TOTAL__', '__ANIMS__')


def fake(group, key, status='placeholder', method='RD image', asset=None):
    """(a list row, the page's record of it) for a made-up row."""
    row = {'group': group, 'asset': asset or key, 'key': key, 'status': status, 'phase': '1', 'method': method}
    kinds = [k for k, v in (('image', method.startswith('RD image')), ('3d', '3D blocky' in method),
                            ('anim', method == 'RD 3D animate')) if v]
    return row, {'g': group, 'k': key, 's': status, 'kd': kinds}


def listing(*pairs):
    rows = [p[0] for p in pairs]
    data = [p[1] for p in pairs]
    groups = []
    for g in dict.fromkeys(d['g'] for d in data):
        every, only_needed = page.commands(g)
        groups.append(dict(name=g, run=True, all=every, need=only_needed))
    return rows, data, groups


class RealList(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.rows = rd.load_rows()
        cls.data = page.table(cls.rows)
        cls.groups = page.sections(cls.data)

    def test_every_printed_command_picks_the_rows_it_counts(self):
        self.assertEqual([], page.mismatches(self.rows, self.data, self.groups))

    def test_the_page_is_built_from_every_row_with_nothing_left_to_fill(self):
        text, summary = page.render(self.rows)
        for mark in PLACEHOLDERS:
            self.assertNotIn(mark, text)
        self.assertTrue(summary.startswith('%d ' % len(self.rows)), summary)
        self.assertEqual(len(self.rows), len(self.data))
        self.assertIn('(%d rows)' % len(self.rows), text)

    def test_every_section_of_the_list_is_described_and_every_description_has_rows(self):
        in_list = {r['group'] for r in self.rows}
        self.assertEqual(set(), in_list - set(page.META), 'a section with no entry in META')
        self.assertEqual(set(), set(page.META) - in_list, 'an entry in META for a section the list no longer has')
        self.assertEqual(set(), set(page.NOTES) - in_list, 'a note for a section the list does not have')

    def test_a_section_with_a_note_prints_no_command_and_the_others_with_jobs_do(self):
        for g in self.groups:
            jobs = [d for d in self.data if d['g'] == g['name'] and d['kd']]
            if g['name'] in page.NOTES:
                self.assertEqual((False, '', '', page.NOTES[g['name']]), (g['run'], g['all'], g['need'], g['note']), g['name'])
            else:
                self.assertEqual(bool(jobs), g['run'], g['name'])
                self.assertEqual(g['run'], bool(g['all']) and bool(g['need']), g['name'])

    def test_every_ticked_row_picks_only_itself(self):
        # The page's picked-rows command is --method KIND with one --asset KEY for each row.
        for d in self.data:
            for kind in d['kd']:
                self.assertEqual({d['k']}, page.selection(self.rows, page.pick_command(kind, [d['k']])), d['k'] + ' ' + kind)

    def test_the_template_prints_what_python_built_and_builds_nothing_itself(self):
        with open(page.TEMPLATE) as f:
            text = f.read()
        for mark in PLACEHOLDERS:
            self.assertIn(mark, text, 'the template lost the place for ' + mark)
        self.assertIn("const RG = '%s';" % page.RG, text)
        for use in ('CMDS.need + styleFlag(need)', 'CMDS.all + styleFlag(jobs)', 'g.all + styleFlag(jobs)', 'g.need + styleFlag(need)'):
            self.assertIn(use, text)
        # What the template still builds: the picked-rows command, which pick_command mirrors.
        self.assertIn("RG + ' --method ' + kind + flags", text)
        self.assertIn("' --asset ' + q(r.k)", text)
        for own in ("' --group '", "' --status placeholder --status missing'"):
            self.assertNotIn(own, text, 'a command built in the template cannot be checked: build it in art_page.commands')

    def test_the_commands_typed_in_the_template_name_flags_the_tool_has_and_pick_what_they_say(self):
        # The intro types one command by hand (not built by art_page.commands): its flags are the tool's own, and the page reads it as
        # the rows still needing art (the line of docs/known-issues.md "the intro's typed command is untested", 2026-11-23).
        with open(page.TEMPLATE) as f:
            text = f.read()
        typed = re.findall(r'<code>(python3 tools/art/rd_generate\.py[^<]*)</code>', text)
        self.assertIn('python3 tools/art/rd_generate.py --status placeholder --dry-run', typed, 'the intro lost its typed command')
        out = io.StringIO()
        with contextlib.redirect_stdout(out), self.assertRaises(SystemExit):
            rd.main(['--help'])
        # The options list of the help (two spaces, then the flag), not the examples its description gives.
        known = set(re.findall(r'^ {2}(?:-[a-zA-Z], )?(--[a-z][a-z0-9-]*)', out.getvalue(), re.M))
        self.assertIn('--status', known, 'the help text was not read: ' + out.getvalue()[:200])
        rows, _, _ = listing(fake('Blocks', 'stone', 'placeholder'), fake('Blocks', 'iron', 'missing (future)'),
                             fake('Materials', 'dust', 'RD art (promoted)'))
        for command in typed:
            for flag in re.findall(r'--[a-z][a-z0-9-]*', command):
                self.assertIn(flag, known, command + ' types a flag rd_generate does not have')
            words = shlex.split(command)
            self.assertEqual(['python3', 'tools/art/rd_generate.py'], words[:2])
            if '--status' in words:
                self.assertEqual({'stone'}, page.selection(rows, command), command + ' does not pick the rows still needing art')

    def test_a_wrong_command_stops_the_build(self):
        saved = page.ONLY_NEEDED
        page.ONLY_NEEDED = ' --status placeholder'  # forgets the rows that are missing
        try:
            with self.assertRaisesRegex(ValueError, 'pick the wrong rows'):
                page.render(self.rows)
        finally:
            page.ONLY_NEEDED = saved


class Selection(unittest.TestCase):
    def setUp(self):
        self.rows, self.data, _ = listing(
            fake('Blocks', 'stone', 'placeholder'), fake('Blocks', 'iron', 'missing (future)'),
            fake('Materials', 'dust', 'RD art (promoted)'), fake('Body models (GeckoLib)', 'drone', 'placeholder', '3D blocky'),
            fake('Body models (GeckoLib)', 'drone_idle', 'placeholder', 'RD 3D animate'), fake('Hand', 'mask', 'placeholder', 'hand'))

    def keys(self, flags):
        return page.selection(self.rows, page.RG + flags)

    def test_the_flags_the_page_uses_read_like_the_tools_own(self):
        self.assertEqual({'stone', 'iron'}, self.keys(' --group Blocks'))
        self.assertEqual({'stone'}, self.keys(' --group Blocks --status placeholder'))
        self.assertEqual({'iron'}, self.keys(' --group Blocks --status missing'))
        self.assertEqual({'stone', 'iron', 'dust', 'drone', 'drone_idle'}, self.keys(''))  # hand work is never run
        self.assertEqual({'drone'}, self.keys(' --method 3d'))
        self.assertEqual({'drone_idle'}, self.keys(' --asset "drone_*" --method anim'))
        self.assertEqual({'stone', 'iron'}, self.keys(' --status placeholder --status missing --group Blocks'))

    def test_the_model_style_changes_the_price_and_no_rows(self):
        self.assertEqual(self.keys(' --method 3d'), self.keys(' --method 3d --model-style blocky_lite'))

    def test_a_command_it_cannot_read_is_refused_not_guessed(self):
        for bad in (' --verbose', ' --promote stone=1', ' stone', ' --group', ' --method 3d --model-style'):  # the last two have no value
            with self.assertRaises(ValueError, msg=bad):
                self.keys(bad)
        with self.assertRaises(ValueError):
            page.selection(self.rows, 'ls --group Blocks')

    def test_quoting_gives_the_same_words_back(self):
        # (No $ or backtick here: shlex keeps their backslash, which a real shell drops, and no section name has one.)
        for word in ('Blocks', 'Tools & modules', 'Unfinished (Sequenced Assembly)', 'say "hi"', 'back\\slash'):
            self.assertEqual([word], shlex.split(page.shell_quote(word)), word)
        self.assertEqual('Blocks', page.shell_quote('Blocks'))
        self.assertEqual('"Tools & modules"', page.shell_quote('Tools & modules'))


class Mismatches(unittest.TestCase):
    def test_a_list_whose_commands_pick_exactly_the_counted_rows_is_clean(self):
        rows, data, groups = listing(fake('Blocks', 'stone'), fake('Blocks', 'iron', 'missing'), fake('Sky', 'sun', 'RD art (promoted)'))
        self.assertEqual([], page.mismatches(rows, data, groups))
        page.check(rows, data, groups)

    def test_a_section_name_inside_another_name_picks_both_and_is_caught(self):
        rows, data, groups = listing(fake('Blocks', 'stone'), fake('Blocks (machines)', 'furnace'))
        problems = page.mismatches(rows, data, groups)
        self.assertTrue(any(p.startswith('Blocks: ') and 'furnace' in p for p in problems), problems)
        with self.assertRaisesRegex(ValueError, re.escape('--group Blocks')):
            page.check(rows, data, groups)

    def test_a_row_the_page_counts_but_the_command_cannot_pick_is_caught(self):
        rows, data, groups = listing(fake('Blocks', 'stone'), fake('Blocks', 'iron'))
        data[1]['kd'] = ['image']
        rows[1]['method'] = 'hand'  # the tool never runs it, the page counts its price
        problems = page.mismatches(rows, data, groups)
        self.assertTrue(any('missing: iron' in p for p in problems), problems)

    def test_a_status_the_page_calls_needing_art_but_the_filter_does_not_is_caught(self):
        rows, data, groups = listing(fake('Blocks', 'stone'), fake('Blocks', 'iron', 'missing (future)'))
        rows[1]['status'] = 'absent'  # the page's records say 'missing (future)'
        self.assertTrue(page.mismatches(rows, data, groups))

    def test_commands_typed_in_the_page_data_that_are_not_the_built_ones_are_caught(self):
        rows, data, groups = listing(fake('Blocks', 'stone'))
        groups[0]['all'] = page.RG + ' --group blocks'
        self.assertTrue(any('not commands(' in p for p in page.mismatches(rows, data, groups)))

    def test_a_key_that_is_another_rows_asset_name_picks_both_and_is_caught(self):
        rows, data, groups = listing(fake('Blocks', 'furnace'), fake('Blocks', 'furnace_side', asset='furnace'))
        problems = page.mismatches(rows, data, groups)
        self.assertTrue(any(p.startswith('row furnace (image)') and 'furnace_side' in p for p in problems), problems)


@unittest.skipUnless(shutil.which('node'), 'node is not installed, so the page script is not run')
class PageScript(unittest.TestCase):
    """The page's own script, run in node against a stub DOM (art_page_dom.js): what it draws is what a reader copies."""

    @classmethod
    def setUpClass(cls):
        cls.rows = rd.load_rows()
        text, _ = page.render(cls.rows)
        with tempfile.TemporaryDirectory() as tmp:
            path = os.path.join(tmp, 'art.html')
            with open(path, 'w') as f:
                f.write(text)
            cls.drawn = cls.run_page(path)
            # A reader's earlier ticks, kept in localStorage: an icon, a model and an animation, from sections the page runs.
            runs = {g['name'] for g in page.sections(page.table(cls.rows)) if g['run']}
            pickable = [d for d in page.table(cls.rows) if d['kd'] and d['g'] in runs]
            cls.ticked = []
            for kind in ('image', '3d', 'anim'):
                row = next((d for d in pickable if kind in d['kd'] and d not in cls.ticked), None)
                if row:
                    cls.ticked.append(row)
            cls.picked = cls.run_page(path, {'artSel': [d['k'] for d in cls.ticked]})

    @staticmethod
    def run_page(path, storage=None):
        """What the page script draws in node, as (label, command) pairs; `storage` seeds localStorage as a reader's earlier ticks would."""
        args = ['node', os.path.join(HERE, 'art_page_dom.js'), path]
        with tempfile.TemporaryDirectory() as tmp:
            if storage is not None:
                seed = os.path.join(tmp, 'storage.json')
                with open(seed, 'w') as f:
                    json.dump(storage, f)
                args.append(seed)
            run = subprocess.run(args, capture_output=True, text=True, timeout=60)
        if run.returncode != 0:
            raise AssertionError('the page script failed in node: ' + run.stderr[-800:])
        return [tuple(c) for c in json.loads(run.stdout)['commands']]

    def test_every_command_the_page_draws_picks_the_number_of_rows_it_says(self):
        jobs = [d for d in page.table(self.rows) if d['kd']]
        self.assertTrue(self.drawn, 'the script drew no command')
        for label, command in self.drawn:
            got = len(page.selection(self.rows, command))
            if label:  # "All 66 rows" or "Only the 52 still needing art"
                said = re.match(r'(?:All|Only the) (\d+) ', label)
                self.assertIsNotNone(said, label)
                self.assertEqual(int(said.group(1)), got, '%s: %s' % (label, command))
            elif '--status' in command:  # the two for the whole list say nothing, so they are compared with the rows themselves
                self.assertEqual(sum(1 for d in jobs if page.needs(d['s'])), got, command)
            else:
                self.assertEqual(len(jobs), got, command)

    def test_rows_ticked_before_get_one_command_a_kind_that_picks_exactly_those_rows(self):
        self.assertTrue(self.ticked, 'no row to tick')
        commands = [c for label, c in self.picked if ' --asset ' in c]
        kinds = {shlex.split(c)[shlex.split(c).index('--method') + 1]: c for c in commands}
        self.assertEqual(len(commands), len(kinds), 'two commands for one kind: %s' % commands)
        wanted = {kind for d in self.ticked for kind in d['kd']}
        self.assertEqual(wanted, set(kinds), 'a command for each kind the ticked rows have, and for no other')
        for kind, command in kinds.items():
            self.assertEqual({d['k'] for d in self.ticked if kind in d['kd']}, page.selection(self.rows, command), command)
            words = shlex.split(command)
            self.assertEqual({d['k'] for d in self.ticked if kind in d['kd']}, {w for f, w in zip(words, words[1:]) if f == '--asset'}, 'the rows named, not only the rows run: ' + command)
            # An icon is priced by itself; a model or an animation brings the model style along.
            self.assertEqual(kind != 'image', ' --model-style ' in command, command)

    def test_nothing_ticked_draws_no_picked_rows_command(self):
        self.assertFalse([c for _, c in self.drawn if ' --asset ' in c], 'the page drew a picked-rows command with nothing ticked')

    def test_the_page_draws_the_whole_list_commands_and_both_of_each_section_it_runs(self):
        commands = [c for _, c in self.drawn]

        def drawn(base):  # the page adds --model-style to a command for rows with a 3D model
            return any(c == base or c.startswith(base + ' --model-style ') for c in commands)

        for base in page.commands():
            self.assertTrue(drawn(base), base)
        for g in page.sections(page.table(self.rows)):
            if g['run']:
                self.assertTrue(drawn(g['all']), g['all'])


if __name__ == '__main__':
    unittest.main()
