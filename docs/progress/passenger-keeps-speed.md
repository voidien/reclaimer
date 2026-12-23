## 2026-12-23: a passenger who gets up keeps the ship's speed (`passenger-keeps-speed`)
- Getting up from a Create seat aboard a ship under way now leaves the body going as fast as the ship, as `seat-keeps-speed` does for a pilot at the Helm. Vanilla zeroes the speed of any rider, so a passenger stood still in the world and the hull ran into them.
- `ShipFrame.tick`: the vessel a rider of any seat is aboard, by Sable's own count. No balance numbers, saves or networking changed. Row `n1223e-da-seat-keeps-speed`.
- Tests: `AeronauticsGameTests.aPassengerGettingUpKeepsTheShipsSpeed`. Seen to fail: 1 of 1 fault.
- Not seen in a client yet.
