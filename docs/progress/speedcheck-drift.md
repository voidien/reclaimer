## Debug: debug speedcheck says what carries the body and the windows let go off a drift (2026-12-12, speedcheck-drift)
The idea `n1212c-idea-speedcheck-frame`, raised by both carried-drift-grace's builder and its reviewer, built under the standing yes for read-only debug commands. `carried-drift-grace`'s cause, the server dropping a ship's frame before the client, had to be worked out by hand from the samples, and the windows its drift lets go were recorded nowhere.

- `debug speedcheck` ends with a carry line (`FlightTracker.carryLine`): "carried by: a vessel's frame, X b/s" (or "at rest"), "the drift kept from a lost frame, X b/s, for T s", or "nothing (judged in the world)". `FlightTracker` counts the ticks a drift has gone on.
- A window over the limit let go as the body slowed off a drift is counted (`SpeedCheckStats.recordExcused`, from `ServerFlightHandler`), and once any are, a line says how many and when the last was.
- Docs: `docs/debug-commands.md` (the `debug speedcheck` row).
- Tests: `FlightTrackerDriftTest.theCarryLineSaysAFrameADriftAndHowLongOrNothing`, `SpeedCheckStatsTest.windowsLetGoOffADriftAreCountedOnALineOfTheirOwn` (new); the three `FlightGameTests` speed check tests (`theSpeedCheckCountsLegalFlight`, `theSpeedCheckCountsAPullBack`, `theSpeedCheckCountsVanillasOwnPullBacks`) now expect the carry line as the reply's last, "carried by: nothing (judged in the world)" (the first ship failed on their line counts). Faults (`tools/fault.py`): the drift's ticks not counted and the let-go windows not counted, both caught; a third (the tick count not reset by a clear) was not caught: the reset was dead code, as a clear zeroes the drift and the next frame zeroes the count, so it was taken out.
- Not seen in a client: a command's text in chat.

Known issues: none.

## Decisions pending (for the owner)
- (n1212c-da-speedcheck-drift) Built under the standing yes (read-only debug): `debug speedcheck` names what carries the body now and counts the windows let go off a drift. Closes: n1212c-idea-speedcheck-frame.
