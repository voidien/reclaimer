## 2026-12-21: CC's `setCollect` takes an optional Dust Tank (`cc-collect-tank`)

The owner's answer of 2026-12-21 (`n1221f-cc-collect-tank`): yes, a Charging Pad's `setCollect` takes optional tank coordinates. Built on `drone-tank`.

- `setCollect(id, x, y, z[, tankX, tankY, tankZ])`: with the second position the collector brings its dust to the Dust Tank there (any block offering `DustSources.BLOCK`), as a sneak-use of the Helper Drone item on a tank does; without it, to its owner as before. `getDrones` reads the tank back as `destination`.
- Refused, changing nothing: a tank position where no Dust Tank is, or whose chunk is not loaded ("no Dust Tank at ... (or its chunk is not loaded)"), and a tank position given with only one or two of its numbers ("a Dust Tank position needs all three numbers, x, y and z").
- `DroneJobs.collect(level, drone, at, tank)`; the three-argument form stays and means no tank.
- Docs: `docs/CC_PERIPHERALS.md` (Charging Pad), the ROM help pages (`tools/cc_wiki.py --rom`).
- Tests: unit `DroneJobsTest.aCollectorsDustTankIsItsDestinationAndKeepsItsPoint`, `FoundScriptsShippedTest` (the new signature); GameTest `CCDroneJobGameTests` (the job test: a tank position with no tank and one missing a number are refused, a real Dust Tank reads back as the destination).

Not seen in a client: no text a player reads in the game changed; the refusals are CC errors, shown in the test.

## Decisions pending (for the owner)
- `n1221i-da-cc-collect-tank-words` (decided alone): the wording of the two new refusals.
- `n1221i-cc-collect-tank-partial` (question, built as recommended): a tank position given with only one or two of its numbers is an error, not ignored.
