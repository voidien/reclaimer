## Debug tools: `debug tug` reads an Asteroid Tug or a Mag Clamp (2026-11-30)
- **What changed:** a read-only command, `debug tug` (the block under the crosshair, found in a ship's plot as `debug anchor` finds an Anchor) or `debug tug <pos>`, for the two blocks `debug clamp` never covered (`debug/TugReadout`, `AsteroidTugBlockEntity.debugLines`). A tug: the ship it stands on (or "in the world, on no ship") and its status; the rock it holds (ship id, blocks when grabbed, its level, loaded or not, whether the joint holds it now), what grabbed it (power, or a computer or an addon), whether it is powered, carried to another level without its rock, or its rock removed for good; or that it holds none and whether it waits for its power to go. A Mag Clamp: the same first line, on and by a computer, its energy, and the ship it holds or pulls in. Built from this stretch's idea n1130e-debug-tug (raised by the known-issue triage over L115, a tug set down that kept waiting) under the briefing's third item, the debug tools we would actually use. `docs/debug-commands.md` says it.
- **Tests:** GameTests `AsteroidTugGameTests.aTugHoldsARockFastAndLetsItGo` and `MagClampGameTests.aMagClampLocksAnotherShipAndLetsItGo` read it while each holds: the tug's three lines whole (on its ship, holding, the rock's 27 blocks, loaded, the joint holding, grabbed by a call), the clamp's first and last lines whole and its power line's start.
- **Fault checks (`tools/fault.py`, main suite):** baseline green; 4 of 4 caught: the tug's lines left out, the ship line always "in the world", the clamp's joint line inverted, the rock's block count 0 (each "debug tug does not say what ... holds").
- Not seen in a client: a debug command's chat lines, read by the tests.
- Decided alone (debug aid): page row `n1130e-da-debug-tug`.
- Closes: n1130e-debug-tug

## Decisions pending (for the owner)
- None.
