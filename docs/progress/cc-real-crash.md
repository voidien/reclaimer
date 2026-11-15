## A Helm's computer hears its ship crash into a wall (2026-11-15, tests only)
- Closes the known issue of "CC events, PR 6: the Helm": "Not tested: the events as the ship layer itself posts them in a real collision (its own tests cover when they fire)."
- `CCPeripheralGameTests.aHelmsComputerHearsItsShipCrashIntoAWall` (main suite, at 5,000 / 6,400, in a batch of its own, `cc_ship_crash`, whose end puts the crash numbers back as `ship_crash_fast`'s does): a 9 by 9 iron deck with a Helm in its middle and its leading row glass, a computer listening to the Helm, flown at 60 into a stone wall twelve blocks off. The computer hears `vr_ship_hit` against the world (closing 60.0, share 1.0), `vr_ship_rested`, and one `vr_ship_crash` at 60.0 counting 18, the blocks the deck lost; the 9 stone of the wall that broke are nobody's and are not counted. `AeronauticsGameTests.aListeningComputerHearsItsShip` still posts the events itself, for the cases a real hit can't set up.
- `ShipCrashGameTests.setup()` (the crash numbers the batch puts back after it) is open to the package for it.
- **Its own batch, found in the full suite:** in `ship_crash_fast` it passed alone and failed beside the batch's other tests (the hit heard, nothing broken): `aSpeedFromBeforeCrashesWentOffIsNotAHit` turns crashes off for four ticks, and the deck reached the wall in them.
- **Seen to fail:** 2 of 2 faults caught (`tools/fault.py`, cold): the ship's own blocks never taken as crash targets (`ShipCrash`: "the deck lost no blocks", 9 stone broke and the hit was still heard), and `ShipSweeper` posting `ShipHitEvent` only for a stop slower than its least closing speed ("no hit against the world closing at about 60.0").
- Docs: `docs/design/ships-and-stations.md`, CC events "Done, PR 6", names it.
- No game code changed.

## Decisions pending (for the owner)
- None.

## Ideas for the owner
- None.
