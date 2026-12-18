## Helper drones: a drone's row is written at its last place when its chunk unloads (2026-12-17)

Known issue `drone-index-3`: `link/DroneRows.onEntityLeave` gated its unload write on a removal reason, and a real chunk unload makes a drone leave its level with none (`UNLOADED_TO_CHUNK` comes after), so the owner's Control Panel row stayed where the once-a-second look last moved it, up to a chunk behind.

- `DroneRows.onEntityLeave`: a leave with no reason or `UNLOADED_TO_CHUNK` writes the row and the outbox at the drone's exact place (`moved(drone, true)`), even within their chunk; a leave that ends the drone for good still forgets it. `helper/DroneIndex` already read both.
- GameTest `DroneRowsGameTests.aDroneWhoseChunkUnloadsHasItsRowAtItsLastPlace`: a real unload (forced chunks let go, as `DroneIndexGameTests` does), its owner online far away, the drone stepped 3 blocks within its chunk first; both faults caught (`tools/ship.sh --faults`).

Tests: `DroneRowsGameTests.aDroneWhoseChunkUnloadsHasItsRowAtItsLastPlace` (new), `aDroneUnloadedKeepsItsRow` (unchanged).

Not seen in a client: no player text changed.

## Decisions pending
- None.
