## Remote control: a body left aboard its own vessel is told the vessel was lost, not a seat (2026-12-17)

Known issue `wake-clear-of-holes-2`: a body left aboard a vessel through its own Uplink, whose vessel a black hole's edge took while the player was away, woke to "My Uplink Seat was lost while I was away…", though it had no seat: `Links.toldSeatLost` gave every lost seat the same line, and a body's own Uplink records the player as its seat.

- `Links.toldSeatLost`: a link whose seat is the player's own id gives the new line `message.void_reclaimer.link.vessel_lost`, "The vessel I left my main body aboard was lost while I was away. It stopped charging when it went."; a real seat keeps its line.
- GameTest: `WakeClearOfBlackHolesGameTests.takenWhileAway` now counts both lines, once and never, for a seat and for a body left aboard (`aSeatAwayWhenTheEdgeTookItsVesselIsLostAtLoginAndTheWakeIsTold`, `aBodyLeftAboardAVesselTheEdgeTookWhileAwayIsLostAtLogin`); the fault (the seat line for both) caught (`tools/ship.sh --faults`).
- Wording decided alone: Running page row `n1217n-da-vessel-lost-line`.

Tests: the two away tests above (changed).

Not seen in a client: a chat line; it goes in the stretch's batch client look.

## Decisions pending
- None.
