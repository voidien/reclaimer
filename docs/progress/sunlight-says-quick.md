## Tooling: debug sunlight says when the quick ship-bounds check alone answers (2026-12-09, sunlight-says-quick)

Built under the owner's standing yes for read-only debug commands (2026-11-16), from the debug-tools backlog.
- `ship/Ships.hullOverhead`: with a trace (only `debug sunlight` passes one), the look's first line now says whether any ship's bounds cross the column: "No ship's bounds cross the column: open sky (the game's quick check answers; the look below is walked for this readout)", or "A ship's bounds cross the column: the game walks the look". The game's own look (no trace) is unchanged: it still stops at the quick check. The readout still walks the whole column, so its other lines stay as they were.
- `docs/debug-commands.md`: the `debug sunlight` row says so; `docs/debug-tools-backlog.md`: its line goes.
- Closes: n1201d-debug-sunlight-says-quick
- Tests: `StationGameTests.debugSunlightSaysEachStepOfTheLook` reads the new line under a ship. `ShipShadeLookGameTests.theQuickLookForAHullAnswersAsTheWholeLookDoes` (GameTest) now also checks the first line over 169 columns round a floating deck: it never says the quick check answers where a hull shades, it says a ship's bounds cross under the deck's middle, and it says the quick check answers at the square's far corners.
- Not seen in a client: a debug command's chat lines, which no player reads in play; the GameTest checks them.
- Known issues: none.
