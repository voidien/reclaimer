## 2026-12-24: railings and rungs for ships and stations (`hull-walkways`)
The owner's ask of 2026-12-24, "Maybe more building blocks for ships and stations": the first of four steps, each a look with no machine in it.
- **Deck Railing** (`hull/RailingBlock`): put up as a trim strip is, near an edge of a deck for a rail along it, nearer the middle for one across; up to six in a block, on any face; a wrench takes the one it points at. A block high, two texels thick, and a body bumps into it.
- **Hull Rungs** (`hull/FacePieceBlock`): a flat piece with an up and a down for any face; a wrench turns it a quarter. They stop nobody and nothing climbs them: a climbable block would slow a body that flies past a hull.
- Both from the Replicator at First Structure (8 for 3 Metallic and a plate, the railing a little Carbon too), a crafting recipe for the railing (brass sheets and trusses) and the stonecutter for rungs. Prices and weights (0.05 each) were kept by the owner on 2026-12-24.
- `TrimBlock` keeps its shapes per block now, and has a height.
- Tests: `HullDetailGameTests.railingsStandWhereTheClickPointsAndStopABody`, `rungsRunUpTheFaceTheyAreOn`.
Client look: seen in a test client on a small lander, 2026-12-24 (a railed balcony and roof edge, rungs up the back wall, both in the hand and the hotbar): the rail runs unbroken round its corners. A body bumping into it was only tested by the game test.
