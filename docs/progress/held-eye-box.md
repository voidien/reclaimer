## Held bodies 2.5: eyes, box and walls in the frame (2026-11-08)
- `HeldEntityMixin` hooks three of vanilla's `Entity` methods for a held body:
  - `getEyePosition()` and `getEyePosition(float)` add `Holds.eyeShift`, so the eyes are along the frame's up and the crosshair, reach and use go from where the body looks;
  - `makeBoundingBox` returns `Holds.worldBox`: the body's box stood along its frame's up at its feet, turned with the ship, and the world box round that;
  - `isInWall` asks `Holds.inWall`: the ship's own blocks at the eyes in the frame, a thin square 0.8 of the width across, as vanilla's.
- `Holds.liftClear` now builds the box the body will have once let go from `getDimensions`, and `release` calls `setPos` after clearing the hold so the box is world-upright again.
- New GameTests in `HeldPlayerGameTests`:
  - `aHeldBodyOnACeilingSeesReachesAndBreathesInItsFrame` (batch `held_ceiling`): a Mech hangs from an upside-down deck with a second layer where its world-upright eyes would be. Over 80 ticks of its own tick it is never in a wall and loses no health; `getEyePosition` is on `Holds.eyes` to 0.000000; its look hits the pillar in front 2.500 from the eyes at eye height (1.944); put inside the pillar, it is in a wall.
  - `aHeldBodysBoxStandsAlongItsFrame` (batch `held_box`): on a wall a Mech's box is 0.72 x 0.72 x 2.16 along the wall's up (world +z), its middle 0.0000 off; let go, it is 0.72 x 2.16 x 0.72.
- Fault-checked, each hook alone (`tools/fault.py`): without the eye shift, "its eyes are not along its frame's up" (3.888 off, twice the eye height); without the box, "the held box does not stand along the wall's up"; without the wall check, "inside the pillar it is not in a wall"; without `release`'s `setPos`, "let go, the box is not world-upright".
- All 57 held and hold GameTests pass with the turned box.
- Found: Sable doesn't route vanilla's `isInWall` to a ship's blocks (without the hook the ceiling count stayed 0 and the pillar read as no wall), and vanilla's `pick` on a ship returns its hit in the ship's plot coordinates.

### Known issues
- `getEyeY()` is not hooked: it gives only a y, which a turned frame has no single answer for. Vanilla uses it for a few things (water at the eyes, some mob looks); left for now.
- The eyes and box use the ship's `logicalPose` on both sides, not the client's `renderPose`, because common code must not name `ClientSubLevel`. The client's crosshair is a fraction of a tick behind the drawn ship on a fast-turning deck.
- Entity types that override `makeBoundingBox` (shulkers, interaction entities, wind charges) keep vanilla's upright box when held.
