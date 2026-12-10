## Tools: benches warm their work longer (bench-time-warmup)

2026-12-10, test code only, under the standing yes (backlog row n1202a-bench-time-warmup).

- Closes: n1202a-bench-time-warmup

## What was built
- `gametest/perf/BenchWarm.warm`: `TickCostBench.time` now warms its work as many times as it times it (five at the least), and on until 200 ms have gone by or ten times as many runs; it was five runs, which left an energy bench's first round up to ten times slower than the rest.
- `BenchWarmTest`: quick work is warmed ten times as often as it is timed; slow work stops at its least runs once the 200 ms are gone.

## Decisions pending (for the owner)
- None.

Not seen in a client: test code, no player text. Not run as a bench here: the benches run only when asked (`docs/testing.md`), so the next bench reading shows whether round 1 now matches the rest.
