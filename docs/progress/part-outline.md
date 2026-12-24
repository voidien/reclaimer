## 2026-12-23: every block of ours shows how it will go in (`part-outline`)
- With a door, a hatch, a clamp, a thruster or any other block of ours in hand, the cyan outline that plates and trims already had shows where the next click sets it down, and which way round where its shape tells (a door, a hatch, an iris, a housing). A clamp or a thruster is a plain cube, so its front does not show yet. Before, a hatch or an engine housing was placed, looked at and broken again (seen in a play run).
- None shows where a click would place nothing: in your own body's place, or where the block can't stand. Other mods' blocks show none.
- Client only: `client/render/PlateShapeGhost` draws it, `hull/NextPlaced` asks the item's own placing rules. No numbers, saves or networking changed.
- Decided alone: row `n1223e-da-part-outline`.
- Tests: `HullShapeGameTests.aPartGoesInAsItsOutlineShowed`. Seen to fail: 2 of 2 faults.
- Client look: a door, a lamp, a hatch, an iris, a clamp and two thrusters clicked onto a ship's deck and wall, each outlined first and set down in its outline. Aimed at a hatch, a click opens the hatch though the outline shows a place on top of it, as with plates.
