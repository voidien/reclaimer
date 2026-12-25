## 2026-12-24: a mast, a landing leg, a radiator and a porthole (`hull-outside`)
The second step of the owner's "more building blocks for ships and stations"; looks only, their models drawn by the model kit (`tools/art/models/specs/block/`).
- **Antenna Mast** and **Landing Leg** (`hull/ColumnPieceBlock`): grow away from the face they are put on, piece on piece, as long as the player likes; the last piece is the end (the arms, the foot). The state knows it, so no block entity. A ship still rests on its blocks' own collision, the leg's among them.
- **Radiator Panel** (`hull/FacePieceBlock`): fins and copper pipes that run on into the next panel. It cools nothing.
- **Porthole** (`hull/PortholeBlock`): a hull block with a round window and a brass rim, along the way the player looks.
- From the Replicator at First Structure and by crafting; prices, hardness and weights are first guesses (rows on the Running page).
- Tests: `HullDetailGameTests.aColumnGrowsAndItsLastPieceIsTheEnd`, `aPortholeLooksWhereThePlayerDoes`; `turnsWithAShip` for every state.
Client look: seen in a test client on a small lander, 2026-12-24 (a mast of four lengths, four legs, radiators on three sides, three portholes a side): ends and joins are right, and the ship assembled whole.
