# Stenciled plate

A whole hull plate with markings painted into its sides by the Stencil. `side` is the way the side faces: `"up"`, `"down"`, `"north"`, `"south"`, `"east"` or `"west"`; on a ship, the ship's own ways, which stay as they were when it was assembled however it turns. A script changes the sides that are painted; painting a bare one and wiping one are done by hand.

- `getSides()`: list of the painted sides
- `getMarking(side)`: the name of what that side shows, as the Marking's, or nil for a bare one
- `setMarking(side, name)`: shows another there, by its name in any case; it lies as it did. A bare side or a name there is none of is an error
- `getMarkings()`: list of every name `setMarking` takes
- `getColor(side)`: its dye, by name (a warning sign stays yellow and black whatever this says), or nil for a bare side
- `setColor(side, name)`: dyes a painted side for nothing, and all of the landing circle it is in: one of the sixteen dye names
