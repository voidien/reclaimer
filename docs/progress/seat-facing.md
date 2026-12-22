## 2026-12-22: The Uplink Seat faces a way (`seat-facing`)
- The Uplink Seat faces you as you place it (the owner's ask of 2026-12-22): a horizontal facing on the block, its model turned with it, and turned or flipped with a blueprint, a schematic or anything else that rotates blocks. A computer reads it with `getFacing()`.
- Whoever sits in it faces the way the seat does, and the main body wakes looking that way, on the ground and aboard a vessel that turns. Before, the sitter faced south whatever way the seat's base stood, and the body woke looking the way it had when it left.
- Aboard a vessel the sitter now stands on the seat where the vessel is, and rides and turns with it. That had never been tried.
- A seat placed before this faces south, the way its sitter always did. The Ponder scenes' seats face the reader.
- Tests: `UplinkSeatGameTests.aSeatFacesWhoeverPlacesItAndSoDoesItsSitter` (all four ways, the sitter, a seat turned under it, the wake), `aSeatTurnsWithItsStructureAndAnOldOneFacesSouth` (every rotation and mirror; a state saved with no facing), `aSeatOnAShipThatTurnsTurnsTheBodyLinkedFromIt` (now the sitter too), `CCPeripheralGameTests.theUplinkSeatIsAPeripheral`.
- Client look: on this branch joined with the new models (`models-entities`), four seats each facing their own way stood as their facing says; that model's front is north, as the block states here expect. On the present base alone all four sides look the same. A sitter's body was not looked at in a client.

## Decisions pending (for the owner)
- (n1222y-q-seat-wake-look) which way you look on waking from a seat. Built: the way the seat faces. Another: the way you looked when you left, as before, with only the sitter turned. Recommended: keep.
- (n1222y-q-seat-get-facing) the computer call `getFacing()` on the seat (a side's name, in the vessel's own frame aboard one), named as the Station Camera's is. Recommended: keep.
