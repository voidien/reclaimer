## seat-turns-with-ship: a main body linked from an Uplink Seat on a ship turns with the ship (2026-11-28)

The known-issues sweep (the owner, 2026-11-28), L127 (found in the review of aboard-facing). A seat aboard a ship carried the main body linked from it to a free spot beside the seat each tick, but only its spot: after the ship turned, the player woke facing the way they faced in the world.

- **`UplinkSeatBlockEntity.keepShip`.** The facing the link has is taken into the ship's frame once (`AboardFacing.local`, the same math as a body left aboard through its own Uplink), and each tick the link is carried to the seat's spot turned as the ship now is (`AboardFacing.world`); within `AboardFacing.TURNED` the link's facing is left as it was. The facing in the frame is not saved: a seat loaded again takes it afresh from the link's facing, which every turn has already written there, and it is taken again for another player or a new link (the link's epoch). So no saved field changes: the link's yaw and pitch are written by the path a ship through the portal already took (`Links.homeCarriedTo` now takes the facing, as its Uplink twin does).
- Known issues: L127 deleted.
- **Test.** `UplinkSeatGameTests.aSeatOnAShipThatTurnsTurnsTheBodyLinkedFromIt`: a seat on a deck, a player linked from it facing 30, the deck moved 20 blocks and turned a quarter: the link's place moved and its facing is -60, and the player wakes facing -60.

Faults caught: 1 of 1 (`tools/fault.py`): the link carried with the seat's old facing (the fix taken out), and the test went red: "the body left facing 30.0 faces 30.0 after the deck's quarter turn, not -60.0".

Not seen in a client: no text changed; the facing is read in the GameTest.

## Decisions pending (for the owner)
- None.
