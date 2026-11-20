## Drifting asteroids PR 1: a small rock lifts whole and drifts, by hand, measured (2026-11-19)

Build order step 8, first item. The Drifting Asteroids Calls page was answered as recommended (2026-11-19, rows `n1119g-drift-*`), and its plan starts with "measure first": the lift and a way to try it by hand, with its cost read before anything lifts a rock by itself.

- New `asteroid/DriftingRocks`:
  - `blocksOf(body)`: a small rock's blocks as the generator places them.
  - `untouched(level, body, blocks)`: all of these hold: its chunks are loaded, every block is in the new block tag `#void_reclaimer:drifting_rock` (by default `#void_reclaimer:asteroid_blocks`), and nothing else is within a block of it. So a rock that was mined or built on stays still.
  - `motion(random)`: 0.2 to 1 block a second, tumbling at up to one turn a minute.
  - `lift(level, blocks, motion)`: one Sable ship named `void_reclaimer:drifting_rock`, given its push and tumble.
  - `drifting(level)`, `field(level)`, `smallNear(...)`.
- After the lift it is an ordinary ship. The ship layer's keeper keeps a slow drift going after Sable puts it to sleep.
- `debug drift` lists the drifting rocks. `debug drift lift [count]` lifts the nearest untouched small rocks within 256 blocks, 1 to 64 of them (`debug/DriftDebug`, `[drift]` lines in the log; in `docs/debug-commands.md`).
- Tests:
  - Unit test `DriftingRocksTest` (4: also a rock that pulls never drifts, and `smallNear` passes over every one that pulls in the places of a real seed that have both).
  - GameTest `DriftingRockGameTests.aSmallRockLiftsWholeAndDriftsOff`:
    - a test rock of about 240 blocks is untouched as placed;
    - it is not untouched with a plank built on top, with its top block mined out, or with that block swapped for a plank;
    - once lifted, no block of it is left in the world, and the ship is named and listed as drifting;
    - 40 ticks later it has gone 1.2 to 2 blocks east at 0.8 a second and spins at 0.1 about up.
  - Bench cases `ShipCostBench.twelveDriftingRocksBench` and `twentyFourDriftingRocksBench`: 12 and 24 rocks of the field's own sizes (radius 3 to 8), lifted and drifting.
- Docs:
  - `docs/design/machines-and-materials.md` ("Drifting rocks": what is built and what PR 2 and PR 3 add);
  - the tag row in `docs/design/extension-points.md`.
- Found by the first client looks: in a real world no small rock lifted. `debug drift why` (new, `DriftingRocks.why`) told why:
  - Every real small rock high in deep space had snow layers (`minecraft:snow`) on its top faces. They come from vanilla: while it rains, `ServerLevel.tickPrecipitation` lays snow wherever `Biome.shouldSnow` holds, which ignores `has_precipitation: false` and cools `deep_space`'s temperature of 0.5 with height, below freezing above about y 360. So a new block tag `#void_reclaimer:drifts_along` (`minecraft:snow`): such a block touching a face of the rock does not keep it still, and `lift` takes it along (`DriftingRocks.along`).
  - Rocks of 500 blocks and up (about 40% of small rocks, radius about 4.9 to 8) pull, and hold a Dense Core. Their field stays where they were generated, so they never drift (`DriftingRocks.mayDrift`, by the natural gravity rules); `smallNear` passes over them. A default taken alone (Running page, `n1119p-drift-pulling`).
  - The GameTests never saw either: their rock is about 240 blocks and placed by hand. The GameTest now puts a snow layer on its rock, which lifts with it.
- Nothing lifts a rock by itself yet. PR 2 adds that, as the page answered: one rock in four, on a player's first approach within 96 blocks, at most 12 round a player, none within 1,000 blocks of the spawn, with config and a cancellable event.

Bench (GameTest server, the Omen, `tools/gametest.sh main twelvedriftingrocksbench,twentyfourdriftingrocksbench`, `BENCH drift` lines):

| Rocks | Blocks | Tick mean (max) | Sable | Ship layer |
|---|---|---|---|---|
| 12 | 7,152 | 0.94 ms (2.59) | 0.31 ms | 0.133 ms |
| 24 | 17,884 | 1.42 ms (5.77) | 0.46 ms | 0.260 ms |

So PR 2's cap of 12 drifting rocks round a player costs about a millisecond of a 50 ms tick. The save size goes in the client look below: a GameTest run writes no chunk saves.

Seen to fail (`tools/fault.py`, 8 of 8 caught):
- the check for a block beside the rock dropped: "a rock with a block built on it may lift";
- the `#void_reclaimer:drifting_rock` tag check dropped: "a rock with a block of another kind in it may lift";
- the tumble zeroed: "the rock tumbles at 0.000, 0.000, 0.000";
- the ship's name left unset: "the lifted rock is named null".
- snow beside the rock not let through: "a rock with snow settled on it is not untouched";
- the snow not lifted along: "the snow on the rock stayed in the world as Block{minecraft:snow}[layers=1]";
- `smallNear` without `mayDrift`: "near (-3584.0, 512.0, -2560.0), the rocks that may drift are not the small ones that do not pull";
- `mayDrift` always true: "a rock that pulls, with its field and Dense Core where it was generated, may drift".

Client look: a real world's rock field at 2937 478 -3552, 2026-11-19 (`drift-client3`, 117 to 119 fps throughout).
- Before the lift, `debug drift why` said: 12 small rocks within 256 blocks, 6 of them pull and never drift. The other 6 were "untouched, it may lift", each with 2 to 8 snow blocks drifting along on it. Before the fix, all 12 had read "not untouched".
- `debug drift lift 12` lifted all 6 and skipped none. All 6 were still drifting 20 s later, and a drifting rock was in the photo.
- `debug drift why` after the lift: every lifted rock's place was air, with nothing left round it, so the snow went along.
- The level's `sublevels` directory went from 217,856 bytes in 45 files to 247,296 bytes in 46 files. So the 6 rocks (about 1,500 blocks) add about 29 KB to the save.
