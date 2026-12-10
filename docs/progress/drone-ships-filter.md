## Helper drones: a drone item's saved ships match its synced copy (2026-12-10, drone-ships-filter)

A fix from the review of `drone-ship-ids-on-item` (2737b8322), its one should-fix finding (no must-fix).

- `HelperLinks`' compact constructor now keeps only the ships of the places the links name, so the saved codec (which builds through it) and the stream codec (which went through `withShips`) give the same value; `withShips` is a plain copy now. Before, a `/give` or hand-edited item with a ship for a place no link names kept it on the server and lost it on the client: the two stacks differed, a container resynced on each click, and in creative the client's copy overwrote the server's. No path in the mod made such a map.
- Tests: `HelperLinksTest.aSavedShipOfAPlaceNoLinkNamesIsDroppedAsTheSyncedCopyDropsIt` (fastTest); faults: the constructor keeping every ship, caught.
- The review's other note, kept as built: a drone picked up after it saw its ship's id no longer stacks with one that has the same links but no ship id; empty and absent ships compare equal.
- Not seen in a client: no text or layout changed.

## Decisions pending (for the owner)
- None.

Known issues: none.
