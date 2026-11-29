## held-crew-plot-box: who is held near a turned ship to be its crew is measured in the ship's own frame (2026-11-29)
Fixes known issue `held-crew-turned-ship-loose-box` (the re-review of `crew-crosses-with-ship`), away-work item 4. A body held in a ship's frame within 2 blocks of the ship is its crew when the ship crosses the Atmospheric Portal (`ShipPortalTravel.crewOf`, `heldOn`), but the 2 blocks were measured round the ship's world box, which is loose round a turned ship: a 12-long hull at 45° reaches 2 to 4 blocks past its blocks at the corners, so a body a field held in such a corner, six blocks off the hull, was crew and was set down by the ship's nearest quarter turn, perhaps on the gate's side of the arrived hull.

- **`ShipPortalTravel.heldOn`** carries the body's box into the ship's own coordinates (`inShip`: the box round its eight corners, each through the ship's pose) and tests it against the box of the ship's blocks (`getPlot().getBoundingBox()`, its maximum inclusive), grown by `HELD_NEAR`. A level ship reads as before.
- **`offBlocks`**, the distance `debug portal why` prints, is measured the same way, axis by axis (the largest), and the readout says "crew within 2.0 on each axis", so it says what the crew test does (the review's note).
- **The review** (the Opus reviewer, on e770e98ed): nothing blocking; the plot box's coordinates and inclusive maximum checked against `cross`, `ShipGate.worldExtents` and `Lightning`; a standing crew member can't be missed at any yaw, pitch or roll, the in-ship test only ever looser by the turned body's box and an L-shaped hull's empty corner.
- `docs/known-issues/held-crew-turned-ship-loose-box.md` is deleted and the list rebuilt.
- **Test.** `ShipPortalGameTests.aBodyHeldInATurnedShipsCornerIsNoCrew` (aero, batch `ship_portal_turned`, at 135_000 200 3_000): a 12-long hull turned 45°; a body held on the hull is crew, and one held in its world box's far corner, about six blocks off the hull, is not. The class's ten tests pass. Fault: the world box let back in beside the ship's own: caught (the body in the corner was crew).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
