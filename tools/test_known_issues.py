#!/usr/bin/env python3
"""Tests tools/known_issues.py, which builds docs/known-issues.md from a file per issue (the owner, 2026-11-28), on a copy of it in a
throwaway tree: the order of the lines, the check of the built list, and each kind of file it refuses."""
import os
import shutil
import subprocess
import sys
import tempfile
import unittest

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from known_issues import WIDE  # noqa: E402

LAYOUT = """# Known issues

The header.

## World

An opening line.

<!-- issues -->

## Ships

### Held bodies

<!-- issues -->

## Fixed since (for the record)

### Ships, fixed

<!-- issues -->
"""


class KnownIssuesTest(unittest.TestCase):
    def setUp(self):
        self.root = tempfile.mkdtemp()
        os.makedirs(os.path.join(self.root, 'tools'))
        os.makedirs(os.path.join(self.root, 'docs', 'known-issues'))
        shutil.copy(os.path.join(HERE, 'known_issues.py'), os.path.join(self.root, 'tools', 'known_issues.py'))
        self.write('_layout.md', LAYOUT)

    def tearDown(self):
        shutil.rmtree(self.root)

    def write(self, name, text):
        with open(os.path.join(self.root, 'docs', 'known-issues', name), 'w', encoding='utf-8') as f:
            f.write(text)

    def run_tool(self, *args):
        done = subprocess.run([sys.executable, '-I', os.path.join(self.root, 'tools', 'known_issues.py'), *args],
                              capture_output=True, text=True)
        return done.returncode, done.stderr

    def listed(self):
        with open(os.path.join(self.root, 'docs', 'known-issues.md'), encoding='utf-8') as f:
            return f.read()

    def test_lines_go_under_their_heading_l_files_by_number_then_by_name(self):
        self.write('L10.md', 'area: World\n\nTen. (a, 2026-11-01)\n')
        self.write('L2.md', 'area: World\n\nTwo,\nwrapped. (b, 2026-11-02)\n')
        self.write('zz-slug.md', 'area: World\n\nNew. (zz-slug, 2026-11-28)\n')
        self.write('ab-slug.md', 'area: World\n\nAlso new. (ab-slug, 2026-11-28)\n')
        self.write('L5.md', 'area: Held bodies\n\nHeld. (c, 2026-11-03)\n')
        self.write('L7.md', 'area: Ships, fixed\n\nFixed once. (d, 2026-11-04)\n')
        self.write('_notes.md', 'not an issue')
        self.write('.L3.md.swp', 'an editor\'s file')
        self.write('L3.md~', 'an editor\'s backup')
        self.assertEqual((0, ''), self.run_tool())
        self.assertEqual(LAYOUT
                         .replace('An opening line.\n\n<!-- issues -->\n',
                                  'An opening line.\n\n- Two, wrapped. (b, 2026-11-02) ([L2](known-issues/L2.md))\n'
                                  '- Ten. (a, 2026-11-01) ([L10](known-issues/L10.md))\n'
                                  '- Also new. (ab-slug, 2026-11-28) ([ab-slug](known-issues/ab-slug.md))\n'
                                  '- New. (zz-slug, 2026-11-28) ([zz-slug](known-issues/zz-slug.md))\n')
                         .replace('### Held bodies\n\n<!-- issues -->\n',
                                  '### Held bodies\n\n- Held. (c, 2026-11-03) ([L5](known-issues/L5.md))\n')
                         .replace('### Ships, fixed\n\n<!-- issues -->\n',
                                  '### Ships, fixed\n\n- Fixed once. (d, 2026-11-04) ([L7](known-issues/L7.md))\n'),
                         self.listed())

    def test_the_count_line_says_how_many_are_open_now_by_kind(self):
        # The owner's answer n1201a-p-ki-tidy: the header's "189 open" was one day's count and went stale; the build writes it now.
        self.write('_layout.md', LAYOUT.replace('The header.\n', 'The header.\n\n<!-- count -->\n')
                   .replace('## Fixed since', '## Still to look at in a running game\n\n<!-- issues -->\n\n## Fixed since'))
        self.write('L1.md', 'area: World\n\nOne. (a, 2026-11-01)\n')
        self.write('L2.md', 'area: Held bodies\n\nTwo. (b, 2026-11-01)\n')
        self.write('L3.md', 'area: Still to look at in a running game\n\nA look. (c, 2026-11-01)\n')
        self.write('L4.md', 'area: Ships, fixed\n\nFixed once. (d, 2026-11-01)\n')
        self.write('L5.md', 'area: Ships, fixed\n\nFixed twice. (e, 2026-11-01)\n')
        self.assertEqual((0, ''), self.run_tool())
        self.assertIn('The header.\n\n**3 open now** (written by the build): 2 issues, and 1 things still to look at in a running game; '
                      '2 fixed ones are kept as a record at the end.\n', self.listed())
        self.assertNotIn('<!-- count -->', self.listed())
        os.remove(os.path.join(self.root, 'docs', 'known-issues', 'L2.md'))
        self.assertEqual(1, self.run_tool('--check')[0], 'a fix that left the count as it was')
        self.assertEqual(0, self.run_tool()[0])
        self.assertIn('**2 open now**', self.listed())

    def test_two_count_lines_are_refused(self):
        self.write('_layout.md', LAYOUT.replace('The header.\n', '<!-- count -->\nThe header.\n<!-- count -->\n'))
        code, said = self.run_tool()
        self.assertEqual(1, code)
        self.assertIn('two "<!-- count -->" lines', said)

    def test_the_check_passes_the_built_list_and_fails_a_hand_edit_a_stale_list_or_none(self):
        self.write('L1.md', 'area: World\n\nOne. (a, 2026-11-01)\n')
        code, said = self.run_tool('--check')
        self.assertEqual(1, code)
        self.assertIn('no docs/known-issues.md', said)
        self.assertEqual(0, self.run_tool()[0])
        self.assertEqual((0, ''), self.run_tool('--check'))
        with open(os.path.join(self.root, 'docs', 'known-issues.md'), 'a', encoding='utf-8') as f:
            f.write('- A hand edit.\n')
        code, said = self.run_tool('--check')
        self.assertEqual(1, code)
        self.assertIn('Edit the files in docs/known-issues/', said)
        self.assertEqual(0, self.run_tool()[0])
        os.remove(os.path.join(self.root, 'docs', 'known-issues', 'L1.md'))
        self.assertEqual(1, self.run_tool('--check')[0], 'a fix that deleted its file and left the list as it was')

    def test_a_file_it_cannot_place_or_read_is_refused_by_name(self):
        cases = [
            ('L1.md', 'area: Nowhere\n\nLost.\n', 'L1 ("Nowhere")'),
            ('L1.md', 'area: Fixed since (for the record)\n\nA heading with no issues mark.\n', 'L1 ("Fixed since'),
            ('L1.md', 'World\n\nNo area line.\n', 'L1.md: the first line is not "area: "'),
            ('L1.md', 'area: World\nNo blank line.\n', 'L1.md: no blank line after the area line'),
            ('L1.md', 'area: World\n\n', 'L1.md: no issue after the area line'),
            ('L1.md', 'area: World\n\n- A dash.\n', 'L1.md: the issue starts with "- "'),
            ('a b.md', 'area: World\n\nA space in the name.\n', 'a b.md: an issue\'s file is NAME.md'),
            ('far-cable.MD', 'area: World\n\nThe wrong ending.\n', 'far-cable.MD: an issue\'s file is NAME.md'),
            ('far-cable', 'area: World\n\nNo ending.\n', 'far-cable: an issue\'s file is NAME.md'),
            ('L3.txt', 'area: World\n\nA text file.\n', 'L3.txt: an issue\'s file is NAME.md'),
            ('L1.md', 'area: World\n\nOne paragraph.\n\nAnd a second.\n', 'L1.md: a second paragraph'),
            ('new-slug.md', 'area: Ships, fixed\n\nFixed, and filed as new.\n', 'new-slug.md: its area "Ships, fixed" is under "Fixed since"'),
        ]
        for name, text, expected in cases:
            with self.subTest(name=name, text=text):
                self.write(name, text)
                try:
                    code, said = self.run_tool()
                    self.assertEqual(1, code, said)
                    self.assertIn(expected, said)
                    self.assertFalse(os.path.exists(os.path.join(self.root, 'docs', 'known-issues.md')), 'nothing is written')
                finally:
                    os.remove(os.path.join(self.root, 'docs', 'known-issues', name))
                    if os.path.exists(os.path.join(self.root, 'docs', 'known-issues.md')):
                        os.remove(os.path.join(self.root, 'docs', 'known-issues.md'))

    def test_windows_line_ends_a_byte_order_mark_and_blank_lines_round_the_text_are_read_as_one_line(self):
        self.write('L1.md', '\ufeffarea: World\r\n\r\nOne,\r\nwrapped.\r\n\r\n')
        self.assertEqual((0, ''), self.run_tool())
        self.assertIn('\n- One, wrapped. ([L1](known-issues/L1.md))\n', self.listed())

    def test_a_layout_it_cannot_use_is_refused(self):
        self.write('_layout.md', '# Known issues\n\n<!-- issues -->\n')
        self.assertIn('before any heading', self.run_tool()[1])
        self.write('_layout.md', '## World\n\n<!-- issues -->\n\n## World\n\n<!-- issues -->\n')
        self.assertIn('the heading "World" is there twice', self.run_tool()[1])
        self.write('_layout.md', '## World\n\n<!-- issues -->\n\n<!-- issues -->\n')
        self.assertIn('two "<!-- issues -->" lines under "World"', self.run_tool()[1])

    def test_fields_under_the_area_line_stay_out_of_the_text_and_make_a_tail(self):
        # n1130y-ki-waits-line: status, waits and checked, in any order, shown after the text; a file without them is unchanged.
        self.write('L1.md', 'area: World\nchecked: 2026-12-01\nwaits: n1210-q-x\nstatus: blocked\n\nStuck. (a, 2026-11-01)\n')
        self.write('L2.md', 'area: World\nwaits: a Sable update\n\nWaits. (b, 2026-11-02)\n')
        self.write('L3.md', 'area: World\n\nPlain. (c, 2026-11-03)\n')
        self.assertEqual((0, ''), self.run_tool())
        listed = self.listed()
        self.assertIn('\n- Stuck. (a, 2026-11-01) (blocked; waits: n1210-q-x; checked 2026-12-01) ([L1](known-issues/L1.md))\n', listed)
        self.assertIn('\n- Waits. (b, 2026-11-02) (waits: a Sable update) ([L2](known-issues/L2.md))\n', listed)
        self.assertIn('\n- Plain. (c, 2026-11-03) ([L3](known-issues/L3.md))\n', listed)
        self.assertNotIn('status:', listed)

    def test_reachable_says_whether_a_player_can_get_there(self):
        # n1213a-idea-known-issue-reachable: yes, no or unchecked, shown last in the tail; any other word is refused by name.
        self.write('L1.md', 'area: World\nreachable: no\nstatus: narrowing\n\nTest only. (a, 2026-12-13)\n')
        self.assertEqual((0, ''), self.run_tool())
        self.assertIn('\n- Test only. (a, 2026-12-13) (narrowing; reachable in play: no) ([L1](known-issues/L1.md))\n', self.listed())
        self.write('L1.md', 'area: World\nreachable: maybe\n\nX.\n')
        code, said = self.run_tool()
        self.assertEqual(1, code, said)
        self.assertIn('L1.md: "reachable: maybe" is not one of yes, no, unchecked', said)
        os.remove(os.path.join(self.root, 'docs', 'known-issues', 'L1.md'))
        code, out, err = self.run_new('reach-fix', 'World', 'Found by a test.', '--reachable', 'unchecked')
        self.assertEqual((0, ''), (code, err))
        self.assertEqual('area: World\nreachable: unchecked\n\nFound by a test. (`reach-fix`, 2026-11-30)\n', self.read('reach-fix.md'))

    def test_a_bad_field_is_refused_by_name(self):
        cases = [
            ('area: World\nstatus: stuck\n\nX.\n', 'L1.md: "status: stuck" is not one of open, narrowing, blocked, answered'),
            ('area: World\nchecked: 2026-13-01\n\nX.\n', 'L1.md: "checked: 2026-13-01" is not a day as YYYY-MM-DD'),
            ('area: World\nchecked: 12-10\n\nX.\n', 'L1.md: "checked: 12-10" is not a day'),
            ('area: World\nwaits:\n\nX.\n', 'L1.md: the field "waits:" is empty'),
            ('area: World\nstatus: open\nstatus: blocked\n\nX.\n', 'L1.md: the field "status:" is there twice'),
            ('area: World\nstatus: open\nNo blank line.\n', 'L1.md: "No blank line." is no field'),
            ('area: World\nowner: me\n\nX.\n', 'L1.md: no blank line after the area line'),
        ]
        for text, expected in cases:
            with self.subTest(text=text):
                self.write('L1.md', text)
                code, said = self.run_tool()
                self.assertEqual(1, code, said)
                self.assertIn(expected, said)

    def run_sweep(self, *args):
        done = subprocess.run([sys.executable, '-I', os.path.join(self.root, 'tools', 'known_issues.py'), '--sweep', *args],
                              capture_output=True, text=True, env=dict(os.environ, VR_TODAY='2026-12-10'))
        return done.returncode, done.stdout, done.stderr

    def test_sweep_lists_never_checked_then_oldest_checked_and_skips_blocked_and_answered(self):
        self.write('L1.md', 'area: World\nchecked: 2026-12-08\n\nRecent. (a, 2026-11-01)\n')
        self.write('L2.md', 'area: World\nchecked: 2026-11-30\nstatus: narrowing\nwaits: L1\n\nOlder. (b, 2026-11-02)\n')
        self.write('L3.md', 'area: World\n\nNever, newer. (c, 2026-11-20)\n')
        self.write('L4.md', 'area: Held bodies\n\nNever, older. (d, 2026-11-04)\n')
        self.write('L5.md', 'area: World\nstatus: blocked\n\nBlocked. (e, 2026-11-01)\n')
        self.write('L6.md', 'area: World\nstatus: answered\nchecked: 2026-11-01\n\nAnswered. (f, 2026-11-01)\n')
        self.write('L7.md', 'area: Ships, fixed\n\nA record. (g, 2026-11-01)\n')
        code, out, err = self.run_sweep()
        self.assertEqual((0, ''), (code, err))
        lines = out.strip().split('\n')
        self.assertEqual('known issues to sweep: 4 open, 2 never checked; skipped: 1 blocked, 1 answered', lines[0])
        self.assertEqual(['L4', 'L3', 'L2', 'L1'], [line.split()[2] for line in lines[2:]])
        self.assertEqual(['never', 'never', '10', '2'], [line.split()[0] for line in lines[2:]])
        self.assertIn('narrowing  L2 (World, 2026-11-02): waits: L1', lines[4])
        code, out, _ = self.run_sweep('held')
        self.assertEqual(0, code)
        self.assertEqual(['L4'], [line.split()[2] for line in out.strip().split('\n')[2:]])
        self.assertEqual(2, self.run_sweep('nowhere')[0])
        self.assertEqual(2, self.run_sweep('a', 'b')[0])

    def test_sweep_fixable_also_skips_an_issue_that_waits_or_names_a_row_not_yet_answered(self):
        os.makedirs(os.path.join(self.root, 'docs', 'history'))
        with open(os.path.join(self.root, 'docs', 'history', 'running-decisions-answered.md'), 'w', encoding='utf-8') as f:
            f.write('- n1201a-old-row: Keep\n')
        self.write('L1.md', 'area: World\n\nPlain. (a, 2026-11-01)\n')
        self.write('L2.md', 'area: World\nwaits: L1\n\nWaits. (b, 2026-11-02)\n')
        self.write('L3.md', 'area: World\n\nThe row n1209f-open-row asks. (c, 2026-11-03)\n')
        self.write('L4.md', 'area: World\n\nThe row n1201a-old-row was answered. (d, 2026-11-04)\n')
        self.write('L5.md', 'area: World\nstatus: blocked\n\nBlocked. (e, 2026-11-05)\n')
        code, out, err = self.run_sweep('--fixable')
        self.assertEqual((0, ''), (code, err))
        lines = out.strip().split('\n')
        self.assertEqual('known issues to sweep: 2 fixable, 2 never checked; skipped: 1 blocked, 0 answered, 1 waiting, '
                         '1 on an open row', lines[0])
        self.assertEqual(['L1', 'L4'], [line.split()[2] for line in lines[2:]])
        code, out, _ = self.run_sweep('world', '--fixable')
        self.assertEqual(['L1', 'L4'], [line.split()[2] for line in out.strip().split('\n')[2:]])
        self.assertEqual(4, len(self.run_sweep()[1].strip().split('\n')[2:]))

    def run_new(self, *args):
        done = subprocess.run([sys.executable, '-I', os.path.join(self.root, 'tools', 'known_issues.py'), '--new', *args],
                              capture_output=True, text=True, env=dict(os.environ, VR_TODAY='2026-11-30'))
        return done.returncode, done.stdout, done.stderr

    def read(self, name):
        with open(os.path.join(self.root, 'docs', 'known-issues', name), encoding='utf-8') as f:
            return f.read()

    def test_new_writes_the_file_then_a_second_for_the_same_slug_and_builds_the_list(self):
        # n1128f-ki-new: the file in the form the fold asks for, the slug and date at its end, and the list built from it.
        code, out, err = self.run_new('drift-fix', 'Held bodies', 'A held body drifts\n  a block a day.')
        self.assertEqual((0, ''), (code, err))
        self.assertEqual(os.path.join('docs', 'known-issues', 'drift-fix.md'), out.strip())
        self.assertEqual('area: Held bodies\n\nA held body drifts a block a day. (`drift-fix`, 2026-11-30)\n', self.read('drift-fix.md'))
        self.assertEqual(0, self.run_new('drift-fix', 'World', 'A second one.')[0])
        self.assertEqual('area: World\n\nA second one. (`drift-fix`, 2026-11-30)\n', self.read('drift-fix-2.md'))
        self.assertIn('- A held body drifts a block a day. (`drift-fix`, 2026-11-30) ([drift-fix](known-issues/drift-fix.md))', self.listed())
        self.assertIn('([drift-fix-2](known-issues/drift-fix-2.md))', self.listed())
        self.assertEqual((0, ''), self.run_tool('--check'))

    def test_new_refuses_a_closed_or_unknown_area_a_bad_slug_or_no_text_and_writes_nothing(self):
        for args in (('x-fix', 'Ships, fixed', 'Fixed?'), ('x-fix', 'Nowhere', 'Lost.'), ('X Fix', 'World', 'Bad slug.'),
                     ('x-fix', 'World', '   '), ('x-fix', 'World', '- A bullet.'), ('x-fix', 'World')):
            code, out, err = self.run_new(*args)
            self.assertEqual(2, code, args)
            self.assertEqual('', out, args)
        self.assertIn('The open ones: World; Held bodies', self.run_new('x-fix', 'Nowhere', 'Lost.')[2])
        self.assertEqual(['_layout.md'], sorted(os.listdir(os.path.join(self.root, 'docs', 'known-issues'))))

    def test_new_writes_the_fields_it_is_given_and_refuses_bad_ones_keeping_nothing(self):
        # ki-new-fields: the fields go under the area line in the build's order, whatever order they were given in.
        code, out, err = self.run_new('wait-fix', 'World', 'Waits on a row.', '--checked', '2026-12-09', '--status', 'blocked',
                                      '--waits', 'row  n1210-q-x')
        self.assertEqual((0, ''), (code, err))
        self.assertEqual('area: World\nstatus: blocked\nwaits: row n1210-q-x\nchecked: 2026-12-09\n\nWaits on a row. (`wait-fix`, 2026-11-30)\n',
                         self.read('wait-fix.md'))
        self.assertIn('(blocked; waits: row n1210-q-x; checked 2026-12-09)', self.listed())
        self.assertEqual((0, ''), self.run_tool('--check'))
        for args in (('--status', 'stuck'), ('--checked', '12-09')):
            code, out, err = self.run_new('bad-fix', 'World', 'Bad field.', *args)
            self.assertEqual(1, code, args)
            self.assertIn('bad-fix.md was not kept', err)
        for args in (('--status',), ('--colour', 'red'), ('--waits', 'a', '--waits', 'b')):
            self.assertEqual(2, self.run_new('bad-fix', 'World', 'Bad flag.', *args)[0], args)
        self.assertEqual(['_layout.md', 'wait-fix.md'], sorted(os.listdir(os.path.join(self.root, 'docs', 'known-issues'))))

    def test_it_takes_no_other_argument(self):
        self.assertEqual(2, self.run_tool('--write')[0])
        self.assertEqual(2, self.run_tool('--check', 'x')[0])
        self.assertEqual(0, self.run_tool('--help')[0])

