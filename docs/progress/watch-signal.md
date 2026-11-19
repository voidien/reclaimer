## 2026-11-19: the watch drone, PR 3: the pad's redstone signal
**What:** a watch drone's Charging Pad now gives a redstone signal while the drone sees something. This was decided on the Watch Drone Calls page, taken as recommended (`docs/design/plans.md`, "Watch drone").

**Built:**
- **Strength** (`WatchSight.signal`, pure):
  - 5 while weather forms;
  - 10 under its warning;
  - 15 while it is here;
  - 15 while rocks are on course, and through the 10 s quiet spell after the last one;
  - 0 when all is calm.
- **How it gets out:**
  - Each second it watches, the drone asks its pad for that strength (`ChargingPadBlockEntity.watch`). The pad's own tick then tells its neighbours (`updateNeighborsAt`), so the drone touches no block beyond its pad (the helper chunk rule).
  - The ask lasts 2 s. When the drone stops watching (unlinked, gone, its chunk unloaded), the signal falls.
- **Which signal:** weak, on every side (`ChargingPadBlock.isSignalSource`, `getSignal`). The pad is no full block, so it does not pass power through itself.
- **Not saved.** The pad remembers what it last told as unknown until its first tick, so a pad loaded again tells its neighbours once. No lamp stays lit from before a save.
- **Follows the weather, not the warnings:** a warning an addon cancelled (`WatchDroneWarningEvent`) still gives the signal.
- **Computers:** `getWatchSignal()` on the pad's computer (`docs/CC_PERIPHERALS.md`).

**Tests:**
- `WatchSightTest.thePadsSignalGrowsWithTheWeatherAndRocksAreFull`.
- GameTest `CCDroneJobGameTests.aWatchDroneTellsEachChangeOfTheWeatherAndRocksOnCourse` now has a redstone lamp beside the pad. At each step it checks the pad's strength (computer and world) and the lamp:
  - calm: 0, dark;
  - forming: 5, lit;
  - warning: 10;
  - an active storm whose warning was cancelled: 15;
  - over: 0, dark;
  - a rock on course: 15, lit;
  - the drone gone: 0 within 2 s, dark.
- GameTest `CCDroneJobGameTests.aPadLoadedAgainLetsALampItNoLongerLightsGoDark` (x 529 400): a lit lamp beside a pad put down without telling its neighbours, as a chunk loads one, is dark 10 ticks later.
- `CCPeripheralGameTests.theChargingPadIsAPeripheral` lists `getWatchSignal`.

Seen to fail (`tools/fault.py`, 8 of 8 caught):
- the block giving no signal ("the pad gave 5 (the world read 0), the lamp lit false");
- the pad not telling its neighbours ("the world read 5, the lamp lit false");
- the ask never lapsing ("with the drone gone the pad gave 15");
- the told strength starting at 0, not unknown ("a lamp the pad no longer lights stayed lit after the pad was loaded again");
- a warning at 15, not 10, in the unit test ("expected: <10> but was: <15>") and in the GameTest ("with a warning the pad gave 15");
- the rocks left out of the strength ("a rock on course gave 0");
- `getWatchSignal` reading 0 ("the pad gave 0 (the world read 5)").

Not seen in a client: a redstone lamp's state is read in the GameTest.
