## World: gravity at a point, total and by source (2026-12-08, gravity-sources)
IDEA-004 (row `n1207a-gravity-readout`): the one function the gravity overlay and the Cortex's and the Helm's CC readouts will read.
- `space/GravityAt`: `sum(sources)` (pure) adds the sources as the game does: the fields (`field`, a generator's or an addon's; `asteroid`, a big asteroid's own) one after another and the spins (`spin`) one after another, each capped at normal gravity, then both together capped again (`GravityFields.pull`); a black hole's pull (`black_hole`) and the boots (`boots`) on top, uncapped, as the game gives them apart. `at(level, point, body)` gathers them on either side (a client by what the server sent): every field whose sphere holds the point, every spinning ship round it, the nearest black hole, and the body's Mag Boots while they hold it (toward the face they hold, at the hold's pull); `on(body)` reads it at the middle of the body's box. Pulls in blocks a tick squared; `share()` in shares of normal gravity.
- `blackhole/BlackHoleGravity.perTickAt(level, point)`: the black hole's pull at a point, which `perTick(entity)` now calls; same numbers.
- Read only: nothing moves by it, and the game's own callers are unchanged.
- Tests: `GravityAtTest` (nothing; each source alone; fields capped at one g; a spin under the same cap as the fields; spins capped among themselves before the fields; a black hole and the boots past the cap; the sources kept in order).
- Seen to fail (`tools/fault.py`, 4 of 4): spins summed with the fields in one capped sum; a black hole capped with the fields; no cap on fields and spins together; the sources' order lost.
- Docs: `docs/design/world-and-dust.md`, "Seeing gravity".
- Not seen in a client: no player text.
- Known issues: none.

## Decisions pending (for the owner)
- (n1208j-da-gravity-sum) A black hole's pull and the boots are added on top of the fields' capped sum, uncapped, as the game applies them apart; the fields and spins are capped together as `GravityFields.pull` caps them. Decided alone, an invisible detail of a read-only sum.
