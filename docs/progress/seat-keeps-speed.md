## 2026-12-23: a pilot who gets up keeps the ship's speed (`seat-keeps-speed`)
- Getting up from the Helm of a ship under way now leaves the body going as fast as the ship, at the place it stands. Before, the body stood still in the world: the hull ran into it and pushed it out through the cockpit, and with the dampener off the ship flew away from it (seen on the first ship, play run 21).
- `ShipFrame.tick` gives it on the client, on the first tick out of the seat; `ShipFrame.serverMoved` keeps it through the teleport vanilla sends with the news that the seat is empty (`UP_TICKS`, 20). Not for a body held in a frame, carried by an orbit catch-up, or moved out of the ship's reach.
- No balance numbers, saves or networking changed. Row `n1223e-da-seat-keeps-speed`.
- Tests: `AeronauticsGameTests.aPilotGettingUpKeepsTheShipsSpeed`, `ShipFrameTest.onlyAPilotStillByTheirVesselLeavesWithItsSpeed`. Seen to fail: FAULTS.
- Not seen in a client yet.
