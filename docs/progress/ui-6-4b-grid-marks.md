## UI 6.4b: towers and Monoliths on the Planetary Grid (2026-11-07)
- Plan step 6.4b, with `reclaimer`'s rulings of 2026-11-07: the grid shows where the planet's Spire towers stand and where Data Monoliths are raised, from the `planet_marks` bit sets 6.4a added.
- **On the grid** (`client/hud/PlanetaryGridLayer`): a needle 1 px wide under a 3 px cap, 5 px tall, at the lower right of a sector with a tower; a pillar 2 x 4 px at the lower left of a sector with a raised Monolith; both in the accent colour (`Kit.ACCENT`, the owner's answer of 2026-11-07). The amber plus of a sector in progress stays in the middle.
- **The shapes** (`client/hud/PlanetaryGridLayout`): `PLUS`, `MONOLITH` and `TOWER` as pure rectangle lists relative to a cell, drawn by one fill helper. They never overlap and stay 2 px inside the 18 px cell, clear of the 1 px outline of the player's own sector.
- Tests: unit `PlanetaryGridLayoutTest` gains two (every glyph inside the cell clear of the outline, and no pixel filled twice across the three).
- **In-game checklist:** on Earth, hold a Planetary Grid (`/give @s void_reclaimer:planetary_grid`) in a sector with an assembled Spire tower and a raised Data Monolith: within a second, that cell shows a pale cyan needle at its lower right and a pillar at its lower left; start a pulse and the amber plus shows between them. Only towers in loaded chunks are marked.

## Decisions pending (for the owner)
- None left: the owner answered on 2026-11-07, the marks in the accent colour (`Kit.ACCENT`), the shapes as `reclaimer` ruled.
