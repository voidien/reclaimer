## Sable's own patches say a vessel's blocks random tick (2026-11-24, `sable-random-ticks-read`)
The T14's lane of the 2026-11-24 stretch ("CI plus known issues"); after `plot-random-tick-tried` (the GameTest that could not tell, because the test server did not random tick its control blocks). Read in the Sable 2.0.6 jar with `javap`: `dev/ryanhcode/sable/mixin/stop_lightning/ServerLevelMixin` has `sable$preventLightningInPlot`, a wrap of `ServerLevel.tickChunk`'s `isThundering()` call; `mixin/prevent_overgrowth/VineBlockMixin` stops a vine's `randomTick` spreading beyond a sublevel; and `mixin/plot/ServerLevelMixin.sable$shouldTickBlocksAt` answers for a plot's chunks. Those patches only make sense if a plot's chunks go through `tickChunk` and their blocks are random ticked, so block wear's weather aboard a vessel most likely works as written. Still seen in no game.
- `docs/known-issues.md`: the line says what was read.
- No code change.

Seen to fail: not a test.

Not seen in a client: a read of a jar; no game run.
