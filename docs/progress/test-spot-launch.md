## 2026-11-18: two drone tests no longer share a spot
`HelperDroneGameTests.aDroneFerriesIntoAndOutOfAStationAnchorsChest` (at x 90,300, its third chest at 90,312) failed whenever the `HelperDrone` tests ran by themselves, on `main` and on older commits alike. The cause: `aDroneCarriesPayloadsToTheLaunchController` stood at 90,312. Its 15 by 15 launch pad, cleared to air, took the ferry test's chest, and its sweep of drones within 40 blocks took the ferry test's drone. In the full suite the two fell into different groups of the default batch, so CI never showed it.
- The launch test moves to x 91,752, which keeps its chunk-local x of 8 so the pad stays in one chunk. It is about 250 blocks from any other test's spot.
- Checks: `tools/gametest.sh main HelperDrone` now passes all 10 (before, 9 of 10 on `main`), and fastTest passes.
- Found while checking block wear PR 7b with `tools/gametest.sh main "Helper,CCDroneJob,BlockWear"`.

## Ideas for the owner
- **`GameTestSpotsTest` did not flag the clash.** The two cubes overlap: same batch, 12 blocks apart, 10 each way. The net missed it, and why is still to be found. It may be how it reads one of the two calls. Worth a look so it catches the next one.
