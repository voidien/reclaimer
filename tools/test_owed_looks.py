#!/usr/bin/env python3
"""tools/owed_looks.py lists a merge's owed client look until a later "Client look" names it (owed-looks-tool).

    python3 tools/test_owed_looks.py
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import owed_looks  # noqa: E402

TEXT = """# Progress
## Ideas for the owner
- An idea that says Not seen in a client: in passing.

## HUD: a new mark (2026-12-01, new-mark)
- Not seen in a client: the deadline left no time.

## Tooling: a tool (2026-12-02, some-tool)
- Not seen in a client: a tool's text.

## Ships: a tooltip (2026-12-03, tooltip)
- Client look: `tooltip` whole at GUI 2. Not seen in a client: the too-heavy line: no scene had one.

## old-thing: archived wording (2026-11-20)
Not seen in a client: owed to the batch look.

## Docs: batch look (2026-12-04, look-batch)
- Client look: `new-mark`, `old-thing`: both whole.
- Not seen in a client: `tooltip`'s too-heavy line (needs a scene).
"""


class OwedLooksTest(unittest.TestCase):
    def owed(self, text, since=None):
        return set(owed_looks.owed(owed_looks.entries(text), since))

    def test_a_later_batch_look_pays_what_it_names(self):
        self.assertNotIn('new-mark', self.owed(TEXT))
        self.assertNotIn('old-thing', self.owed(TEXT))

    def test_a_batch_look_of_the_same_date_pays_even_when_it_comes_first(self):
        text = ("# Progress\n## Docs: the batch (2026-12-12, look-batch)\n- Client look: `late-thing`: seen.\n"
                "## Late: a thing (2026-12-12, late-thing)\n- Not seen in a client: owed to the batch look.\n")
        self.assertNotIn('late-thing', self.owed(text))

    def test_a_look_left_unpaid_is_listed(self):
        self.assertIn('new-mark', self.owed(TEXT.split('## Docs: batch look')[0]))

    def test_a_reason_with_nothing_to_see_owes_none(self):
        self.assertNotIn('some-tool', self.owed(TEXT))

    def test_a_part_left_unseen_in_the_same_line_stays_owed(self):
        self.assertIn('tooltip', self.owed(TEXT))

    def test_only_known_slugs_are_named_and_entries_only(self):
        self.assertEqual({'tooltip'}, self.owed(TEXT))

    def test_both_heading_forms_give_date_and_slug(self):
        found = {(d, s) for d, s, _ in owed_looks.entries(TEXT)}
        self.assertIn(('2026-11-20', 'old-thing'), found)
        self.assertIn(('2026-12-03', 'tooltip'), found)

    def test_every_heading_form_gives_date_and_slug(self):
        text = ("# Progress\n## Batch client look, 2026-12-09 (`batch-a`)\n## UI: a thing (`thing-b`, 2026-12-10)\n"
                "## Debug: a readout (readout-c)\n## Looks: the five owed (2026-12-11)\n")
        found = [(d, s) for d, s, _ in owed_looks.entries(text)]
        self.assertEqual([('2026-12-09', 'batch-a'), ('2026-12-10', 'thing-b'), ('2026-12-10', 'readout-c')], found[:3])
        self.assertEqual('2026-12-11', found[3][0])
        self.assertTrue(found[3][1].startswith(owed_looks.NO_SLUG))

    def test_a_batch_look_titled_by_its_date_pays_and_owes_nothing_itself(self):
        text = ("# Progress\n## HUD: a mark (2026-12-08, a-mark)\n- Not seen in a client: owed to the batch look.\n"
                "## Batch client look, 2026-12-09 (`batch-a`)\n- Client look: `a-mark`: whole.\n"
                "## Client looks: the rest (2026-12-10)\n- Not seen in a client: the toast, hidden by another.\n")
        self.assertEqual(set(), self.owed(text))

    def test_a_heading_with_no_date_or_slug_stays_in_its_entry(self):
        text = ("# Progress\n## HUD: a mark (2026-12-08, a-mark)\n- Did a thing.\n## Tests\n"
                "- Not seen in a client: the mark at GUI 3.\n")
        self.assertEqual({'a-mark'}, self.owed(text))

    def test_a_slug_named_inside_the_reason_is_not_owed(self):
        text = ("# Progress\n## Cache: names (2026-12-08, names-cache)\n- Not seen in a client: the line comes with "
                "`names-shown`, which gets its look.\n## Goggles: names (2026-12-09, names-shown)\n- Client look: whole.\n")
        self.assertEqual({'names-cache'}, self.owed(text))

    def test_a_slug_in_brackets_before_the_colon_is_named(self):
        text = ("# Progress\n## Jade: names (2026-12-06, names-jade)\n- Not seen in a client: owed to the batch.\n"
                "## Lane look (2026-12-07, lane-look)\n- Client look (names-jade): Jade over a renamed block, whole.\n")
        self.assertEqual(set(), self.owed(text))

    def test_since_keeps_only_newer(self):
        text = TEXT.split('## Docs: batch look')[0]
        self.assertEqual({'tooltip'}, self.owed(text, '2026-12-02'))


if __name__ == '__main__':
    unittest.main()
