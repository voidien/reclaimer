## Black holes Phase 5: the inner band's tears replayed for a vessel that was away (2026-11-29)
- **What changed:** the third pure piece of the catch-up's second design (the owner's answer `n1129j-catchup-unsafe`: losses and all). `blackhole/TideReplay.Cursor` replays what the inner band would have torn off a vessel over its path's spans in the band (`OrbitPath.walk`'s `bandWindows`), as the live looks of `BlackHoleTides` do it:
  - a look every quarter of a second;
  - its tears owed by the depth of the nearest block still on;
  - spent nearest first by `TideMath.spend`, at most 64 broken a look, 256 asked;
  - a block kept by the predicate (an addon's cancel) costs nothing.
  
  Nothing owed is carried from one span to the next, or across a look with no block in the band, as a live vessel leaving the band carries none. So a hard block that one pass cannot pay for holds on every pass. The vessel keeps its orientation while away (n1129j-catchup-spin), so each block stays at its offset from the middle. It is a cursor, so the catch-up can replay one look a tick. Nothing calls it yet. Whether torn loot is lost or dropped is the executor's, after the owner's answer `n1129k-wake-tide-loot`.
- **Tests:** `TideReplayTest` (unit):
  - a pass from 10 r down to 1.67 r owes about seven tears, as a sum of the live rate every thousandth of a second does;
  - a circle at 1.5 r owes ten tears a second;
  - a block costing more than a pass owes holds over 100 passes, and one costing less is broken;
  - a block that leaves the band each lap holds over 20 laps;
  - a look breaks 64 at most and drops the whole tears left;
  - a kept block costs nothing and the next is broken;
  - a replay run a look at a time breaks the same blocks in the same order as one run.
  
  `TideReplayTest` 7 of 7.
- **Fault checks (`tools/fault.py`):** 4 of 4 caught, each by a readable failure:
  - the owed carried from one span to the next (the hard block broke within 100 passes);
  - the owed kept across a look with no block in the band (the side block broke within 20 laps);
  - no cap on a look (125 broken, not 64);
  - the depth taken at the vessel's middle, not its nearest block (the side block never owed a tear).

## Decisions pending (for the owner)
- None for this piece: the breaks a tick (`n1129k-wake-tide-rate`) and the loot (`n1129k-wake-tide-loot`) are the executor's.
