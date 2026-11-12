## CC item 2: the dock ends' GameTests (2026-11-12)

Tests only: the GameTest cases PR I's note (`approachDock`) left owed. No game code changed.

- **The rig takes a step.** `AeronauticsGameTests.approachDock(...)` has a second form with a step run first on every tick it watches (`DockRig`: the server, the station's name, the peripheral, the computer, the Helm, the ship). The rig now also keeps the script speaking after the station is gone.
- `aScriptsApproachDockIsRefusedByATakenCellAndGivenAgainDocks` (clamp powered): a block nothing bumps into (`structure_void`) stands in the station's plot where the block behind the bow would land. The command ends `refused` once, the Helm reads no command and is still the script's. The cell freed and the command given again in the same tick, while the clamp still remembers the refusal, the game bus hears `refused` then `docked`.
- `aScriptsApproachDockEndsWhenItsClampIsGone` (no signal): the station removed while the ship waits; `out_of_range` once, the script keeps the Helm.
- `aScriptsApproachDockEndsWhenItsClampTakesAnotherVessel` (no signal): a block of stone made a vessel in the cell at the clamp's face and docked by hand while the ship waits; `out_of_range` once, nothing told `docked` for the ship that still flies.
- `aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd` (no signal): the waiting ship set with its bow in the cell; two ticks on, in one tick, `clearAutopilot()` and the clamp's `dock()` by hand. The clamp takes the ship and no end is told.
- `StationGameTests.aClampTellsOfAShipDockedAndLetGo` (the reviewer's assert): a ship docked by hand, with no Helm flying it in, is no autopilot command's end.

- **A fix to a test on `main`: `StationGameTests.aHelmShowsTheWayInToAClamp` runs in a batch of its own (`docking_range`).** For 12 ticks it sets the config `ship.dockingRange` to 1, which every Helm on the server reads. A script's `approachDock` in another test that stood during those ticks ended `out_of_range` at once, and its ship never moved: the first whole-suite run of this PR failed that way, the same test each time (`aDockAfterTheScriptEndedItsApproachIsNotToldAsTheCommandsEnd`). PR I's two tests on `main` share the rig and passed only by where they fall in the run. Tests of one batch run side by side; batches run one after another.
- **The rig's failures say how it stood**: whether the command was kept, what the Helm said then and at the end, the tick the command went and the ends told. That is how the cause above was read.

**Seen to fail:** 5 of 5 faults caught (`tools/fault.py`): a refusal that never ends the command; one that ends a command given a moment ago (the retry then reads `refused` twice and no `docked`); no `out_of_range` for a clamp that is gone; a command that keeps a clamp holding another vessel; `docked` told without asking the Helm's script. The assert in `StationGameTests` has no fault of its own: nothing in the code today can make it fail short of removing the whole attribution.

**Known limits** (of PR I's list, what is still not on a real ship): a station that is turned or moves, and a second clamp in range. The one-tick false `docked` for a pilot sitting down stays as it was.

## Ideas for the owner
- **A guard for config set by a GameTest**: two dozen GameTest classes set a config value for a few ticks and put it back (in the aero suite `ANCHOR_MAX_BLOCKS`, `STATION_MAX_BLOCKS`, `BODY_PUSH_SPIN`, `TRACTOR_MOST_MASS`, `HELM_SPEED_CAP`), most beside every other test of their batch. A unit test could fail for a GameTest that calls `Config.X.set(` without a batch of its own, or list the ones allowed, as `RestartListedTest` guards restart tests; it would have caught this one before it cost a ship.
- **A block of stone as a second visitor is enough to test a clamp from the autopilot's side**: the same step could test "prefer a clamp that would take the ship" if that idea is taken.
