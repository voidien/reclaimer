## Black holes Phase 5: the time stamp in a ship's saved row (2026-11-29)
- **What changed:** the second piece of the owner's answer `n1129d-bh5-catch-up`, "a time stamp in the saved rows". Each ship's remembered row (`ship/motion/ShipSpeeds.Speeds`, saved in `void_reclaimer_ship_speeds`) gains `tick`, the game tick at which its speeds and place were true.
  - `ShipResume.remember` writes it from `level.getGameTime()` on each step.
  - The save writes `tick` (a long) only for a stamped row, so a row with none is never saved as tick 0, which would mean the world's whole age away.
  - The load reads it only when it is a long. A row saved before stamps, or one with any other tag there, reads as `NO_STAMP` and never catches up, exactly as today.
  - The pure `ShipSpeeds.awayTicks(row, now)` counts the whole ticks a row was away before the tick about to run: -1 with no stamp (checked before any subtraction), and never below 0.
  - Nothing reads the stamp for play yet. The catch-up's rules and its wake come next, after the owner's answers to the catch-up questions on the Running page (`n1129j-catchup-*`).
- **Saved data:** one new optional key in an existing level SavedData. An older build ignores it, and an old save loads unchanged (Extensibility 9). A world opened in an older build and back again comes back with no stamps, so its ships do not catch up until each is seen once more. `ships-and-stations.md` names the key and how it reads.
- **Tests:**
  - `ShipSpeedsTest.aTimeStampIsSavedAndARowSavedWithoutOneHasNoneNotTickZero`: a stamp round-trips; a row with none saves no key; a save from before stamps, and a stamp of the wrong tag kind, read as no stamp.
  - `ShipSpeedsTest.timeAwayCountsWholeTicksBeforeTheOneAboutToRunAndNoneWithoutAStamp`.
  - GameTest `ShipResumeGameTests.aShipRemovedForGoodForgetsItsSpeeds` (Aeronautics suite): a loaded ship's row is stamped with exactly its level's last physics step's tick (`ShipLayer.lastStepTick`), so a stamp a tick early fails as well as a late one.
  
  Results: `ShipSpeedsTest` 19 of 19; `ShipResumeGameTests` 3 of 3 (Aeronautics suite).
- **Fault checks (`tools/fault.py`):** 6 of 6 caught, each by a readable failure:
  - a row with no stamp saved with one (`only a stamped row saves a stamp`);
  - the stamp read with a bare `getLong` (old rows came back as tick 0, 5 tests failed);
  - no stamp taken as a stamp;
  - time away allowed below 0;
  - `remember` writing no stamp (the GameTest: "not stamped");
  - `remember` stamping a tick early (the GameTest: "stamped 38, the last step at 39"), added after the review.

- **Review (Opus reviewer, 2026-11-29, on a frozen commit):** old saves and older builds both ways, no row ever written or read as 0, no caller comparing rows, deep space's shared clock (it ticks with only deep space occupied; checked in the published vanilla sources) and the GameTest's tolerance were sound. Taken: the GameTest now checks the exact tick of the last physics step, so a stamp one tick early fails too; `awayTicks` names its one right caller (before the step); `Speeds.stamped()` so nothing does arithmetic on the sentinel; the design doc and class javadocs name the key. Its ideas: `debug orbit` showing a row's stamp age; a cap on a clock far ahead of a stamp (a copied dimension folder) among the catch-up questions; `ShipResumeEvent` carrying the time away; a GameTest at the loaded-chunk edge for a ship re-stamped while frozen; `tools/ship.sh` refusing a note's `RESULTS_LINE`-style placeholders.

## Decisions pending (for the owner)
- None for this piece: the key is the one the answer named. The catch-up's own questions are rows `n1129j-catchup-*`.
