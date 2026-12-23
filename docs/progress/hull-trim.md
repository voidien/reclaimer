## 2026-12-22: brass and copper trim strips (`hull-trim`)
- Thin strips for the edges of a hull (the owner's answer on details of 2026-12-22: "Brass and copper trim strips"). Click near an edge of a block's face for a strip along it, or nearer the middle for one across it. A face takes up to six, and an outline shows which one the next click lays.
- A wrench takes off the strip it points at. Each strip is one item, and all come back when the block or its face goes.
- They lie on any solid face, stop nobody and weigh next to nothing.
- 12 for one plate and a little dust in the replicator, or 16 from two brass or two copper plates at a crafting table (row n1222k-details).
- Made in code: both textures and icons (`tools/art/plates/make_plates.py`).
- Tests: `TrimLineTest` (which line a click means, on every face; the outline is where the model is), `HullDetailGameTests.aStripGoesWhereTheClickPointsAndComesBack`.
- Faults: 11 planted, all caught. One was missed at first: a strip that is already there refused a second one only because the game sets no block twice. The test now asks the strip itself.
- Client look: brass and copper strips along the edges of a wall, one unbroken line over many blocks.
- Known issues: none.

Decisions pending (for the owner):
- n1222k-details: the names, prices and milestone of the hull details. Default: Brass and Copper Trim Strip, 12 for a plate at First Structure, only for looks.
