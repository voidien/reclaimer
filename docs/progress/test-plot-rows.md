## 2026-12-23: a test ship no longer inherits an older test's drones (`test-plot-rows`)
- `debugGridSaysWhatTheGridWalkFound` went red in a full check: "Drones: 3 linked here", where its new deck has none. The three were left in the drone index by a portal test, not loaded. Sable gives a removed ship's plot to the next ship made, and a drone that is not loaded goes by the plot alone (`control/GridDrones` says so), so whether the deck inherited them hung on the order of the tests.
- The shared test deck (`TestGrids.build`) now takes such rows off the index as it is built (`forgetOldDrones`): only drones not loaded, and only those linked into its own plot.
- Tests only: nothing in the game changed. There, a drone not loaded that was linked to a scrapped ship can still show on the next ship made, until it loads; that was known when the list was built.
- The test now leaves such a drone behind itself, sees it counted, and sees it gone. Seen to fail: with the guard turned round, it goes red with "Drones: 1 linked here".
- Not seen in a client: nothing in the game changed.
