## Control Panel, readout kinds: the Fabricator (2026-12-05, readouts-fabricator)
- From row(s): cp-readout-coverage (a readout for each far screen block, one PR each), cp-trial-rows (decide and log); the Control Panel plan's PR 32. Builds on `readouts-gravity` and `readouts-station-core`.
- **What changed:**
  - `display/ReadoutKinds`: a new titled kind, `fabricator` (`FABRICATOR`, a method reference to `fabricator`), reading the nearest Fabricator, or the pinned one, through the existing pin (`nearest`).
  - `display/Readouts`: the pure formatter `fabricator` and its snapshot `Fabricator`, in the goggles' words and order: "FABRICATOR", the job in front ("Idle", "Making Stick, 42%", "Stick is done: no room to put it"), "On Forge Energy: 4x as fast" while a job runs on power, "Queue: n of m", "n items to take" and "Standing orders: n" when there are any, "Energy n / m FE". A small `cut` helper cuts an item name with "~".
  - `datagen/ModDataMapProvider` + `readout.json`: the Fabricator mapped; `datagen/ModLangProvider` + `en_us.json`: "Fabricator".
  - Docs: `docs/design/extension-points.md` (the `readout` row's built-ins), `docs/design/plans.md` (the built-in readouts), `docs/design/replicator-and-tools.md` (the Fabricator's readout).
- **Tests:**
  - `ReadoutsTest` (unit): `theFabricatorSaysItsJobItsQueueAndItsOutputAsItsGogglesDo` (idle, working on power with output and orders, waiting for room, no power line on dust alone), `theFabricatorFitsWithALongNameAndTheLargestNumbers` (8 lines of 48 characters, both cut names).
  - `gametest/control/BlockReadoutGameTests.aFabricatorsReadoutFollowsItsJobAndItsEnergy`: in the world it reads its kind, idle, an empty queue and no energy; "Making Stick, ..." and "Queue: 1 of 8" after a stick is queued from a chest beside it; "Energy 100 / n FE" after 100 FE go in.
  - `BlockReadoutCoverageGameTests`: the Fabricator off `STILL_MISSING` (two left: Probe Launcher, Data Monolith).
- **Seen to fail:** unit, 3 of 3 (`tools/fault.py` in the light lane, baseline green): the Forge Energy line shown on dust alone (caught once the dust-alone case checked the whole list; at first it checked one line and missed it); the making name not cut; "1 items to take". GameTests, 0 of 3 run: the full CI held the heavy lock past the lane's 20:15 end. Still to run: `main aFabricatorsReadoutFollowsItsJobAndItsEnergy` with the queue read as 0, then the energy read as 0; `main everyMachineAndFarScreenBlockHasAReadoutKind` with the Fabricator put back on `STILL_MISSING`. The GameTest itself has not run green yet either (no `tools/verify.sh`).
- Not seen in a client: time was short at the end of the 12-05e lane (the lane's brief said to skip it); the lines are the goggles' own, the unit test holds them to 8 of 48 characters, and `/void_reclaimer holo <pos> look` shows them in the next batch look.
- Left: `tools/verify.sh` and the three GameTest faults above, then landing.
- Old wording: none.

## Decisions pending (for the owner)
- Decided alone, yours to undo: n1205d-da-readouts-fabricator-1: the Fabricator's lines are its goggles' lines in their order ("Idle" / "Making X, n%" / "X is done: no room to put it", the Forge Energy line, the queue, items to take, standing orders, energy), under the title "FABRICATOR". Why: one wording for goggles and readout, and the plan's four items (front job and progress, queue, output fill, power) are all in it.
- Decided alone, yours to undo: n1205d-da-readouts-fabricator-2: "the output's fill" reads as the goggles' "n items to take", shown only when there are any, not as slots used of nine. Why: the goggles' own number, and an empty line costs a row of eight.
- Decided alone, yours to undo: n1205d-da-readouts-fabricator-3: an item name is cut with "~" at 35 characters while making and 21 while waiting for room. Why: the longest that keeps each line within 48 characters with "100%" and the waiting words.
- Decided alone, yours to undo: n1205d-da-readouts-fabricator-4: the "kept for a missing mod" line is left out of the readout. Why: it is a warning before breaking the block, which the goggles show where the player stands; seven lines stay under the eight a screen holds.
