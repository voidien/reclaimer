## Black holes Phase 5: the time stamp in a ship's saved row (2026-11-29)
- **What changed:** the second piece of the owner's answer `n1129d-bh5-catch-up`, "a time stamp in the saved rows". Each ship's remembered row (`ship/motion/ShipSpeeds.Speeds`, saved in `void_reclaimer_ship_speeds`) gains `tick`, the game tick at which its speeds and place were true.
  - `ShipResume.remember` writes it from `level.getGameTime()` on each step.
  - The save writes `tick` (a long) only for a stamped row, so a row with none is never saved as tick 0, which would mean the world's whole age away.
  - The load reads it only when it is a long. A row saved before stamps, or one with any other tag there, reads as `NO_STAMP` and never catches up, exactly as today.
  - The pure `ShipSpeeds.awayTicks(row, now)` counts the whole ticks a row was away before the tick about to run: -1 with no stamp (checked before any subtraction), and never below 0.
  - Nothing reads the stamp for play yet. The catch-up's rules and its wake come next, after the owner's answers to the catch-up questions on the Running page (`n1129j-catchup-*`).
- **Saved data:** one new optional key in an existing level SavedData. An older build ignores it, and an old save loads unchanged (Extensibility 9).
- **Tests:**
  - `ShipSpeedsTest.aTimeStampIsSavedAndARowSavedWithoutOneHasNoneNotTickZero`: a stamp round-trips; a row with none saves no key; a save from before stamps, and a stamp of the wrong tag kind, read as no stamp.
  - `ShipSpeedsTest.timeAwayCountsWholeTicksBeforeTheOneAboutToRunAndNoneWithoutAStamp`.
  - GameTest `ShipResumeGameTests.aShipRemovedForGoodForgetsItsSpeeds` (Aeronautics suite): a loaded ship's row is stamped with this tick or the last.
  
  RESULTS_LINE
- **Fault checks (`tools/fault.py`):** FAULTS_LINE

## Decisions pending (for the owner)
- None for this piece: the key is the one the answer named. The catch-up's own questions are rows `n1129j-catchup-*`.
