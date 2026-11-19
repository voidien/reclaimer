## 2026-11-19: the GameTest that switches crashes off runs in a batch of its own
**What:** a flaky-test root cause, found when grav-sync PR 3's verify failed three ship-crash GameTests that pass alone. `ShipCrashGameTests.aSpeedFromBeforeCrashesWentOffIsNotAHit` turns `Config.CRASH_BREAKS_BLOCKS` off for four ticks, and the config is global: in the shared batch `ship_crash_fast`, a deck that met its wall in those ticks broke and wore nothing. In PR 3's verify run (2026-11-19, 12:25) `aSlowRealCrashStillBreaks` ("a crash at 12: 0 of 13 glass broke, the deck going -0.06, -0.006 short of the wall"), `aSlowCrashWearsAHullItWouldHaveBroken` and `aCrashTwiceAsHardAsAHullTakesWearsItAndBreaksNone` failed so; the class run alone on the same tree passed, 14 of 14. The same thing had already moved `CCPeripheralGameTests.aHelmsComputerHearsItsShipCrashIntoAWall` to a batch of its own (`cc_ship_crash`).

**Built:** the test is in batch `ship_crash_off`, whose `@AfterBatch` (`afterCrashesOff`) puts the crash numbers back as `ship_crash_fast`'s does. Test code only; no game code changed.

**Tests:** `tools/gametest.sh main ShipCrashGameTests` passes with the new batch.
Seen to fail: not faultable, a timing interaction between tests of one batch; the three failures above are the failure it removes.
Not seen in a client: test code only.
