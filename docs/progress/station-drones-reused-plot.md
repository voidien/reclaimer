## 2026-12-21: A Station Core holds no chunk for a drone's gone ship (`station-drones-reused-plot`)

- Fixes the known issue `station-drones-reused-plot`: Sable gives a gone ship's plot to the next ship. A drone never works on that new ship, but its Station Core placed the drone's collect or mine point by the plot alone and held the chunk the new ship was in: one chunk of the station's cap, on a stranger.
- `StationChunks` reads a loaded drone's links with the ship each was made on (`HelperDrone.linksWithShips`, what its item already carries): a point whose plot now holds another ship holds no chunk, as one whose ship is gone. A source or destination on a reused plot no longer counts as at the new ship's station either.
- Not covered: a drone that is not loaded has no ship ids in its index row, so it is still placed by the plot until it loads. A drone the core keeps is loaded, and keeping the ids in the row would change saved data.
- Tests: `StationDronesGameTests.aDronesPointAboardAShipIsHeldWhereTheShipIsInTheWorld` also links a drone to the same point on a ship that is gone: the core holds its own chunk alone. Faults: the point placed by its plot alone, the drone's own ships not asked; caught (2 of 2, in the ship that merged this).
- Not seen in a client: nothing a player reads changed.
