#!/usr/bin/env python3
"""Tests tools/found_scripts.py, which builds docs/found-scripts.md, the index of the found CC scripts, from the scripts and LuaProgramsTest
(n1201c-found-scripts-index), in a throwaway tree: what each column is read from, the check of the index and of CC_PERIPHERALS.md's
table, each kind of file it refuses, and that the repo's own index is current."""
import os
import sys
import tempfile
import unittest
from pathlib import Path

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import found_scripts as fs  # noqa: E402

TESTS = """
    void fuelGaugeIsBrokenOnPurposeByAFunctionReadNotCalledAndWorksOnceThatLineIsMended() throws IOException {
    void fuelGaugeMendedSaysFuelAndEnergy() throws IOException {
    void stockIsBrokenOnPurposeByAnIpairsThatStopsAtTheFirstEmptySlotAndCountsAllOnceTheLetterIsGone() throws IOException {
"""

TABLE = """# CC

**Old programs (item 11).** Programs found so far:

| Kind and log | Program | What it does |
|---|---|---|
| ship, 6 "Last Burn" | `last-burn [blocks]` | Digs. |
| ship, 6 "Last Burn" | `fuel-gauge` | **Broken on purpose, to be mended by the player.** Reads the tanks. |
| mind, 2 "Handover" | `stock [part of a name]` | **Broken on purpose, to be mended by the player.** Counts. |

After the table.
"""


def lore(name, title):
    return f'-- {name}\n--\n-- Saved with the log called "{title}". A hand.\n--\nprint("hi")\n'


class FoundScriptsTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.put('void_reclaimer/ship/6/last-burn.lua', lore('last-burn', 'Last Burn'))
        self.put('void_reclaimer/ship/6/fuel-gauge.lua', lore('fuel-gauge', 'Last Burn'))
        self.put('void_reclaimer/mind/2/stock.lua', lore('stock', 'Handover'))
        self.write(fs.TESTS, TESTS)
        self.write(fs.PERIPHERALS, TABLE)

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, rel, text):
        path = self.root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8')

    def put(self, place, text):
        self.write(f'{fs.SCRIPTS}/void_reclaimer/found_scripts/{place}', text)

    def rows(self):
        text, _, _ = fs.build(self.root)
        return [line for line in text.splitlines() if line.startswith('| ') and not line.startswith('| Kind')]

    def check(self):
        self.assertEqual(0, fs.main(['x'], self.root))
        return fs.main(['x', '--check'], self.root)

    def test_each_column_is_read_from_the_place_the_lore_and_the_test_name(self):
        self.assertEqual([
            '| mind | 2 "Handover" | `stock` | yes | an ipairs that stops at the first empty slot |',
            '| ship | 6 "Last Burn" | `fuel-gauge` | yes | a function read not called |',
            '| ship | 6 "Last Burn" | `last-burn` | no | |',
        ], self.rows())

    def test_the_count_line_counts_the_scripts_and_the_broken(self):
        text, _, _ = fs.build(self.root)
        self.assertIn('3 scripts, 2 of them broken on purpose', text)

    def test_a_kind_of_another_namespace_keeps_its_namespace_and_a_path_may_hold_slashes(self):
        self.put('addon/wreck/deep/3/probe.lua', lore('probe', 'Deep'))
        self.assertIn('| addon:wreck/deep | 3 "Deep" | `probe` | no | |', self.rows())

    def test_the_index_written_passes_the_check_and_a_stale_one_fails(self):
        self.assertEqual(0, self.check())
        self.put('void_reclaimer/ship/6/braking.lua', lore('braking', 'Last Burn'))
        self.assertEqual(1, fs.main(['x', '--check'], self.root))

    def test_a_hand_edit_of_the_index_fails_the_check(self):
        self.assertEqual(0, self.check())
        index = self.root / fs.INDEX
        index.write_text(index.read_text().replace('| no |', '| yes |'), encoding='utf-8')
        self.assertEqual(1, fs.main(['x', '--check'], self.root))

    def test_a_peripherals_row_on_the_wrong_log_fails(self):
        self.write(fs.PERIPHERALS, TABLE.replace('| ship, 6 "Last Burn" | `last-burn', '| ship, 5 "Last Burn" | `last-burn'))
        self.assertEqual(1, self.check())
        found, broken = fs.scripts(self.root), fs.bugs(self.root)
        self.assertEqual(['docs/CC_PERIPHERALS.md: `last-burn` is on ship, 5 "Last Burn"; the script is on ship, 6 "Last Burn"'],
                         fs.check_peripherals(found, broken, self.root))

    def test_a_broken_script_whose_row_does_not_say_so_fails_and_so_does_the_other_way(self):
        self.write(fs.PERIPHERALS, TABLE.replace('`fuel-gauge` | **Broken on purpose, to be mended by the player.**', '`fuel-gauge` |'))
        self.assertEqual(1, self.check())
        self.write(fs.PERIPHERALS, TABLE.replace('`last-burn [blocks]` | Digs.', '`last-burn [blocks]` | **Broken on purpose.** Digs.'))
        self.assertEqual(1, self.check())

    def test_a_script_with_no_row_or_two_rows_or_a_row_for_no_script_fails(self):
        for table in (TABLE.replace('| ship, 6 "Last Burn" | `last-burn [blocks]` | Digs. |\n', ''),
                      TABLE.replace('| ship, 6 "Last Burn" | `last-burn [blocks]` | Digs. |\n', '| ship, 6 "Last Burn" | `last-burn` | A. |\n' * 2),
                      TABLE.replace('After the table.', '').rstrip('\n') + '\n| ship, 6 "Last Burn" | `gone` | Gone. |\n'):
            self.write(fs.PERIPHERALS, table)
            self.assertEqual(1, self.check(), table)

    def test_a_script_with_no_lore_line_is_refused_not_guessed(self):
        self.put('void_reclaimer/ship/6/braking.lua', '-- braking\nprint("x")\n')
        with self.assertRaisesRegex(fs.Bad, 'braking.lua: no lore line'):
            fs.build(self.root)

    def test_a_misplaced_file_is_refused(self):
        self.put('void_reclaimer/ship/first/braking.lua', lore('braking', 'Last Burn'))
        with self.assertRaisesRegex(fs.Bad, 'not placed as a found script'):
            fs.build(self.root)

    def test_a_broken_test_that_names_no_bug_or_no_script_is_refused(self):
        self.write(fs.TESTS, TESTS.replace('ByAFunctionReadNotCalled', 'InOneLine'))
        with self.assertRaisesRegex(fs.Bad, 'does not name its bug'):
            fs.build(self.root)
        self.write(fs.TESTS, TESTS + '    void desk2IsBrokenOnPurposeByAWrongEventAndWorksOnce() {\n')
        with self.assertRaisesRegex(fs.Bad, 'not in the data: desk2'):
            fs.build(self.root)

    def test_the_repos_own_index_is_current_and_verify_runs_the_check(self):
        self.assertEqual(0, fs.main(['x', '--check']), 'run python3 tools/found_scripts.py and commit docs/found-scripts.md')
        verify = (fs.ROOT / 'tools/verify.sh').read_text(encoding='utf-8')
        self.assertIn('python3 tools/found_scripts.py --check', verify)


if __name__ == '__main__':
    unittest.main()
