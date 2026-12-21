## 2026-12-21: A GameTest run starts without our saved data (`gametest-drone-index`)

- `tools/gametest.sh` and `tools/gametest-warm.sh start` cleared the last run's entities but kept our `void_reclaimer_*.dat` files, all but the ship speeds. The drone index then named drones that were gone, a Station Core kept them as its own, and the second full run in one checkout failed two `StationDronesGameTests` (fluid-blocks' ship, 2026-12-21). CI's fresh world never showed it.
- Every `void_reclaimer_*.dat` now goes at the start of a run; a restart test's second half (`VR_KEEP_WORLD`) keeps them.
- Tests: `tools/test_gametest.sh` checks both. Fault 1 of 1 caught (the old file name put back).
- The same ghost rows in play are fixed by `drone-ghost-rows`.
- Not seen in a client: a test tool only.
