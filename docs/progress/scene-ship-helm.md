## Debug: `scene ship` no longer goes back to a wreck (idea i062, 2026-11-12)

The owner's yes to idea i062. `scene ship` went back to any live ship named "Test Ship", so a piece with no Helm stopped a new ship
being built. Now (`debug/TestScenes.ship`):

- it goes back only to a Test Ship that still has a Helm, wherever that ship has flown, as before;
- a Test Ship with no Helm is renamed "Test Ship wreck" (`TestScenes.SHIP_WRECK_NAME`) and left where it is;
- the new ship is built at the scene's spot, or 24 blocks above it for each step a wreck lies within 24 blocks (`TestScenes.shipSpot`),
  so it is never assembled inside the old one.

Tests: `StationGameTests.theShipSceneIsReadyToFly` (aero suite) now breaks the Helm and builds again: the old ship is renamed, there is
one Test Ship, a new one, and it stands clear of the wreck. Fault checks, both caught: going back to any Test Ship ("the ship with no Helm is still named Test Ship"), and
building at the spot whatever lies there ("the new ship was built 0.03 blocks from the wreck").

Not seen in the game. A wreck is never removed, so each one stays until the owner removes it or the world is reset.

## Decisions pending (for the owner)

- **`scene ship` renames a helmless Test Ship and keeps it, instead of removing it.** Default taken: rename and keep, since a removal
  cannot be undone and the wreck may be what you were looking at. Say if the scene should delete its wrecks.
