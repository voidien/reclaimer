## 2026-12-23: three hull paints from the style test (`hull-paints`)
- **Steel Hull Plate** (broad plain yard steel), **Freighter Hull Plate** (old olive paint chipped to rust) and **Brass Hull Plate** (bronze with rows of bright rivets): the looks the owner liked beside andesite and brass, as paints. Eight Hull Plates round a light gray, green or orange dye make eight.
- Each is the whole set: block, slab, stairs and every shape of the wheel. They weigh, break and wear as a Hull Plate does, and a flat hull joins them into bigger panels.
- Drawn in code (`tools/art/plates/looks.py`): no Retro Diffusion picture behind them.
- Tests: the ones every paint is held to (`HullGameTests.paintedPlatesAreHullPlatesInColour`, `WearLookModelsTest`, `BlockCategoriesTest`), widened to the three.
- Seen to fail: `tools/fault.py`, 1 of 1 caught (a paint that breaks otherwise than a plate).
- Client look: the three beside the other eight, as a wall with slopes, slab and stairs: each reads as its own hull, the joints and rivets run on from block to block.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-hull-paints: which liked looks become paints, their names and dyes. Default: Working steel, Worn freighter and Brass age, as Steel, Freighter and Brass Hull Plate; Plain and flat is left out, as a flat plate has nothing to show beside the Pale one. Recommended: keep it.
