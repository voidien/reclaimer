## tug-bench-restores: the tug bench puts its settings back after its batch, and a unit test holds every such batch to a hook (2026-11-27)

From the known-issues sweep of 2026-11-27. Test code only. `AsteroidTugBench.bigRockTowBench` set the tug's cap to 100,000 blocks and the sweep's settings, and put them back only at its own end: a bench that failed half way left them for the rest of the run. Its batch `bench_tug` now has an `@AfterBatch` hook (the cap back to its default, `ShipSpeedLimitGameTests.sweepRestore`). The known-issues line said every batch calling `sweepSetup` or `ShipCrashGameTests.setup` had such a hook, "read by a script over the sources"; that script is now a unit test, which found this one.

- `gametest/AsteroidTugBench`: `afterBench`.
- Test: `GameTestStaticsTest.everyBatchThatSetsTheSweepsConfigHasAHookAfterIt` (31 batches today) and `theScanFindsTheBatchesThatSetAndTheOnesWithAHook`.
- Docs: the known-issues line names the test.

Faults caught: 1 of 1 (the bench loses its `@AfterBatch`: "a test that sets the sweep's or the crash tests' config and fails leaves it set for the rest of the run", naming `AsteroidTugBench: bench_tug`).

Not seen in a client: test code only.

Known issues: none.
