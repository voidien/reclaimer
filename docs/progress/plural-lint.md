## Tests: a count before a plural noun needs a one-item line (2026-12-10, `plural-lint`)
- `PluralLintTest` reads the English lang file and fails on a line with a count right before a plural noun (`%s blocks`, `%1$s drones`) that has no `<key>_one` line, the convention the plural pass of 2026-11-22 used. A word after a placeholder that ends in "s" counts as a plural noun, but for 17 verbs ("%s sends", "%s is") and words ending in "ss" ("truss"); a placeholder right after "of " or "/" is a total ("%s of %s blocks") and is skipped. A second test pins the rule on made-up lines. In `fastTest`; reads `src/generated`, so run runData after a lang change.
- Today's 67 such lines are in `src/test/resources/plural-lint-allowed.txt`, each with a reason: `measure` (35: a distance in blocks or a time), `limit` (17: a capacity or a set limit), `count` (15: 4 debug commands' counts, and 11 lines a player can read with a 1 in them, such as "1 sections missing", "1 logs recovered", "+1 rows": to fix, then off the list). A listed key that no longer hits fails too, so the list only shrinks. `docs/design/ui.md`'s style guide says so.
- Fault check (`tools/fault.py`, run in the ship's hold with `--faults`), 4 of 4 caught: the `_one` look dropped, totals no longer skipped, verbs no longer skipped, a listed key taken off the list.
- Closes: t1121a-plural-lint
- Not seen in a client: a unit test over the lang file; it changes no text.

## Decisions pending (for the owner)
- (Decided alone: tests.) Totals ("of %s", "/ %s") are not looked at, and a list of 17 verbs stands in for telling a noun from a verb: the test reads text, not grammar.
- (Decided alone: tests.) The 67 lines are listed rather than fixed here: a fix needs a `_one` key and the code path that picks it, one area each. The 11 player-facing `count` lines are the list's work.
