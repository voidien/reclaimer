## 2026-12-23: the half chest's test has a place of its own (`half-chest-own-spot`)
- The full run on `main` of b6af91f7b (51312858096, seed 3064959479) failed `aContainerThatReachesIntoAnUnloadedChunkIsLeftOut`: "its other half's chunk loaded true". The Crew Pack's test works at the same x and z, 220 blocks up, and loads the chunks round it, so in some orders the chunk the test needs unloaded was there. `GameTestSpotsTest` compares cubes, not columns, and saw nothing.
- The test has a new spot and writes the chunk down with `WaitSpots.waitsOn`, so another test beside it in one batch fails at once by name.
- The same run's three crash tests of the Lifter (`aSetDownOutlivesACrash`, `aSavedSetDownOutlivesACrash`, `aLiftCutInTwoNeverHappened`) wiped the chest they then looked for: `crash-tests-own-traces` is their fix. No item is lost in the game.
- Tests only; the mod is unchanged.
- Seen to fail: 1 of 1 fault. Put back at the old spot and run with the Crew Pack's test, it fails with "a wait-spot clash in one batch".
- Not seen in a client: tests only.
- Known issues: none.
