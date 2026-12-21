## 2026-12-21: a drone's point aboard a ship is held where the ship is (`station-drones-plot-point`)

A fix found in review of `station-drones` (its known issue `station-drones-plot-point`): a miner whose mine point is aboard a ship (a rock fragment from `asteroid/Fracture`) made its Cored station force the point's chunk in Sable's plot area, straight from the block position: the fragment was not held, so the miner's real work place was not kept, a cap slot was spent, and a forced plot chunk outside Sable's own holders could load a stored ship's plot.

- `StationChunks`: a collect or mine point is held by the chunk its block is in, in the world (`Ships.worldCentre`): aboard a ship, the chunk the ship is in now; a point whose ship is not loaded, or gone, holds no chunk, and its drone costs its own chunk alone.
- Docs: `docs/design/ships-and-stations.md` (Station Core).
- Tests: GameTest `StationDronesGameTests.aDronesPointAboardAShipIsHeldWhereTheShipIsInTheWorld` (a drone whose collect point, standing in for a mine point, is on a deck a chunk off: the station holds its own chunk and the deck's chunk in the world, no plot chunk).
- Faults (`tools/fault.py`): 1 of 1 caught: the point's chunk taken from its plot position, not the ship's place in the world (the station held a plot chunk millions of blocks off).

Not seen in a client: nothing a player reads changed.

Known issues: `station-drones-plot-point` fixed (deleted); `station-drones-reused-plot` filed (a gone ship's plot given to another ship).
