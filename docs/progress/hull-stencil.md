## 2026-12-25: The Stencil, a tool that paints the markings into our hull plates (`hull-stencil`)
The other half of the owner's answer "Both." (`n1225d-marks-how`): beside the thin sheet, a stencil tool that paints our plates. Built the recommended way of saving (`n1225h-marks-stencil`, option a), which the owner has not answered yet: **it stays off `main` until the owner's Keep.**
- **Stencil** (`stencil`, `hull/StencilItem`): paints any of the 56 markings into a side of a whole hull plate, all 14 grades and paints. Nothing stands off the side. The same wheel, key and pick as the Marking. It costs nothing and is never used up.
- **By hand:** a click paints, a sneaking click wipes; a dye colours a painting (a landing circle as a whole), a wrench turns it. Lines meet and landing circles join, as sheets do.
- **A painted plate** (`<plate>_stenciled`, 14 blocks, `hull/StenciledPlateBlock`): up to six painted sides. It drops, weighs, wears and is as strong as its plate, has its tags and its item, and is the plain plate again with the last side wiped. All of it turns with a ship, a print or a contraption.
- **For scripts:** `StenciledPlatePeripheral`, the Marking's functions a side at a time, and `getSides()`.
- From the Fabricator at Expansion, at the Plate Carver's price.
- The Marking now keeps which way up it lies on a contraption that tips over (`TransformableBlock`): Create turned the face it is on, and not that.
- Art: the Stencil's icon, in `tools/art/plates/make_plates.py`.
- A painted plate broken aboard a ship is put back by a repair with its paint (`#void_reclaimer:ghost_keeps_data`). Unlike the plain plate, a vanilla piston does not push it, as it pushes no block that holds data; Create's contraptions carry it.
- Tests: `LyingTest`, `StencilGameTests` (4), `StencilShipGameTests` (aero), `CCPeripheralGameTests.theStenciledPlateIsAPeripheral`. Faults (`tools/fault.py`): 21 of 21 caught.
Client look: 2026-12-25, a floor and a wall of gray, dark and pale hull plates with letters, numbers, warning signs, arrows, lines, hazard stripes and landing circles 3, 4 and 5 wide painted in, a Marking's sheet beside the same arrow painted, worn, damaged and failing plates under paint; edge on and close up no flicker and no seam; the same as a ship, tilted; a letter picked on the wheel and painted with a click, the outline, the icon in hand. White reads well on gray and dark, black and blue on pale. All as meant.

## Decisions pending (for the owner)
- (n1225h-marks-stencil) **How a painted plate is saved:** as the row's (a), a painted plate of each grade that holds up to six painted sides and is the plain plate again once wiped. Taken for the build; the row is open, and the branch waits for it. A world saved with painted plates and opened in a version without them loses those plates.
- (n1225i-stencil-mix) **Sheets and paint side by side** do not join: a line painted in a plate does not turn to meet a Marking's sheet, nor do the two make one landing circle. Or: they join. Taken: they do not; a sheet stands off the plate a little, so a circle of both would show it.
- (n1225i-stencil-wipe) **Sneaking and clicking wipes a side.** Or: a wet sponge or a water bucket wipes it. Taken: the Stencil itself.
- (n1225i-stencil-price) **Price and milestone:** the Plate Carver's: two iron, two andesite alloy and 8 / 4 / 0 / 2 dust in the Fabricator, at Expansion. Taken: these.
- (n1225i-stencil-free) **Painting is free,** and the tool never wears out. Or: each painting takes a dye. Taken: free, as the brief said; only a colour takes a dye.
- (n1225i-stencil-shape) **Another shape for a painted plate** (the shape wheel) loses the paint, for only whole plates are painted. Or: it is refused until the plate is wiped. Taken: the paint goes, as it cost nothing.
- (n1225i-stencil-carver) **The Plate Carver on a painted plate** is refused with its usual message. Or: it cuts it and the paint goes. Taken: refused.
- (n1225i-stencil-script) **A computer program** changes the marking and colour of sides that are painted, for free, but paints no bare side and wipes none: the plate is a peripheral only while something is painted on it. Or: it may do both. Taken: painted sides only.
