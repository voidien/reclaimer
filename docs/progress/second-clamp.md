## `approachDock()` takes the nearer of two clamps in range (2026-11-15, tests only)
- Closes the last part of the known issue of "CC: `approachDock()`" (2026-11-12): "No GameTest ... nor for a second clamp in range (unit tests cover the gates)". The other parts are `station-turned-dock`'s and `cleared-before-dock`'s.
- `AeronauticsGameTests.aScriptsApproachDockTakesTheNearerOfTwoClamps` (X 397,000): the `approachDock` rig, its clamp powered, and a second station built six blocks west of the first through the rig's station hook, before the command is given: a core, a block and a clamp facing south as the first's does, powered, so both clamps are free, ready and well inside the docking range. The command takes the nearer clamp (`DockingApproach.nearestClamp`) and keeps it; the test checks the command was kept, the second clamp holds nothing, the first took the vessel within 600 ticks, and the game bus was told one end, `approachDock docked`. It logs both clamps' distances from the bow as the command is given ("Two clamps").
- **Measured** (cold run): the second station assembled; as the command was given, the first clamp's cell was 4.03 blocks from the bow's middle and the second's 8.73. The first clamp took the vessel after 71 watched ticks, the command kept to the last, the one end `approachDock docked`; the second clamp held nothing.
- **Seen to fail** (`tools/fault.py`): `nearestClamp` taking the furthest clamp in range failed with "the further clamp took the vessel, not the nearer". (`DockingClampBlockEntity.loaded` keeps no order, so a fault that took any clamp in range would show only some runs; this one shows every run.)
- Docs: `docs/design/ships-and-stations.md`, the `approachDock` "Done" line, names the test.
- No game code changed.

## Known issues
- None new. Checked after `cleared-before-dock` found that a powered clamp looks only every `LOOK_TICKS` (5) of the game's time: no other GameTest gives a dock a window shorter than that look. The station dock test waits 15 ticks (three looks), the real-computer dock tests check only order, and the `approachDock` rig's "docked after N ticks" is a log line, not a check.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
