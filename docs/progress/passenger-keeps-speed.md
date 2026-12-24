## 2026-12-23: a passenger who gets up keeps the ship's speed (`passenger-keeps-speed`)
- Getting up from a Create seat aboard a ship under way now leaves the body going as fast as the ship, as `seat-keeps-speed` does for a pilot at the Helm. Vanilla zeroes the speed of any rider, so a passenger stood still in the world and the hull ran into them.
- `ShipFrame.tick`: the vessel a rider of any seat is aboard, by Sable's own count. No balance numbers, saves or networking changed. Row `n1223e-da-seat-keeps-speed`.
- Tests: `AeronauticsGameTests.aPassengerGettingUpKeepsTheShipsSpeed`. Seen to fail: 1 of 1 fault.
- Client look: a passenger who got up with Shift from a Create seat on a deck going 8 b/s, dampener off, kept 8.0 b/s and stayed 0.0 blocks from it for the 10 seconds watched (play run 54, with `hull-touch` and `seat-shift-spent` in too). In play run 53 the same deck flew into an asteroid and stopped, which was the test's spot, not the seat.
