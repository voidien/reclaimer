## Docs: a baseline for the ship-cost bench, and how to name a bench (i088, 2026-11-13)
Ran six of `ShipCostBench`'s cases on the T14 (Ryzen 5 PRO 5650U, 12 threads, flat-out tick rate) at `main` 24147733, with `tools/gametest.sh main quietSpaceBench,aBigStationBench,aRockFieldBench,aShuttleThroughAFrameBench,aStationWithMachinesBench,everyHeavyCaseBench`. All six passed in about a minute. Each logs the last 200 ticks (`BENCH <case>:` in `build/gametest-main.log`); the tick time is the whole server tick, Sable physics runs 10 steps a tick in every case:

| Case | Ships, blocks | Tick mean / max (ms) | Sable physics mean / max (ms) | Ship layer mean (ms) |
|---|---|---|---|---|
| quiet | 0, 0 | 0.34 / 1.40 | 0.12 / 1.17 | 0.009 |
| station | 1, 5,736 | 0.61 / 32.90 | 0.12 / 0.89 | 0.022 |
| shuttle | 1, 176 | 0.74 / 8.35 | 0.23 / 7.28 | 0.033 |
| machines | 1, 173 | 0.97 / 3.58 | 0.17 / 2.08 | 0.040 |
| rocks | 40, 1,080 | 1.97 / 3.89 | 0.99 / 2.17 | 0.253 |
| all | 43, 7,165 | 3.35 / 6.99 | 1.21 / 2.58 | 0.415 |

What it shows: a station of 5,736 blocks costs a mean of 0.61 ms a tick, close to an empty world's 0.34, while forty small rocks cost most (0.25 ms in the ship layer and about 1 ms of physics for 1,080 blocks), probably because each is its own body (not checked). Everything at once stays near 3.4 ms of a 50 ms tick. The station's 32.9 ms maximum is a single tick in the window; its cause is not known (not looked into). One run, not an average, so the table is a rough baseline: a later run that moves a mean by more than about a third is worth a second look.

The bench filter's rule is now in the `tools/gametest.sh main bench` row: a term must be a bench method's exact name (or `bench` for all of them); a class name alone matches nothing, and the server stops with "No test functions were given!". I hit that first.

## Ideas for the owner
- Run the six cases above once a week (i088) and add a row to the baseline when a change touches Sable, ships or stations; a script that appends the `BENCH` summary lines to a file under `docs/` would make it a one-line job. Not built; say if you want it.
