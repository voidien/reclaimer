## 2026-12-24: a ship set down beside another leaves room for who hovers beside it (`landing-room`)
- **Fixed:** the room asked for beside a taken landing spot was measured to the hull alone, so a passenger hovering 1.5 to 2 blocks off the flank could be set down partly inside the ship parked next to it. Everyone who crosses with the ship counts now, where they are set down and, when the ship comes askew, where they swing to with it (`ShipGate.withOne`).
- **Fixed:** a spot close ahead of a ship that still flies out from the gate counted as clear, and a faster ship ran into the one set down there. Another ship's box now reaches as far as it comes in three seconds, as seen from the ship set down (`LandingSpots.along`). With no other spot, such a one is still taken.
- Closes `portal-side-spot-tight-for-others`.
- Reviewed (rule 9). Fixed from it: a passenger test that could not fail, those aboard a ship that arrives askew, the turned box of a ship still settling, and no test of the last resort.
- Tests: two in `LandingSpotsTest`, one in `ShipGateTest`, and three GameTests in `ShipPortalGameTests`. Not tested: another ship's speed in the two ticks before it settles (`Settling.speed`).
- Not seen in a client: nothing new to look at.
