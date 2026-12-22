## 2026-12-21: The crew keeps its spot when the portal lays a ship a quarter turn round (`portal-crew-spot`)
- A ship through the Atmospheric Portal is laid down in quarter turns: its own nearest one and the one between the gates. The hull's blocks turned about the middle of the ship's centre block, but the crew's spots turned about that block's corner. So whenever there was a turn, everyone not at the Helm came out one block beside their place (1.4 blocks for a half turn), which could be inside a wall.
- Both now turn about the same middle (`StationMath.rotatePoint`). A ship that crosses without a turn, and the pilot in the seat, were never off.
- `ShipPortalGameTests.aShipThroughASideGateKeepsItsCrewsView` was meant to catch this, but measured the held body's spot from the gold block's corner, which moves with the turn in the same wrong way. It measures from the block's middle now.
- Tests: that GameTest, and `StationMathTest.aPointTurnsWithTheBlocksRoundIt` (every quarter turn). Faults: `faults/portal-crew-spot.txt`, with the ship.
- Known issues: none new. Not seen in a client: nothing drawn changed.
