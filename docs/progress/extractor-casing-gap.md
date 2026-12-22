## 2026-12-21: A Matter Extractor says where its casing has a gap (`extractor-casing-gap`)

Found by reading the code in the known-issues sweep.

- The casing is 26 frame blocks, the cube's hidden middle among them. One left out gave only what the casing is ("a 3 x 3 x 3 cube of frame blocks..."), so a hollow cube, or one with a block missed at the back, looked right and would not form.
- It now names the gap: "The casing is missing one frame block. With the extractor toward you, it is in the top layer, far row, right.", the count and the first one with more missing, and "the one hidden in the middle of the cube" for a hollow cube. In words, not coordinates: aboard a vessel a block has none a player can use. With more than half of it missing the line says what the casing is, as before.
- What forms, and when, is as before.
- Tests: `MatterExtractorGameTests.aCasingWithAGapSaysWhereItIs`.
- A row on the Running page (decided alone, yours to undo): `n1221n-da-extractor-casing-gap`.

Not seen in a client: the test reads each line; they show on the action bar, which wraps a long line, where the line they replace already did.
