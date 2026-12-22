## 2026-12-22: The uplink, seat and link tests no longer need the bodies that are going (body overhaul, step 3b: `link-tests-move`)
- The tests that took the Shuttle, the Frigate or the Titan as "a big body" now take the test pack's `skiff`, `freighter` and `leviathan` (`TestBodies`), in `UplinkModuleGameTests`, `LinkGameTests`, `LinkSwapGameTests`, `ShellOrderGameTests`, `OrbitSceneRideGameTests`, `HelperSteeringGameTests`, `UplinkSeatGameTests`, `DebugMenusGameTests` and the restart tests of `control/RestartGameTests`. No game code changed.
- The two tests that came in meanwhile with `uplink-wake-waits-for-ship` use the `freighter` too.
- Tests: 123 tests in the eight main-suite classes passed on this branch alone, and three restart tests; 6 of 6 groups of faults caught (`tools/fault.py`). The two later faults (links across dimensions, the orbit scene) are checked with the joined batch.
- Not seen in a client: tests only.
- Known issues: none.
