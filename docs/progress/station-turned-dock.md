## `approachDock()` docks at a turned station and at a drifting one (2026-11-15, tests only)
- Closes part of the known issue of "CC: `approachDock()`" (2026-11-12): "No GameTest ... for a station that is turned or moves". It also does the in-game check that section still owes, "the same at a station that drifts", on the GameTest server.
- The `approachDock` rig (`AeronauticsGameTests`) takes a hook run once on the station's ship, five ticks after the station is assembled and before the watch begins (a new overload; the others pass none). A test that finds no station ship, or two, fails there.
- `aScriptsApproachDockDocksAtATurnedStation` (X 394,000): the station is turned 30 degrees about the up, so the clamp no longer looks along a world axis. `aScriptsApproachDockDocksAtADriftingStation` (X 395,000): the station drifts north, away from the vessel and along its approach, at 2 blocks a second (`ShipSpeed.set`, `Vec3(0, 0, -2)`). North because the rig's forced chunks run along z; 2 blocks a second because a hold blind to the clamp's own velocity would then trail the cell by about 2 blocks and never reach it. Each checks that the command was kept, the clamp took the vessel within 600 ticks, and the game bus was told one end, `approachDock docked`. Each logs where the clamp stood as the watch began and at the end ("Dock at a station").
- **Measured** (cold runs, both passed): the turned station's clamp stood at 394,000.75 / 200.50 / 2,991.43, its face 30.0 degrees off south, and took the vessel after 71 watched ticks. The drifting station's face was 0.0 degrees off south; it took the vessel after 86 watched ticks, and its clamp went from 395,000.50 / 200.50 / 2,991.40 to 395,000.50 / 200.50 / 2,931.50 over the 600-tick watch, the station keeping its drift with the vessel on its clamp. Each ended `approachDock docked`, the command kept to the last. A drift of a quarter of a block a second east was tried first: too slow, since the hold's lag stayed inside the clamp's reach and the face-velocity fault below went uncaught.
- The rig also checks the clamp's face as the watch begins: within 2 degrees of 30 off south for the turned station and of 0 for the drifting one, so the hook really turned the station and the drift did not.
- **Seen to fail** (`tools/fault.py`), two faults, both caught: `DockingApproach.dock` ignoring the station's turn (`new Quaterniond()` for its orientation) failed with "the clamp of a station turned 30 degrees did not take the ship"; the clamp's face velocity read as zero failed with "the clamp of a station drifting north at 2 blocks a second did not take the ship".
- Docs: `docs/design/ships-and-stations.md`, the `approachDock` "Done" line, names the tests.
- No game code changed.

## Known issues
- Still no GameTest for a second clamp in range. (A command ended a tick before a dock is `cleared-before-dock`'s.)

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
