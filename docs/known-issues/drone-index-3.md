area: Remote control and helper drones (`link/`, `helper/`)

`link/DroneRows.onEntityLeave` never does its unload write in a real chunk unload: it gates that branch on a removal reason, and a real unload makes the drone leave its level with none (the chunk stops being visible first; `UNLOADED_TO_CHUNK` comes after, when the entity no longer counts as in the level). So a drone's row in the owner's list is not written at its exact last place when its chunk unloads; its once-a-second look still moves the row from chunk to chunk. `helper/DroneIndex` writes on both. (`drone-index`, 2026-12-09)
