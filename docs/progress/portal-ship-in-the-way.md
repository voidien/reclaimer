## 2026-12-24: a second ship is no longer put together inside the first at the portal (`portal-ship-in-the-way`)
- **Found in review, then in a test:** the look at the portal's far side read the world's blocks only, and a ship is none. While one player's ship still lay where it came out, the next one through was put together inside it. A First Ship cannot lift its own weight on Earth, so there it lies until it is taken apart.
- The ships beyond are asked too, block by block (`ShipPortalTravel.shipInTheWay`). The second ship is turned back with "The far side of the portal is not clear for the vessel.", as for any block in the way. A ship lying beside the landing spot is not in the way.
- Nothing saved changes.
- Tests: `ShipPortalGameTests.aShipIsTurnedBackWhileAnotherLiesWhereItWouldLand`, seen to fail without the fix.
- Not seen in a client: the message is one the client looks of `portal-lands-clear` have shown.
