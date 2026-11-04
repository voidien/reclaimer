## Ship blocks, PR 5: paints and hazard stripes
- Hull Plate in four tones from the GUI kit's palette, **Plum**, **Cyan**, **Pale** and **Dark**, and a **Hazard Plate** in yellow and black stripes, each a block, slab and stairs (the owner's answer: "a few tones"). 15 blocks; the family is now 32.
- Paint only: each weighs (0.6) and breaks (1.2) as a Hull Plate does. Their masses are two files on the tags `void_reclaimer:hull/painted` and `hull/painted_slab`, so a new paint needs no file of its own.
- Recipes: eight Hull Plates around a dye make eight (purple, cyan, white, black, yellow). The Replicator also makes 8 Hazard Plates at First Structure (6 Metallic, 2 Silicate, 1 Carbon; placeholder), to mark a dock before there are dyes. Slabs and stairs as for the grades.
- `HullGrade.PAINTS` and `EVERY`: one table still drives every plate block.
- No CC peripheral: no state.
- Test: `HullGameTests.paintedPlatesAreHullPlatesInColour`. Placeholder textures: the four tones are the Hull Plate recoloured; `hazard_plating` is stripes.
