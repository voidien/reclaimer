## held-crew-clear-spot: a crew member held on a ship's wall crosses the portal with its box clear of the hull (2026-11-29)
Fixes known issue `held-crew-off-the-deck-crosses-into-the-hull` (found by `crew-crosses-with-ship`'s review), away-work item 4. A crew member held on a ship's wall or underside (Mag Boots on a side, a Gravity Generator's point field) was set down on the far side at its feet's place with its box upright, so half the box could lie in the arrived hull's blocks; on Earth nothing holds it again, so vanilla pushed it out or it took a tick of suffocation.

- **`Holds.clearSpot(entity)` (new, read only):** where a body held in a ship's frame would stand once let go, lifted along its up until the boxes it will have meet none of the ship's blocks, with the gap on top, as `liftClear` does; where it stands now when it needs no lift, cannot be cleared, is held in no frame or the world's, or its ship is not here. `liftClear` now takes its place from the same code (`lifted`), so a let-go is unchanged.
- **`ShipPortalTravel.cross`** takes each crew member's spot from `clearSpot` (the same as its position for one not held), so one held on a wall lands with its box clear.
- Known issues: `held-crew-off-the-deck-crosses-into-the-hull` is deleted; the re-review's other finding it held, the loose world box of a turned ship, is its own file now, `held-crew-turned-ship-loose-box`.
- **Test.** `ShipPortalGameTests.aCrewMemberHeldOnAWallLandsClearOfTheLooseHull` (aero, batch `ship_portal_wall`, at 134_000 200 3_000): a ship with a wall, moved up to the pane, a test player held on the wall's east face with its feet on it (its upright box half in the wall); its clear spot is lifted off the face; the far side leaves the hull loose, and the player, crew, lands on Earth with its box clear of every block. The class's nine tests pass. Fault: the crossing taking the feet's place again: caught (the body landed with its box in the loose hull).

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
