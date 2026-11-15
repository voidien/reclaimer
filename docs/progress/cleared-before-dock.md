## A command cleared a tick before a dock tells no `docked` end (2026-11-15, tests only)
- Closes part of the known issue of "CC: `approachDock()`" (2026-11-12): "No GameTest ... for a command ended a tick before a dock telling nothing".
- `AeronauticsGameTests.aCommandClearedTheTickBeforeADockTellsNoDockedEnd` (aero suite, rig at 396,000 / 200 / 3,000): the `approachDock` rig, its clamp powered. Each tick the test reads the approach's distance from the Helm's readout; once the hull is at most a tick from the clamp's cell at the speed it closes, the script clears its command (`clearAutopilot`). The vessel coasts on, and from the clear the test asks the clamp to dock each tick (`DockingClampBlockEntity.dock`, as a computer on the clamp can). The test checks that the clamp took the vessel, that the clear came first and was kept, that the dock came within the two ticks a Helm's last word of flying counts (`DockingAutopilots.FRESH`), so the dock would have counted as the command's end, and that the game bus was told one end, `approachDock cleared`, and no `docked`. It logs what it saw ("Cleared before the dock").
- **Why the test docks the clamp itself:** a powered clamp looks for a ship only when the game's time is a multiple of `LOOK_TICKS` (5), so left to itself the dock comes anywhere up to five ticks after the hull reaches the cell, by when the run began. The first version left it to the clamp: two cold runs docked two ticks after the clear, the third, on the same path to the hundredth (0.179 at the 64th watched tick down to 0.031 at the 69th), five ticks after, past `FRESH`, so the guard was never asked.
- **Measured** (cold run): the hull closed about 0.03 blocks a tick at the end (0.147 at the 65th watched tick, 0.031 at the 69th, 0.005 at the 70th); the script cleared at the 70th, the test's own `dock()` took the vessel at the 71st, a tick on, and the game bus was told only `approachDock cleared`.
- **Seen to fail** (`tools/fault.py`): the guard in `DockingAutopilots.onShipDocked` that the command still stands (`script.autopilot() != null`) left out, the end then named `approachDock`, failed with "a command cleared 1 ticks before the dock: the game bus was told [approachDock cleared, approachDock docked], not its clear alone". With the dock left to the clamp's own look, the same fault was not asked: that run docked five ticks after the clear, past `FRESH`.
- Docs: `docs/design/ships-and-stations.md`, the `approachDock` "Done" line, names the test.
- No game code changed.

## Known issues
- Still no GameTest for a second clamp in range.

## Known issues that later tests already cover (2026-11-15)
The same line's first part, "No GameTest for the `refused` and `out_of_range` ends on a real ship", is answered by later aero tests on the real rig: `aScriptsApproachDockIsRefusedByATakenCellAndGivenAgainDocks` (`refused`, then `docked`), `aScriptsApproachDockEndsWhenItsClampIsGone` and `aScriptsApproachDockEndsWhenItsClampTakesAnotherVessel` (`out_of_range`). The station turned or moving is the `station-turned-dock` note's.
- "CC item 2, PR H" (2026-11-11): "No GameTest for a pilot taking the seat under `matchVelocity` telling nothing". Since n1112l (2026-11-12) a pilot taking the chair is told: the command ends `pilot` and its match goes with it. `anotherComputersMatchVelocityKeepsItsMatchUntilAPilotSits` checks this under `matchVelocity` and `aPilotTakingTheSeatEndsAScriptsCommandAndTellsOfIt` checks it for any command. The line's second half is `aRefusedMatchVelocityKeepsTheMatchItHad` (2026-11-15).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
