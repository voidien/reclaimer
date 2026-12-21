## 2026-12-21: a Station Core's kept drones stay kept (`station-drones-steady`)

A fix found in review of `station-drones` (its known issue `station-drones-cap-churn`): a core with more drones than its cap fits ranked them by where they were at each look, so a drone left out that drifted into the next chunk was the nearest at the next look and pushed out the farthest working drone, whose chunks were let go mid-route; with five tank drones parked at a cap of 9 that swapped a drone every 100 ticks, each swap loading two far chunks at once.

- `KeptDrones.choose(drones, cap, keptBefore)`: the drones the last look kept come first, while they still fit, then the nearest (ties by id). A smaller cap still keeps the nearer of the kept; room left goes to the nearest of the rest. `StationChunks.tickCore` passes the last plan's drones.
- Docs: `docs/design/ships-and-stations.md` (Station Core).
- Tests: unit `KeptDronesTest.aDroneKeptAtTheLastLookStaysKeptWhenOneLeftOutDriftsCloser`; GameTest `StationDronesGameTests` (the cap test: the miner left out is moved beside the core and the tank drone kept before stays kept).

- Faults: 2 of 2 caught (nearest first again, unit; a core that keeps no drones, GameTest).

Not seen in a client: nothing a player reads changed.

Known issues: `station-drones-cap-churn` fixed (deleted).

## Decisions pending (for the owner)
- `n1221i-station-drones-count` (already on the page): this changes "nearest first" to "kept before first, then nearest"; the row's text says so.
