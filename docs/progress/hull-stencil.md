## 2026-12-25: The Stencil, a tool that paints the markings into our hull plates (`hull-stencil`)
The other half of the owner's answer "Both." (`n1225d-marks-how`): beside the thin sheet, a stencil tool that paints our plates. The owner kept it on 2026-12-25 (`n1225i-stencil-keep`).
- **Stencil** (`stencil`, `hull/StencilItem`): paints any of the 56 markings into a side of a whole hull plate, all 14 grades and paints. Nothing stands off the side. The same wheel, key and pick as the Marking. It costs nothing and is never used up.
- **By hand:** a click paints, a sneaking click wipes; a dye colours a painting (a landing circle as a whole), a wrench turns it. Lines meet and landing circles join, as sheets do.
- **A painted plate** (`<plate>_stenciled`, 14 blocks, `hull/StenciledPlateBlock`): up to six painted sides. It drops, weighs, wears and is as strong as its plate, has its tags and its item, and is the plain plate again with the last side wiped. All of it turns with a ship, a print or a contraption.
- **For scripts:** `StenciledPlatePeripheral` reads the painted sides (`getSides`, `getMarking`, `getColor`). Changing one is a turtle's work and takes one Marking each time (`n1225m-marks-stencil-turtle`, "Yes, only a turtle, and it pays"): `marking.stencil`, `stencilUp` and `stencilDown`, on sides that are painted already (`n1225i-stencil-script`, "Painted sides only").
- **The outline** shows the picked marking on the plate before the click, as a Marking's does (`hull/NextMarking`); the tests compare it with every click.
- From the Fabricator at Expansion, at the Plate Carver's price.
- The Marking now keeps which way up it lies on a contraption that tips over (`TransformableBlock`): Create turned the face it is on, and not that.
- Art: the Stencil's icon, in `tools/art/plates/make_plates.py`.
- A painted plate broken aboard a ship is put back by a repair with its paint (`#void_reclaimer:ghost_keeps_data`). Unlike the plain plate, a vanilla piston does not push it, as it pushes no block that holds data; Create's contraptions carry it.
- Tests: `LyingTest`, `StencilGameTests` (4), `StencilShipGameTests` (aero), `CCPeripheralGameTests.theStenciledPlateIsAPeripheral`. Faults (`tools/fault.py`): 21 of 21 caught.
Client look: 2026-12-25, a floor and a wall of gray, dark and pale hull plates with letters, numbers, warning signs, arrows, lines, hazard stripes and landing circles 3, 4 and 5 wide painted in, a Marking's sheet beside the same arrow painted, worn, damaged and failing plates under paint; edge on and close up no flicker and no seam; the same as a ship, tilted; a letter picked on the wheel and painted with a click, the outline, the icon in hand. White reads well on gray and dark, black and blue on pale. All as meant.
- **Fixed after the review (2026-12-25):** a right-click on a painted plate near a Nanite Swarm ghost prints, as on a plain plate (`#void_reclaimer:printed_near_ghosts`); the bits of a broken one are the plate's colour, not that of the paint on its underside; and the Handbook tells of the Marking and the Stencil. Tests: `StencilShipGameTests.aBrokenPaintedPlateIsPutBackWithItsPaint` (the repair, which only the tag's test covered), `StencilGameTests`, `StenciledPlateModelTest`; 3 more faults, each caught. The in-game help's wrong name for the plate's peripheral is fixed by `cc-wiki-types`.
- **Fixed after the second review (2026-12-25):** the outline showed only the side's edges with a Stencil in hand, not the picked marking; and a landing circle of a datapack that is gone for a while keeps its place in the circle, painted or as a sheet.
- Known issue: the Waker does not start on a painted plate (`waker-painted-plate`).

## Decided by the owner
On the agent board, 2026-12-25: keep it (`n1225i-stencil-keep`); sheets and paint do not join (`-mix`); the Stencil wipes (`-wipe`); the price stays (`-price`); painting by hand is free (`-free`); another shape loses the paint (`-shape`); the Plate Carver refuses a painted plate (`-carver`); a program changes painted sides only (`-script`), by a turtle, which pays (`n1225m-marks-stencil-turtle`).

## Decisions pending (for the owner)
- (n1225q-stencil-bare) **May a turtle paint a bare side of a plate too?** No, only change one that is painted (taken, from "Painted sides only") / yes, for one Marking.
