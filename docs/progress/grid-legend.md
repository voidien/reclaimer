## UI: the Planetary Grid's map has a legend in the full HUD (2026-12-11, grid-legend)

- The UI audit's Planetary Grid ("the tooltip is its only legend"; proposal: "a 3-line legend in full mode"): in the full HUD mode the held Grid's map gets three lines under its counts, on its backdrop, right-aligned: "Restored" and "Ruined" after swatches of the cells' green and brown; "Spire at work" after the amber plus (drawn 7 px tall); "Monolith" and "Spire" after their glyphs. Only where the lines end 8 px above the screen's bottom (at 427 x 240 they fit with both count lines); not in no hints, minimal or hidden. Layout in `PlanetaryGridLayout` (`legendShown`, `bounds`, `legendScale`); the panel style itself (thin frame) waits for the art swap.
- Tests: `PlanetaryGridLayoutTest.theLegendShowsInTheFullHudWhereItFits`, `theLegendsGlyphsFitTheirMark`; faults 3 of 3 caught.
- Client look: see below.

## Decisions pending (for the owner)
- n1211z-da-grid-legend: the Planetary Grid's map shows a three-line legend in the full HUD only (Restored / Ruined swatches, "Spire at work", the Monolith and Spire glyphs), five new lang lines under `hud.void_reclaimer.planetary_grid.legend.*`. (Decided alone: screen layout and wording, the UI audit's proposal; the words are the blocks' own names.)
