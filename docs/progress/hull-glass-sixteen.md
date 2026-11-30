## Known issues: the look for a hull walks through sixteen of a ship's glass blocks and no more, tested (L108 closed) (2026-11-30)
- **What changed:** L108's last open part, the bound read from the code and never tested: the look for a hull overhead walks through up to sixteen of one ship's glass blocks in a row, and more count as the ship's hull (`Ships.SHIP_GLASS_STEPS`). A test now holds it, so L108 is closed (its other halves, the eighth world block and stacked blocks, were fixed this morning in `hull-look-eight` and `hull-look-stacked`). The design doc ("Shade from a ship") states the bound and names the test. A test and docs only; no game code changed.
- **Tests:** GameTest `StationGameTests.aLookWalksThroughSixteenOfAShipsGlassAndNoMore` (Aeronautics suite, at 291,000 200 3,000): a ship of glass alone, two columns side by side, sixteen and seventeen panes tall; the block under the sixteen reads open sky, the block under the seventeen reads a hull.
- **Fault checks (`tools/fault.py`, Aeronautics suite):** baseline green; 2 of 2 caught: `SHIP_GLASS_STEPS` 17 ("a column of seventeen of a ship's glass blocks lets the sun through: the look walks through more than sixteen") and 15 ("a column of sixteen of a ship's glass blocks reads as its hull: the look walks through fewer than sixteen").
- Not seen in a client: no text a player reads.

## Decisions pending (for the owner)
- None.
