## The 17 known GameTest statics, looked at by hand (2026-11-23, `warm-statics-looked-at`)
The owner's answer of 2026-11-24 on the row `t1123d-warm-statics-collections` was Keep, and "look at the 17 `GameTestStaticsTest.KNOWN` statics by hand later". Each was read for a test that fails half way and leaves it set for the next run of the warm server. None does:
- Nine hold a config value read at the first setup and put back by an `@AfterBatch` hook, which runs after the batch, pass or fail: `ShipCrashGameTests` (`mostBefore`, `pastBefore`, `safeBefore`, `breaksBefore`), `ShipSpeedLimitGameTests` (`limitBefore`, `breaksBefore`, `benchLimitBefore`, `benchSweepBefore`) and `ShipKeeperGameTests.precisionBefore`. A script over the sources paired every test that calls `ShipCrashGameTests.setup` or `ShipSpeedLimitGameTests.sweepSetup` with its batch and found a hook for each (two callers read as having none: `SweepWhyGameTests`, whose batch is a constant the script could not read and which has its hook, and `AsteroidTugBench`, below).
- `GravityGameTests.farPlayer` is taken away by `afterShipBatch`, pass or fail.
- `TestEventListeners.fieldAnswer`, `noFractures`, `SPIRE_COST_AT` and `SPIRE_COST_MODE` are each set by one test and put back in its `finally`; the first and the last two also act only on one place.
- `AssemblyRigGameTests.lastSeen` only fills a log line; `WarmRuns.run` and `listening` are the warm server's own.
- One state that is not among the 17 and is put back in a test's last step, not a hook: `AsteroidTugBench.bigRockTowBench` (`tugMostBlocks`, the sweep settings). A bench that fails half way leaves them, but it runs only when named.

The known-issues line is rewritten with this, and the javadoc of `GameTestStaticsTest.KNOWN` no longer says "none was looked at". The `static final` collections are still not scanned (the row stays Keep).

Seen to fail: nothing to fail here: a doc line and a comment; no logic changed. The finding is read from the code (and the script's pairing of tests with batch hooks), not run: no test was made to fail half way to see a static left set.

Not seen in a client: a comment and a doc line; no client look.
