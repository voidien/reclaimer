## 2026-11-16: factory-runs, how each factory exhibit is started moves out of its test (for i093)
How a visitor starts each factory exhibit (its motors scrolled to 64 RPM, fed where its label says) lived inside `FactoryRunGameTests`. It now lives in `debug/showcase/factory/FactoryRuns`, so the coming `/void_reclaimer showcase run <exhibit>` (approved idea i093) can start a built exhibit the same way the test does. The test keeps only what a test needs: building the exhibit in its own grid, holding its chunks, waiting, and the room's state for a failure. A refactor with no change to play.

One step is now named rather than hidden: the assembly line's base goes on the belt once the belt has set itself up (`Run.place`), where before the test's check for the result put it there as a side effect, with a flag a warm server had to reset. The test waits for it as before.

Checked with `tools/gametest.sh main FactoryRun`.
