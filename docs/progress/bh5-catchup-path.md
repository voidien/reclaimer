## Black holes Phase 5: the catch-up's path, its fate, end and spans in the inner band (2026-11-29)
- **What changed:** the second pure piece of the catch-up's second design, on top of `bh5-catchup-conic`. `OrbitPath.walk(hole, start, seconds, limits, inset)` gives where something round a black hole goes in a time, by the owner's answer `n1129j-catchup-unsafe` (every vessel in reach, losses and all). It returns a `Path`:
  - `ON`: still on its conic, where `OrbitMath.advance` puts it.
  - `LOST`: its closest pass crosses the edge (a graze counts), at the crossing's time and place.
  - `LEFT`: it goes out past the reach and on in a straight line at the speed it left with (`advance` is never asked past the exit).
  - `CLIPPED`: it met a limit first, another black hole's reach or the level's height (`Limits`). On the conic this is found by slices of one lap at most and bisection; on the tail, exactly.
  - Something already outside the reach goes straight; something inside the edge is lost at once.
  
  Its spans within the inner band (`bandWindows`) are each closest pass under the band plus `inset` (the hull's reach from its middle, since the tides look at the hull), cut to the path's own time. A start in the band going out is half a span, and a band past the farthest pass is the whole lap. `OrbitPath.Fate` is a new fixed set (`extension-points.md`). Nothing calls it yet.
- **Left for later, with their PRs:** the spec's list of path events and its samples along the arc. They serve the crash and the debug readout, which will add them with their callers.
- **Tests:** `OrbitPathWalkTest` (unit), against `StepOracle` (test sources): the game's own pull (`OrbitMath.pull`) stepped by velocity Verlet at a thousandth of a second, which finds the edge, the reach and a height limit for itself.
  - 150 seeded starts end as the oracle's: the same fate, LOST within 2 ms of its crossing, and the others within half a block. Each fate is met more than 5 times.
  - Falling from rest 5 r out is lost at the free-fall time, and on before it.
  - An ellipse dipping inside the edge is lost only at its pass.
  - An exact graze is lost: the edge is set at the closest pass as worked out, and the start half a second before it, so rounding cannot decide it.
  - An unbound orbit leaves at the reach and goes straight.
  - A circle stays where Kepler puts it.
  - A tail aimed at another reach, or past the top, stops at its surface.
  - An inclined orbit rising past the top stops on its conic, at the oracle's time.
  - Two laps give two spans, a start at the closest pass gives half a span, and a hull's inset widens them.
  
  `OrbitPathWalkTest` 9 of 9, `OrbitPathTest` 6 of 6, `ExtensionPointsListedTest` 5 of 5. The fuzz first met no LEFT fate (its starts were too slow to leave); its speeds now reach 2.2 times a circle's and its times 30 s.
- **Fault checks (`tools/fault.py`):** 6 of 6 caught, each by a readable failure:
  - `advance` asked past the exit (the fuzz's end, and "it left at the reach");
  - a graze not counted as a crossing (caught once the graze test was made exact);
  - other reaches ignored on the tail;
  - the tail at the start's speed, not the exit's;
  - the hull's inset ignored;
  - a lap skipped between spans.

## Decisions pending (for the owner)
- None for this piece: a CLIPPED path stops at the limit, as the recommended default of `n1129k-wake-clipped`; the wake reads its other answers.
