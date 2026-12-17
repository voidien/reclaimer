## Tools: frame cost's file has the drawing's spread (2026-12-17, framecost-spread)
- For the Sable A/B review (sable-ab-1217, its section 6: a 2-second mean hides one hitch, and six runs a side are enough only when frames are many and pairable): `/vrclient framecost`'s file now ends with two lines, the game's drawing of a frame as a median and a 99th percentile (nearest rank) with the frames over twice the median, and every frame's drawing in microseconds, in order (`FrameCost.Tally.renderAt`, `spread`). The heading, the paths and the chat lines are as before, so `quick.sh framecost`, `ab_swap.py` and the A/B scripts read it as they did. Read only; no game, save or network change.
- Tests: two in `FrameCostTest` (median and 99th percentile by nearest rank over 100 frames with one hitch; chat keeps its lines without the spread) and the file test's two new lines. Faults: 3 of 3 caught (the nearest rank off by one; a hitch over the median, not twice it; no frame kept), in `~/Projects/reclaimer-audit/framecost-spread/faults.txt`.
- Not seen in a client: a debug file's lines, covered by the unit tests; the first A/B run with it reads them.

## Decisions pending (for the owner)
- (n1217i-framecost-spread) `/vrclient framecost`'s file gains the drawing's median, 99th percentile, hitch count and every frame's drawing (a debug tool, decided alone for the Sable A/B review).
