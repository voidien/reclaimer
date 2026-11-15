## A real computer docked by `approachDock()` boots again at the station and hears the dock (2026-11-15, tests only)
- Closes the first known issue of "CC: a docked vessel's own computer hears `vr_autopilot_done ... docked`" (2026-11-12): "The test computers are stand-ins: no test restarts a real CC computer, so "a real startup finishes within 200 ticks" is the in-game check above, not a test." It also does that section's owed in-game check, on the GameTest server.
- `AeronauticsGameTests.aRealComputerDockedHearsOfTheDockAfterItsRestart` (aero suite, batch `cc_real_dock` of its own; rig at 393,000 / 200 / 3,000; computer id 5,226,020): the `approachDock` rig, its clamp powered. On the rig's first watched tick a real CC computer is set on top of the vessel's Helm (`CCRealComputerGameTests.startComputerWith`, now package-private). Its `startup.lua` notes each boot in `boots.log`, finds the Helm with `peripheral.find("void_reclaimer:helm")`, calls `listen()` and waits for `vr_autopilot_done`, which it writes to `done.log` with the boot it came to. The clamp takes the vessel: its blocks, the computer among them, are the station's; CC boots the computer there, and the end the dock kept at the Helm's new place reaches the second boot. The test checks the dock and its one end (`approachDock docked`), that the computer listened to the vessel's Helm before the dock, two boots, and `done.log` exactly `2 approachDock docked`. Each tick before the dock calls `CCRealComputerGameTests.pace()`; from the dock on each tick waits 50 ms, the game's own pace, until the second boot has heard, so the 200 ticks the end is kept are the ten seconds a player's computer has. It logs what it saw ("Real dock:").
- **Measured** (first cold run, passed): the computer listened to the vessel's Helm from the 23rd watched tick, the clamp took the vessel at the 75th, and the second boot heard the end 3 ticks later, about 150 ms at the game's pace: well inside the 200 ticks it is kept. The first boot heard nothing at the Helm's old place: `done.log` held only the second boot's line.
- **Seen to fail** (`tools/fault.py`): two faults, two caught: `ListeningComputers.listen` not handing over what was kept for the place, and `CCEventBridge.onHelmAutopilotEnded` never holding the docked end. Each fails with "the docked computer's second boot did not hear the end the dock kept for it, once and alone: boots 2, heard []": the computer is still started again, and hears nothing.
- Docs: `docs/design/ships-and-stations.md`, the `vr_autopilot_done` line, names the test.
- No game code changed.

## Known issues that later tests already cover (2026-11-15, more)
Two more "not tested" lines in `PROGRESS.md` that later tests answer, so they need no new test:
- "Known issues: Station Anchor A2, the hold": "No test of a broken Anchor's let-go, of a station set down, of two Anchors on one station, or of the upkeep over the block limit in the game". `AnchorHoldGameTests` has all four: `aBrokenAnchorLetsItsStationGo`, `aHeldStationSetDownLetsGoOnce`, `twoAnchorsShareOneUpkeep` and `aStationOverTheLimitCostsMoreToHold`.
- "Known issues (the box shape)": "No GameTest drives the wrench itself or the CC functions". The CC half is covered: `CCPeripheralGameTests.theGravityGeneratorIsAPeripheral` calls `getShape`, `setShape` (an unknown shape refused) and `setBox`. The wrench half stays untested.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None new.
