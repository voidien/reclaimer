## 2026-12-21: Test areas wait for their block entities to tick (`loaded-area-blocks-tick`)

The red main on 7e7bd588c (GitHub run 50845736063, seed 2122044808): `AnchorHoldGameTests.anAnchorLoadedBeforeItsStationWaitsForIt` saw an Anchor that had not let go 120 ticks after it loaded, though its grace is 100. The log shows the test took 125 ticks, so `TestAreas.inLoadedArea` found the chunk entity-ticking at once; but the level calls a forced chunk entity-ticking as its tickets say, while its entities still load on the IO worker, and `LevelChunk.isTicking`, which every block entity's tick asks, waits for them. On a busy runner (481 ms for the 125 ticks) the Anchor's block entity never ticked past its grace. The same seed replayed here was green (2690 of 2690): a race with real time, not an order.

- `TestAreas.whenBlocksTick` (new): runs the body once `PlotTicks.ticks` says the spot's block entities tick, paced in real time, however long (the test's timeout ends it). `inLoadedArea` and `inEntityTickingArea` run it before every body.
- `tools/gametest.sh --entity-delay N` (`-PgametestEntityDelay`, `GameTestFilter.entityDelay`, `GameTestPlotDelayMixin`): a world chunk's block entities do not tick for N ticks after first asked, so a test that does not wait fails every time. Listed in `docs/debug-commands.md`; `docs/testing.md` says why.
- `anAnchorLoadedBeforeItsStationWaitsForIt`'s failure now says when the Anchor loaded and last ticked (`setDownFacts`).
- Tests: at `--entity-delay 150` the Anchor test fails without the wait and passes with it (fault 1 of 1 caught); the property is read by the same parse as `--chunk-delay` (`GameTestFilterTest`).

Not seen in a client: test harness only.

## Decisions pending (for the owner)
- `n1221i-da-entity-delay-knob` (decided alone): a new `--entity-delay N` knob for `tools/gametest.sh`, apart from `--chunk-delay`, so the weekly slow-chunks run keeps its meaning.
