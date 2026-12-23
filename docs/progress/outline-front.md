## 2026-12-23: the outline of a thruster or a clamp marks its front (`outline-front`)
- A block whose outline is a plain cube but that faces one way (a thruster, a clamp, a machine) now has a small diamond on its front in the outline before it is placed: a thruster's nozzle, a clamp's jaws. `part-outline` could not show it.
- Client only: `NextPlaced.hiddenFront`, `frontMark`; no numbers, saves or networking changed. Row `n1223e-da-part-outline`.
- Tests: `NextPlacedTest.theMarkIsAClosedDiamondOnTheFrontItNames`. Seen to fail: 2 of 2 faults.
- Not seen in a client yet.
