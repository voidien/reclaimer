## Tooling: ccrun-drawing-chars, CC's drawing characters read right in `quick.sh ccrun` (2026-12-20)
The known issue `quick-ccrun`: `quick.sh ccrun` printed what a CC computer showed as CC's own bytes, so the frame round an error's source line (CC's drawing characters, 128 to 159) came out as odd marks in a terminal.

- `tools/client-test/cc_text.py FILE`: prints a file a CC computer wrote as UTF-8: 160 to 255 as ISO-8859-1, 128 to 159 as the Unicode sextant with the same cells lit (U+1FB00 on, the left half as U+258C, an empty cell as a space). `quick.sh ccrun` prints `/vrrun.out` through it.
- `docs/debug-commands.md`, the `ccrun` row, names it. Deleted `docs/known-issues/quick-ccrun.md`.

Tests: `tools/test_quick_ccrun.py`: `test_cc_drawing_characters_print_as_the_sextants_with_the_same_cells_lit` (raw bytes through `quick.sh ccrun`) and `test_every_drawing_character_is_the_unicode_block_with_its_cells` (all 32 by their Unicode names, and the bounds 128 and 159).

Faults caught (`tools/fault.py`, 3 of 3, `tool python3 tools/test_quick_ccrun.py`): `ccrun` printing with `cat` again; the sextants not skipping the left half; byte 159 left out (missed at first; the test now reads 159 too and catches it).

Not seen in a client: the tool's test runs `quick.sh ccrun` against a stand-in computer; the mapping is checked against Python's Unicode names (16.0). Whether a terminal font draws the sextants is the terminal's.

Known issues: none.

## Decisions pending (for the owner)
- (n1220a-da-ccrun-sextants) `quick.sh ccrun` prints CC's drawing characters as Unicode sextants and its other bytes as ISO-8859-1, through `tools/client-test/cc_text.py` (`ccrun-drawing-chars`).
