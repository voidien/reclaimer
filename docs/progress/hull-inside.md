## 2026-12-24: a tread floor, padded walls and a console desk (`hull-inside`)
The third step of the owner's "more building blocks for ships and stations": what the rooms inside were missing.
- **Tread Plate** and **Padded Plate**: two more paints (`HullGrade.PAINTS`), so each has the block, slab, stairs and all seventeen shapes, joins over a wall as the others do, wears, and is painted with a dye (gray, brown). Drawn in `tools/art/plates/looks.py` (`tread`, `padded`).
- **Bridge Console** (`hull/BridgeConsoleBlock`): a desk of keys, lamps and a screen, its front to whoever sets it down; several side by side are one long desk. It does nothing, and its text says a Helm flies the ship.
- Test: `HullDetailGameTests.aConsoleFacesWhoSetItDown`; the paints are in the tables the unit tests already check.
Client look: seen in a test client on a small lander's bridge, 2026-12-24 (a tread floor, padded walls, seven consoles as one desk under the window).
