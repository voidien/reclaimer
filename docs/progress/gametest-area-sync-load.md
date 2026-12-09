## Tests: an entity-ticking test area loads its chunks on the spot (2026-12-09, gametest-area-sync-load)

The fix for red `main` on GitHub, twice: run 48352892620 (on e11f8b343, seed 3776940852), where `aHeldPigStandsStillOnTheWorldsFloorBesideItsShip` did not succeed or fail within its 400 ticks (363 ms), and run 48356696702 (on d440ee392), where `aParkedShuttlePointsWhereItsDeckCarriesIt` (x 337,800) did the same (400 ticks in 600 ms). Both wait in `inEntityTickingArea` at a far-off spot.
- Cause: `TestAreas.inEntityTickingArea` forces the 3 x 3 and waits, in ticks, for the chunk to tick entities, which needs the 5 x 5 at full status. The outer ring loads off-thread in wall time, while the GameTest server runs ticks back to back: the batch's 400 ticks took 363 ms, so a far-off spot's ring (x 324,400) was not ready before the timeout. The deck was built late (`VR_LEFT_SHIPS` found it still loaded) and the pig's checks never ran.
- Fix: it now also loads the 5 x 5 on the server thread before the wait (`ServerLevel.getChunk`, which blocks for generation); the forced neighbours' tickets keep the ring, and the chunk ticks entities a tick or two later. Every test using it (163 files) starts sooner, never later.
- Tests: the failed test alone on the fix: 110 ticks (its own delays are 105, so the area wait is now about 5 ticks; on the runner it was over 290). Then the whole main and aero suites by hand (the branch is test-only, so `tools/verify.sh` skips the GameTests): all 2296 main and 291 aero passed.
- Not seen in a client: test harness only.

## Decisions pending (for the owner)
- None.
