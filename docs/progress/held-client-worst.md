## Performance: a parked big body's safety sweep reads only the blocks near its boxes (2026-12-10, held-client-worst)

- The owner's Build it on `n1210r-idea-held-client-worst`: find the last 1.1 ms worst tick of `HeldClient` in perf_parked. Timed step by step (frame-cost lines kept only while measuring): all of it was one call of `bigSweep` made anew, the rest's safety sweep of a Colossus lying across its deck. Its reach, the one box around its 19 boxes, was 35 x 22 x 63 blocks: gathering the ship's parts there took about 0.7 ms (49,000 cells, 2,079 parts) and the sweep among them about 0.33 ms, though only 340 of those parts lay within reach of a box.
- Now `Holds.partsNear` reads, in that same reach and order, only the cells a box grown by the sweep's reach (0.1, the jam probe's 0.05, the move's length) and half a block for a shape standing out of its cell overlaps (`space/hold/NearCells`, a bit per cell). What it leaves out is a part no box can meet, so the sweep's answer is the same. 20,000 cells, 393 parts: the gather about 0.3 to 0.5 ms, the sweep about 0.12 ms. The server's sweep reads the same way.
- perf_parked, `hold/HeldClient tick` worst over 120 frames, before: 137, 1,064, 991, 280, 199, 1,156, 1,197 µs (the safety sweep falls in the window or not); after: 821, 122, 744, 171, 573 µs. The mean stays about 30 to 50 µs. The rest is the palette reads of 20,000 cells, about 15 ns each: the next lever would be fewer cells (a margin per side, or the boxes' own shapes in place of their bounds), not faster reads.
- Tests: `NearCellsTest` (4: the grown box's cells, nothing outside the reach, 200 random scenes against the rule read plainly, a long row near a quarter of its reach or less); `HeldPartsGameTests.aBigBodysSweepReadsTheBlocksNearItsBoxesAndMovesAlike` (a long turned body of 7 boxes over two random scenes of 13 shapes, fences among them, at 3 heights and 4 moves: the near parts are the reach's in order, every part within the sweep's reach of a box kept, and `TurnedSweep.sweep` the same among them as among them all; 24 sweeps, 13 stopped by blocks). Faults, 6 of 6 caught: no move length in the margin, no sweep reach in it, no out-of-cell half block, a margin so wide nothing is saved, the last z cell of a row not marked, a row's index with its sizes swapped.
- No reviewer: the change keeps every sweep's answer (the GameTest compares them), and the owner's rule keeps the reviewer for risky changes.

Closes: n1210r-idea-held-client-worst

## Decisions pending (for the owner)
- None.

Known issues: none.
Not seen in a client: no player text and nothing drawn changes; measured in the test client's perf_parked.
