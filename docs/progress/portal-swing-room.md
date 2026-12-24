## 2026-12-24: a tilted ship no longer swings into what lies beside the gate (`portal-swing-room`)
- A ship that came through the portal askew was checked and put together square to the blocks, then turned to its exact way two ticks later, its ends swinging up to 3 blocks into a ship or a wall beside the spot. Now the blocks it will reach once turned are looked at as well, and it is set down at a clear side spot instead. With none clear it takes its own spot as before, and is never turned back for this.
- Closes the known issue `portal-tilted-ship-swings-into-another`.
- Tests: `ShipGateTest.theCellsAHullSwingsIntoAreThoseOfItsTurnedBlocks`, `ShipPortalGameTests.aShipThatWouldSwingIntoAWallLandsBesideIt` and `aShipThatWouldSwingIntoAWallStillCrossesWithNoOtherSpot`; seen to fail with 5 faults.
- Not seen in a client: an askew ship beside a wall (the straight landing beside a ship is looked at in `land-beside`).
