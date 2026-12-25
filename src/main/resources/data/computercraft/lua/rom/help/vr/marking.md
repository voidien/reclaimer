# Marking

A thin sheet of paint on a flat side of a block: a line, an arrow, a number, a letter, a warning sign or a part of a landing circle. A computer can read one; only a turtle can put one on or change one, and it pays for it ("The marking API", next).

- `getMarking()`: the name of what it shows: `"line"`, `"arrow"`, `"7"`, `"a"`, `"caution"`, `"landing_circle"`
- `getMarkings()`: list of every name there is, which `marking.place` takes
- `getColor()`: its dye, by name (a warning sign stays yellow and black whatever this says)

## The marking API (turtles only)
Every turtle has a global `marking`; no other computer has it. The program names the marking and its colour, and each one put on or changed takes one Marking from any of the turtle's slots. Each `place` and `stencil` takes the turtle's turn and gives `true`, or `false` and why: no Marking to use, no room, no flat side to paint, a sign that takes no color, or it shows that already. A refusal takes nothing. A name or colour there is none of is an error.

- `marking.place(name [, color])`: paints the block behind the empty space in front, or paints over the marking there; `color` is one of the sixteen dye names, and without it a new one is white (hazard stripes yellow) and an old one keeps its own
- `marking.placeUp(name [, color])`: the same above the turtle
- `marking.placeDown(name [, color])`: the same below it
- `marking.stencil(name [, color])`: paints over what the Stencil painted into the side of the hull plate right in front; a bare side is refused
- `marking.stencilUp(name [, color])`: the same for the plate above the turtle
- `marking.stencilDown(name [, color])`: the same for the plate below it
- `marking.list()`: every name the others take
