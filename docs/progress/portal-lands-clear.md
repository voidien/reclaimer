## 2026-12-24: a ship that has crossed a portal once can cross it again, whichever way round (`portal-lands-clear`)
- **Found in the two-player survival run:** a ship backing out of deep space into the portal was turned back with "The far side of the portal is not clear for the vessel.", though nothing at all stood in front of Earth's gate. Its passenger went through the pane alone and came out 526 blocks from the gate.
- A crossing set the plot's centre block down in the middle of the landing spot, not the hull. Sable makes the first block it is given the new plot's centre, so after one crossing the whole hull lies on one side of it. A crossing that turned the ship half round then put the hull into the gate itself, and any other set it down some blocks to the side.
- The hull's own box is centred now: two free blocks between the pane and the hull whichever way it arrives (north and west had one) and in the middle of the gate, whichever block is the plot's centre (`ShipGate.landing`).
- Whoever crosses with a ship is on the portal's cooldown beyond: one flying a block behind the hull could be set down in the pane there, which sent them back alone (found in review).
- Nothing saved changes.
- Tests: `ShipGateTest.aHullIsSetDownByItsOwnMiddleAndNotItsCentreBlock`, `ShipPortalGameTests.aShipWithItsCentreBlockAtOneEndLandsClearOfTheGate`.
- Client look (two-client session of 2026-12-24): the First Ship through the portal to Earth and, backing in, out again: set down clear of the gate both ways, no "not clear".
