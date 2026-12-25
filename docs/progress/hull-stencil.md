## 2026-12-25: The Stencil, a tool that paints the markings into our hull plates (`hull-stencil`)
The other half of the owner's answer "Both." (`n1225d-marks-how`): beside the thin sheet, a stencil tool that paints our plates. Built the recommended way of saving (`n1225h-marks-stencil`, option a), which the owner has not answered yet: **it stays off `main` until the owner's Keep.**
- **Stencil** (`stencil`, `hull/StencilItem`): paints any of the 56 markings into a side of a whole hull plate, all 14 grades and paints. Nothing stands off the side. The same wheel, key and pick as the Marking. It costs nothing and is never used up.
- **By hand:** a click paints, a sneaking click wipes; a dye colours a painting (a landing circle as a whole), a wrench turns it. Lines meet and landing circles join, as sheets do.
- **A painted plate** (`<plate>_stenciled`, 14 blocks, `hull/StenciledPlateBlock`): up to six painted sides. It drops, weighs, wears and is as strong as its plate, has its tags and its item, and is the plain plate again with the last side wiped. All of it turns with a ship, a print or a contraption.
- **For scripts:** `StenciledPlatePeripheral`, the Marking's functions a side at a time, and `getSides()`.
- From the Fabricator at Expansion, at the Plate Carver's price.
- The Marking now keeps which way up it lies on a contraption that tips over (`TransformableBlock`): Create turned the face it is on, and not that.
- Art: the Stencil's icon, in `tools/art/plates/make_plates.py`.
