## 2026-12-23: a whole hull plate shows where it will go (`whole-plate-ghost`)
- With a hull plate in hand and "Full Block" on the shape wheel, the cyan outline now shows the cube the next plate would fill, as it already did for slopes, stairs and trims. Before, only the game's own outline was there: black, round the block aimed at, and on dark hull in space neither it nor the side aimed at could be made out (seen in a play run).
- Lamps, windows, wired plates and Cover Frames, which are plates too, show it as well. Client only: no numbers, saves or networking changed.
- Tests: `HullShapeGameTests.onePlateGoesInAsTheShapePickedAndComesBack` now also asks that what is outlined is what goes in, whole and in every shape.
- Client look: beside dark hull the cube stands on the top aimed at and out from a side, the same with a Cover Frame in hand, and nothing with an empty hand.
- Seen to fail: 1 of 1 fault.
