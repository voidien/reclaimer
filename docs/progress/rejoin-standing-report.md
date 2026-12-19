## Ships: rejoin-standing-report, a guest standing on a deck at logout keeps the place their client last reported (2026-12-19, rejoin-standing-report)

A fix of the known issue `rejoin-standing-guest-stale-place` (review of rejoin-disarm): a guest standing on a deck with no gravity field, whom Sable tracks, had their logout place on the hull taken from the server's copy, which lags the hull for the closing client's quiet half second, so the catch-up put them back about 8 blocks behind the deck.

- `blackhole/CrewAway.placeAtLogout`: a body aboard its vessel, neither seated nor held, takes its place from its client's last report when that report counts (`hoverOn`'s `byLastReport`: it moved them with this vessel's frame, and the server has not moved them since), as a hovering body already did; else the server's place as before. The rule is `CrewAway.placeByReport`, pure.
- The design doc's crew-away item (`docs/design/plans.md`) says so. No saved data format, packet, event or config change: the line's `hull_place` is the same field, written from the report.

Tests: unit test `CrewAwayTest.aBodyAboardTakesItsReportedPlaceOnlyStandingFree`. A GameTest can't stage it: a test player's connection sends no moves, so its reading never counts as moving and the server's place is used, as before (the hovering and catch-up GameTests run that path). To look at in the next LAN play test: a guest standing on a moving deck logs out and back in, and lands where they stood.
Faults: 1 in `~/Projects/reclaimer-audit/solo-1218/rejoin-standing-report/faults.txt` (the report taken over a seat), caught by the unit test.
Not seen in a client: no text or picture changes.

## Decisions pending (for the owner)

- None.
