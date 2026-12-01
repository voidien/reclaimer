## Ships at portals: the look reads only loaded panes near a ship, and searches each portal's frame once (2026-11-30)
- **Why:** verify's main GameTest suite went from about 315 s to 485-560 s on 11-29 (the 11-30 audit's one high finding, row n1201a-t-verify-slow). Comparing a run from before with one from after, batch by batch, every batch matched until `scene_portal:0` (batch 124 of 432), and every batch after it ran slower; nothing before it changed.
- **The cause:** the portal scene test (`TestScenesGameTests.thePortalScenesDriftAShipAtALitPortal`, 11-29) builds two lit portals at the scenes' far places (144 panes) and takes away only their ships. From then on, whenever any ship existed (most later tests build one), `ShipPortalTravel` did the following every 2 ticks:
  - it found the frame of every pane on the level's list again, 144 frame searches for two portals;
  - it read each pane with `getBlockState` even when the pane's chunk was unloaded, which loads that chunk.

  The full CI runs the main suite in two shuffled lanes, so only the lane that held the scene grew, by about 30%. Verify runs the batches in one fixed order, so everything after batch 124 paid. A player's own portal costs the same: 72 frame searches every 2 ticks for a 12 x 6 portal while any ship exists, and a chunk load when its chunk is not loaded (audit row n1201a-g-portal-scan, "Fix it next").
- **What changed:**
  - `ShipPortalTravel.rects(level, near)` skips a pane whose portal it has already found (`PortalShape.Rect.contains`), and a pane in a chunk that is not loaded (as `PortalSweep` already did for players).
  - The ships' tick also skips panes farther than `PANE_REACH` (the widest portal, `REACH` and `HELD_NEAR`) from every ship's bounds, so a lit portal far from every ship is never searched.
  - Earth's own gate is read only when its middle is loaded and near.
  - `rects(level)` (the debug command's "why" lines) passes every pane, but still reads only loaded ones, once per portal.
  - Nothing saved changes. `docs/design/ships-and-stations.md` (stations PR 3) says so.
- **Tests:**
  - GameTest `PortalGameTests.theShipsLookSearchesALitPortalOnceAndLeavesAFarPanesChunkUnloaded`: it lights a 12 x 6 portal, puts a pane 2,900,000 blocks out on the level's list, and counts what the look asks about. It wants the lit portal asked about once, as one rectangle, the far pane asked once, and the far chunk still not loaded. The far pane is taken off the list in a `finally`.
  - Unit test `PortalShapeTest.aRectangleContainsItsPanesAndNothingElse`.
  - `PortalGameTests` (main, 7 tests) and `ShipPortalGameTests` (aero, 11) pass.
  - `tools/fault.py`: 4 of 4 caught, each read:
    - without the loaded check: "the ships' look loaded the far pane's chunk";
    - without the found-portal skip: "read the lit portal from 72 of its 72 panes";
    - with `nearAny` always false: `aShipFliesThroughThePortalWithItsPilotAndKeepsGoing` fails, "the ship did not cross";
    - with `contains` ignoring the plane: the unit test fails.
- **Still to do:** the portal scene test should take its two portals down at the end, so their panes leave the list (next PR, test only). Then verify's main suite is measured again on main, to see how much of the 11-29 jump this gives back.

## Decisions pending (for the owner)
- None.
