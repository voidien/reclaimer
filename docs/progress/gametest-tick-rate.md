## GameTests at a held tick rate: done
- `tools/gametest.sh --tick-rate N main|aero [filter]` (or `-PgametestTickRate=N`, or `VR_TICK_RATE=N`, which reaches `tools/restart-test.sh`) holds a GameTest run at N ticks a second. A GameTest server otherwise never waits between ticks, about 4 ms each when idle, and a test's timeout is in ticks. A run that doesn't ask goes exactly as fast as before.
- It shows tests that only pass because the server is fast. It can't show a test racing background work, as the relay test was: a slower tick gives that work more time, not less.
- **Tests:** `GameTestFilterTest`. **Seen:** one test took 1,988 ms held at 20 and 317 ms plain, for the same 37 or so ticks.
