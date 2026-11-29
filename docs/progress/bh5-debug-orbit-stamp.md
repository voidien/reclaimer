## Debug tools: `debug orbit` says how old each vessel's remembered row is (2026-11-29)
- **What changed:** a read-only debug aid for the orbit catch-up (decided alone, the trial's rule; both reviewers of black holes Phase 5's catch-up pieces suggested it). Wherever `debug orbit` says what a vessel "comes back with" after an unload, it now also says how many ticks ago that row was taken, or that it has no time stamp, so it would not catch up: "comes back with 22.77 b/s, taken 0 ticks ago". The pure `ShipSpeeds.comesBackWith` builds it, with no arithmetic on a row that has no stamp. `docs/debug-commands.md` says so.
- **Tests:** `ShipSpeedsTest.debugOrbitSaysTheSpeedAndHowLongAgoItsRowWasTakenOrThatItHasNoStamp` (unit): no row, 0, 1 and 1,200 ticks ago, and no stamp. `DebugAttractorGameTests` and `BlackHoleGameTests` read `debug orbit`'s lines as before. Results: `ShipSpeedsTest` 20 of 20, `BlackHoleGameTests` 18 of 18, `DebugAttractorGameTests` 2 of 2, whose orbit scene readout now ends "comes back with 15.12 b/s, taken 0 ticks ago".
- **Fault checks (`tools/fault.py`):** 2 of 2 caught, each by a readable failure: a row with no stamp read as stamped, and "1 ticks ago".
- **Decided alone:** Running page row `n1129j-da-debug-orbit-stamp`.

## Decisions pending (for the owner)
- None.
