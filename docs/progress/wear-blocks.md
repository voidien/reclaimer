## 2026-11-17: block wear, PR 3b: the other ship blocks wear
The second half of PR 3 in `docs/design/plans.md`, "Block wear and repair" (build order step 7), on top of `wear-weather`: the plan's other plain ship blocks get the property, so crashes, debris and Earth's weather wear them as they wear the hull plating.
- The viewport, the deck grating and the hull truss (`blockwear/WearingTransparent`), the viewport pane (`WearingPane`), the deck grating slab (`WearingSlab`) and the hull frame (`WearingPillar`). Each is placed whole and keeps its shape as it wears (a pane's sides, a slab's half, a beam's axis); each gets Earth's weather on its random tick (`BlockWeather`).
- Saves: a block saved before this loads whole (its state has no `wear`); an older build loads a worn one at its default stage. The registered types (`TransparentBlock`, `IronBarsBlock`, `SlabBlock`, `RotatedPillarBlock`) are unchanged, so nothing that reads them changes.
- Tests: GameTest `BlockWearGameTests.theOtherShipBlocksWearToo` (183_000, 80, 800: each of the six is a whole block that wears, and worn by two through the one call it is damaged with its shape kept).
- Docs: `docs/design/extension-points.md` (the blocks that wear), `docs/design/structure.md` (`blockwear/`), `docs/design/plans.md` (3b done).
- Not seen in a client: no art yet (PR 4); a worn block looks whole.
