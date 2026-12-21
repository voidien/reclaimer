## 2026-12-21: A Station Core keeps its drones working (`station-drones`)

The owner's answer of 2026-12-21 (`n1221b-away-loading`, the cap `n1221f-station-chunks-cap`: 9): a Station Core keeps loaded "its chunk, its tank drones' collect points, and a ferry flying between two Cored stations (its own chunk)", within `station.loadedChunks`; and, the owner's answer of 2026-12-21 on `n1221h-station-drones-which`, "Miners too: their mine point and the chunk they are in". The second part, after `station-chunks`.

- `station/KeptDrones` (pure): which drones are the station's (`atStation`: the destination aboard the core's ship, or for a core in the world a world block in its chunk), what each costs (`cost`: a tank drone, one with a collect point, 2 chunks, its collect point's and its own; a miner 2, its mine point's and its own; a ferry whose source is at a Cored station, this one or another, 1, its own), `choose` (nearest first, ties by id, while the drones' chunks and the core's fit in the cap; each drone counted apart, so the cap holds even when drones that shared a chunk part) and `chunks`.
- `station/StationChunks`: each core's look reads the saved drone index (`DroneIndex`), so a drone already stopped in an unloaded chunk is woken; a loaded drone is taken where it is, an unloaded one where the index last saw it. Its plan (kept drones) is held per station; a kept drone's chunk follows it the tick it flies into the next one (`EntityEvent.EnteringSection`), so it never stops at the edge of the held chunks. `keptDrones(level, station)` reads it. Plans go with a release, the sweep and the server's stop. Whether a source is Cored is read from the loaded station hearts; `Ships.idAt` reads Sable's plot map, no chunk.
- `debug stations`: "keeps 5 chunks loaded for itself and 2 drones".
- Config: `station.loadedChunks`' comment says what the cap counts now (runData).
- Docs: `docs/design/ships-and-stations.md` (the Station Core), `docs/debug-commands.md`.
- Tests: unit `KeptDronesTest` (5); GameTests `StationDronesGameTests.aCoresTankDroneIsKeptLoadedChunkByChunkAsItFliesToItsCollectPoint` (a tank drone flies 72 blocks out of every chunk the test holds, never more than 2 ticks out of its core's chunks, within the cap), `aCoreKeepsItsTankDronesMinersAndFerriesFromCoredStationsNearestFirstWithinItsCap` (kept: a tank drone, a miner and a ferry from another Cored station; not: a ferry from no core, a ferry bound for the other station; caps 9, 5, 3, 2 and 1).

Not seen in a client: no new text a player reads but the debug line.

The owner answered `n1221h-station-drones-which` on 2026-12-21: as built, and miners too (built here).

Known issues (found in review, `docs/known-issues/`): `station-drones-cap-churn` (more drones than the cap fits swap every look, freezing one mid-route; the next PR), `station-drones-plot-point` (a mine point aboard a ship forces a plot chunk).

## Decisions pending (for the owner)
- `n1221i-station-drones-count` (question, built as recommended): how a core counts its drones against `station.loadedChunks`: a tank drone and a miner 2 chunks each (its point's chunk and its own), a ferry with a Cored source 1, nearest first (ties by id); a drone that does not fit under the cap is not kept, and the cap is never exceeded.
