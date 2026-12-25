# Marking

A thin sheet of paint on a flat side of a block: a line, an arrow, a number, a letter, a warning sign or a part of a landing circle. A script can keep a number or a sign on a hangar up to date.

- `getMarking()`: the name of what it shows: `"line"`, `"arrow"`, `"7"`, `"a"`, `"caution"`, `"landing_circle"`
- `setMarking(name)`: shows another, by its name in any case; it lies as it did. A name there is none of is an error
- `getMarkings()`: list of every name `setMarking` takes
- `getColor()`: its dye, by name (a warning sign stays yellow and black whatever this says)
- `setColor(name)`: dyes it for nothing, and all of the landing circle it is in: one of the sixteen dye names
