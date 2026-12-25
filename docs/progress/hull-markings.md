## 2026-12-25: Markings, painted lines, arrows, numbers, letters, warning signs and landing circles for any flat side (`hull-markings`)
The owner's answers on the decoration page (`n1225d-marks`, 2026-12-25): all five kinds; one item, picked on a wheel; any of the sixteen dyes; warning signs stay yellow and black; "The landing circles doesn't need to look like a heli pad. It's for spaceships."; both the thin sheet and a stencil that paints our plates. This is the thin sheet, whole; the stencil is a design only (below).
- **Marking** (`marking`, `hull/MarkingBlock`): one item for 56 markings (`hull/Marking`): nine lines, five arrows, the digits, the letters, five warning signs and a landing circle. It goes on the flat side of any block, upright on a wall and turned to the player on a floor or ceiling, stops nothing, and turns with a ship.
- **Joining:** a line turns to go on from its like beside it; landing circles that fill a square, 2 by 2 to 9 by 9, become one circle.
- **By hand:** a dye colours it (a landing circle as a whole), another marking paints over it, a wrench turns it and, sneaking, takes it off.
- **The wheel** (`MarkingWheelScreen`): on the shape wheel's key with a Marking in hand; the kind in the inner ring, its markings in the outer one.
- **For scripts:** `MarkingPeripheral` only reads the marking and its colour. Changing one is a turtle's work, and it pays (the owner's answers `n1225h-marks-script`, "It takes a Marking", with the note "Computers actually can't do markings themselves. Maybe only a turtle and it pays", and `n1225m-marks-turtle`, "The program names the marking and its colour"): `marking.place`, `placeUp` and `placeDown` (`compat/cc/MarkingApi`), a global only turtles have, take one Marking from any slot each time and nothing when refused.
- **The outline** (`client/render/MarkingGhost`, the owner's answer `n1225h-idea-marking-outline`, "Build it"): with a Marking in hand the picked one shows see-through where a click would paint it, turned to meet the lines beside it, over a marking already there too, and as the whole of the landing circle it would make. `hull/NextMarking` asks the click's own rules, and the GameTests compare the two on every click.
- From the Replicator at First Structure at the trim's price, twelve at a time, or sixteen from an iron sheet and white dye. Weight 0.01.
- Art: `tools/art/markings/make_markings.py`, checked by `tools/verify.sh`.
- Tests: `MarkingTest`, `MarkRingTest`, `MarkingWheelScreenTest`, `MarkingGameTests` (2), `MarkingShipGameTests` (aero), `CCPeripheralGameTests.theMarkingIsAPeripheral`, `CCRealTurtleGameTests.aTurtlePaintsAMarkingAndPaysForIt`. Faults (`tools/fault.py`): 10 of 10 caught.
Client look: 2026-12-25, a hangar of hull plates and white concrete: landing circles 5 and 3 wide, hazard stripes along two edges, lines with a corner and a three-way, arrows, letters, numbers and all five signs in ten dyes; the same hangar as a ship, turned and tilted; a letter picked by holding the wheel's key and put down with a click; the outline and the icon in hand. All as meant.
Not seen in a client: the see-through marking in the outline, a turtle painting.

## Decisions pending (for the owner)
- (n1225h-marks-fall) **A Marking whose block goes:** it stays where it is, as trim and Storage Labels do, so nothing pops off into space. Or: it comes off and drops. Taken: it stays.
- (n1225h-marks-circle) **Landing circles:** any square from 2 by 2 to 9 by 9 joins by itself, and one dye colours the whole circle. Or: only 3, 5, 7 and 9 wide; or a dye for each block. Taken: any square, one dye.
- (n1225h-marks-paint) **Painting over a placed Marking** with another in hand costs nothing. Or: it takes one. Taken: free.
- (n1225h-marks-colour) **Colours before a dye:** white, and yellow for the hazard stripes. Taken: these.
- (n1225h-marks-price) **Price:** twelve for one plate and 3 / 1 dust, as Copper Trim Strips; by hand sixteen from an iron sheet and a white dye. Taken: these.
- (n1225h-marks-set) **The markings are a fixed set in the code,** so an addon cannot add its own yet. Or: a datapack list. Taken: fixed; an unknown name is kept, so a list can come later without hurting a save.
- (n1225h-marks-stencil) **The stencil that paints our plates:** not built, because a painted plate needs a new way of saving. (a) A painted plate of each grade that holds the plate and up to six painted sides and turns back into the plain plate when it is wiped, as the Carved Block and Cover Frame do. (b) The paint kept in the chunk's own data: ships and schematics would lose it. (c) No stencil: the thin sheet does it. Recommended: (a), as a step of its own.
- (n1225h-marks-script) **A computer program sets a marking and its colour for free.** Or: it costs an item. Taken: free, as painting over one by hand is.

## Ideas for the owner
- (n1225h-idea-marking-outline) **The placing outline shows the picked marking itself,** turned and joined as it would land. The outline is an empty square today, so a wrong turn only shows after the click. (section: ui)
