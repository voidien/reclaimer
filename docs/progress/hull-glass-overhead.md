## hull-glass-overhead: a ship's own glass under its deck no longer reads as open sky (2026-11-28)

The known-issues sweep (the owner, 2026-11-28: worst for a player first, one branch per issue). The look for a hull over a panel or a body in the world ended at the first block of a ship it met. So a ship's own glass under its own solid deck, or one ship's glass under another's hull, read as open sky to everything below.

- **`Ships.hullOverhead`.** A ship's block that occludes still ends the look as its hull. Glass, or any block of a ship that doesn't occlude, now lets the look go on.
- **`Ships.pastShipGlass` (new).** It walks on along the ray through the ship's own blocks, in its plot's coordinates, one block after the next, up to 16. An occluding one is the hull and shades. Otherwise the world height where the ray comes out into open air is where the world look goes on, up to the eight passes it had, so the next world block or another ship's hull is still met.
- **Why the plot is walked, not looked into again:** a first try went on with a new clip from just past the glass, and failed ("hull false, light 10"). Sable's clip does not meet a block the ray starts inside, so the stone straight above the glass was never seen. Walking the plot's blocks reads the block right after the glass.
- **`Ships.leavesCube` (new, pure):** where a segment leaves a unit cube, or NaN when it never is in it.
- **Narrowed in `docs/known-issues.md`:** the line now gives only the limits: eight passes in all (each world block, and each run of one ship's glass, is one), and sixteen of one ship's glass blocks in a row count as its hull.
- **Tests.**
  - `StationGameTests.aShipsOwnGlassUnderItsDeckStillShadesAPanel` (aero, new): a 5 x 5 layer of glass with stone on top as one ship shades a panel below, flat and turned 20 degrees about X. A 3 x 3 ship of glass alone does not.
  - `aShipOverAGlassRoofStillShadesAPanel` (aero) still passes beside it.
  - `HullLookTest` (unit, new): a ray straight through a cube, one starting inside it, a slanted one leaving by its side, and three that miss.
- `docs/design/machines-and-materials.md`, "Shade from a ship": the sentence on a ship's own glass.

Faults caught: 3 of 3. The look ending at the ship's first block ("a panel under a ship's own glass and its stone deck reads open sky: hull false, light 10"); every block of a ship counted as its hull ("a ship of glass alone read as a hull"); and the cube's near face given for its far one (three of the unit tests).

Not seen in a client: no text changed; the panel's light is read in the GameTest.

## Decisions pending (for the owner)
- None.
