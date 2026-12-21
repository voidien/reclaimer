# Helper drones (`helper`)

Read `docs/design/plans.md` ("Helper drones") first. The rules a review asked for:

- **A drone never loads a chunk.** Reading a block in a chunk that is not loaded loads it, or generates it, on the server thread: a lag spike, and a chunk kept in memory for nothing. So every block lookup outside the drone's own cell checks `level.isLoaded(pos)` first, and a chunk that is not loaded reads as nothing there:
  - a cell to fly through (`canFlyThrough`): not free; a ship's block there is looked for in the ship's plot (`outsideShips`), and a plot chunk that is not loaded holds none (keep its `isLoaded` guard: a fault that drops it is not caught, as a plot read loaded nothing in the test either way);
  - a rock to mine (`isRock`): none, so a far mine point finds nothing and the miner waits;
  - an inventory at a link (`HelperDrone.inventoryAt`): none, so nothing is loaded or unloaded;
  - the rock it digs: read only while `rockFound` says it is still there.
- `getCapability`, `getBlockState`, `getBlockEntity` and `destroyBlock` all read the block, so each needs the check. Saved rows (`ChargingPads`, the station list) are not lookups, and `Stations.loaded` already checks.
- A new lookup gets a test that names a far chunk, checks `hasChunk` is false before and after (`HelperSteeringGameTests.aDroneCountsBlocksAndTheWorldsEdgesAndNeverLoadsAChunkToLook`, `HelperMiningGameTests.aMinerWithItsMinePointUnloadedLoadsNoChunk`, `HelperDroneGameTests.aDroneReadsNoInventoryInAChunkThatIsNotLoaded`, `HelperShipGameTests.aDroneLooksForAShipsBlocksAndLoadsNoPlotChunk`).
- **The drone index (`DroneIndex`) is written on every change it holds:** a new way to change a drone's links, owner or level calls `DroneIndex.note`, and a new way for a drone to end for good (not a takeover, not an old copy going) calls `DroneIndex.forget` before `discard()`. A plain `discard()` keeps the row on purpose. The index takes a row off by itself only as a ghost (`dropGhosts`): its chunk loaded with its entities, no drone in any level, no player flying it, its owner here.
