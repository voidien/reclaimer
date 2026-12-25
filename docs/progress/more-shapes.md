## 2026-12-25: ten more shapes for every hull plate, and a shape wheel with two rings (`more-shapes`)
The owner's answers n1225d-shapes ("all six"), n1225d-round ("Eight-sided") and n1225d-wheel ("Two rings").
- **Kept by the owner on the agent board, 2026-12-25:** `n1225h-shapes-keep`, with the upright round edge, the curved hollow and long corners for windows only. Landed with the two other families kept that morning (`keep-stack`).
- **Long slope corners:** an outer and an inner one, each a low and a high half, so a roof of long slopes turns either way.
- **Steep slope:** two blocks high over one deep, in a low and a high half.
- **Round edge, round corner, upright round edge:** two flats round the quarter turn, as the Round Pillar has. The corner joins two edges and caps an upright one.
- **Hollow edge:** what a round edge turned over leaves of its block.
- In every grade and paint, Cover Frames and Wired Hull Plate. Viewports have the four long corners. Hull Lamps have none of the ten.
- **The wheel** has the whole block and the flat shapes on an inner ring, the slopes and rounds on an outer one; a lamp's and a window's shapes stay on one ring. Cells are 22 pixels across, two less than before, to fit a window 240 high. "Let go: place it like this" is now "Let go: place it". Corners are now drawn from in front, where both slopes show.
- The network protocol is 29: an older jar does not know the new shapes.
- **States:** 13,088 more: 64 a shape for each of 14 plates, 128 for each of three Cover Frames, 16 for the Wired Hull Plate, 32 for the Viewport. The four long corners on the Hull Lamp would have added 2,048.
- **Tests:** `PlateShapeTest` (each meeting of a corner with its slopes, the steep halves, the rounds, the hollow edge with the round one, volumes, saved names), `ShapeWheelScreenTest` (every pixel of every cell, both rings, the smallest window, the words in the middle), and `HullShapeGameTests` (all 11: placing, turning, mirroring, weight and drops go over every shape; `aCanopyOfLongSlopesTurnsItsCorner` is new).
- Seen to fail (`tools/fault.py`): 7 of 7 faults caught.
- Known issues: none.
Old wording: "the seventeen cut". A lamp still has the six sloping shapes.

- Looks changed: shape_wheel (the ten new shapes, in two rings; the old and the new picture compared 2026-12-25)
Client look: 2026-12-25, long roofs and a basin with their corners, a round box from above and below, steep slopes both ways up and hollow edges, in Hull Plate and Cyan Hull Plate, a viewport canopy, and the wheel at 640 x 360 and 320 x 240: no gaps, seams run on over the corners. The same pieces as Cover Frames, covered with bricks and bare, and as Wired Hull Plate: whole, the cover's bricks and the wires running on over every edge.

## Decisions pending (for the owner)
- (n1225h-shapes-upright) An upright round edge was added beside the round edge and corner: without it a rounded box could be only two blocks high. Options: keep it (taken); take it off the wheel.
- (n1225h-shapes-hollow) The hollow edge is the curved hollow of the sketch, the exact reverse of a round edge, not an L of thin panels. Options: curved (taken); an L of two thin panels.
- (n1225h-shapes-lamps) Viewports have the long slope's corners, Hull Lamps do not (2,048 states). Options: windows only (taken); lamps too; neither.
