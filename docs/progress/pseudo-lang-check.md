## `PseudoLangFitTest` lists the pinned lines that have no room to grow 40% (2026-11-23, `pseudo-lang-check`)
Built from the owner's answer of 2026-11-23 (the briefing: the four "Later" tool ideas brought forward; the owner typed "follow omens lead"): idea `t1122b-pseudo-lang-check`.

`docs/design/ui.md` says every string has 40% room to grow, and the test client's pseudo-language (`tools/client-test/quick.sh pseudo on`, `pseudo_locale.py`) stretches every line by that much to look at it. A look sees only the screens someone opens; the width tests (`GoggleLineWidthTest` at 60, `BlockItemTooltipsTest` and `DescribedItemTextTest` at 170) read only the English. A line that fits its pin in English with no room to spare is one a player's language wraps first.

- **The test.** `PseudoLangFitTest` (unit, no game) grows every line of the three pinned families by the tool's rule (each run of text between the format marks longer by 40%, rounded up; a mark is two characters, `%%` one, as `GoggleLineWidthTest.width` counts) and writes, to `build/reports/pseudo-lang-tight.txt` after every `fastTest`, each line that comes out wider than its pin, with its grown width and its text. It prints one summary line a family: on 2026-11-23, **21 of 191** goggles and Jade lines (pin 60), **39 of 68** block item tooltips (170) and **26 of 54** item tooltips (170) have no room to grow 40%.
- **It does not fail on them.** Most are already near their pin (a tooltip may be 170 characters by design), so a gate would fail every new long line, and a translation may wrap or be shortened. The list is the point: the lines a player's language meets first. What the test does fail on is the rule drifting from the tool's, and a family going missing (a key prefix that changed).
- **One rule, two implementations.** `src/test/resources/pseudo_locale_widths.txt` holds 20 lines with the width each grows to, written from `lengthen` in the tool; `PseudoLangFitTest.theGrownWidthIsTheRuleOfTheToolsLengthen` and `tools/test_pseudo_locale.py` (`test_the_java_test_reads_the_same_widths`) both check it, so neither can change alone.
- **Not covered:** the holo lines pinned at 48 (`HoloDisplay.MAX_CHARS`) are written by code from data and by computers, not from lang keys, so there is no family of keys to read; and the other widths a screen has (buttons, the Replicator's list) are looked at with the pseudo-language in the client.
- **Docs.** The `pseudo` row of `docs/debug-commands.md` and the 40% rule in `docs/design/ui.md` say where the list is.

Seen to fail (`tools/fault.py`, 2026-11-23): 5 of 5 caught.
- The growth rounded down for up (`ceil` to `floor` in `grownWidth`): fails, two tests (the pinned width and the rule of the tool's `lengthen`).
- An escaped percent counted as two characters (`%%` mark width 1 made 2): fails, two tests.
- The block tooltips' key prefix changed (`.tooltip` to `.tip`): fails, "only 0 lines found: has the key prefix changed?".
- A line exactly at its pin called tight (`>` to `>=`): fails.
- The Python `lengthen` grown by one more character for long lines (`tools/client-test/pseudo_locale.py`): `tools/test_pseudo_locale.py` fails, the Java test's shared fixture of widths disagrees (230 != 231).

Client look: not applicable, a unit test of the lang file; the pseudo-language's own client look was done by the Omen on 2026-11-22.

- Closes: t1122b-pseudo-lang-check

## Decisions pending (for the owner)
- `t1123a-pseudo-lang-choices` (default taken: **a list in `build/reports/pseudo-lang-tight.txt`, no gate**). The idea said the test "would show a line that has no room"; a test that failed on each would fail 86 lines today and every long line to come, so it reports. A gate with a list of the lines meant to be tight (as `GoggleLineWidthTest.LONG` is for goggles) would stop a new tight line at the PR, at the price of a list of 86 to start; say so if the owner wants it, it is a short change.
