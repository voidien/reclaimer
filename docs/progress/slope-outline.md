## 2026-12-23: a slope's outline is a slope (`slope-outline`)
- The black outline of the block aimed at followed the hit box of a shaped plate, which is made of steps, so a smooth slope was covered in a staircase of lines (seen in a play run). It now goes along the shape's own edges, for every shape on the wheel and every block that comes in them, on the ground and aboard a ship.
- The hit box itself is as it was. Client only: no numbers, saves or networking changed.
- Tests: `PlateShapeTest.aSlopesEdgesAreNineAndItsSlantIsOneLine`. Row `n1223e-da-slope-outline`.
- Seen to fail: 1 of 1 fault.
- Client look: a slope, a corner and a round pillar aimed at on the ground, and the slope again aboard a ship at rest: the black lines go along their own edges, with no steps.
