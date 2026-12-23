## 2026-12-22: a hull's plates join into bigger panels (`hull-joined-seams`)
- Plates beside each other are drawn as one skin: bricks of two blocks for the Hull Plate and its paints, long and short panels for Light Alloy, two by two slabs with a copper line for the Armored Plate, and hazard stripes that run on from block to block. Slabs and stairs lie on the same skin (the owner's answer n1222b-q-look, and the pictures they picked it from).
- It is drawn, not saved: `client/render/JoinedPlateModel` swaps a plate's texture for the part of a 4 x 4 block sheet at the block's place (`PlateSheet`). An item, a copycat or a moving contraption shows the single plate. A ship keeps its pattern where it goes, but it may shift by a block or two when the ship is assembled or taken apart, since it follows the block's place.
- The sheets are made by `tools/art/plates/make_plates.py` (`--sheets OUT.png` draws them all).
- Tests: `PlateSheetTest`: every face goes on where the block beside it stops, also across the repeat and below nought; seen to fail with `tools/fault.py` (the north face not turned round; the repeat taken with a plain remainder).
- Known issues: none.
