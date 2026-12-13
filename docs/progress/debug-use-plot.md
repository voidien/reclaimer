## Debug tools: `debug use` finds a ship's block from its world position (2026-12-13, debug-use-plot)
The owner's Build it on `n1213a-idea-debug-use-plot` (from the base-scene builder: `debug use` read air for every station or vessel block, so a scripted check of a door or button aboard a ship could not be done).
- `debug/DebugUse.inPlot`: where the world's own block at the position is air, the ship whose plot holds a block under that world point (the point's centre turned into each ship's frame) is used; the face is the one nearest the player's eyes in the ship's frame. The reply names the plot position and the ship: "Used Lever at ... (the ship NAME's block at world X Y Z) on its west face: success". A world block, or a position with no ship over it, is used as before.
- Tests: `DebugUseGameTests.debugUseOnAShipsBlockByItsWorldPositionUsesItInThePlot` (main suite: a lever on a deck turned 0.4 rad, found and pulled by its world position; a position with no ship finds nothing). Faults: see the PR.
- `docs/debug-commands.md`: the `debug use` row.

## Decisions pending (for the owner)
- None (built on the owner's Build it; a read-and-use debug aid).
