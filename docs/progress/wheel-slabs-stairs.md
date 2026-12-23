## 2026-12-23: stairs on the shape wheel (`wheel-slabs-stairs`)
- The shape wheel of a plain hull plate, in every grade and paint, has a cell for stairs, beside the slab (the owner's answer n1222k-stairs-slabs: "Put slabs and stairs on the wheel too, and keep the items").
- Picked, a plate goes in as its grade's own Stairs block, for one plate. It is the block the crafting table makes, so a flight joins at its corners, and a schematic counts it as stairs. The outline shows how it will join.
- Broken, it gives one Stairs item, not a plate. The plate's tooltip says so.
- A right-click on the wheel makes a placed plate stairs, turns placed stairs, or makes them a plate or any other shape again, for nothing, wear kept. That works on crafted stairs too. A wrench does not turn stairs, as before.
- The slab was on the wheel already, as a shape: it takes a whole plate and gives the plate back. There is no second slab cell. The crafted slab, half a plate, keeps its item and its recipes, and the wheel does not reshape it.
- Nothing can be gained: stairs cost one plate from the stonecutter and one and a half from the crafting table, no recipe takes them, and worn ones drop and mend as a plate does.
- Stairs weigh what is left of the plate, as the other shapes do since `shape-weight`: three quarters, five eighths at an outer corner, seven at an inner one. They weighed a whole plate. Slabs weighed half already.
- Wired plates, lamps, windows and Cover Frames have no stairs block, so their wheels have no such cell.
- The wheel's cells are two pixels smaller, for nineteen to fit the smallest window. Nothing in an old save changes.
- Tests: `PlateStairsWorthTest` (stairs cost a plate or more and no recipe takes them), `ShapeWheelScreenTest` (nineteen cells fit; only a plain plate has stairs), `PlateShapeTest` (the names a saved shape can have; how stairs lie), `HullShapeGameTests.stairsFromTheWheelAreThePlatesOwnStairs` (placed, joined, dropped, reshaped both ways in every grade; none for the others), `everyShapeWeighsWhatIsLeftAndBreaksAsItsPlate` (stairs too).
- 7 of 7 faults caught.
- Client look: the wheel at GUI scale 2 and 3 and a flight of stairs with a corner, on 2026-12-23. No cells overlap.
- Not seen in a client: the outline of stairs before they are placed, and the new tooltip line.
- Known issues: none.

Decisions pending (for the owner):
- n1223a-stairs-drop: stairs placed from the wheel break into a Stairs item, as all stairs do, and the wheel makes placed stairs a plate again. The other way is stairs that give a plate back, but then crafted stairs would too.
- n1223a-slab-cell: the wheel's slab stays the shape that takes and gives a whole plate. Placing the crafted slab instead would use up a plate and give back half.
- n1223a-stairs-weight: stairs, crafted ones too, weigh the metal they have and not a whole plate.
