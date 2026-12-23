## 2026-12-23: the outline of a thruster or a clamp marks its front (`outline-front`)
- A block whose outline is a plain cube but that faces one way (a thruster, a clamp, a machine) now has a small diamond on its front in the outline before it is placed: a thruster's nozzle, a clamp's jaws. `part-outline` could not show it.
- Client only: `NextPlaced.hiddenFront`, `frontMark`; no numbers, saves or networking changed. Row `n1223e-da-part-outline`.
- Tests: `NextPlacedTest.theMarkIsAClosedDiamondOnTheFrontItNames`. Seen to fail: 2 of 2 faults.
- Client look: play run 17, aboard a landed ship in survival. A clamp, a Chemical Thruster on a wall and on a side wall, and an RCS Thruster each came out with the jaws or nozzle on the face the diamond marked; a Charging Pad, not a cube, showed its own low outline and no mark.
