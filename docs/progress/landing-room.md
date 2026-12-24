## 2026-12-24: a ship set down beside another leaves room for who hovers beside it (`landing-room`)
- **Fixed:** the room asked for beside a taken landing spot was measured to the hull alone, so a passenger hovering 1.5 to 2 blocks off the flank could be set down partly inside the ship parked next to it. Everyone who crosses with the ship counts now (`ShipPortalTravel.withAboard`).
- **Fixed:** a spot close ahead of a ship that still flies out from the gate counted as clear, and a faster ship ran into the one set down there. Another ship's box now reaches as far as it comes in three seconds, as seen from the ship set down (`LandingSpots.along`). With no other spot, such a one is still taken.
- Closes `portal-side-spot-tight-for-others`.
- Tests: `LandingSpotsTest.theWayAnotherShipTakesIsNoClearSpot`, and two GameTests in `ShipPortalGameTests`.
- Not seen in a client: nothing new to look at.
