## 2026-12-23: a pilot who gets up keeps the ship's speed (`seat-keeps-speed`)
- Getting up from the Helm of a ship under way now leaves the body going as fast as the ship, at the place it stands. Before, the body stood still in the world: the hull ran into it and pushed it out through the cockpit, and with the dampener off the ship flew away from it (seen on the first ship, play run 21).
- `ShipFrame.tick` gives it on the client, on the first tick out of the seat, to a body that flies; one with its thrusters off drifts on at it (`Drift.leaveSeat`); one that walks, as on an airship's deck over Ruined Earth, is left alone, since Sable carries it with the deck. `ShipFrame.serverMoved` keeps the speed through a teleport in the next second (`UP_TICKS`, 20).
- The client also puts the pilot on the chair's base, where the server has them; it left them at the seat's own spot, inside the base. And a deck's gravity that takes the pilot in the same tick as they get up finds them at rest on the deck, not sliding aft at the ship's speed (`ShipFrame.justUp`).
- A separate review found the walker's case, the drift and the last two; all are fixed here. Left: getting up within about 2 seconds of a black hole catch-up that moved the ship may read a wrong speed for the ship.
- No balance numbers, saves or networking changed. Row `n1223e-da-seat-keeps-speed`.
- Tests: `AeronauticsGameTests.aPilotGettingUpKeepsTheShipsSpeed`, `onlyABodyThatFliesOrDriftsGetsUpAtTheShipsSpeed`, `ShipFrameTest.onlyAPilotStillByTheirVesselLeavesWithItsSpeed`. Seen to fail: FAULTS.
- Not seen in a client yet.
