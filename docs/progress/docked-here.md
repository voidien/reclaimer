## 2026-11-17: a script starting on a docked ship learns where it is (`ap-docked-here`)
The owner's approved item `n1116z-ap-docked-here`, on top of `docked-ship-events`. A script that starts on a ship a clamp already holds (the computer restarted after the dock, or the server did) heard nothing of the dock and had to ask `isDocked()` and then look for the clamp.

- **What it does.** A computer that starts listening (`listen()`) to the Helm of a ship a Docking Clamp already holds is told `vr_docked_here` once: the station's name (`""` for a station with none), then the clamp's middle in the world as x, y and z. It is told to that computer alone, not to the others already listening. A computer that is handed the dock's own `vr_docked` (the one kept for the restarted computer, ten seconds) hears that and no `vr_docked_here`; listening again, which answers false, tells nothing.
- **How.** `HelmPeripheral.listen` stays a plain function and tells the event a tick later from the server's thread, which reads the ship and its clamp (an event queued while a call waits on the main thread is thrown away by CC, which a real computer's restart test showed): `HelmBlockEntity.holdingClamp()` finds the clamp whose docked blocks include the Helm (the loop `names()` runs each second, for the caller to ask once), `ListeningComputers.holds` says whether a `vr_docked` is kept for the Helm, and `ListeningComputers.tell` queues an event on one computer as `queue` does for a block's listeners.
- **Tests.** GameTest `aScriptStartingOnADockedShipLearnsWhereItIs` (spot 427_000, aero suite): a computer listening to the Helm of a free ship hears nothing; after the dock, the first is handed `vr_docked` alone, a second hears `vr_docked_here` with the station's name and the clamp's middle, listening again tells nothing, and the first is not told twice. Fault checks: told even with the dock's event kept, told on every listen, and no clamp found each fail it.
- **Docs.** `docs/CC_PERIPHERALS.md` (the Helm's `listen()` row and events table) and `docs/design/ships-and-stations.md` (the events table).
- Not seen in a client: a CC event, nothing a player sees changes.

### Decisions pending (for the owner)
- **What `vr_docked_here` carries.** Default: the station's name, then the clamp's middle in the world (x, y, z), as the idea said ("the station's name and the clamp's place"); the world's coordinates, not the clamp's block in the station's own plot, which a player cannot use. Told to the one computer that starts listening, and not when it is handed the dock's own event.

### Ideas for the owner
- None.
