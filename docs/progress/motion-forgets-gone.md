## A body forgets a ship that has gone (2026-11-15, tests only)
- Closes the known issue of "`ShipMotion` forgets ships it no longer sees (i055)": "Not tested: that `watch` calls `forget`; it needs Sable's lookup, so no unit test reaches it, and the server's map is shared by a whole GameTest run."
- `ShipHistoryGameTests.aBodyForgetsAShipThatHasGone` (main suite, batch `ship_history`, at 2,800 / 2,400): a test player two blocks over a still 5 x 5 deck runs `body.ShipMotion.watch` once a tick for 10 ticks and has the deck's poses (`ShipMotion.history` above 0). The deck removed, it watches 25 ticks more, past the 20-tick window, and has none. The map is the server's for the whole run, so the test asks only after its own ship.
- **Seen to fail:** 1 of 1 fault caught (`tools/fault.py`, cold): `watch` no longer calling `forget`: "a body kept a gone ship's poses: 5 ticks of history while it stood; 5 ticks 25 game ticks after it went".
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
