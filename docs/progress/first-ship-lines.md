## 2026-12-22: the First Ship has new lines (`first-ship-lines`)
- The ship Starship gives is redrawn with the plate shapes (the owner's answer to n1222b on the hull page: "rebuilt with new lines, same rooms and machines"). Every machine, light and the seat stand where they stood; the stairs that stood in for slopes are gone.
- A pointed nose with a sloped lamp under it, a sloped canopy of seven windows, a delta wing, thin tail fins and rounded engine pods. 120 blocks, eight more than before, still 11 wide, 4 high and 10 long; the eight are plates and windows.
- It asks for nothing new: a shape is its plate, lamp or viewport, so the same recipes, all open by Starship.
- Only a new print has it. A ship already built, or a schematic already placed, stays as it is: a schematic in a pack reads the structure again, so an old First Ship schematic prints the new ship.
- Tests: `FirstShipGameTests` (every block has an item and a recipe by Starship, 14 lights lit, red left and green right, it flies straight on its own sunlight, turns about all three axes and stops; the Blueprint Printer prints it shape for shape).
- Not seen in a client yet: the looks at the plates, shapes, wheel, sloped lamp and window and the First Ship are taken together from the top of the stack (`cover-frame`, whose note has them).
- Known issues: none.
