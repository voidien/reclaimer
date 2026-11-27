## hull-shade-past-world-blocks: a hull over a glass roof shades what is under the glass (2026-11-27)

From the known-issues sweep of 2026-11-27 ("Sunlight: the ray stops at the first block"). A Solar Panel, Solar Tracker, Greenhouse, Backup Core or body under a block of the world's own (a glass roof) kept its full sunlight with a ship's solid hull parked over the roof: the look for a hull (`Ships.hullOverhead`) stopped at the glass. Now a world block is not the end: the look goes on from its top, past up to eight of them, and a ship's occluding block above shades as it does over open space. A ship's own block still ends the look, as before. Nothing saved, nothing sent; the owner's answer of 2026-11-08 (a ship overhead shades) already covers it.

- `ship/Ships.hullOverhead`: the loop. Cost: one more ray only where a world block stands overhead.
- Test: `StationGameTests.aShipOverAGlassRoofStillShadesAPanel` (aero, spot 282_000): a panel under a pane of world glass reads light, and 0 once a stone ship stands over the glass, the world's sky light still open.
- Docs: `docs/design/machines-and-materials.md` ("Shade from a ship"); the known-issues line rewritten to what is left.

Faults caught: 2 of 2 (one pass only: "sees light 10 (10 before the ship)"; a ship's block never shades: both shade tests fail).

Not seen in a client: a server rule read by machines; the two GameTests place real blocks and a real ship.

Known issues: a ship's own glass under its own solid deck still ends the look (in `docs/known-issues.md`).
