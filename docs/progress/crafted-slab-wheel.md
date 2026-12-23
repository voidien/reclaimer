## 2026-12-23: crafted slabs on the shape wheel (`crafted-slab-wheel`)
- The owner's answers: "Reshape crafted slabs on the wheel too" (n1223a-slab-cell) and "Give the second slab back" for a plate placed as one.
- The slab cell of a plain hull plate, in every grade and paint, is now the grade's crafted slab, half a plate. Placed from a plate, or cut from a placed one, the other half comes back as a second slab: to the inventory, or dropped at a player with no room. In creative mode nothing comes back. The wheel's middle and the plate's tooltip say so.
- The second slab is given once the place event has gone round (`hull/PlateSplit`): a claim that refuses the block puts the plate back, and a slab given before that would be one from nothing.
- Another block's place event in between, as Create's Wand of Symmetry posts for each mirrored block, does not lose the second slab.
- A Create Deployer has its owner's pick. With the slab picked it sets a whole plate, for a second slab would lie in it as overflow and stop it; every other shape it sets as picked.
- A placed crafted slab on the wheel only turns between floor and ceiling; any other shape is refused with a line, for each of them is a whole plate. Two slabs in one place count as a whole plate and take any shape.
- Wear is kept. A damaged or failing plate, which breaks into scraps, is not cut in two, for the second slab would be a new one; a worn one, which breaks into a whole plate, is.
- A shaped plate saved as a slab before this stays a whole plate and gives a plate back. Wired plates and Cover Frames keep the slab as a shape, for one plate.
- Tests: `PlateSlabGameTests` (placing in every grade and paint, the last plate, creative, a refused place and the next slab there, a full pack, a mirrored place in between, a Deployer, every shape pair at every wear in two grades and two modes, turning in water, the wired slab); `PlateStairsWorthTest` holds that no recipe makes a slab for less than half a plate or takes one.
- Run on the top of its stack of three branches: 86 main GameTests of these classes and their neighbours and 11 aero ones pass, and fastTest; runData changes nothing. Faults, all caught: the slab given before the place event, a refused place forgotten, another block's event taking the slab's, a Deployer cutting plates, the second slab in creative mode, a failing plate cut in two, half a plate made a whole shape, no slab given on a reshape, a slab that does not turn, a recipe that makes three slabs of a plate.
- Client look: 2026-12-23, in survival: the slab's cell and its line "Right-click: cut to a slab, get the other back" at GUI scales 2 and 3; a placed plate cut (8 plates kept, a slab gained); the slab's outline, then one placed (7 plates and a slab).
- Not seen in a client: the tooltip's new line.

## Decisions pending (for the owner)
- n1223d-q-slab-pays: a placed crafted slab only turns. The wheel could take a second slab from the inventory and make it any whole-plate shape, the other way round from giving one back.
- n1223d-q-slab-worn: a damaged or failing plate is not cut into two slabs; it says to mend it first.
- n1223d-da-deployer-slab: a Create Deployer whose owner has the slab picked sets whole plates; its other shapes stay as picked.