class StaleTest(unittest.TestCase):
    """--stale (n1201c-ki-stale-check, n1130g-ki-name-check, t1123b-ki-stale-lines) in a throwaway git repo: a renamed method is named
    gone, a commit after an issue's day is listed and one before or on it is not, and an issue under "Fixed since" is not read."""

    def setUp(self):
        self.root = tempfile.mkdtemp()
        os.makedirs(os.path.join(self.root, 'tools'))
        os.makedirs(os.path.join(self.root, 'docs', 'known-issues'))
        shutil.copy(os.path.join(HERE, 'known_issues.py'), os.path.join(self.root, 'tools', 'known_issues.py'))
        self.git('init', '-q', '-b', 'main')
        self.put('docs/known-issues/_layout.md', LAYOUT)
        self.put('src/main/java/com/x/space/hold/Holds.java', 'class Holds { boolean holds() { return true; } }\n')
        self.put('src/main/java/com/x/space/Other.java', 'class Other { void spin() {} }\n')
        self.put('src/main/java/com/x/gametest/HoldTests.java',
                 'class HoldTests { void aHeldPigStaysBeforeRestart() {} void aHeldPigStaysAfterRestart() {} }\n')
        # Issue L1 names Holds by its member, its folder and a restart test; L2 names Other only; L3 is a kept record of a fix.
        self.put('docs/known-issues/L1.md', 'area: World\n\nHeld pigs slip: `Holds.holds` in `space/hold/Holds.java` '
                 '(`hold/Holds`, `aHeldPigStays`, vanilla `LevelChunk`, a Sable `ForeignPlot`, `some-slug`). (`slip`, 2026-11-10)\n')
        self.put('docs/known-issues/L2.md', 'area: Held bodies\n\n`Other#spin` spins once. Checked 2026-11-12. (spin, 2026-11-02)\n')
        self.put('docs/known-issues/L3.md', 'area: Ships, fixed\n\n`Gone.vanish` was fixed. (gone, 2026-11-01)\n')
        self.put('src/main/java/com/x/Uses.java', 'import a.LevelChunk;\n')
        self.commit('the start', '2026-11-05T10:00:00')
        self.put('src/main/java/com/x/space/Other.java', 'class Other { void spin() { } }\n')
        self.put('src/main/java/com/x/space/hold/Holds.java', 'class Holds { boolean holds() { return false; } }\n')
        self.commit('same day as the issues', '2026-11-10T15:00:00')
        self.put('src/main/java/com/x/space/hold/Holds.java', 'class Holds { boolean heldNow() { return true; } }\n')
        self.put('src/main/java/com/x/space/Other.java', 'class Other { void spin() { return; } }\n')
        self.commit('holds renamed heldNow', '2026-11-12T09:00:00')
        self.put('src/main/java/com/x/gametest/HoldTests.java',
                 'class HoldTests { void aHeldPigStaysBeforeRestart() {} void aHeldPigStaysAfterRestart() {} }\n// a note\n')
        self.commit('a note in the tests', '2026-11-13T09:00:00')

    def tearDown(self):
        shutil.rmtree(self.root)

    def git(self, *args, env=None):
        return subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@t', '-c', 'commit.gpgsign=false', *args],
                              cwd=self.root, capture_output=True, text=True, check=True, env=env).stdout

    def put(self, path, text):
        full = os.path.join(self.root, path)
        os.makedirs(os.path.dirname(full), exist_ok=True)
        with open(full, 'w', encoding='utf-8') as f:
            f.write(text)

    def commit(self, subject, when):
        self.git('add', '-A')
        self.git('commit', '-q', '--no-verify', '-m', subject,
                 env=dict(os.environ, GIT_AUTHOR_DATE=when, GIT_COMMITTER_DATE=when))

    def run_stale(self, *args):
        done = subprocess.run([sys.executable, '-I', os.path.join(self.root, 'tools', 'known_issues.py'), '--stale', *args],
                              capture_output=True, text=True)
        return done.returncode, done.stdout, done.stderr

    def test_a_renamed_method_is_named_gone_and_the_rest_resolve(self):
        code, out, err = self.run_stale('--names-only')
        self.assertEqual((0, ''), (code, err))
        # A name in no src/ or tools/ file is counted apart from the names of ours that are gone.
        self.assertIn("2 open read; 1 names of ours gone, 1 not in src/ or tools/ (another mod's, or gone); in 1 issue\n", out)
        self.assertIn("L1 (World, 2026-11-10): `Holds.holds` (no holds in Holds.java); "
                      "`ForeignPlot` (not in src/ or tools/: another mod's, or gone)\n", out)
        self.assertNotIn('L2', out, 'Other#spin is still there')
        self.assertNotIn('aHeldPigStays', out, "a restart test's pair is found by its name")
        self.assertNotIn('LevelChunk', out, 'a name src/ uses but is not ours')
        self.assertNotIn('L3', out, 'a record under "Fixed since"')

    def test_a_commit_after_the_issues_day_is_listed_and_one_before_or_on_it_is_not(self):
        code, out, err = self.run_stale()
        self.assertEqual((0, ''), (code, err))
        self.assertIn('2 open read; 1 with commits since their date, 1 of them changing lines that name it; '
                      "1 names of ours gone, 1 not in src/ or tools/ (another mod's, or gone)\n", out)
        self.assertIn('L1 (World, 2026-11-10): 1 naming it, of 2 commits since on its 2 files\n', out)
        # The commit that renamed a named method changed a line naming it: marked and first; one that only touched a file, after it.
        self.assertRegex(out, r'\n  gone: `Holds.holds` \(no holds in Holds.java\)\n'
                              r"  not in src/ or tools/ \(another mod's, or gone\): `ForeignPlot`\n"
                              r'  \* \w+ holds renamed heldNow\n    \w+ a note in the tests\n')
        self.assertNotIn('same day as the issues', out)
        self.assertNotIn('the start', out)
        # L2's date is its newest, the "Checked" one, two days after L1's: Other was touched after L1's day but on L2's, so L2 is
        # untouched since.
        self.assertIn('untouched since their date (1): L2\n', out)
        self.assertNotIn('L3', out)
        self.assertNotIn('Gone', out)
        self.assertEqual('', self.git('status', '--porcelain'), '--stale writes nothing')

    def test_an_area_narrows_it_and_a_wrong_one_is_refused(self):
        code, out, err = self.run_stale('held')
        self.assertEqual(0, code, err)
        self.assertIn('under "held": 1 open read', out)
        self.assertNotIn('L1', out)
        code, out, err = self.run_stale('fixed')
        self.assertEqual(2, code, 'a "Fixed since" area is no open one')
        self.assertIn('The open ones: World; Held bodies', err)
        self.assertEqual(2, self.run_stale('a', 'b')[0])

    def test_wide_names_datagen_skipped_paths_and_bare_files(self):
        wide = WIDE + 1
        for i in range(wide):
            self.put(f'assets/wide/f{i}.txt', 'x\n')
        for i in range(4):
            self.put(f'src/main/java/com/x/s/S{i}.java', 'class S { void spreadOut() {} }\n')
        self.put('src/main/java/com/x/datagen/ModLang.java', 'class ModLang { String fizzLang = "a"; }\n')
        self.put('src/main/java/com/x/Fizz.java', 'class Fizz { String k = fizzLang; }\n')
        self.put('src/main/java/com/x/Gizmo.java', 'class Gizmo {}\n')
        self.put('docs/known-issues/L4.md', 'area: World\n\nThe wide folder `assets/wide` and `spreadOut()`. (wide, 2026-11-14)\n')
        self.put('docs/known-issues/L5.md', 'area: World\n\n`fizzLang` shows raw. (fizz, 2026-11-14)\n')
        self.put('docs/known-issues/L6.md', 'area: World\n\nSee `docs/progress/old-note.md`, `build/out/x.txt`, `run/logs/latest.log`, '
                 '`Gizmo.java` and `Nope.java`. (gizmo, 2026-11-14)\n')
        self.commit('the follow cases', '2026-11-14T10:00:00')
        self.put('assets/wide/f0.txt', 'y\n')
        self.put('src/main/java/com/x/s/S0.java', 'class S { void spreadOut() { } }\n')
        self.put('src/main/java/com/x/datagen/ModLang.java', 'class ModLang { String fizzLang = "b"; }\n')
        self.commit('the provider and the wide ones', '2026-11-15T10:00:00')
        self.put('src/main/java/com/x/Fizz.java', 'class Fizz { String k = fizzLang + ""; }\n')
        self.put('src/main/java/com/x/Gizmo.java', 'class Gizmo { }\n')
        self.commit('fizz and gizmo', '2026-11-16T10:00:00')
        code, out, err = self.run_stale('--names-only')
        self.assertEqual((0, ''), (code, err))
        # A folded progress note, build/ and run/ are no names; a bare file name resolves by its base name, or is gone.
        self.assertIn('L6 (World, 2026-11-14): `Nope.java` (no such file)\n', out)
        self.assertNotIn('progress', out)
        self.assertNotIn('latest.log', out)
        self.assertNotIn('build/', out)
        self.assertNotIn('Gizmo', out)
        self.assertNotIn('L4', out, 'a wide name is not gone')
        self.assertNotIn('L5', out)
        code, out, err = self.run_stale()
        self.assertEqual((0, ''), (code, err))
        # The provider and the folder of WIDE + 1 files are touched by the 11-15 commit, but neither is followed.
        self.assertNotIn('the provider and the wide ones', out)
        self.assertIn('L5 (World, 2026-11-14): 1 naming it, of 1 commit since on its 1 file\n', out)
        self.assertIn('L6 (World, 2026-11-14): 0 naming it, of 1 commit since on its 1 file\n', out)
        self.assertIn(f'named only names too wide to follow (1): L4 (`assets/wide` {wide} files, `spreadOut` 4 files)\n', out)
        self.assertNotIn('no file named to follow (1)', out)

    def test_a_removed_lua_comment_naming_it_marks_the_commit(self):
        # In a hunk a removed "-- pingNow" line reads "--- pingNow"; only a file's header has the ---/+++ lines to skip.
        self.put('tools/cc/prog.lua', '-- pingNow first\nlocal pingNow = 1\n')
        self.put('docs/known-issues/L4.md', 'area: World\n\n`pingNow` pings twice. (ping, 2026-11-14)\n')
        self.commit('the program', '2026-11-14T10:00:00')
        self.put('tools/cc/prog.lua', 'local pingNow = 1\n')
        self.commit('the comment goes', '2026-11-15T10:00:00')
        code, out, err = self.run_stale()
        self.assertEqual((0, ''), (code, err))
        self.assertIn('L4 (World, 2026-11-14): 1 naming it, of 1 commit since on its 1 file\n', out)
        self.assertRegex(out, r'\n  \* \w+ the comment goes\n')



class FullCiChecksTheListTest(unittest.TestCase):
    """The full CI (tools/ci-local.sh) runs the check on main, as tools/verify.sh does on a branch (the owner's idea n1128f-ki-ci-check):
    its tool step is the workflow's "Tool tests" step, read out by the same awk as tools/ci-local.sh's."""

    def test_the_full_cis_tool_step_runs_the_check(self):
        root = os.path.dirname(HERE)
        with open(os.path.join(root, 'tools', 'ci-local.sh'), encoding='utf-8') as f:
            line = next(line for line in f if line.startswith('tools=$(awk '))
        awk = line[len('tools=$(awk '):].rsplit(' .github/workflows/build.yml)', 1)[0]
        self.assertTrue(awk.startswith("'") and awk.endswith("'"), 'tools/ci-local.sh reads the tool step another way: ' + line)
        steps = subprocess.run(['awk', awk[1:-1], '.github/workflows/build.yml'], cwd=root, capture_output=True, text=True, check=True).stdout
        self.assertIn('python3 tools/known_issues.py --check', steps.splitlines())


if __name__ == '__main__':
    unittest.main()
