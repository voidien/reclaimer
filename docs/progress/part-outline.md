## 2026-12-23: every block of ours shows how it will go in (`part-outline`)
- With a door, a hatch, a clamp, a thruster or any other block of ours in hand, the cyan outline that plates and trims already had shows where the next click sets it down and which way round. Before, a hatch or an engine housing was placed, looked at and broken again (seen in a play run).
- None shows where a click would place nothing: in your own body's place, or where the block can't stand. Other mods' blocks show none.
- Client only: `client/render/PlateShapeGhost` draws it, `hull/NextPlaced` asks the item's own placing rules. No numbers, saves or networking changed.
- Decided alone: row `n1223e-da-part-outline`.
- Tests: `HullShapeGameTests.aPartGoesInAsItsOutlineShowed`. FAULTS
- Not seen in a client yet.
