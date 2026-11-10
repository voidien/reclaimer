## Gravity Generator G2: the box shape (2026-11-10)
Held bodies plan, Track G2. A plane field can be a box instead of a sphere: width and depth across the face the generator stands on, centred on it, and height out of that face, each 1 to `gravityMaxRadius`, in the generator's own frame, so a ship's box turns with it. Point mode stays a sphere.

- **By hand:** a sneaking wrench swaps sphere and box; a sneak-click steps all three sides of a box together. **By computer:** `getShape`/`setShape("sphere"|"box")`, `getBox`/`setBox(width, height, depth)`.
- **Power:** by the box's floor, width times depth over four where a sphere has its radius squared; the height is free.
- **Words:** the readout and goggles say "radius 16" or "box 4 wide, 6 high, 12 deep".
- **Code:** `GravityField.Box`, `boxAxes`, `inBox`, `pullBox`, `boxReach`, `fePerTickBox` (pure); `GravityFields.Field` gains `box` and `holds`, and its `radius` is the sphere that holds the box (what `FieldIndex` sorts by); the generator saves `box`, `width`, `height`, `depth` (a save without them is the sphere it was).
- Files (workflow rule 2's list, written here because the stretch was unattended): `space/GravityField`, `GravityFields`, `FieldIndex`, `NaturalGravity`, `station/GravityGeneratorBlock` and `BlockEntity`, `compat/cc/GravityGeneratorPeripheral`, `debug/GravityOverlay`, the lang provider and generated lang, `GravityFieldTest`, `FieldIndexTest`, `GravityGameTests`, `docs/CC_PERIPHERALS.md`, `docs/design/world-and-dust.md`.
- Tests: four unit tests in `GravityFieldTest` (inside and outside each side, the reach holds the corners, the cost, the axes for every facing); `GravityGameTests.aBoxFieldPullsOnlyInsideItsBox` (items inside fall, items past the width and over the height stay, save and client tag, an old save, point mode, the cost, the readout, the sneak-click).
- Faults caught, three of three: `inBox` without the width, `fePerTickBox` without the quarter, a save without the `box` key.

## Known issues (the box shape)
- A sneaking wrench no longer picks the Gravity Generator up, as Create's wrench does for other blocks: the plan put the shape there.
- The debug gravity overlay still draws a box field's rings as the sphere that holds it; its label gives the box's sides.
- Not seen in the client: the goggles line for a box, and a box on a turned ship (only the world's frame is tested; the axes turn by the same pose call as the field's up).
- No GameTest drives the wrench itself or the CC functions; the test calls what they call.

## Decisions pending (for the owner)
- **What a box field costs.** Default taken: its floor's area (width times depth over four in place of the radius squared), so its height is free. The plan said "power grows with the box's area"; say if the height should count.
- **Sneak-wrench on the Gravity Generator swaps the shape** and so no longer picks the block up. Default taken: the plan's wording. The other way is the shape on a sneak-click with an empty hand on a side face, or on a value box.
- **A box's sides by hand** all step together (a cube). Setting each side by hand would need a small screen or Create value boxes; say if you want one.
