# Stenciled plate

A whole hull plate with markings painted into its sides by the Stencil. `side` is the way the side faces: `"up"`, `"down"`, `"north"`, `"south"`, `"east"` or `"west"`; on a ship, the ship's own ways, which stay as they were when it was assembled however it turns. A computer can read them; only a turtle can change one, and it pays for it (`marking.stencil`, "The marking API"). Painting a bare side and wiping one are done by hand.

- `getSides()`: list of the painted sides
- `getMarking(side)`: the name of what that side shows, as the Marking's, or nil for a bare one
- `getMarkings()`: list of every name there is, which `marking.stencil` takes
- `getColor(side)`: its dye, by name (a warning sign stays yellow and black whatever this says), or nil for a bare side
