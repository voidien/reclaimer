## Ships: rejoin-quiet-frame, a hovering guest whose connection drops is still written down aboard their vessel (2026-12-19, rejoin-quiet-frame)

A fix of the known issue `rejoin-quiet-past-frame-range` (review of rejoin-disarm): a hovering guest whose connection dropped (or whose client hung over about 3 s) while their vessel flew on was written down aboard nothing and never carried, since the server drops a body's ship frame once the vessel passes `flight.shipFrameRange` from it, long before the keepalive ends the connection.

- `blackhole/CrewAway.frameAtLogout`: the frame a leaving body flies in is `ShipFrame`'s, or, once the server has dropped it, the vessel their client's last report named when that report counts (`reportedFrame`, pure: `byLastReport` against that vessel); the hover margin and the reported place then judge them as before. `debug ledger crew_away why` reads the same.
- The design doc's crew-away item (`docs/design/plans.md`) says so. No saved data format, packet, event or config change.

Tests: unit test `CrewAwayTest.aReportThatCountsNamesTheFrameTheServerDropped`. A GameTest can't stage it: a test player's connection sends no moves, so its reading never counts (the hovering GameTest runs the frame path). To look at in the next LAN play test: a hovering guest pulls their cable while the deck flies on, and is carried at the rejoin.
Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/rejoin-quiet-frame/faults.txt` (no frame from the report), caught by the unit test.
Not seen in a client: no text or picture changes.

## Decisions pending (for the owner)

- None.
